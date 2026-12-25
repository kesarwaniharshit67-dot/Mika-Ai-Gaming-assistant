package com.mika.ai.core.automation

data class RoutineSignal(
    val batteryPct: Int,
    val tempC: Float,
    val headphonesConnected: Boolean,
    val gameForeground: Boolean
)

object RoutineEvaluator {
    fun evaluateRecommendedActions(signal: RoutineSignal): List<String> {
        val actions = mutableListOf<String>()
        if (signal.batteryPct <= 20 || signal.tempC >= 42.5f) {
            actions.add("SUGGEST_MINI_MODE")
        }
        if (signal.gameForeground && signal.headphonesConnected) {
            actions.add("SUGGEST_FOOTSTEP_BOOST")
        }
        if (signal.gameForeground) {
            actions.add("ACTIVATE_GAMING_PROFILE")
        }
        return actions
    }
}
