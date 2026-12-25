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
}
