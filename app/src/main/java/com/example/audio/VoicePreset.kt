package com.example.audio

import androidx.annotation.StringRes
import com.example.R

enum class VoicePresetId {
    NORMAL,
    GIRL,
    KID,
    MONSTER,
    ROBOT,
    RADIO,
    DEMON,
    HELIUM,
    ALIEN
}

data class DspParameters(
    val pitchFactor: Float = 1.0f,     // 0.55f .. 1.90f
    val echoMix: Float = 0.0f,         // 0.0f .. 0.75f
    val robotize: Float = 0.0f,        // 0.0f .. 1.0f
    val bassBoost: Float = 0.0f,       // 0.0f .. 1.0f
    val brightness: Float = 0.0f,      // 0.0f .. 1.0f
    val radioFilter: Boolean = false,
    val vibratoDepth: Float = 0.0f     // 0.0f .. 1.0f
)

data class VoicePreset(
    val id: VoicePresetId,
    @StringRes val nameRes: Int,
    @StringRes val descRes: Int,
    val defaultParams: DspParameters
)

object VoicePresets {
    val all: List<VoicePreset> = listOf(
        VoicePreset(
            id = VoicePresetId.NORMAL,
            nameRes = R.string.preset_normal,
            descRes = R.string.preset_normal_desc,
            defaultParams = DspParameters(pitchFactor = 1.0f)
        ),
        VoicePreset(
            id = VoicePresetId.GIRL,
            nameRes = R.string.preset_girl,
            descRes = R.string.preset_girl_desc,
            defaultParams = DspParameters(
                pitchFactor = 1.44f,
                brightness = 0.45f
            )
        ),
        VoicePreset(
            id = VoicePresetId.KID,
            nameRes = R.string.preset_kid,
            descRes = R.string.preset_kid_desc,
            defaultParams = DspParameters(
                pitchFactor = 1.72f,
                brightness = 0.55f
            )
        ),
        VoicePreset(
            id = VoicePresetId.MONSTER,
            nameRes = R.string.preset_monster,
            descRes = R.string.preset_monster_desc,
            defaultParams = DspParameters(
                pitchFactor = 0.62f,
                bassBoost = 0.75f,
                echoMix = 0.22f
            )
        ),
        VoicePreset(
            id = VoicePresetId.ROBOT,
            nameRes = R.string.preset_robot,
            descRes = R.string.preset_robot_desc,
            defaultParams = DspParameters(
                pitchFactor = 0.96f,
                robotize = 0.75f
            )
        ),
        VoicePreset(
            id = VoicePresetId.RADIO,
            nameRes = R.string.preset_radio,
            descRes = R.string.preset_radio_desc,
            defaultParams = DspParameters(
                pitchFactor = 1.02f,
                radioFilter = true
            )
        ),
        VoicePreset(
            id = VoicePresetId.DEMON,
            nameRes = R.string.preset_demon,
            descRes = R.string.preset_demon_desc,
            defaultParams = DspParameters(
                pitchFactor = 0.74f,
                echoMix = 0.58f,
                bassBoost = 0.55f
            )
        ),
        VoicePreset(
            id = VoicePresetId.HELIUM,
            nameRes = R.string.preset_helium,
            descRes = R.string.preset_helium_desc,
            defaultParams = DspParameters(
                pitchFactor = 1.62f,
                brightness = 0.60f
            )
        ),
        VoicePreset(
            id = VoicePresetId.ALIEN,
            nameRes = R.string.preset_alien,
            descRes = R.string.preset_alien_desc,
            defaultParams = DspParameters(
                pitchFactor = 1.18f,
                robotize = 0.35f,
                vibratoDepth = 0.75f,
                echoMix = 0.25f
            )
        )
    )

    fun byId(id: VoicePresetId): VoicePreset = all.first { it.id == id }
}
