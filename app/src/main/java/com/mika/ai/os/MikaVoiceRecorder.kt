package com.mika.ai.os

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Universal on-device microphone recorder (16kHz 16-bit mono WAV) for Gemini Native Audio.
 * Works on 100% of Android devices even when Google Speech Recognition Intent is unavailable!
 */
object MikaVoiceRecorder {

    @Volatile
    private var stopRequested = false

    fun stopEarly() {
        stopRequested = true
    }

    @SuppressLint("MissingPermission")
    suspend fun recordWavBytes(maxDurationMs: Long = 5000L): ByteArray? = withContext(Dispatchers.IO) {
        stopRequested = false
        val sampleRate = 16000
        val channelCfg = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelCfg, encoding)
        if (minBuf <= 0) return@withContext null

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelCfg,
                encoding,
                minBuf * 2
            )
        }.getOrNull() ?: return@withContext null

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return@withContext null
        }

        val pcmOut = ByteArrayOutputStream()
        val buf = ByteArray(minBuf)
        val startMs = System.currentTimeMillis()

        try {
            recorder.startRecording()
            while (!stopRequested && (System.currentTimeMillis() - startMs) < maxDurationMs) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    pcmOut.write(buf, 0, read)
                }
            }
        } catch (_: Throwable) {
            return@withContext null
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }

        val pcm = pcmOut.toByteArray()
        if (pcm.size < 3200) return@withContext null
        wrapPcmAsWav(pcm, sampleRate, 1, 16)
    }

    private fun wrapPcmAsWav(pcm: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcm.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return header + pcm
    }
}
