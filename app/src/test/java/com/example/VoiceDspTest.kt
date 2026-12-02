package com.example

import com.example.audio.VoiceDspProcessor
import com.example.audio.VoicePresets
import com.example.audio.WavFileUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VoiceDspTest {

    @Test
    fun `all voice presets process sine wave cleanly`() {
        val sampleRate = VoiceDspProcessor.DEFAULT_SAMPLE_RATE
        val input = ShortArray(2048) { i ->
            (sin(2.0 * PI * 220.0 * i / sampleRate) * 18000.0).toInt().toShort()
        }

        VoicePresets.all.forEach { preset ->
            val dsp = VoiceDspProcessor(sampleRate)
            val output = dsp.processBuffer(input, input.size, preset.defaultParams)
            assertEquals(input.size, output.size)
            val maxAbs = output.maxOf { abs(it.toInt()) }
            assertTrue("Preset ${preset.id} produced silent output", maxAbs > 500)
        }
    }

    @Test
    fun `wav file roundtrip preserves pcm samples`() {
        val tempFile = File.createTempFile("voicemod_test_", ".wav")
        try {
            val samples = ShortArray(512) { i -> ((i * 97) % 10000).toShort() }
            WavFileUtil.writePcmToWav(samples, 22050, tempFile)
            val loaded = WavFileUtil.readWavPcm(tempFile)
            assertNotNull(loaded)
            assertEquals(22050, loaded!!.first)
            assertEquals(samples.size, loaded.second.size)
            assertEquals(samples[100], loaded.second[100])
        } finally {
            tempFile.delete()
        }
    }
}
