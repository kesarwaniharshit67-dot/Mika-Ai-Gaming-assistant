package com.mika.ai.core.uipcb

import androidx.compose.runtime.Immutable

@Immutable
enum class CockpitSkin(
    val id: String,
    val title: String,
    val inspiration: String,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val primaryAccentHex: Long,
    val secondaryAccentHex: Long,
    val cornerRadiusDp: Int,
    val borderWidthDp: Float,
    val showPcbTraces: Boolean
) {
    MIKA_CYBER_PCB(
        "MIKA_CYBER_PCB", "MIKA Cyber-PCB", "Animated Circuit Traces",
        0xFF040814, 0xFF091229, 0xFF00F0FF, 0xFF7C3AED, 16, 1.2f, true
    ),
    MECHA_OVERDRIVE(
        "MECHA_OVERDRIVE", "Mecha Overdrive", "RedMagic Angular Cockpit",
        0xFF09060A, 0xFF1A0B14, 0xFFFF2A54, 0xFF00F0FF, 6, 1.6f, true
    ),
    AERO_GLASS(
        "AERO_GLASS", "Aero Glass", "OPPO ColorOS Frosted Pills",
        0xFF0A1120, 0xFF132238, 0xFF38BDF8, 0xFF818CF8, 24, 0.9f, false
    ),
    TACTICAL_STEALTH(
        "TACTICAL_STEALTH", "Tactical Stealth", "ASUS ROG Matte Obsidian",
        0xFF030305, 0xFF0A0B0F, 0xFFFF3B5C, 0xFF2EE6D6, 8, 1.3f, false
    )
}
