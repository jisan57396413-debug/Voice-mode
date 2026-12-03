package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Settings as MaterialSettingsIcon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.LocalAppContext
import com.example.ui.VoiceModViewModel
import com.example.ui.locString
import com.example.ui.rememberLocalizedContext
import com.example.ui.screens.AddSoundScreen
import com.example.ui.screens.OverlayScreen
import com.example.ui.screens.PictureTapScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalVoiceModColors
import com.example.ui.theme.VoiceModTheme

const val ROUTE_PICTURE_TAP = "picture_tap"
const val ROUTE_ADD_SOUND = "add_sound"
const val ROUTE_OVERLAY = "overlay"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoiceModTheme {
                VoiceModApp()
            }
        }
    }
}

@Composable
fun VoiceModApp(
    viewModel: VoiceModViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isBengali by viewModel.isBengali.collectAsStateWithLifecycle()
    val localizedContext = rememberLocalizedContext(isBengali)

    val activePreset by viewModel.activePreset.collectAsStateWithLifecycle()
    val pictureCards by viewModel.pictureCards.collectAsStateWithLifecycle()
    val isExtractingMedia by viewModel.isExtractingMedia.collectAsStateWithLifecycle()
    val playingSoundIds by viewModel.playingSoundIds.collectAsStateWithLifecycle()
    val masterVolume by viewModel.masterVolume.collectAsStateWithLifecycle()
    val speakerBoostEnabled by viewModel.speakerBoostEnabled.collectAsStateWithLifecycle()
    val singleSoundMode by viewModel.singleSoundMode.collectAsStateWithLifecycle()
    val hapticEnabled by viewModel.hapticEnabled.collectAsStateWithLifecycle()
    val isOverlayRunning by viewModel.isOverlayRunning.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasOverlayPermission by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    var showOverlayPermDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                } else true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msgRes ->
            snackbarHostState.showSnackbar(localizedContext.getString(msgRes))
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_PICTURE_TAP

    val openOverlaySettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        runCatching { context.startActivity(intent) }
    }

    val handleLaunchOverlay: () -> Unit = {
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermDialog = true
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            viewModel.startFloatingOverlay()
        }
    }

    CompositionLocalProvider(LocalAppContext provides localizedContext) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                VoiceModTopHeader(
                    isOverlayRunning = isOverlayRunning,
                    isOnAddSound = currentRoute == ROUTE_ADD_SOUND,
                    isOnOverlay = currentRoute == ROUTE_OVERLAY,
                    isOnSettings = currentRoute == ROUTE_SETTINGS,
                    onOpenAddSound = {
                        if (currentRoute != ROUTE_ADD_SOUND) {
                            navController.navigate(ROUTE_ADD_SOUND) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onToggleOverlayScreen = {
                        if (currentRoute == ROUTE_OVERLAY) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(ROUTE_OVERLAY) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onToggleSettingsScreen = {
                        if (currentRoute == ROUTE_SETTINGS) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(ROUTE_SETTINGS) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_PICTURE_TAP
                ) {
                    composable(ROUTE_PICTURE_TAP) {
                        PictureTapScreen(
                            cards = pictureCards,
                            playingSoundIds = playingSoundIds,
                            isExtractingMedia = isExtractingMedia,
                            hapticEnabled = hapticEnabled,
                            onPlayCard = viewModel::playPictureCard,
                            onStopAll = viewModel::stopAllSounds,
                            onPickImageForCard = viewModel::setPictureCardImage,
                            onRenameCard = viewModel::renamePictureCard,
                            onOpenAddSound = {
                                navController.navigate(ROUTE_ADD_SOUND) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(ROUTE_ADD_SOUND) {
                        AddSoundScreen(
                            cards = pictureCards,
                            playingSoundIds = playingSoundIds,
                            isExtractingMedia = isExtractingMedia,
                            onAddFromMedia = viewModel::addSoundCardFromMedia,
                            onPlayCard = viewModel::playPictureCard,
                            onDeleteCards = viewModel::deletePictureCards,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_OVERLAY) {
                        androidx.activity.compose.BackHandler {
                            navController.popBackStack()
                        }
                        OverlayScreen(
                            isOverlayRunning = isOverlayRunning,
                            hasOverlayPermission = hasOverlayPermission,
                            hasMicPermission = hasMicPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            speakerBoostEnabled = speakerBoostEnabled,
                            activePreset = activePreset,
                            onRequestOverlayPermission = openOverlaySettings,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onToggleSpeakerBoost = viewModel::toggleSpeakerBoost,
                            onLaunchOverlay = handleLaunchOverlay,
                            onStopOverlay = viewModel::stopFloatingOverlay
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            isBengali = isBengali,
                            hapticEnabled = hapticEnabled,
                            masterVolume = masterVolume,
                            speakerBoostEnabled = speakerBoostEnabled,
                            singleSoundMode = singleSoundMode,
                            isOverlayRunning = isOverlayRunning,
                            hasOverlayPermission = hasOverlayPermission,
                            hasMicPermission = hasMicPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            cardsCount = pictureCards.size,
                            onSelectBengali = viewModel::setBengali,
                            onHapticChanged = viewModel::setHapticEnabled,
                            onMasterVolumeChanged = viewModel::setMasterVolume,
                            onSpeakerBoostChanged = viewModel::setSpeakerBoostEnabled,
                            onSingleSoundChanged = viewModel::setSingleSoundMode,
                            onStopAllSounds = viewModel::stopAllSounds,
                            onLaunchOverlay = handleLaunchOverlay,
                            onStopOverlay = viewModel::stopFloatingOverlay,
                            onOpenBubbleSetup = {
                                navController.navigate(ROUTE_OVERLAY) {
                                    launchSingleTop = true
                                }
                            },
                            onRequestOverlayPermission = openOverlaySettings,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onOpenAddSound = {
                                navController.navigate(ROUTE_ADD_SOUND) {
                                    launchSingleTop = true
                                }
                            },
                            onRestoreDefaultCard = viewModel::restoreDefaultOmarCard,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        if (showOverlayPermDialog) {
            AlertDialog(
                onDismissRequest = { showOverlayPermDialog = false },
                title = { Text(locString(R.string.overlay_permission_dialog_title)) },
                text = { Text(locString(R.string.overlay_permission_dialog_body)) },
                confirmButton = {
                    Button(
                        onClick = {
                            showOverlayPermDialog = false
                            openOverlaySettings()
                        },
                        modifier = Modifier.testTag("open_overlay_settings_button")
                    ) {
                        Text(locString(R.string.open_settings))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayPermDialog = false }) {
                        Text(locString(R.string.tts_cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun VoiceModTopHeader(
    isOverlayRunning: Boolean,
    isOnAddSound: Boolean,
    isOnOverlay: Boolean,
    isOnSettings: Boolean,
    onOpenAddSound: () -> Unit,
    onToggleOverlayScreen: () -> Unit,
    onToggleSettingsScreen: () -> Unit
) {
    val ext = LocalVoiceModColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .testTag("top_left_corner_logo")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_user_corner_logo),
                    contentDescription = locString(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = locString(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = locString(R.string.header_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Add Sound Button at the top
            Surface(
                onClick = onOpenAddSound,
                color = if (isOnAddSound) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("top_add_sound_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = locString(R.string.add_sound_btn),
                        tint = if (isOnAddSound) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = locString(R.string.add_sound_btn),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOnAddSound) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
                        maxLines = 1
                    )
                }
            }

            // Compact Game Bubble icon button
            Surface(
                onClick = onToggleOverlayScreen,
                color = when {
                    isOverlayRunning -> ext.deepLime
                    isOnOverlay -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (isOverlayRunning) ext.neonLime else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("top_overlay_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BubbleChart,
                        contentDescription = locString(R.string.nav_overlay),
                        tint = if (isOverlayRunning) ext.neonLime else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Settings button
            Surface(
                onClick = onToggleSettingsScreen,
                color = if (isOnSettings) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (isOnSettings) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("top_settings_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MaterialSettingsIcon,
                        contentDescription = locString(R.string.settings_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
