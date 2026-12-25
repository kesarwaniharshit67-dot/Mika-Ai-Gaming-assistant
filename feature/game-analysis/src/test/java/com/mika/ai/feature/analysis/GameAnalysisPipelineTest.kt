package com.mika.ai.feature.analysis

import org.junit.Assert.assertTrue
import org.junit.Test

class GameAnalysisPipelineTest {
    @Test
    fun lowConfidenceSignal_explicitlyDisclosesUncertainty() {
        val text = GameAnalysisPipeline.formatCoachingCallout(CoachingSignal("Right side sound detect hua", 0.35f, "AUTHORIZED_AUDIO"), "Harshit")
        assertTrue(text.contains("confidence low"))
    }
}
