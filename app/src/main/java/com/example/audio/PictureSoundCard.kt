package com.example.audio

enum class PictureAudioType {
    BUILT_IN,
    WAV_FILE,
    TTS_PHRASE
}

data class PictureSoundCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultArtworkKey: String,
    val customImagePath: String? = null,
    val audioType: PictureAudioType = PictureAudioType.BUILT_IN,
    val builtInSoundId: String? = "booyah",
    val wavFilePath: String? = null,
    val ttsText: String? = null,
    val ttsStyle: TtsVoiceStyle = TtsVoiceStyle.NORMAL,
    val pinnedToOverlay: Boolean = true
)
