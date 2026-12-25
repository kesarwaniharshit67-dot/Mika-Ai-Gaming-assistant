package com.mika.ai.core.ai

import com.mika.ai.os.AiTaskIntent
import org.junit.Assert.assertEquals
import org.junit.Test

class AiRouterEngineTest {
    @Test
    fun selectRoute_visionIntent_prefersGeminiMultimodal() {
        val decision = AiRouterEngine.selectRoute(AiTaskIntent.VISION_ANALYSIS, "GROQ")
        assertEquals("GEMINI", decision.providerId)
    }

    @Test
    fun selectRoute_manualOverride_honorsCustomModel() {
        val decision = AiRouterEngine.selectRoute(AiTaskIntent.SIMPLE_CHAT, "OPENROUTER", "qwen/qwen-2.5-72b-instruct")
        assertEquals("qwen/qwen-2.5-72b-instruct", decision.preferredModel)
    }
}
