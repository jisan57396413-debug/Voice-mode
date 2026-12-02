package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure-Kotlin low-latency real-time DSP engine operating on 16-bit mono PCM @ 22,050 Hz.
 * Supports pitch shifting (dual-grain Hann-windowed delay line), ring-mod robotizer,
 * bass boost + growl saturation, vocal brightness, walkie-talkie bandpass, vibrato, and echo.
 */
class VoiceDspProcessor(
    private val sampleRate: Int = DEFAULT_SAMPLE_RATE
) {
    companion object {
        const val DEFAULT_SAMPLE_RATE = 22050
        private const val PITCH_BUF_SIZE = 4096
        private const val PITCH_BUF_MASK = PITCH_BUF_SIZE - 1
        private const val GRAIN_SAMPLES = 960f
        private const val ECHO_BUF_SIZE = 4096 // ~185ms at 22050Hz
    }

    private val pitchBuffer = FloatArray(PITCH_BUF_SIZE)
    private var pitchWriteIdx = 0
    private var grainPhase = 0f

    private val echoBuffer = FloatArray(ECHO_BUF_SIZE)
    private var echoIdx = 0

    private var lpState = 0f
    private var hpState = 0f
    private var prevSample = 0f
    private var bpLow = 0f
    private var bpHigh = 0f

    private var ringPhase = 0.0
    private var lfoPhase = 0.0

    fun reset() {
        pitchBuffer.fill(0f)
        echoBuffer.fill(0f)
        pitchWriteIdx = 0
        grainPhase = 0f
        echoIdx = 0
        lpState = 0f
        hpState = 0f
        prevSample = 0f
        bpLow = 0f
        bpHigh = 0f
        ringPhase = 0.0
        lfoPhase = 0.0
    }

    fun processBuffer(
        input: ShortArray,
        length: Int,
        params: DspParameters
    ): ShortArray {
        val output = ShortArray(length)
        val usePitch = abs(params.pitchFactor - 1.0f) > 0.02f || params.vibratoDepth > 0.02f

        for (i in 0 until length) {
            var x = input[i] / 32768f

            // 1. Real-time granular pitch shifter + optional vibrato LFO
            if (usePitch) {
                pitchBuffer[pitchWriteIdx] = x

                val vibratoOffset = if (params.vibratoDepth > 0.01f) {
                    lfoPhase += 2.0 * PI * 6.5 / sampleRate
                    if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI
                    (sin(lfoPhase).toFloat() * 0.14f * params.vibratoDepth)
                } else 0f

                val effectivePitch = (params.pitchFactor + vibratoOffset).coerceIn(0.45f, 2.2f)
                val deltaPhase = (1.0f - effectivePitch) / GRAIN_SAMPLES
                grainPhase += deltaPhase
                while (grainPhase >= 1.0f) grainPhase -= 1.0f
                while (grainPhase < 0.0f) grainPhase += 1.0f

                val phase1 = grainPhase
                val phase2 = (grainPhase + 0.5f).let { if (it >= 1.0f) it - 1.0f else it }

                val delay1 = phase1 * GRAIN_SAMPLES
                val delay2 = phase2 * GRAIN_SAMPLES

                val s1 = readInterpolated(pitchWriteIdx - delay1)
                val s2 = readInterpolated(pitchWriteIdx - delay2)

                val w1 = 0.5f * (1f - cos((2.0 * PI * phase1).toFloat()))
                val w2 = 0.5f * (1f - cos((2.0 * PI * phase2).toFloat()))

                x = s1 * w1 + s2 * w2
                pitchWriteIdx = (pitchWriteIdx + 1) and PITCH_BUF_MASK
            }

            // 2. Vocal brightness (for Girl / Kid / Helium clarity)
            if (params.brightness > 0.02f) {
                hpState = 0.88f * (hpState + x - prevSample)
                prevSample = x
                x += hpState * params.brightness * 0.65f
            } else {
                prevSample = x
            }

            // 3. Bass boost & soft monster saturation
            if (params.bassBoost > 0.02f) {
                lpState += 0.14f * (x - lpState)
                val boosted = x + lpState * params.bassBoost * 1.35f
                x = tanh(boosted * (1.0f + params.bassBoost * 0.8f))
            }

            // 4. Robotize (Ring modulation + subtle bitcrush)
            if (params.robotize > 0.02f) {
                ringPhase += 2.0 * PI * 62.0 / sampleRate
                if (ringPhase > 2.0 * PI) ringPhase -= 2.0 * PI
                val carrier = sin(ringPhase).toFloat()
                val ringMod = x * carrier
                val steps = 16f
                val crushed = (ringMod * steps).roundToInt() / steps
                val wet = (ringMod * 0.7f + crushed * 0.3f) * 1.45f
                x = x * (1f - params.robotize) + wet * params.robotize
            }

            // 5. Squad Walkie-Talkie Radio Bandpass + static crackle
            if (params.radioFilter) {
                // Highpass ~400Hz then Lowpass ~2800Hz
                bpHigh = 0.90f * (bpHigh + x - bpLow)
                bpLow = x
                val mid = bpHigh
                val crunched = tanh(mid * 2.4f) * 0.85f
                val staticNoise = (Random.nextFloat() * 2f - 1f) * 0.015f
                x = crunched + staticNoise
            }

            // 6. Echo / Cave Reverb feedback delay
            if (params.echoMix > 0.02f) {
                val delayed = echoBuffer[echoIdx]
                val outWithEcho = x + delayed * params.echoMix
                echoBuffer[echoIdx] = (x + delayed * 0.42f).coerceIn(-0.98f, 0.98f)
                echoIdx = (echoIdx + 1) % ECHO_BUF_SIZE
                x = outWithEcho
            }

            // Soft limiter & convert back to 16-bit PCM
            val limited = tanh(x * 1.1f).coerceIn(-1f, 1f)
            output[i] = (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }

        return output
    }

    private fun readInterpolated(indexFloat: Float): Float {
        var idx = indexFloat
        while (idx < 0f) idx += PITCH_BUF_SIZE
        val i0 = idx.toInt() and PITCH_BUF_MASK
        val i1 = (i0 + 1) and PITCH_BUF_MASK
        val frac = idx - idx.toInt()
        return pitchBuffer[i0] * (1f - frac) + pitchBuffer[i1] * frac
    }

    fun computeRmsLevel(samples: ShortArray, length: Int): Float {
        if (length <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until length) {
            val norm = samples[i] / 32768.0
            sumSq += norm * norm
        }
        val rms = sqrt(sumSq / length).toFloat()
        return (rms * 3.5f).coerceIn(0f, 1f)
    }
}
