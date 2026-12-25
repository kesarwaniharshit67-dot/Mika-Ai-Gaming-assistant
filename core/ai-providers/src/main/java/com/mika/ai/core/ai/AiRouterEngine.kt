package com.mika.ai.core.ai

import com.mika.ai.os.AiTaskIntent

data class RouteDecision(
    val providerId: String,
    val preferredModel: String,
    val fallbackProviderId: String,
    val reason: String
)

object AiRouterEngine {
    fun selectRoute(intent: AiTaskIntent, configuredProviderId: String, customModel: String = ""): RouteDecision {
        if (customModel.isNotBlank()) {
            return RouteDecision(configuredProviderId, customModel, "GEMINI", "User manual model override")
        }
        return when (intent) {
            AiTaskIntent.VISION_ANALYSIS -> RouteDecision("GEMINI", "gemini-2.5-flash", "OPENAI", "Multimodal vision required")
            AiTaskIntent.VOICE_LOW_LATENCY -> RouteDecision("GEMINI", "gemini-flash-lite-latest", "GROQ", "Low-latency native audio")
            AiTaskIntent.COMPLEX_REASONING -> when (configuredProviderId) {
                "CLAUDE" -> RouteDecision("CLAUDE", "claude-3-5-sonnet-latest", "GEMINI", "Claude reasoning")
                "DEEPSEEK" -> RouteDecision("DEEPSEEK", "deepseek-reasoner", "GEMINI", "DeepSeek reasoning")
                "OPENAI" -> RouteDecision("OPENAI", "gpt-4o", "GEMINI", "OpenAI reasoning")
                else -> RouteDecision(configuredProviderId, "auto", "OPENROUTER", "Auto reasoning tier")
            }
            AiTaskIntent.LONG_DOCUMENT -> RouteDecision("GEMINI", "gemini-2.5-flash", "CLAUDE", "Long context window")
            AiTaskIntent.SIMPLE_CHAT -> when (configuredProviderId) {
                "GROQ" -> RouteDecision("GROQ", "llama-3.3-70b-versatile", "GEMINI", "Fast low-cost chat")
                "MISTRAL" -> RouteDecision("MISTRAL", "mistral-small-latest", "GEMINI", "Multilingual fast chat")
                else -> RouteDecision(configuredProviderId, "auto", "GROQ", "Balanced chat")
            }
        }
    }
}
