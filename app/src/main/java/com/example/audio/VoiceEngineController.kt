package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.CustomClipRepository
import com.example.data.PictureCardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

/**
 * Shared application-wide coordinator synchronizing VoiceMod state across
 * MainActivity, VoiceModViewModel, and FloatingOverlayService.
 */
class VoiceEngineController private constructor(private val appContext: Context) {

    companion object {
        @Volatile
        private var instance: VoiceEngineController? = null

        fun getInstance(context: Context): VoiceEngineController {
            return instance ?: synchronized(this) {
                instance ?: VoiceEngineController(context.applicationContext).also { instance = it }
            }
        }
    }

    val liveVoiceEngine = LiveVoiceEngine()
    val prankSoundEngine = PrankSoundEngine(appContext)
    val ttsPrankManager = TtsPrankManager(appContext)
    val clipRepository = CustomClipRepository(appContext)
    val pictureCardRepository = PictureCardRepository(appContext)

    private val _activePreset = MutableStateFlow(VoicePresetId.GIRL)
    val activePreset: StateFlow<VoicePresetId> = _activePreset.asStateFlow()

    private val _dspParams = MutableStateFlow(VoicePresets.byId(VoicePresetId.GIRL).defaultParams)
    val dspParams: StateFlow<DspParameters> = _dspParams.asStateFlow()

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _customClips = MutableStateFlow<List<CustomPrankClip>>(emptyList())
    val customClips: StateFlow<List<CustomPrankClip>> = _customClips.asStateFlow()

    private val _pictureCards = MutableStateFlow<List<PictureSoundCard>>(emptyList())
    val pictureCards: StateFlow<List<PictureSoundCard>> = _pictureCards.asStateFlow()

    private val _masterVolume = MutableStateFlow(1.0f)
    val masterVolume: StateFlow<Float> = _masterVolume.asStateFlow()

    private val _speakerBoostEnabled = MutableStateFlow(true)
    val speakerBoostEnabled: StateFlow<Boolean> = _speakerBoostEnabled.asStateFlow()

    private val _singleSoundMode = MutableStateFlow(true)
    val singleSoundMode: StateFlow<Boolean> = _singleSoundMode.asStateFlow()

    private val _hapticEnabled = MutableStateFlow(true)
    val hapticEnabled: StateFlow<Boolean> = _hapticEnabled.asStateFlow()

    init {
        liveVoiceEngine.updateParameters(_dspParams.value)
        _customClips.value = clipRepository.loadClips()
        _pictureCards.value = pictureCardRepository.loadCards()
        prankSoundEngine.speakerBoostEnabled = _speakerBoostEnabled.value
        prankSoundEngine.singleSoundMode = _singleSoundMode.value
    }

    fun selectPreset(presetId: VoicePresetId) {
        _activePreset.value = presetId
        val params = VoicePresets.byId(presetId).defaultParams
        _dspParams.value = params
        liveVoiceEngine.updateParameters(params)
    }

    fun updateDspParams(params: DspParameters) {
        _dspParams.value = params
        liveVoiceEngine.updateParameters(params)
    }

    fun resetPresetParams() {
        val params = VoicePresets.byId(_activePreset.value).defaultParams
        updateDspParams(params)
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _masterVolume.value = clamped
        prankSoundEngine.masterVolume = clamped
    }

    fun setSpeakerBoostEnabled(enabled: Boolean) {
        _speakerBoostEnabled.value = enabled
        prankSoundEngine.speakerBoostEnabled = enabled
    }

    fun toggleSpeakerBoost() {
        setSpeakerBoostEnabled(!_speakerBoostEnabled.value)
    }

    fun setSingleSoundMode(enabled: Boolean) {
        _singleSoundMode.value = enabled
        prankSoundEngine.singleSoundMode = enabled
    }

    fun setHapticEnabled(enabled: Boolean) {
        _hapticEnabled.value = enabled
    }

    fun setOverlayRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun playBuiltInSound(soundId: String) {
        prankSoundEngine.playBuiltIn(soundId)
    }

    fun playCustomClip(clip: CustomPrankClip) {
        prankSoundEngine.playCustomFile(clip.id, clip.filePath)
    }

    fun playPictureCard(card: PictureSoundCard) {
        when (card.audioType) {
            PictureAudioType.WAV_FILE -> {
                val path = card.wavFilePath
                if (path != null && File(path).exists()) {
                    prankSoundEngine.playCustomFile(card.id, path)
                } else {
                    prankSoundEngine.playBuiltIn(card.builtInSoundId ?: "omar_fire", card.id)
                }
            }
            PictureAudioType.TTS_PHRASE -> {
                val spoken = card.ttsText
                val spoke = if (!spoken.isNullOrBlank()) {
                    ttsPrankManager.speakPreview(spoken, card.ttsStyle)
                } else false
                if (!spoke) {
                    prankSoundEngine.playBuiltIn(card.builtInSoundId ?: "omar_fire", card.id)
                }
            }
            PictureAudioType.BUILT_IN -> {
                prankSoundEngine.playBuiltIn(card.builtInSoundId ?: "omar_fire", card.id)
            }
        }
    }

    fun stopAllSounds() {
        prankSoundEngine.stopAll()
        liveVoiceEngine.stopPlayback()
    }

    suspend fun setPictureCardImage(cardId: String, uri: Uri): Boolean {
        val outFile = File(
            pictureCardRepository.imagesDir,
            "img_${cardId}_${System.currentTimeMillis()}.jpg"
        )
        val ok = MediaAudioExtractor.copyImageUriToFile(appContext, uri, outFile)
        if (!ok) return false
        updateCards { list ->
            list.map { card ->
                if (card.id == cardId) {
                    card.customImagePath?.let { old -> runCatching { File(old).delete() } }
                    card.copy(customImagePath = outFile.absolutePath)
                } else card
            }
        }
        return true
    }

    suspend fun setPictureCardMediaAudio(
        cardId: String,
        uri: Uri,
        sourceLabel: String
    ): Boolean {
        val outWav = File(
            pictureCardRepository.audioDir,
            "media_${cardId}_${System.currentTimeMillis()}.wav"
        )
        val ok = MediaAudioExtractor.extractAudioToWav(appContext, uri, outWav)
        if (!ok) return false
        updateCards { list ->
            list.map { card ->
                if (card.id == cardId) {
                    card.wavFilePath?.let { old -> runCatching { File(old).delete() } }
                    card.copy(
                        audioType = PictureAudioType.WAV_FILE,
                        wavFilePath = outWav.absolutePath,
                        subtitle = sourceLabel
                    )
                } else card
            }
        }
        return true
    }

    fun assignRecordedAudioToCard(cardId: String, label: String): Boolean {
        val outWav = File(
            pictureCardRepository.audioDir,
            "rec_${cardId}_${System.currentTimeMillis()}.wav"
        )
        val ok = liveVoiceEngine.exportRecordedModdedWav(outWav)
        if (!ok) return false
        updateCards { list ->
            list.map { card ->
                if (card.id == cardId) {
                    card.wavFilePath?.let { old -> runCatching { File(old).delete() } }
                    card.copy(
                        audioType = PictureAudioType.WAV_FILE,
                        wavFilePath = outWav.absolutePath,
                        subtitle = label
                    )
                } else card
            }
        }
        return true
    }

    fun assignTtsToCard(
        cardId: String,
        text: String,
        style: TtsVoiceStyle,
        subtitleLabel: String
    ) {
        updateCards { list ->
            list.map { card ->
                if (card.id == cardId) {
                    card.copy(
                        audioType = PictureAudioType.TTS_PHRASE,
                        ttsText = text,
                        ttsStyle = style,
                        subtitle = subtitleLabel
                    )
                } else card
            }
        }
    }

    fun assignBuiltInToCard(cardId: String, soundId: String, subtitleLabel: String) {
        updateCards { list ->
            list.map { card ->
                if (card.id == cardId) {
                    card.copy(
                        audioType = PictureAudioType.BUILT_IN,
                        builtInSoundId = soundId,
                        subtitle = subtitleLabel
                    )
                } else card
            }
        }
    }

    fun updatePictureCardTitle(cardId: String, title: String) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return
        updateCards { list ->
            list.map { if (it.id == cardId) it.copy(title = cleaned) else it }
        }
    }

    fun togglePictureCardPin(cardId: String) {
        updateCards { list ->
            list.map { if (it.id == cardId) it.copy(pinnedToOverlay = !it.pinnedToOverlay) else it }
        }
    }

    fun addPictureCard(title: String): PictureSoundCard {
        val newCard = PictureSoundCard(
            id = "card_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Custom Prank" },
            subtitle = "Tap picture to play",
            defaultArtworkKey = "fire_gamer",
            audioType = PictureAudioType.BUILT_IN,
            builtInSoundId = "omar_fire",
            pinnedToOverlay = true
        )
        updateCards { list -> listOf(newCard) + list }
        return newCard
    }

    suspend fun importMediaClipToSoundboard(uri: Uri, name: String, sourceLabel: String): CustomPrankClip? {
        val id = UUID.randomUUID().toString().take(8)
        val outWav = File(clipRepository.clipsDir, "media_$id.wav")
        val ok = MediaAudioExtractor.extractAudioToWav(appContext, uri, outWav)
        if (!ok) return null
        val clip = CustomPrankClip(
            id = id,
            name = name.trim().ifBlank { "My Voice" },
            filePath = outWav.absolutePath,
            sourcePresetLabel = sourceLabel,
            pinnedToOverlay = true
        )
        val updated = listOf(clip) + _customClips.value
        _customClips.value = updated
        clipRepository.saveClips(updated)
        return clip
    }

    suspend fun addPictureCardFromMedia(
        title: String,
        subtitle: String,
        mediaUri: Uri,
        optionalImageUri: Uri?
    ): PictureSoundCard? {
        val cardId = "card_${UUID.randomUUID().toString().take(8)}"
        val outWav = File(
            pictureCardRepository.audioDir,
            "media_${cardId}_${System.currentTimeMillis()}.wav"
        )
        val audioOk = MediaAudioExtractor.extractAudioToWav(appContext, mediaUri, outWav)
        if (!audioOk) return null

        var customImgPath: String? = null
        if (optionalImageUri != null) {
            val outImg = File(
                pictureCardRepository.imagesDir,
                "img_${cardId}_${System.currentTimeMillis()}.jpg"
            )
            if (MediaAudioExtractor.copyImageUriToFile(appContext, optionalImageUri, outImg)) {
                customImgPath = outImg.absolutePath
            }
        }

        val newCard = PictureSoundCard(
            id = cardId,
            title = title.trim().ifBlank { "Custom Voice" },
            subtitle = subtitle,
            defaultArtworkKey = "fire_gamer",
            customImagePath = customImgPath,
            audioType = PictureAudioType.WAV_FILE,
            wavFilePath = outWav.absolutePath,
            pinnedToOverlay = true
        )
        updateCards { list -> listOf(newCard) + list }
        return newCard
    }

    fun deletePictureCard(cardId: String) {
        deletePictureCards(setOf(cardId))
    }

    fun deletePictureCards(cardIds: Set<String>) {
        if (cardIds.isEmpty()) return
        prankSoundEngine.stopAll()
        updateCards { list ->
            list.filter { it.id in cardIds }.forEach { target ->
                target.customImagePath?.let { runCatching { File(it).delete() } }
                target.wavFilePath?.let { runCatching { File(it).delete() } }
            }
            list.filterNot { it.id in cardIds }
        }
    }

    fun restoreDefaultOmarCard(): Boolean {
        val defaultCard = pictureCardRepository.defaultCards().firstOrNull() ?: return false
        if (_pictureCards.value.any { it.id == defaultCard.id }) return false
        updateCards { list -> listOf(defaultCard) + list }
        return true
    }

    private fun updateCards(transform: (List<PictureSoundCard>) -> List<PictureSoundCard>) {
        val updated = transform(_pictureCards.value)
        _pictureCards.value = updated
        pictureCardRepository.saveCards(updated)
    }

    fun saveRecordedClip(name: String, presetLabel: String): CustomPrankClip? {
        val id = UUID.randomUUID().toString().take(8)
        val outFile = File(clipRepository.clipsDir, "rec_$id.wav")
        val ok = liveVoiceEngine.exportRecordedModdedWav(outFile)
        if (!ok) return null
        val clip = CustomPrankClip(
            id = id,
            name = name.trim().ifBlank { "Prank Clip" },
            filePath = outFile.absolutePath,
            sourcePresetLabel = presetLabel,
            pinnedToOverlay = true
        )
        val updated = listOf(clip) + _customClips.value
        _customClips.value = updated
        clipRepository.saveClips(updated)
        return clip
    }

    fun createTtsClip(
        buttonName: String,
        spokenText: String,
        style: TtsVoiceStyle,
        styleLabel: String,
        onDone: (CustomPrankClip?) -> Unit
    ) {
        val id = UUID.randomUUID().toString().take(8)
        val outFile = File(clipRepository.clipsDir, "tts_$id.wav")
        ttsPrankManager.synthesizeToFile(spokenText, style, outFile) { success ->
            if (!success) {
                onDone(null)
                return@synthesizeToFile
            }
            val clip = CustomPrankClip(
                id = id,
                name = buttonName.trim().ifBlank { spokenText.take(18) },
                filePath = outFile.absolutePath,
                sourcePresetLabel = styleLabel,
                pinnedToOverlay = true
            )
            val updated = listOf(clip) + _customClips.value
            _customClips.value = updated
            clipRepository.saveClips(updated)
            onDone(clip)
        }
    }

    fun togglePinToOverlay(clipId: String) {
        val updated = _customClips.value.map {
            if (it.id == clipId) it.copy(pinnedToOverlay = !it.pinnedToOverlay) else it
        }
        _customClips.value = updated
        clipRepository.saveClips(updated)
    }

    fun deleteClip(clip: CustomPrankClip) {
        val updated = _customClips.value.filterNot { it.id == clip.id }
        _customClips.value = updated
        clipRepository.saveClips(updated)
        clipRepository.deleteClipFile(clip)
    }
}
