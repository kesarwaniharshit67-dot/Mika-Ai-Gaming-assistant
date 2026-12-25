package com.mika.ai.core.profiler

import com.mika.ai.os.AdaptivePerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDeviceClassifierTest {
    @Test
    fun classify_4gbDevice_selectsLowResourceTier() {
        val rec = AdaptiveDeviceClassifier.classify(RawDeviceCapabilities(4096, 8, 90, 0), "Harshit")
        assertEquals(AdaptivePerformanceTier.LOW, rec.tier)
        assertTrue(rec.hinglishSummary.contains("Harshit"))
    }

    @Test
    fun classify_12gbFlagship_selectsFlagshipTier() {
        val rec = AdaptiveDeviceClassifier.classify(RawDeviceCapabilities(12288, 8, 120, 0), "Harshit")
        assertEquals(AdaptivePerformanceTier.FLAGSHIP, rec.tier)
    }

    @Test
    fun classify_mediaTekHelio_enablesTighterThermalGuardAndHighOnlySampling() {
        val rec = AdaptiveDeviceClassifier.classify(RawDeviceCapabilities(6144, 8, 90, 0, "MediaTek", "MT6789 Helio G99"), "Harshit")
        assertEquals(AdaptivePerformanceTier.LOW, rec.tier)
        assertEquals(39.5f, rec.warnTempC, 0.01f)
        assertTrue(rec.preferHighSamplingOnly)
        assertTrue(rec.hinglishSummary.contains("MediaTek Helio"))
    }

    @Test
    fun classify_mediaTekDimensity_keeps39_5ThermalGuard() {
        val rec = AdaptiveDeviceClassifier.classify(RawDeviceCapabilities(8192, 8, 120, 0, "MediaTek", "MT6877 Dimensity 1080"), "Harshit")
        assertEquals(AdaptivePerformanceTier.HIGH, rec.tier)
        assertEquals(39.5f, rec.warnTempC, 0.01f)
        assertTrue(rec.hinglishSummary.contains("Dimensity"))
    }
}
