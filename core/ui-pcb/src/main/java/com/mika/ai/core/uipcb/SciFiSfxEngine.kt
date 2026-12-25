package com.mika.ai.core.uipcb

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

enum class SciFiSfx(val label: String, val startHz: Double, val endHz: Double, val durationMs: Int) {
    IGNITION("Game Launch Ignition", 180.0, 880.0, 220),
    SIDEBAR_SLIDE("Hydraulic Sidebar Slide", 320.0, 620.0, 110),
    TOGGLE_CLICK("Mechanical Toggle Click", 950.0, 1400.0, 45),
    MODE_SHIFT("Reactor Mode-Shift Hum", 240.0, 520.0, 160),
    HOLOGRAM_PING("Hologram Tap Ping", 1100.0, 1650.0, 85),
    CHARGE_CHIME("Energy Pod Charge Chime", 520.0, 1040.0, 240),
    ALERT_BEEP("Alert Warning Beep", 880.0, 660.0, 140),
    MIKA_CHIME("Mika Anime Crystal Chime", 780.0, 1560.0, 190),
    HEAD_PAT("Mika Head-Pat Sparkle", 660.0, 1320.0, 150),
    SPIN_BOUNCE("360 Spin Whoosh", 220.0, 980.0, 210),
    FOOTSTEP_SONAR("Footstep Sonar Ping", 1800.0, 2200.0, 95)
}

enum class HapticPattern {
    TICK, IGNITION, DOUBLE_TAP, ALERT
}

object SciFiSfxEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.92f
    @Volatile var hapticsEnabled: Boolean = true

    fun synthesizeSweepPcm16(startHz: Double, endHz: Double, durationMs: Int, sampleRate: Int = 22050, gain: Float = 0.7f): ShortArray {
        val totalSamples = ((sampleRate * durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(totalSamples)
        var phase = 0.0
        var phase2 = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples.toDouble()
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / sampleRate
            phase2 += 2.0 * PI * (freq * 2.0) / sampleRate
            val env = when {
                t < 0.06 -> t / 0.06
                t > 0.72 -> (1.0 - t) / 0.28
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val clickTransient = if (t < 0.08) (1.0 - t / 0.08) * 0.28 * sin(phase2 * 1.5) else 0.0
            val wave = sin(phase) * 0.72 + sin(phase2) * 0.28 + clickTransient
            val sample = (wave * env * gain.coerceIn(0f, 1f) * Short.MAX_VALUE * 0.82).toInt()
            out[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun play(ctx: Context, sfx: SciFiSfx, haptic: HapticPattern? = HapticPattern.TICK) {
        if (haptic != null) vibrate(ctx, haptic)
        if (!enabled || volume <= 0.01f) return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am?.mode == AudioManager.MODE_IN_CALL || am?.mode == AudioManager.MODE_IN_COMMUNICATION) return

        scope.launch {
            runCatching {
                val sampleRate = 22050
                val pcm = synthesizeSweepPcm16(sfx.startHz, sfx.endHz, sfx.durationMs, sampleRate, volume)
                val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(sfx.durationMs.toLong() + 60L)
                track.stop()
                track.release()
            }
        }
    }

    fun vibrate(ctx: Context, pattern: HapticPattern) {
        if (!hapticsEnabled) return
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vib.hasVibrator()) return
            val effect = when (pattern) {
                HapticPattern.TICK -> VibrationEffect.createOneShot(18L, 120)
                HapticPattern.IGNITION -> VibrationEffect.createWaveform(longArrayOf(0, 28, 35, 55), intArrayOf(0, 140, 0, 230), -1)
                HapticPattern.DOUBLE_TAP -> VibrationEffect.createWaveform(longArrayOf(0, 18, 45, 22), intArrayOf(0, 150, 0, 180), -1)
                HapticPattern.ALERT -> VibrationEffect.createWaveform(longArrayOf(0, 60, 50, 60), intArrayOf(0, 220, 0, 220), -1)
            }
            vib.vibrate(effect)
        }
    }
}
