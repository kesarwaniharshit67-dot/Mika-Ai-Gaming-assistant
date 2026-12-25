package com.mika.ai.core.character

enum class MikaIdleReaction {
    LOOK_AROUND,
    BLINK_SMILE,
    ADJUST_HAIR,
    STRETCH,
    SLEEPY_CALL,
    THINKING,
    WAVE_USER
}

/**
 * Context-aware non-repeating idle selector for Mika's 3D rig (Native Canvas or Filament GLB).
 */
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
