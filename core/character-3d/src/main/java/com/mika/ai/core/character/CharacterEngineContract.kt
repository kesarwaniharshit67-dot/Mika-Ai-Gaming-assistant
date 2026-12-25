package com.mika.ai.core.character

enum class MikaIdleReaction {
    LOOK_AROUND, BLINK_SMILE, ADJUST_HAIR, STRETCH, SLEEPY_CALL, THINKING, WAVE_USER
}

enum class CharacterRenderBackend {
    NATIVE_ARTICULATED_RIG, // <5MB RAM — default for 4GB RAM & overlays
    FILAMENT_GLTF_VRM       // Google Filament gltfio-android PBR/cel-shaded slot
}

class MikaIdleSelector {
    private var lastReaction: MikaIdleReaction? = null

    fun nextReaction(isIdleLong: Boolean, batteryLow: Boolean): MikaIdleReaction {
        val pool = when {
            isIdleLong -> listOf(MikaIdleReaction.SLEEPY_CALL, MikaIdleReaction.STRETCH, MikaIdleReaction.LOOK_AROUND)
            batteryLow -> listOf(MikaIdleReaction.BLINK_SMILE, MikaIdleReaction.THINKING)
            else -> MikaIdleReaction.values().toList()
        }.filterNot { it == lastReaction }
        val pick = pool.firstOrNull() ?: MikaIdleReaction.BLINK_SMILE
        lastReaction = pick
        return pick
    }
}
