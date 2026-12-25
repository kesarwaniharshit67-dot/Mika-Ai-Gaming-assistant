package com.mika.ai.os

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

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

sealed class MikaUniverseEvent {
    data class ThemeSkinChanged(val skinId: String) : MikaUniverseEvent()
    data class FocusModeChanged(val profileId: String) : MikaUniverseEvent()
    data class GameLaunched(val packageName: String, val displayName: String) : MikaUniverseEvent()
    data class BulletAlert(val sender: String, val text: String) : MikaUniverseEvent()
    data class ThermalPressure(val tempC: Float, val freeRamMb: Int) : MikaUniverseEvent()
}

object MikaEventBus {
    private val _events = MutableSharedFlow<MikaUniverseEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<MikaUniverseEvent> = _events.asSharedFlow()

    fun emit(event: MikaUniverseEvent) {
        _events.tryEmit(event)
    }
}
