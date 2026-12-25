package com.mika.ai.core.profiler

import com.mika.ai.os.AdaptivePerformanceTier

data class RawDeviceCapabilities(
    val totalRamMb: Int,
    val cpuCores: Int,
    val refreshRateHz: Int,
    val thermalSeverity: Int = 0
)

data class AdaptiveRecommendation(
    val tier: AdaptivePerformanceTier,
    val hinglishSummary: String
)

object AdaptiveDeviceClassifier {
    /**
     * Classifies Android devices into 5 adaptive profiles strictly from measured hardware
     * capabilities (RAM, cores, Hz, thermal state) rather than chipset marketing names.
     */
    fun classify(cap: RawDeviceCapabilities, userName: String = "Commander"): AdaptiveRecommendation {
        val tier = when {
            cap.totalRamMb <= 3200 || cap.cpuCores <= 4 -> AdaptivePerformanceTier.ULTRA_LOW
            cap.totalRamMb <= 4600 || cap.thermalSeverity >= 3 -> AdaptivePerformanceTier.LOW
            cap.totalRamMb <= 6800 -> AdaptivePerformanceTier.BALANCED
            cap.totalRamMb <= 9600 -> AdaptivePerformanceTier.HIGH
            else -> AdaptivePerformanceTier.FLAGSHIP
        }
        val msg = "$userName, tumhare phone mein ${cap.totalRamMb / 1024}GB RAM aur ${cap.refreshRateHz}Hz display hai. " +
            "Main ${tier.title} (${tier.recommendedRender}, Blur ${tier.recommendedBlur}) apply kar doon?"
        return AdaptiveRecommendation(tier, msg)
    }
}
