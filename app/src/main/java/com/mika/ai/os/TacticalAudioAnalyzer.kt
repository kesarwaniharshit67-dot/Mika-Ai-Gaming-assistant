package com.mika.ai.os

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

enum class AudioDirection(val label: String) {
    LEFT("LEFT"),
    CENTER("FRONT/CENTER"),
    RIGHT("RIGHT"),
    QUIET("QUIET")
}

enum class AudioProximity(val label: String) {
    SILENT("SILENT"),
    FAR("FAR"),
    MID("MID"),
    NEAR("NEAR")
}

data class AudioRadarReading(
    val direction: AudioDirection,
    val proximity: AudioProximity,
    val balance: Float, // -1.0 (full Left) .. +1.0 (full Right)
    val dbLevel: Float,
    val hintText: String
)

/**
 * Pure non-root stereo RMS directional audio cue analyzer.
 * Analyzes legal stereo L/R loudness balance from permitted PCM-16 audio streams.
 * Honest capability note: cannot legally determine exact enemy count or floor height on non-root Android.
 */
object TacticalAudioAnalyzer {

    fun analyzeStereoPcm16(samples: ShortArray, userName: String = "Commander"): AudioRadarReading {
        if (samples.size < 2) {
            return AudioRadarReading(AudioDirection.QUIET, AudioProximity.SILENT, 0f, -90f, "Listening for cues...")
        }
        var sumL = 0.0
        var sumR = 0.0
        val frames = samples.size / 2
        for (i in 0 until frames) {
            val l = samples[i * 2].toDouble() / 32768.0
            val r = samples[i * 2 + 1].toDouble() / 32768.0
            sumL += l * l
            sumR += r * r
        }
        val rmsL = sqrt(sumL / frames)
        val rmsR = sqrt(sumR / frames)
        val peakRms = maxOf(rmsL, rmsR)
        val total = rmsL + rmsR
        if (peakRms < 0.008 || total < 0.012) {
            return AudioRadarReading(AudioDirection.QUIET, AudioProximity.SILENT, 0f, -55f, "Quiet — hold angle")
        }

        val balance = ((rmsR - rmsL) / total).toFloat().coerceIn(-1f, 1f)
        val db = (20.0 * log10(peakRms.coerceAtLeast(1e-6))).toFloat().coerceIn(-60f, 0f)
        val dir = when {
            balance <= -0.22f -> AudioDirection.LEFT
            balance >= 0.22f -> AudioDirection.RIGHT
            else -> AudioDirection.CENTER
        }
        val prox = when {
            db >= -13f -> AudioProximity.NEAR
            db >= -24f -> AudioProximity.MID
            else -> AudioProximity.FAR
        }
        val hint = when {
            prox == AudioProximity.NEAR && dir != AudioDirection.CENTER -> "$userName, strong cue ${dir.label} (CLOSE) — check cover!"
            prox == AudioProximity.NEAR -> "$userName, loud sound straight ahead (CLOSE)!"
            dir != AudioDirection.QUIET -> "Audio cue: ${dir.label} (${prox.label}) • ${db.toInt()}dB"
            else -> "Quiet"
        }
        return AudioRadarReading(dir, prox, balance, db, hint)
    }

    fun isAffirmativeFilterReply(text: String): Boolean {
        val t = text.lowercase().trim()
        return listOf("haan", "ha ", "yes", "apply", "laga do", "kar do", "on kar").any { t.contains(it) || t == "ha" }
    }

    fun formatCompactDirection(reading: AudioRadarReading): String =
        if (reading.direction == AudioDirection.QUIET) "RADAR • QUIET"
        else {
            val pct = (abs(reading.balance) * 100).toInt().coerceIn(0, 100)
            "SOUND: ${reading.direction.label} ($pct%) • ${reading.proximity.label}"
        }
}
