package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

/**
 * Handles real-time mic-to-speaker voice modification, raw voice recording,
 * live-effect preview playback, and exporting modded WAV files.
 */
class LiveVoiceEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dsp = VoiceDspProcessor(VoiceDspProcessor.DEFAULT_SAMPLE_RATE)

    private var liveMicJob: Job? = null
    private var recordJob: Job? = null
    private var playbackJob: Job? = null

    private val _isLiveMicActive = MutableStateFlow(false)
    val isLiveMicActive: StateFlow<Boolean> = _isLiveMicActive.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlayingRecorded = MutableStateFlow(false)
    val isPlayingRecorded: StateFlow<Boolean> = _isPlayingRecorded.asStateFlow()

    private val _hasRecording = MutableStateFlow(false)
    val hasRecording: StateFlow<Boolean> = _hasRecording.asStateFlow()

    private val _waveformBars = MutableStateFlow(List(24) { 0.08f })
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    private val _recordingDurationSec = MutableStateFlow(0f)
    val recordingDurationSec: StateFlow<Float> = _recordingDurationSec.asStateFlow()

    @Volatile
    private var currentParams: DspParameters = DspParameters()

    @Volatile
    private var recordedRawPcm: ShortArray? = null

    fun updateParameters(params: DspParameters) {
        currentParams = params
    }

    @SuppressLint("MissingPermission")
    fun startLiveMic(): Boolean {
        if (_isLiveMicActive.value) return true
        stopRecording()
        stopPlayback()

        val sampleRate = VoiceDspProcessor.DEFAULT_SAMPLE_RATE
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val minPlayBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val chunkSize = 512
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf * 2
            )
        } catch (_: Throwable) {
            null
        } ?: return false

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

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
                .setBufferSizeInBytes(minPlayBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            recorder.release()
            return false
        }
        track.setVolume(1.0f)

        dsp.reset()
        _isLiveMicActive.value = true

        liveMicJob = scope.launch {
            val buffer = ShortArray(chunkSize)
            try {
                recorder.startRecording()
                track.play()
                while (isActive && _isLiveMicActive.value) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val processed = dsp.processBuffer(buffer, read, currentParams)
                        track.write(processed, 0, read)
                        pushWaveformSample(dsp.computeRmsLevel(processed, read))
                    }
                }
            } catch (_: Throwable) {
                // Handled on cleanup
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { track.stop() }
                runCatching { track.release() }
                _isLiveMicActive.value = false
                resetWaveform()
            }
        }
        return true
    }

    fun stopLiveMic() {
        _isLiveMicActive.value = false
        liveMicJob?.cancel()
        liveMicJob = null
        resetWaveform()
    }

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        if (_isRecording.value) return true
        stopLiveMic()
        stopPlayback()

        val sampleRate = VoiceDspProcessor.DEFAULT_SAMPLE_RATE
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf * 2
            )
        } catch (_: Throwable) {
            null
        } ?: return false

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        _isRecording.value = true
        _recordingDurationSec.value = 0f

        recordJob = scope.launch {
            val chunk = ShortArray(512)
            val collected = ArrayList<Short>(sampleRate * 10)
            val maxSamples = sampleRate * 30 // 30s max prank clip
            try {
                recorder.startRecording()
                while (isActive && _isRecording.value && collected.size < maxSamples) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        for (i in 0 until read) {
                            collected.add(chunk[i])
                        }
                        _recordingDurationSec.value = collected.size.toFloat() / sampleRate
                        pushWaveformSample(dsp.computeRmsLevel(chunk, read))
                    }
                }
            } catch (_: Throwable) {
                // Ignore
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (collected.isNotEmpty()) {
                    val arr = ShortArray(collected.size) { collected[it] }
                    recordedRawPcm = arr
                    _hasRecording.value = true
                }
                _isRecording.value = false
                resetWaveform()
            }
        }
        return true
    }

    fun stopRecording() {
        _isRecording.value = false
        recordJob?.cancel()
        recordJob = null
    }

    fun playRecordedModded() {
        val raw = recordedRawPcm ?: return
        if (_isPlayingRecorded.value) {
            stopPlayback()
            return
        }
        stopLiveMic()

        val sampleRate = VoiceDspProcessor.DEFAULT_SAMPLE_RATE
        val minPlayBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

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
                .setBufferSizeInBytes(minPlayBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }
        track.setVolume(1.0f)

        dsp.reset()
        _isPlayingRecorded.value = true

        playbackJob = scope.launch {
            val chunkSize = 512
            val slice = ShortArray(chunkSize)
            try {
                track.play()
                var offset = 0
                while (isActive && _isPlayingRecorded.value && offset < raw.size) {
                    val count = min(chunkSize, raw.size - offset)
                    System.arraycopy(raw, offset, slice, 0, count)
                    val processed = dsp.processBuffer(slice, count, currentParams)
                    track.write(processed, 0, count)
                    pushWaveformSample(dsp.computeRmsLevel(processed, count))
                    offset += count
                }
            } catch (_: Throwable) {
                // Ignore
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                _isPlayingRecorded.value = false
                resetWaveform()
            }
        }
    }

    fun stopPlayback() {
        _isPlayingRecorded.value = false
        playbackJob?.cancel()
        playbackJob = null
        resetWaveform()
    }

    fun exportRecordedModdedWav(outFile: File): Boolean {
        val raw = recordedRawPcm ?: return false
        val exportDsp = VoiceDspProcessor(VoiceDspProcessor.DEFAULT_SAMPLE_RATE)
        val processed = exportDsp.processBuffer(raw, raw.size, currentParams)
        WavFileUtil.writePcmToWav(processed, VoiceDspProcessor.DEFAULT_SAMPLE_RATE, outFile)
        return true
    }

    private fun pushWaveformSample(level: Float) {
        val current = _waveformBars.value.toMutableList()
        current.removeAt(0)
        current.add(level.coerceIn(0.06f, 1.0f))
        _waveformBars.value = current
    }

    private fun resetWaveform() {
        _waveformBars.value = List(24) { 0.08f }
    }
}
