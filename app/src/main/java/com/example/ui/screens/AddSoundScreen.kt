package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PictureSoundCard
import com.example.ui.locString
import com.example.ui.theme.LocalVoiceModColors

@Composable
fun AddSoundScreen(
    cards: List<PictureSoundCard>,
    playingSoundIds: Set<String>,
    isExtractingMedia: Boolean,
    onAddFromMedia: (
        title: String,
        subtitle: String,
        mediaUri: Uri,
        optionalImageUri: Uri?,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onPlayCard: (PictureSoundCard) -> Unit,
    onDeleteCards: (Set<String>) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val ext = LocalVoiceModColors.current
    var soundTitle by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteVoicesDialog by remember { mutableStateOf(false) }

    val videoSubtitle = locString(R.string.upload_video_title)
    val mp3Subtitle = locString(R.string.upload_mp3_title)

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddFromMedia(
                soundTitle.ifBlank { "Video Voice" },
                videoSubtitle,
                uri,
                pickedPhotoUri
            ) { ok ->
                if (ok) onNavigateBack()
            }
        }
    }

    val mp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAddFromMedia(
                soundTitle.ifBlank { "MP3 Sound" },
                mp3Subtitle,
                uri,
                pickedPhotoUri
            ) { ok ->
                if (ok) onNavigateBack()
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Back header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("add_sound_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = locString(R.string.back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = locString(R.string.add_sound_screen_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = locString(R.string.add_sound_screen_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Optional Sound Name + Optional Photo Selector
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = soundTitle,
                            onValueChange = { soundTitle = it },
                            label = { Text(locString(R.string.add_sound_name_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_sound_name_input")
                        )

                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (pickedPhotoUri != null) ext.neonLime else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("add_sound_pick_photo_button")
                        ) {
                            Icon(
                                imageVector = if (pickedPhotoUri != null) Icons.Rounded.CheckCircle else Icons.Rounded.Image,
                                contentDescription = null,
                                tint = if (pickedPhotoUri != null) ext.neonLime else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = locString(R.string.add_sound_pick_photo_optional),
                                color = if (pickedPhotoUri != null) ext.neonLime else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Loading progress while extracting audio
            item {
                AnimatedVisibility(visible = isExtractingMedia) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = locString(R.string.extracting_audio_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // OPTION 1: UPLOAD (Video -> Voice added to first interface)
            item {
                AddSoundOptionCard(
                    title = locString(R.string.upload_video_title),
                    description = locString(R.string.upload_video_desc),
                    icon = Icons.Rounded.VideoLibrary,
                    badgeIcon = Icons.Rounded.CloudUpload,
                    accentColor = MaterialTheme.colorScheme.primary,
                    enabled = !isExtractingMedia,
                    testTag = "add_sound_upload_video_card",
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                )
            }

            // OPTION 2: MP3 (Audio/Voice file -> added to first interface)
            item {
                AddSoundOptionCard(
                    title = locString(R.string.upload_mp3_title),
                    description = locString(R.string.upload_mp3_desc),
                    icon = Icons.Rounded.AudioFile,
                    badgeIcon = Icons.Rounded.MusicNote,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    enabled = !isExtractingMedia,
                    testTag = "add_sound_upload_mp3_card",
                    onClick = {
                        mp3Picker.launch(arrayOf("audio/*"))
                    }
                )
            }

            // OPTION 3: DELETE VOICE (Select one or more voices to delete)
            item {
                AddSoundOptionCard(
                    title = locString(R.string.delete_voice_btn),
                    description = locString(R.string.delete_voice_desc),
                    icon = Icons.Rounded.DeleteOutline,
                    badgeIcon = Icons.Rounded.Checklist,
                    accentColor = MaterialTheme.colorScheme.error,
                    enabled = !isExtractingMedia,
                    testTag = "add_sound_delete_voice_card",
                    onClick = { showDeleteVoicesDialog = true }
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showDeleteVoicesDialog) {
        var selectedDeleteIds by remember(showDeleteVoicesDialog, cards) {
            mutableStateOf(setOf<String>())
        }
        val allSelected = cards.isNotEmpty() && selectedDeleteIds.size == cards.size

        AlertDialog(
            onDismissRequest = { showDeleteVoicesDialog = false },
            title = {
                Text(
                    text = locString(R.string.select_voices_to_delete),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (cards.isEmpty()) {
                    Text(
                        text = locString(R.string.no_voices_to_delete),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    selectedDeleteIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        cards.map { it.id }.toSet()
                                    }
                                },
                                modifier = Modifier.testTag("toggle_select_all_voices_button")
                            ) {
                                Text(
                                    text = locString(
                                        if (allSelected) R.string.deselect_all else R.string.select_all
                                    )
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(cards, key = { it.id }) { card ->
                                val isChecked = selectedDeleteIds.contains(card.id)
                                val isPreviewPlaying = playingSoundIds.contains(card.id) ||
                                    (card.builtInSoundId != null && playingSoundIds.contains(card.builtInSoundId))

                                Surface(
                                    onClick = {
                                        selectedDeleteIds = if (isChecked) {
                                            selectedDeleteIds - card.id
                                        } else {
                                            selectedDeleteIds + card.id
                                        }
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = BorderStroke(
                                        width = if (isChecked) 1.5.dp else 1.dp,
                                        color = if (isChecked) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("delete_voice_row_${card.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedDeleteIds = if (checked) {
                                                    selectedDeleteIds + card.id
                                                } else {
                                                    selectedDeleteIds - card.id
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MaterialTheme.colorScheme.error,
                                                checkmarkColor = MaterialTheme.colorScheme.onError
                                            ),
                                            modifier = Modifier.testTag("delete_checkbox_${card.id}")
                                        )

                                        PictureCardArtwork(
                                            card = card,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = card.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = card.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        IconButton(
                                            onClick = { onPlayCard(card) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("preview_delete_voice_${card.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isPreviewPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                                contentDescription = card.title,
                                                tint = if (isPreviewPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCards(selectedDeleteIds)
                        showDeleteVoicesDialog = false
                    },
                    enabled = selectedDeleteIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_voices_button")
                ) {
                    Text(locString(R.string.delete_selected_count).format(selectedDeleteIds.size))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteVoicesDialog = false }) {
                    Text(locString(R.string.tts_cancel))
                }
            }
        )
    }
}

@Composable
private fun AddSoundOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    badgeIcon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = accentColor.copy(alpha = 0.14f)
        ),
        border = BorderStroke(1.8.dp, accentColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.22f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
