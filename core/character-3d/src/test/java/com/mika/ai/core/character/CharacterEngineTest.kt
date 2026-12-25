package com.mika.ai.core.character

import org.junit.Assert.assertNotEquals
import org.junit.Test

class CharacterEngineTest {
    @Test
    fun idleSelector_neverRepeatsBackToBack() {
        val sel = MikaIdleSelector()
        val first = sel.nextReaction(isIdleLong = true, batteryLow = false)
        val second = sel.nextReaction(isIdleLong = true, batteryLow = false)
        assertNotEquals(first, second)
    }
}
