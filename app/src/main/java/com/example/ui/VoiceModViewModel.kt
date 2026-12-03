package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.CustomPrankClip
import com.example.audio.DspParameters
import com.example.audio.PictureSoundCard
import com.example.audio.SoundCategory
import com.example.audio.TtsVoiceStyle
import com.example.audio.VoiceEngineController
import com.example.audio.VoicePresetId
import com.example.audio.VoicePresets
import com.example.overlay.FloatingOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

private val Context.voiceModDataStore by preferencesDataStore(name = "voicemod_prefs")

class VoiceModViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private val KEY_IS_BENGALI = booleanPreferencesKey("is_bengali")
        private val KEY_MASTER_VOLUME = floatPreferencesKey("master_volume")
        private val KEY_SPEAKER_BOOST = booleanPreferencesKey("speaker_boost")
        private val KEY_SINGLE_SOUND = booleanPreferencesKey("single_sound_mode")
        private val KEY_HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
    }

    private val appContext = application.applicationContext
    private val controller = VoiceEngineController.getInstance(appContext)

    val activePreset: StateFlow<VoicePresetId> = controller.activePreset
    val dspParams: StateFlow<DspParameters> = controller.dspParams
    val isLiveMicActive: StateFlow<Boolean> = controller.liveVoiceEngine.isLiveMicActive
    val isRecording: StateFlow<Boolean> = controller.liveVoiceEngine.isRecording
    val isPlayingRecorded: StateFlow<Boolean> = controller.liveVoiceEngine.isPlayingRecorded
    val hasRecording: StateFlow<Boolean> = controller.liveVoiceEngine.hasRecording
    val recordingDurationSec: StateFlow<Float> = controller.liveVoiceEngine.recordingDurationSec
    val waveformBars: StateFlow<List<Float>> = controller.liveVoiceEngine.waveformBars

    val customClips: StateFlow<List<CustomPrankClip>> = controller.customClips
    val pictureCards: StateFlow<List<PictureSoundCard>> = controller.pictureCards
    val playingSoundIds: StateFlow<Set<String>> = controller.prankSoundEngine.playingIds
    val masterVolume: StateFlow<Float> = controller.masterVolume
    val speakerBoostEnabled: StateFlow<Boolean> = controller.speakerBoostEnabled
    val singleSoundMode: StateFlow<Boolean> = controller.singleSoundMode
    val hapticEnabled: StateFlow<Boolean> = controller.hapticEnabled
    val isOverlayRunning: StateFlow<Boolean> = controller.isOverlayRunning
    val isTtsReady: StateFlow<Boolean> = controller.ttsPrankManager.isReady

    private val _selectedCategory = MutableStateFlow(SoundCategory.ALL)
    val selectedCategory: StateFlow<SoundCategory> = _selectedCategory.asStateFlow()

    private val _isBengali = MutableStateFlow(true)
    val isBengali: StateFlow<Boolean> = _isBengali.asStateFlow()

    private val _isSavingTts = MutableStateFlow(false)
    val isSavingTts: StateFlow<Boolean> = _isSavingTts.asStateFlow()

    private val _isExtractingMedia = MutableStateFlow(false)
    val isExtractingMedia: StateFlow<Boolean> = _isExtractingMedia.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<Int> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            appContext.voiceModDataStore.data.collect { prefs ->
                _isBengali.value = prefs[KEY_IS_BENGALI] ?: true
                controller.setMasterVolume(prefs[KEY_MASTER_VOLUME] ?: 1.0f)
                controller.setSpeakerBoostEnabled(prefs[KEY_SPEAKER_BOOST] ?: true)
                controller.setSingleSoundMode(prefs[KEY_SINGLE_SOUND] ?: true)
                controller.setHapticEnabled(prefs[KEY_HAPTIC_ENABLED] ?: true)
            }
        }
    }

    fun setBengali(bn: Boolean) {
        _isBengali.value = bn
        viewModelScope.launch {
            appContext.voiceModDataStore.edit { prefs ->
                prefs[KEY_IS_BENGALI] = bn
            }
        }
    }

    fun toggleLanguage() {
        setBengali(!_isBengali.value)
    }

    fun selectPreset(presetId: VoicePresetId) {
        controller.selectPreset(presetId)
    }

    fun updateDspParams(params: DspParameters) {
        controller.updateDspParams(params)
    }

    fun resetDspParams() {
        controller.resetPresetParams()
    }

    fun toggleLiveMic() {
        if (isLiveMicActive.value) {
            controller.liveVoiceEngine.stopLiveMic()
        } else {
            if (!controller.liveVoiceEngine.startLiveMic()) {
                _snackbarEvents.tryEmit(R.string.mic_init_error_toast)
            }
        }
    }

    fun toggleRecording() {
        if (isRecording.value) {
            controller.liveVoiceEngine.stopRecording()
        } else {
            if (!controller.liveVoiceEngine.startRecording()) {
                _snackbarEvents.tryEmit(R.string.mic_init_error_toast)
            }
        }
    }

    fun toggleRecordedPlayback() {
        controller.liveVoiceEngine.playRecordedModded()
    }

    fun saveRecordedClip(name: String, presetLabel: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = controller.saveRecordedClip(name, presetLabel)
            if (saved != null) {
                _snackbarEvents.tryEmit(R.string.clip_saved_toast)
            }
        }
    }

    fun playPictureCard(card: PictureSoundCard) {
        controller.playPictureCard(card)
    }

    fun setPictureCardImage(cardId: String, uri: Uri) {
        viewModelScope.launch {
            val ok = controller.setPictureCardImage(cardId, uri)
            _snackbarEvents.tryEmit(if (ok) R.string.picture_updated_toast else R.string.media_error_toast)
        }
    }

    fun importVideoOrAudioForCard(cardId: String, uri: Uri, sourceLabel: String) {
        viewModelScope.launch {
            _isExtractingMedia.value = true
            val ok = controller.setPictureCardMediaAudio(cardId, uri, sourceLabel)
            _isExtractingMedia.value = false
            _snackbarEvents.tryEmit(if (ok) R.string.audio_imported_toast else R.string.media_error_toast)
        }
    }

    fun addSoundCardFromMedia(
        title: String,
        subtitle: String,
        mediaUri: Uri,
        optionalImageUri: Uri?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isExtractingMedia.value = true
            val card = controller.addPictureCardFromMedia(
                title = title,
                subtitle = subtitle,
                mediaUri = mediaUri,
                optionalImageUri = optionalImageUri
            )
            _isExtractingMedia.value = false
            _snackbarEvents.tryEmit(if (card != null) R.string.sound_added_home_toast else R.string.media_error_toast)
            onComplete(card != null)
        }
    }

    fun assignRecordedAudioToCard(cardId: String, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = controller.assignRecordedAudioToCard(cardId, label)
            if (ok) {
                _snackbarEvents.tryEmit(R.string.audio_imported_toast)
            }
        }
    }

    fun assignTtsToCard(cardId: String, text: String, style: TtsVoiceStyle, subtitleLabel: String) {
        controller.assignTtsToCard(cardId, text, style, subtitleLabel)
        _snackbarEvents.tryEmit(R.string.audio_imported_toast)
    }

    fun assignBuiltInToCard(cardId: String, soundId: String, subtitleLabel: String) {
        controller.assignBuiltInToCard(cardId, soundId, subtitleLabel)
        _snackbarEvents.tryEmit(R.string.audio_imported_toast)
    }

    fun renamePictureCard(cardId: String, title: String) {
        controller.updatePictureCardTitle(cardId, title)
    }

    fun togglePictureCardPin(cardId: String) {
        controller.togglePictureCardPin(cardId)
    }

    fun addPictureCard(title: String) {
        controller.addPictureCard(title)
    }

    fun deletePictureCard(cardId: String) {
        controller.deletePictureCard(cardId)
    }

    fun deletePictureCards(cardIds: Set<String>) {
        if (cardIds.isEmpty()) return
        controller.deletePictureCards(cardIds)
        _snackbarEvents.tryEmit(R.string.voices_deleted_toast)
    }

    fun selectCategory(category: SoundCategory) {
        _selectedCategory.value = category
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        controller.setMasterVolume(clamped)
        viewModelScope.launch {
            appContext.voiceModDataStore.edit { prefs ->
                prefs[KEY_MASTER_VOLUME] = clamped
            }
        }
    }

    fun setSpeakerBoostEnabled(enabled: Boolean) {
        controller.setSpeakerBoostEnabled(enabled)
        viewModelScope.launch {
            appContext.voiceModDataStore.edit { prefs ->
                prefs[KEY_SPEAKER_BOOST] = enabled
            }
        }
    }

    fun toggleSpeakerBoost() {
        setSpeakerBoostEnabled(!speakerBoostEnabled.value)
    }

    fun setSingleSoundMode(enabled: Boolean) {
        controller.setSingleSoundMode(enabled)
        viewModelScope.launch {
            appContext.voiceModDataStore.edit { prefs ->
                prefs[KEY_SINGLE_SOUND] = enabled
            }
        }
    }

    fun setHapticEnabled(enabled: Boolean) {
        controller.setHapticEnabled(enabled)
        viewModelScope.launch {
            appContext.voiceModDataStore.edit { prefs ->
                prefs[KEY_HAPTIC_ENABLED] = enabled
            }
        }
    }

    fun restoreDefaultOmarCard() {
        val restored = controller.restoreDefaultOmarCard()
        _snackbarEvents.tryEmit(
            if (restored) R.string.settings_restored_toast else R.string.settings_already_present_toast
        )
    }

    fun playBuiltInSound(soundId: String) {
        controller.playBuiltInSound(soundId)
    }

    fun playCustomClip(clip: CustomPrankClip) {
        controller.playCustomClip(clip)
    }

    fun importMediaClipToSoundboard(uri: Uri, name: String, sourceLabel: String) {
        viewModelScope.launch {
            _isExtractingMedia.value = true
            val clip = controller.importMediaClipToSoundboard(uri, name, sourceLabel)
            _isExtractingMedia.value = false
            _snackbarEvents.tryEmit(if (clip != null) R.string.clip_saved_toast else R.string.media_error_toast)
        }
    }

    fun stopAllSounds() {
        controller.stopAllSounds()
    }

    fun previewTts(text: String, style: TtsVoiceStyle) {
        val ok = controller.ttsPrankManager.speakPreview(text, style)
        if (!ok) {
            _snackbarEvents.tryEmit(R.string.tts_unavailable_toast)
        }
    }

    fun saveTtsClip(
        buttonName: String,
        spokenText: String,
        style: TtsVoiceStyle,
        styleLabel: String,
        onComplete: (Boolean) -> Unit
    ) {
        _isSavingTts.value = true
        controller.createTtsClip(buttonName, spokenText, style, styleLabel) { clip ->
            viewModelScope.launch(Dispatchers.Main) {
                _isSavingTts.value = false
                if (clip != null) {
                    _snackbarEvents.tryEmit(R.string.clip_saved_toast)
                } else {
                    _snackbarEvents.tryEmit(R.string.tts_unavailable_toast)
                }
                onComplete(clip != null)
            }
        }
    }

    fun togglePinToOverlay(clipId: String) {
        controller.togglePinToOverlay(clipId)
    }

    fun deleteClip(clip: CustomPrankClip) {
        controller.deleteClip(clip)
    }

    fun createShareIntent(clip: CustomPrankClip): Intent? {
        val file = File(clip.filePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, clip.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun startFloatingOverlay() {
        FloatingOverlayService.start(appContext)
    }

    fun stopFloatingOverlay() {
        FloatingOverlayService.stop(appContext)
    }

    fun getActivePresetNameRes(): Int {
        return VoicePresets.byId(activePreset.value).nameRes
    }
}
