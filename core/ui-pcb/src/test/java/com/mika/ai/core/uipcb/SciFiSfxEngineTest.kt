package com.mika.ai.core.uipcb

import org.junit.Assert.assertTrue
import org.junit.Test

class SciFiSfxEngineTest {
    @Test
    fun synthesizeSweepPcm16_producesNonSilentAudioBuffer() {
        val pcm = SciFiSfxEngine.synthesizeSweepPcm16(220.0, 880.0, 120, 22050, 0.8f)
        assertTrue(pcm.size > 2000)
        assertTrue(pcm.any { it.toInt() != 0 })
    }
}
