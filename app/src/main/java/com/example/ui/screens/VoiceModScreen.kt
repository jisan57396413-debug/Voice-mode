package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.DspParameters
import com.example.audio.VoicePreset
import com.example.audio.VoicePresetId
import com.example.audio.VoicePresets
import com.example.ui.locString
import com.example.ui.theme.LocalVoiceModColors
import java.util.Locale

@Composable
fun VoiceModScreen(
    activePreset: VoicePresetId,
    dspParams: DspParameters,
    isLiveMicActive: Boolean,
    isRecording: Boolean,
    isPlayingRecorded: Boolean,
    hasRecording: Boolean,
    recordingDurationSec: Float,
    waveformBars: List<Float>,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectPreset: (VoicePresetId) -> Unit,
    onUpdateDsp: (DspParameters) -> Unit,
    onResetDsp: () -> Unit,
    onToggleLiveMic: () -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePlayRecorded: () -> Unit,
    onSaveRecordedClip: (name: String, presetLabel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val extColors = LocalVoiceModColors.current
    var showSaveDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 600.dp
        val presetColumns = if (isWide) 4 else 3

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Studio Card with Live Waveform + Primary Mic Actions
            item {
                StudioHeroCard(
                    activePreset = activePreset,
                    dspParams = dspParams,
                    isLiveMicActive = isLiveMicActive,
                    isRecording = isRecording,
                    isPlayingRecorded = isPlayingRecorded,
                    hasRecording = hasRecording,
                    recordingDurationSec = recordingDurationSec,
                    waveformBars = waveformBars,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = onRequestMicPermission,
                    onToggleLiveMic = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleLiveMic()
                    },
                    onToggleRecord = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleRecord()
                    },
                    onTogglePlayRecorded = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayRecorded()
                    },
                    onOpenSaveDialog = { showSaveDialog = true }
                )
            }

            // 2. Mic Permission Warning Banner (if not granted yet)
            if (!hasMicPermission) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = locString(R.string.mic_permission_needed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = onRequestMicPermission,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("grant_mic_button")
                            ) {
                                Text(locString(R.string.grant_permission))
                            }
                        }
                    }
                }
            }

            // 3. Voice Effects Grid
            item {
                Text(
                    text = locString(R.string.voice_presets_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                val rows = VoicePresets.all.chunked(presetColumns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                VoicePresetCard(
                                    preset = preset,
                                    isSelected = preset.id == activePreset,
                                    accentColor = presetAccentColor(preset.id, extColors),
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPreset(preset.id)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(presetColumns - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Fine-Tune DSP Sliders
            item {
                DspFineTuneCard(
                    dspParams = dspParams,
                    onUpdateDsp = onUpdateDsp,
                    onResetDsp = onResetDsp
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSaveDialog) {
        val activePresetName = locString(VoicePresets.byId(activePreset).nameRes)
        SavePrankClipDialog(
            defaultName = "$activePresetName ${locString(R.string.default_clip_name)}",
            onDismiss = { showSaveDialog = false },
            onConfirm = { clipName ->
                showSaveDialog = false
                onSaveRecordedClip(clipName, activePresetName)
            }
        )
    }
}

@Composable
private fun StudioHeroCard(
    activePreset: VoicePresetId,
    dspParams: DspParameters,
    isLiveMicActive: Boolean,
    isRecording: Boolean,
    isPlayingRecorded: Boolean,
    hasRecording: Boolean,
    recordingDurationSec: Float,
    waveformBars: List<Float>,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleLiveMic: () -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePlayRecorded: () -> Unit,
    onOpenSaveDialog: () -> Unit
) {
    val activeMeta = VoicePresets.byId(activePreset)
    val extColors = LocalVoiceModColors.current

    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLiveMicActive) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Generated Hero Art Banner
            Image(
                painter = painterResource(id = R.drawable.img_studio_banner_1796214863109),
                contentDescription = locString(R.string.hero_title),
                contentScale = ContentScale.Crop,
                alpha = 0.32f,
                modifier = Modifier.matchParentSize()
            )
            // Scrim for crisp text contrast
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = locString(R.string.hero_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = locString(R.string.hero_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = "${locString(activeMeta.nameRes)} · ${
                                String.format(Locale.US, "%.2fx", dspParams.pitchFactor)
                            }",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Live Animated Neon Waveform Visualizer
                NeonWaveformVisualizer(
                    bars = waveformBars,
                    isActive = isLiveMicActive || isRecording || isPlayingRecorded,
                    activeColor = when {
                        isRecording -> MaterialTheme.colorScheme.error
                        isLiveMicActive -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )

                // Primary Live Mic CTA + Record CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (!hasMicPermission) onRequestMicPermission() else onToggleLiveMic()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiveMicActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (isLiveMicActive) {
                                MaterialTheme.colorScheme.onSecondary
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            }
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("live_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isLiveMicActive) Icons.Rounded.Stop else Icons.Rounded.Hearing,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = locString(
                                if (isLiveMicActive) R.string.live_mic_stop else R.string.live_mic_start
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            if (!hasMicPermission) onRequestMicPermission() else onToggleRecord()
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isRecording) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("record_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) {
                                "${locString(R.string.stop_recording)} ${String.format(Locale.US, "%.1fs", recordingDurationSec)}"
                            } else {
                                locString(R.string.record_prank)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Modded Playback & Save Deck when user has recorded a voice sample
                AnimatedVisibility(visible = hasRecording && !isRecording) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extColors.neonLime.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = locString(R.string.recorded_ready),
                                style = MaterialTheme.typography.bodySmall,
                                color = extColors.neonLime
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onTogglePlayRecorded,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extColors.neonLime,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("play_modded_button")
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingRecorded) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = locString(
                                            if (isPlayingRecorded) R.string.stop_playback else R.string.play_transformed
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenSaveDialog,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("save_clip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = locString(R.string.save_as_button),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = locString(R.string.live_mic_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NeonWaveformVisualizer(
    bars: List<Float>,
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val idleColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f))
            .border(
                width = 1.dp,
                color = if (isActive) activeColor.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.small
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = bars.size.coerceAtLeast(1)
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
            val centerY = size.height / 2f

            bars.forEachIndexed { index, amp ->
                val clamped = if (isActive) amp.coerceIn(0.10f, 1f) else 0.12f
                val barHeight = (size.height * clamped).coerceAtLeast(4f)
                val x = index * (barWidth + gap)
                val topY = centerY - barHeight / 2f
                val barColor = if (isActive) {
                    activeColor.copy(alpha = (0.45f + clamped * 0.55f).coerceIn(0.4f, 1f))
                } else {
                    idleColor.copy(alpha = 0.5f)
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

@Composable
private fun VoicePresetCard(
    preset: VoicePreset,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = 0.18f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        label = "preset_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant,
        label = "preset_border"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "preset_scale"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("preset_card_${preset.id.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size((38 * iconScale).dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isSelected) 0.28f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = presetIcon(preset.id),
                    contentDescription = locString(preset.nameRes),
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = locString(preset.nameRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = locString(preset.descRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DspFineTuneCard(
    dspParams: DspParameters,
    onUpdateDsp: (DspParameters) -> Unit,
    onResetDsp: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = locString(R.string.dsp_controls_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onResetDsp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dsp_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(locString(R.string.dsp_reset))
                }
            }

            DspSliderRow(
                label = locString(R.string.dsp_pitch),
                valueLabel = String.format(Locale.US, "%.2fx", dspParams.pitchFactor),
                value = dspParams.pitchFactor,
                range = 0.55f..1.90f,
                accentColor = MaterialTheme.colorScheme.primary,
                onValueChange = { onUpdateDsp(dspParams.copy(pitchFactor = it)) }
            )

            DspSliderRow(
                label = locString(R.string.dsp_echo),
                valueLabel = "${(dspParams.echoMix * 100).toInt()}%",
                value = dspParams.echoMix,
                range = 0f..0.75f,
                accentColor = MaterialTheme.colorScheme.secondary,
                onValueChange = { onUpdateDsp(dspParams.copy(echoMix = it)) }
            )

            DspSliderRow(
                label = locString(R.string.dsp_robot),
                valueLabel = "${(dspParams.robotize * 100).toInt()}%",
                value = dspParams.robotize,
                range = 0f..1f,
                accentColor = LocalVoiceModColors.current.electricViolet,
                onValueChange = { onUpdateDsp(dspParams.copy(robotize = it)) }
            )

            DspSliderRow(
                label = locString(R.string.dsp_bass),
                valueLabel = "${(dspParams.bassBoost * 100).toInt()}%",
                value = dspParams.bassBoost,
                range = 0f..1f,
                accentColor = LocalVoiceModColors.current.amberGold,
                onValueChange = { onUpdateDsp(dspParams.copy(bassBoost = it)) }
            )
        }
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
    }
}

@Composable
private fun SavePrankClipDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(locString(R.string.save_clip_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(locString(R.string.save_clip_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_clip_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                modifier = Modifier.testTag("confirm_save_clip_button")
            ) {
                Text(locString(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(locString(R.string.tts_cancel))
            }
        }
    )
}

private fun presetIcon(id: VoicePresetId): ImageVector = when (id) {
    VoicePresetId.NORMAL -> Icons.Rounded.Mic
    VoicePresetId.GIRL -> Icons.Rounded.Face3
    VoicePresetId.KID -> Icons.Rounded.ChildCare
    VoicePresetId.MONSTER -> Icons.Rounded.Whatshot
    VoicePresetId.ROBOT -> Icons.Rounded.SmartToy
    VoicePresetId.RADIO -> Icons.Rounded.Radio
    VoicePresetId.DEMON -> Icons.Rounded.TheaterComedy
    VoicePresetId.HELIUM -> Icons.Rounded.AutoAwesome
    VoicePresetId.ALIEN -> Icons.Rounded.GraphicEq
}

@Composable
private fun presetAccentColor(
    id: VoicePresetId,
    ext: com.example.ui.theme.VoiceModExtendedColors
): Color = when (id) {
    VoicePresetId.NORMAL -> MaterialTheme.colorScheme.onSurface
    VoicePresetId.GIRL -> MaterialTheme.colorScheme.secondary
    VoicePresetId.KID -> ext.amberGold
    VoicePresetId.MONSTER -> MaterialTheme.colorScheme.error
    VoicePresetId.ROBOT -> MaterialTheme.colorScheme.primary
    VoicePresetId.RADIO -> ext.neonLime
    VoicePresetId.DEMON -> ext.electricViolet
    VoicePresetId.HELIUM -> MaterialTheme.colorScheme.primary
    VoicePresetId.ALIEN -> ext.neonLime
}
