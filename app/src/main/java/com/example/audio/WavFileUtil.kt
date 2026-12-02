package com.example.audio

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavFileUtil {

    fun writePcmToWav(
        samples: ShortArray,
        sampleRate: Int,
        outFile: File
    ) {
        outFile.parentFile?.mkdirs()
        val dataSize = samples.size * 2
        val totalDataLen = dataSize + 36

        FileOutputStream(outFile).use { fos ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(totalDataLen)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // PCM chunk size
            header.putShort(1) // PCM format
            header.putShort(1) // Mono
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2) // Byte rate
            header.putShort(2) // Block align
            header.putShort(16) // Bits per sample
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)
            fos.write(header.array())

            val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in samples) {
                pcmBytes.putShort(sample)
            }
            fos.write(pcmBytes.array())
        }
    }

    fun readWavPcm(file: File): Pair<Int, ShortArray>? {
        if (!file.exists() || file.length() < 44) return null
        val bytes = file.readBytes()
        if (bytes.size < 44) return null

        val headerBuf = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = headerBuf.getInt(24)
        val bitsPerSample = headerBuf.getShort(34).toInt()
        if (bitsPerSample != 16) return null

        // Find 'data' chunk robustly (handles TTS WAVs that may have extra metadata chunks)
        var offset = 12
        var dataOffset = 44
        var dataSize = bytes.size - 44
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkLen = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            if (chunkId == "data") {
                dataOffset = offset + 8
                dataSize = chunkLen.coerceAtMost(bytes.size - dataOffset)
                break
            }
            offset += 8 + chunkLen + (chunkLen and 1)
        }

        val sampleCount = (dataSize / 2).coerceAtLeast(0)
        val out = ShortArray(sampleCount)
        val dataBuf = ByteBuffer.wrap(bytes, dataOffset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            out[i] = dataBuf.short
        }
        return sampleRate to out
    }
}
