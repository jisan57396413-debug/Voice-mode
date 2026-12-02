package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class VoiceModExtendedColors(
    val neonLime: Color = NeonLime,
    val deepLime: Color = DeepLime,
    val amberGold: Color = AmberGold,
    val electricViolet: Color = ElectricViolet,
    val surfaceElevated: Color = CarbonSurfaceElevated
)

val LocalVoiceModColors = staticCompositionLocalOf { VoiceModExtendedColors() }

private val VoiceModDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = DeepCyan,
    onPrimaryContainer = SoftCyan,
    secondary = HyperMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = DeepMagenta,
    onSecondaryContainer = SoftMagenta,
    tertiary = NeonLime,
    onTertiary = ObsidianBg,
    tertiaryContainer = DeepLime,
    onTertiaryContainer = NeonLime,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonSurfaceVariant,
    surfaceContainerHigh = CarbonSurfaceElevated,
    outline = CyberOutline,
    outlineVariant = CyberOutline.copy(alpha = 0.5f),
    error = CrimsonAlert,
    onError = TextPrimary
)

val VoiceModShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoiceModTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalVoiceModColors provides VoiceModExtendedColors()
    ) {
        MaterialTheme(
            colorScheme = VoiceModDarkColorScheme,
            typography = VoiceModTypography,
            shapes = VoiceModShapes,
            content = content
        )
    }
}
