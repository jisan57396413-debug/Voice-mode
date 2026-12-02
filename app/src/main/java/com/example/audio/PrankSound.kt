package com.example.audio

import androidx.annotation.StringRes
import com.example.R

enum class SoundCategory {
    ALL,
    GAMING,
    COMEDY,
    CUSTOM
}

enum class SoundAccent {
    CYAN,
    MAGENTA,
    LIME,
    AMBER,
    VIOLET
}

data class BuiltInSound(
    val id: String,
    @StringRes val nameRes: Int,
    val category: SoundCategory,
    val accent: SoundAccent,
    val defaultOverlayPin: Boolean = false
)

data class CustomPrankClip(
    val id: String,
    val name: String,
    val filePath: String,
    val sourcePresetLabel: String,
    val pinnedToOverlay: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

enum class TtsVoiceStyle(
    @StringRes val labelRes: Int,
    val pitch: Float,
    val speechRate: Float
) {
    GIRL(R.string.preset_girl, 1.55f, 1.08f),
    KID(R.string.preset_kid, 1.82f, 1.15f),
    MONSTER(R.string.preset_monster, 0.52f, 0.82f),
    ROBOT(R.string.preset_robot, 0.88f, 0.88f),
    NORMAL(R.string.preset_normal, 1.0f, 1.0f)
}

object BuiltInSounds {
    val all: List<BuiltInSound> = listOf(
        BuiltInSound("omar_fire", R.string.snd_omar_fire, SoundCategory.GAMING, SoundAccent.MAGENTA, true)
    )
}
