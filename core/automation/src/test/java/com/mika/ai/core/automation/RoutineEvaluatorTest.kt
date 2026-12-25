package com.mika.ai.core.automation

import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineEvaluatorTest {
    @Test
    fun evaluate_lowBatteryAndGamingHeadphones() {
        val actions = RoutineEvaluator.evaluateRecommendedActions(RoutineSignal(18, 43.0f, true, true))
        assertTrue(actions.contains("SUGGEST_MINI_MODE"))
        assertTrue(actions.contains("SUGGEST_FOOTSTEP_BOOST"))
    }
}
