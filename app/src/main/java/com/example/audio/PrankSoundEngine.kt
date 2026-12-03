package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural audio synthesizer and low-latency PCM player for built-in gaming prank
 * sound effects and custom WAV prank clips.
 */
class PrankSoundEngine(private val context: Context) {

    companion object {
        private const val SR = 22050
        private const val BOOST_GAIN_MB = 1000
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, ShortArray>()
    private val activeTracks = CopyOnWriteArrayList<AudioTrack>()
    private val activePlayers = ConcurrentHashMap<String, MediaPlayer>()
    private val activeEnhancers = ConcurrentHashMap<Int, LoudnessEnhancer>()

    private val _playingIds = MutableStateFlow<Set<String>>(emptySet())
    val playingIds: StateFlow<Set<String>> = _playingIds.asStateFlow()

    @Volatile
    var masterVolume: Float = 1.0f

    @Volatile
    var speakerBoostEnabled: Boolean = true

    @Volatile
    var singleSoundMode: Boolean = true

    fun playBuiltIn(id: String, extraPlayingTag: String? = null) {
        val tag = extraPlayingTag ?: id
        if (id == "omar_fire") {
            playRawResource(tag, R.raw.omar_fire_voice)
            return
        }
        scope.launch {
            if (singleSoundMode) stopAll()
            val pcm = cache.getOrPut(id) { synthesizeSound(id) }
            playPcm(tag, SR, pcm)
        }
    }

    fun playRawResource(tag: String, rawResId: Int) {
        scope.launch {
            if (singleSoundMode) {
                stopAll()
            } else {
                // Stop previous instance of the same clip so rapid re-tap restarts cleanly
                activePlayers.remove(tag)?.let { prev ->
                    releaseEnhancer(runCatching { prev.audioSessionId }.getOrDefault(0))
                    runCatching { prev.stop() }
                    runCatching { prev.release() }
                }
            }

            val player = try {
                MediaPlayer.create(
                    context.applicationContext,
                    rawResId,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                    0
                )
            } catch (_: Throwable) {
                null
            } ?: run {
                runCatching { MediaPlayer.create(context.applicationContext, rawResId) }.getOrNull()
            } ?: return@launch

            val vol = masterVolume.coerceIn(0f, 1f)
            runCatching { player.setVolume(vol, vol) }

            val sessionId = runCatching { player.audioSessionId }.getOrDefault(0)
            attachBoostIfEnabled(sessionId)

            activePlayers[tag] = player
            _playingIds.value = _playingIds.value + tag

            player.setOnCompletionListener { mp ->
                activePlayers.remove(tag, mp)
                _playingIds.value = _playingIds.value - tag
                releaseEnhancer(sessionId)
                runCatching { mp.release() }
            }
            player.setOnErrorListener { mp, _, _ ->
                activePlayers.remove(tag, mp)
                _playingIds.value = _playingIds.value - tag
                releaseEnhancer(sessionId)
                runCatching { mp.release() }
                true
            }
            runCatching { player.start() }
        }
    }

    fun playCustomFile(id: String, filePath: String) {
        scope.launch {
            if (singleSoundMode) stopAll()
            val loaded = WavFileUtil.readWavPcm(File(filePath)) ?: return@launch
            playPcm(id, loaded.first, loaded.second)
        }
    }

    fun stopAll() {
        val players = activePlayers.values.toList()
        activePlayers.clear()
        players.forEach { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }

        val enhancers = activeEnhancers.values.toList()
        activeEnhancers.clear()
        enhancers.forEach { le -> runCatching { le.release() } }

        val snapshot = activeTracks.toList()
        activeTracks.clear()
        _playingIds.value = emptySet()
        snapshot.forEach { track ->
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun attachBoostIfEnabled(audioSessionId: Int) {
        if (!speakerBoostEnabled || audioSessionId <= 0) return
        runCatching {
            activeEnhancers.remove(audioSessionId)?.let { old -> runCatching { old.release() } }
            LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(BOOST_GAIN_MB)
                enabled = true
                activeEnhancers[audioSessionId] = this
            }
        }
    }

    private fun releaseEnhancer(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        activeEnhancers.remove(audioSessionId)?.let { le ->
            runCatching { le.release() }
        }
    }

    private fun playPcm(id: String, sampleRate: Int, pcm: ShortArray) {
        if (pcm.isEmpty()) return

        while (activeTracks.size >= 4) {
            val oldest = activeTracks.firstOrNull() ?: break
            activeTracks.remove(oldest)
            releaseEnhancer(runCatching { oldest.audioSessionId }.getOrDefault(0))
            runCatching { oldest.stop() }
            runCatching { oldest.release() }
        }

        val vol = masterVolume.coerceIn(0f, 1f)
        val scaled = if (vol < 0.99f) {
            ShortArray(pcm.size) { i -> (pcm[i] * vol).toInt().toShort() }
        } else pcm

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            null
        } ?: return

        val sessionId = runCatching { track.audioSessionId }.getOrDefault(0)
        attachBoostIfEnabled(sessionId)

        activeTracks.add(track)
        _playingIds.value = _playingIds.value + id

        try {
            track.setVolume(1.0f)
            track.play()

            val chunkSize = 2048
            var offset = 0
            while (coroutineContextActive() && activeTracks.contains(track) && offset < scaled.size) {
                val count = min(chunkSize, scaled.size - offset)
                val written = track.write(scaled, offset, count)
                if (written <= 0) break
                offset += written
            }
            // Allow hardware buffer tail to finish playing cleanly
            Thread.sleep(120L)
        } catch (_: Throwable) {
            // Interrupted or stopped
        } finally {
            activeTracks.remove(track)
            _playingIds.value = _playingIds.value - id
            releaseEnhancer(sessionId)
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun coroutineContextActive(): Boolean = true

    private fun synthesizeSound(id: String): ShortArray {
        return when (id) {
            "omar_fire" -> synthOmarFireHype()
            "airhorn" -> synthAirhorn()
            "headshot" -> synthHeadshot()
            "booyah" -> synthBooyah()
            "sad_trombone" -> synthSadTrombone()
            "sus" -> synthSusAlert()
            "bonk" -> synthBonk()
            "police" -> synthPoliceSiren()
            "walkie" -> synthWalkieBeep()
            "laser" -> synthLaser()
            "loot" -> synthLootCoin()
            "countdown" -> synthCountdown()
            "fart" -> synthTrollSplat()
            else -> synthOmarFireHype()
        }
    }

    private fun sawWave(phase: Double): Double {
        val p = phase - kotlin.math.floor(phase)
        return 2.0 * p - 1.0
    }

    private fun squareWave(phase: Double): Double {
        val p = phase - kotlin.math.floor(phase)
        return if (p < 0.5) 1.0 else -1.0
    }

    private fun toShort(v: Double): Short =
        (tanh(v) * 31500.0).toInt().coerceIn(-32768, 32767).toShort()

    // Energetic Free Fire Battle-Royale Hype Intro: Bass drop + fire crackle + power chord fanfare
    private fun synthOmarFireHype(): ShortArray {
        val total = (SR * 1.35).toInt()
        val out = ShortArray(total)
        var bassPhase = 0.0
        var leadPhase = 0.0
        var fifthPhase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            // Punchy 808 bass drop
            val bassFreq = 135.0 * exp(-t * 4.2) + 48.0
            bassPhase += bassFreq / SR
            val bassEnv = exp(-t * 2.2)
            val bass = sin(2 * PI * bassPhase) * bassEnv * 0.95

            // Dramatic 3-hit gaming synth riff: E4 -> G4 -> B4 -> E5
            val noteFreq = when {
                t < 0.16 -> 329.63
                t < 0.32 -> 392.00
                t < 0.48 -> 493.88
                else -> 659.25
            }
            val noteStart = when {
                t < 0.16 -> 0.0
                t < 0.32 -> 0.16
                t < 0.48 -> 0.32
                else -> 0.48
            }
            val localT = t - noteStart
            val leadEnv = if (t < 0.48) exp(-localT * 5.0) else exp(-localT * 2.4)
            leadPhase += noteFreq / SR
            fifthPhase += (noteFreq * 1.5) / SR
            val lead = (sawWave(leadPhase) * 0.55 + squareWave(fifthPhase) * 0.25 + sin(2 * PI * leadPhase) * 0.4) * leadEnv

            // Fire whoosh transient at start
            val whoosh = if (t < 0.22) (Random.nextDouble() * 2.0 - 1.0) * exp(-t * 14.0) * 0.65 else 0.0

            out[i] = toShort((bass + lead + whoosh) * 1.25)
        }
        return out
    }

    // Classic MLG 3-hit brassy stadium horn: BEEP-BEEP-BEEEEEEP
    private fun synthAirhorn(): ShortArray {
        val total = (SR * 1.15).toInt()
        val out = ShortArray(total)
        val freqs = doubleArrayOf(349.23, 440.0, 523.25, 698.46)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val env = when {
                t < 0.14 -> 1.0
                t < 0.19 -> 0.0
                t < 0.33 -> 1.0
                t < 0.38 -> 0.0
                t < 0.92 -> 1.0
                else -> ((1.15 - t) / 0.23).coerceIn(0.0, 1.0)
            }
            var mix = 0.0
            for (k in freqs.indices) {
                phases[k] += freqs[k] / SR
                mix += sawWave(phases[k]) * 0.32
            }
            out[i] = toShort(mix * env * 1.2)
        }
        return out
    }

    // Crisp sniper crack + bright metallic headshot ding!
    private fun synthHeadshot(): ShortArray {
        val total = (SR * 0.65).toInt()
        val out = ShortArray(total)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val crack = if (t < 0.035) (Random.nextDouble() * 2.0 - 1.0) * exp(-t * 95.0) * 1.3 else 0.0
            p1 += 1760.0 / SR
            p2 += 2637.0 / SR
            val dingEnv = exp(-t * 6.0)
            val ding = (sin(2 * PI * p1) * 0.65 + sin(2 * PI * p2) * 0.5) * dingEnv
            out[i] = toShort((crack + ding) * 1.2)
        }
        return out
    }

    // Triumphant 4-note esports victory arpeggio
    private fun synthBooyah(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val noteLen = (SR * 0.11).toInt()
        val tailLen = (SR * 0.45).toInt()
        val total = noteLen * 3 + tailLen
        val out = ShortArray(total)
        var phase = 0.0
        var subPhase = 0.0
        for (i in 0 until total) {
            val idx = (i / noteLen).coerceAtMost(3)
            val localT = (i - idx * noteLen).toDouble() / SR
            val freq = notes[idx]
            phase += freq / SR
            subPhase += (freq * 0.5) / SR
            val env = if (idx < 3) exp(-localT * 5.5) else exp(-localT * 3.2)
            val wave = (sawWave(phase) * 0.5 + squareWave(subPhase) * 0.28 + sin(2 * PI * phase) * 0.45)
            out[i] = toShort(wave * env * 1.2)
        }
        return out
    }

    // Classic comedic Wah-Wah-Wah-Waaaah descending trombone
    private fun synthSadTrombone(): ShortArray {
        val total = (SR * 1.45).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val (freq, env) = when {
                t < 0.28 -> 293.66 to exp(-t * 3.0)
                t < 0.56 -> 277.18 to exp(-(t - 0.28) * 3.0)
                t < 0.84 -> 261.63 to exp(-(t - 0.56) * 3.0)
                else -> {
                    val dt = t - 0.84
                    val slide = 246.94 - dt * 38.0 + sin(2 * PI * 5.5 * dt) * 6.0
                    slide to ((1.45 - t) / 0.61).coerceIn(0.0, 1.0)
                }
            }
            phase += freq / SR
            val brass = sawWave(phase) * 0.6 + sin(2 * PI * phase) * 0.5
            out[i] = toShort(brass * env * 1.2)
        }
        return out
    }

    // Dramatic bass boom + rising sus sting
    private fun synthSusAlert(): ShortArray {
        val total = (SR * 0.95).toInt()
        val out = ShortArray(total)
        var bassP = 0.0
        var stingP = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val bassFreq = 110.0 * exp(-t * 3.5) + 42.0
            bassP += bassFreq / SR
            val bass = sin(2 * PI * bassP) * exp(-t * 4.5) * 1.0
            val stingFreq = 440.0 + (t / 0.95) * 420.0
            stingP += stingFreq / SR
            val stingEnv = if (t < 0.15) t / 0.15 else exp(-(t - 0.15) * 3.2)
            val sting = (sawWave(stingP) * 0.4 + sin(2 * PI * stingP) * 0.4) * stingEnv
            out[i] = toShort((bass + sting) * 1.2)
        }
        return out
    }

    // Cartoon hollow wooden BONK!
    private fun synthBonk(): ShortArray {
        val total = (SR * 0.35).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val freq = 145.0 + 520.0 * exp(-t * 28.0)
            phase += freq / SR
            val env = exp(-t * 13.0)
            val wave = sin(2 * PI * phase) + 0.4 * sin(2 * PI * phase * 2.1)
            out[i] = toShort(wave * env * 1.25)
        }
        return out
    }

    // Emergency police siren wail
    private fun synthPoliceSiren(): ShortArray {
        val total = (SR * 1.2).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val lfo = 0.5 + 0.5 * sin(2 * PI * 2.5 * t - PI / 2)
            val freq = 640.0 + lfo * 620.0
            phase += freq / SR
            val env = if (t > 1.05) ((1.2 - t) / 0.15).coerceIn(0.0, 1.0) else 1.0
            val wave = sawWave(phase) * 0.5 + sin(2 * PI * phase) * 0.6
            out[i] = toShort(wave * env * 1.0)
        }
        return out
    }

    // Tactical squad walkie-talkie squelch + roger beep
    private fun synthWalkieBeep(): ShortArray {
        val total = (SR * 0.48).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val sample = when {
                t < 0.09 -> (Random.nextDouble() * 2.0 - 1.0) * 0.5
                t < 0.18 -> {
                    phase += 1480.0 / SR
                    squareWave(phase) * 0.45
                }
                t < 0.22 -> 0.0
                t < 0.34 -> {
                    phase += 1960.0 / SR
                    squareWave(phase) * 0.5
                }
                else -> (Random.nextDouble() * 2.0 - 1.0) * exp(-(t - 0.34) * 20.0) * 0.4
            }
            out[i] = toShort(sample * 1.2)
        }
        return out
    }

    // Sci-fi laser blaster pew
    private fun synthLaser(): ShortArray {
        val total = (SR * 0.35).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val freq = 180.0 + 1850.0 * exp(-t * 14.0)
            phase += freq / SR
            val env = exp(-t * 8.0)
            out[i] = toShort((sawWave(phase) * 0.65 + sin(2 * PI * phase) * 0.45) * env * 1.2)
        }
        return out
    }

    // Crisp 8-bit coin/loot pickup
    private fun synthLootCoin(): ShortArray {
        val total = (SR * 0.42).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val freq = if (t < 0.085) 987.77 else 1318.51
            phase += freq / SR
            val env = if (t < 0.085) 0.9 else exp(-(t - 0.085) * 9.0)
            out[i] = toShort((squareWave(phase) * 0.45 + sin(2 * PI * phase) * 0.55) * env * 1.2)
        }
        return out
    }

    // Urgent 3-2-1 bomb countdown ticks
    private fun synthCountdown(): ShortArray {
        val total = (SR * 0.95).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val (freq, active) = when {
                t < 0.08 -> 880.0 to true
                t in 0.28..0.36 -> 880.0 to true
                t in 0.56..0.64 -> 880.0 to true
                t in 0.78..0.94 -> 1320.0 to true
                else -> 880.0 to false
            }
            phase += freq / SR
            val wave = if (active) sin(2 * PI * phase) * 0.9 else 0.0
            out[i] = toShort(wave * 1.2)
        }
        return out
    }

    // Classic comedic prank splat/buzz
    private fun synthTrollSplat(): ShortArray {
        val total = (SR * 0.68).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / SR
            val wobble = sin(2 * PI * 24.0 * t) * 18.0
            val freq = (88.0 - t * 38.0 + wobble).coerceAtLeast(35.0)
            phase += freq / SR
            val env = sin(PI * (t / 0.68).coerceIn(0.0, 1.0)).pow(0.4)
            val flutter = 0.65 + 0.35 * sin(2 * PI * 32.0 * t)
            val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.22
            val wave = (sawWave(phase) * 0.8 + noise) * env * flutter
            out[i] = toShort(wave * 1.25)
        }
        return out
    }
}
