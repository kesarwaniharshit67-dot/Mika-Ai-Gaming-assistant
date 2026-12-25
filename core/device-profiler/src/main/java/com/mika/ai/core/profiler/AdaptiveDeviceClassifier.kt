package com.mika.ai.core.profiler

import com.mika.ai.os.AdaptivePerformanceTier

data class RawDeviceCapabilities(
    val totalRamMb: Int,
    val cpuCores: Int,
    val refreshRateHz: Int,
    val thermalSeverity: Int = 0,
    val socVendor: String = "",
    val socModel: String = ""
)

data class AdaptiveRecommendation(
    val tier: AdaptivePerformanceTier,
    val hinglishSummary: String,
    val warnTempC: Float = 41.0f,
    val preferHighSamplingOnly: Boolean = false
)

object AdaptiveDeviceClassifier {
    fun classify(cap: RawDeviceCapabilities, userName: String = "Commander"): AdaptiveRecommendation {
        val raw = "${cap.socVendor} ${cap.socModel}".uppercase()
        val isMediaTek = raw.contains("MEDIATEK") || raw.contains("MT") || raw.contains("HELIO") || raw.contains("DIMENSITY")
        val isHelio = raw.contains("HELIO") || Regex("MT67\\d+").containsMatchIn(raw)
        val isDimensity = raw.contains("DIMENSITY") || Regex("MT68\\d+|MT69\\d+").containsMatchIn(raw)

        val tier = when {
            cap.totalRamMb <= 3200 || cap.cpuCores <= 4 -> AdaptivePerformanceTier.ULTRA_LOW
            cap.totalRamMb <= 4600 || cap.thermalSeverity >= 3 || (isHelio && cap.totalRamMb <= 6400) -> AdaptivePerformanceTier.LOW
            cap.totalRamMb <= 6800 -> AdaptivePerformanceTier.BALANCED
            cap.totalRamMb <= 9600 -> AdaptivePerformanceTier.HIGH
            else -> AdaptivePerformanceTier.FLAGSHIP
        }
        val warnTemp = if (isMediaTek) 39.5f else 41.0f
        val preferHighOnly = isHelio || cap.totalRamMb <= 4600
        val socNote = when {
            isDimensity -> "MediaTek Dimensity tuned (Mali thermal guard ${warnTemp}°C)"
            isHelio -> "MediaTek Helio tuned (lightweight Mali frame pacing, ${warnTemp}°C guard)"
            isMediaTek -> "MediaTek tuned (thermal guard ${warnTemp}°C)"
            raw.contains("SNAPDRAGON") || raw.contains("QUALCOMM") || raw.contains("SM") -> "Snapdragon tuned"
            raw.contains("EXYNOS") || raw.contains("S5E") -> "Exynos tuned (thermal guard 39.8°C)"
            raw.contains("UNISOC") || raw.contains("UMS") -> "Unisoc tuned (battery-safe pacing)"
            raw.contains("TENSOR") -> "Tensor tuned (thermal guard 39.8°C)"
            else -> "Adaptive SoC tuned"
        }
        val msg = "$userName, ${cap.totalRamMb / 1024}GB RAM • ${cap.refreshRateHz}Hz • $socNote. " +
            "${tier.title} (${tier.recommendedRender}, Blur ${tier.recommendedBlur}) ready!"
        return AdaptiveRecommendation(tier, msg, warnTempC = warnTemp, preferHighSamplingOnly = preferHighOnly)
    }
}
