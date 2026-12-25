package com.mika.ai.os

enum class AdaptivePerformanceTier(
    val title: String,
    val recommendedRender: String,
    val recommendedBlur: String,
    val maxParticles: Boolean
) {
    ULTRA_LOW("Ultra Low Resource", "Static Avatar", "Off (Solid Glass)", false),
    LOW("Low Resource", "Lightweight 2.5D", "Low", false),
    BALANCED("Balanced", "Standard 3D", "Medium", true),
    HIGH("High Performance", "Standard 3D", "High", true),
    FLAGSHIP("Flagship Performance", "High-Quality 3D", "Full Blur + Glow", true)
}

enum class AiTaskIntent {
    SIMPLE_CHAT,
    COMPLEX_REASONING,
    VISION_ANALYSIS,
    VOICE_LOW_LATENCY,
    LONG_DOCUMENT
}
