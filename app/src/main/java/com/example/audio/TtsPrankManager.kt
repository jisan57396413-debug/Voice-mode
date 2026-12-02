package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Wraps Android TextToSpeech so users can generate funny custom voice prank lines
 * in Girl, Kid, Monster, or Robot styles and save them directly to the Soundboard.
 */
class TtsPrankManager(context: Context) {

    private var tts: TextToSpeech? = null
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                val preferred = Locale.getDefault()
                val res = engine.setLanguage(preferred)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                _isReady.value = true
            }
        }
    }

    fun speakPreview(text: String, style: TtsVoiceStyle): Boolean {
        val engine = tts ?: return false
        if (!_isReady.value || text.isBlank()) return false
        if (!configureLanguageForText(engine, text)) {
            // If Bengali voice data isn't installed on this device, avoid silent failure
            return false
        }
        engine.setPitch(style.pitch)
        engine.setSpeechRate(style.speechRate)
        val res = engine.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "preview_${System.currentTimeMillis()}"
        )
        return res == TextToSpeech.SUCCESS
    }

    fun synthesizeToFile(
        text: String,
        style: TtsVoiceStyle,
        outFile: File,
        onComplete: (Boolean) -> Unit
    ) {
        val engine = tts
        if (engine == null || !_isReady.value || text.isBlank()) {
            onComplete(false)
            return
        }
        if (!configureLanguageForText(engine, text)) {
            onComplete(false)
            return
        }
        outFile.parentFile?.mkdirs()
        val utteranceId = UUID.randomUUID().toString()
        engine.setPitch(style.pitch)
        engine.setSpeechRate(style.speechRate)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    onComplete(outFile.exists() && outFile.length() > 44)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) onComplete(false)
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) onComplete(false)
            }
        })

        val params = Bundle()
        val result = engine.synthesizeToFile(text, params, outFile, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            onComplete(false)
        }
    }

    private fun configureLanguageForText(engine: TextToSpeech, text: String): Boolean {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        if (hasBengali) {
            val bnBd = Locale("bn", "BD")
            if (engine.isLanguageAvailable(bnBd) >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = bnBd
                return true
            }
            val bnIn = Locale("bn", "IN")
            if (engine.isLanguageAvailable(bnIn) >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = bnIn
                return true
            }
            return false
        }
        val current = Locale.getDefault()
        if (engine.isLanguageAvailable(current) >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = current
        } else {
            engine.language = Locale.US
        }
        return true
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
