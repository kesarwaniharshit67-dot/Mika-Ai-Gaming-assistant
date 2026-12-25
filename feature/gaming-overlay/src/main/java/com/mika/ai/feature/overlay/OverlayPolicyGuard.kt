package com.mika.ai.feature.overlay

object OverlayPolicyGuard {
    const val MIN_AVATAR_DP = 110
    const val MAX_AVATAR_DP = 270
    const val ANTI_CHEAT_GUARANTEE = "Zero memory reading, zero process injection, zero automated aiming or input."

    fun clampAvatarSizeDp(requestedDp: Int): Int = requestedDp.coerceIn(MIN_AVATAR_DP, MAX_AVATAR_DP)
}
