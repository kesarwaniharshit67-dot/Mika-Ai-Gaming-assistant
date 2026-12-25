package com.mika.ai.os

import androidx.compose.runtime.Immutable

@Immutable
enum class TouchSamplingMode(val id: String, val label: String, val detail: String) {
    HIGH("HIGH", "High (Low Power)", "Balanced polling & thermals"),
    ULTRA("ULTRA", "Ultra-High", "Lowest touch latency preset")
}

@Immutable
enum class EdgeProtectionLevel(val id: String, val label: String) {
    SMALLEST("SMALLEST", "Smallest"),
    MEDIUM("MEDIUM", "Medium"),
    BROAD("BROAD", "Broad")
}

@Immutable
enum class GpuPreset(val id: String, val label: String) {
    STANDARD("STANDARD", "Standard"),
    POWER_SAVING("POWER_SAVING", "Power Saving"),
    HIGH_QUALITY("HIGH_QUALITY", "High Quality"),
    CUSTOM("CUSTOM", "Custom")
}

@Immutable
enum class GameSpaceTab(val id: String, val label: String) {
    LOBBY("LOBBY", "GAME LOBBY"),
    SUPER_BASE("SUPER_BASE", "SUPER BASE")
}

@Immutable
data class EnergyCubeConfig(
    val touchSampling: TouchSamplingMode = TouchSamplingMode.HIGH,
    val touchSensitivity: Int = 0,     // -2..+2
    val touchSmoothness: Int = 0,      // -2..+2
    val touchStabilization: Int = 0,   // -2..+2
    val edgeProtection: EdgeProtectionLevel = EdgeProtectionLevel.MEDIUM,
    val gpuPreset: GpuPreset = GpuPreset.STANDARD,
    val msaaLevel: Int = 2,            // 1, 2, 4
    val afLevel: Int = 4,              // 1, 2, 4, 8
    val autoVrs: Boolean = true,
    val targetRefreshHz: Int = 90,     // 60, 90, 120, 144
    val chargeBypassAlert: Boolean = true,
    val chargeLimitPct: Int = 80,
    val wellbeingBreakReminder: Boolean = true,
    val wifiLowLatencyHint: Boolean = true,
    val netChangeGuard: Boolean = true,
    val antiMistouchSecondaryExit: Boolean = true,
    val antiMistouchNoStatusBar: Boolean = true,
    val antiMistouchNoThreeFinger: Boolean = false,
    val infoPillEnabled: Boolean = true,
    val auxiliaryLineEnabled: Boolean = false,
    val counterOverlayEnabled: Boolean = false,
    val crosshairQuickHide: Boolean = false,
    val enhancedColorMode: Boolean = false
) {
    fun clamped(): EnergyCubeConfig = copy(
        touchSensitivity = touchSensitivity.coerceIn(-2, 2),
        touchSmoothness = touchSmoothness.coerceIn(-2, 2),
        touchStabilization = touchStabilization.coerceIn(-2, 2),
        msaaLevel = if (msaaLevel in listOf(1, 2, 4)) msaaLevel else 2,
        afLevel = if (afLevel in listOf(1, 2, 4, 8)) afLevel else 4,
        targetRefreshHz = if (targetRefreshHz in listOf(60, 90, 120, 144)) targetRefreshHz else 90,
        chargeLimitPct = chargeLimitPct.coerceIn(60, 100)
    )
}

@Immutable
data class TriggerProfile(
    val id: String,
    val name: String,
    val mode: PerformanceMode,
    val crosshair: CrosshairStyle,
    val footstepLevel: Int,
    val rapidFireCpsLabel: String,
    val macroNote: String
)

@Immutable
data class GameSpacePluginSpec(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val stratRating: Int, // 1..3
    val opRating: Int,    // 1..3
    val diffcRating: Int  // 1..3
)

object GameSpacePluginCatalog {
    val all: List<GameSpacePluginSpec> = listOf(
        GameSpacePluginSpec("crosshair", "Crosshair", "AIM", "Center reticle with Quick Hide toggle for FPS & BR titles.", 2, 3, 1),
        GameSpacePluginSpec("hunt", "Hunt Filter", "VISION", "Night cyan & amber contrast overlay for dark corners.", 3, 2, 1),
        GameSpacePluginSpec("aux_line", "Auxiliary Line", "TACTICAL", "Dashed range & AoE grid lines over gameplay.", 3, 1, 2),
        GameSpacePluginSpec("stopwatch", "Stopwatch", "TIMING", "Draggable match & enemy cooldown timer.", 3, 2, 1),
        GameSpacePluginSpec("counter", "Event Counter", "UTILITY", "Floating tally counter for kills, pulls & zone events.", 2, 1, 1),
        GameSpacePluginSpec("footstep", "Sound EQ Boost", "AUDIO", "LoudnessEnhancer +6/+12 dB cue amplification.", 2, 3, 1),
        GameSpacePluginSpec("live_graph", "Info Overlay", "TELEMETRY", "Live Choreographer FPS, ping, temp & RAM sparkline.", 2, 2, 1),
        GameSpacePluginSpec("rgb_edge", "LED Edge Strip", "STYLE", "Mode-reactive crimson/gold/green breathing bezel.", 1, 1, 1),
        GameSpacePluginSpec("net_guard", "Net Guard VPN", "NETWORK", "Local non-root firewall to reduce background ping spikes.", 2, 3, 2),
        GameSpacePluginSpec("dnd", "Bullet Shield", "FOCUS", "Silence pop-ups & route alerts away during clutches.", 1, 3, 1),
        GameSpacePluginSpec("touch_lock", "Touch Shield", "GUARD", "Full-screen double-tap accidental touch lock.", 1, 2, 1),
        GameSpacePluginSpec("afk_dim", "Screen Hang-Up", "POWER", "Black anti-burn-in AFK dimmer with battery readout.", 1, 1, 1),
        GameSpacePluginSpec("mika_3d", "Mika 3D Float", "AI", "Interactive 3D companion with voice lip-sync & poses.", 2, 3, 1),
        GameSpacePluginSpec("screen_vision", "AI Vision Coach", "AI", "Live screen tactical hints & darkness alerts.", 3, 3, 2)
    )

    val defaultTriggerProfiles: List<TriggerProfile> = listOf(
        TriggerProfile("tp_bgmi", "BGMI Sniper", PerformanceMode.RISE, CrosshairStyle.SNIPER_X, 2, "5 CPS", "Cover pe jhuk ke peek + gyro quick-scope"),
        TriggerProfile("tp_ff", "FF One-Tap", PerformanceMode.RISE, CrosshairStyle.CYBER_DOT, 1, "10 CPS", "Drag up smooth • Sensitivity high"),
        TriggerProfile("tp_codm", "CODM Rush", PerformanceMode.GT_PRO, CrosshairStyle.REDMAGIC_PLUS, 2, "5 CPS", "Pre-fire corners with Footstep +12dB"),
        TriggerProfile("tp_moba", "MOBA Rank", PerformanceMode.GT_PRO, CrosshairStyle.OFF, 0, "3 CPS", "Watch minimap timer every 15s"),
        TriggerProfile("tp_cool", "Cool Grind", PerformanceMode.ECO, CrosshairStyle.OFF, 0, "3 CPS", "Low heat 60Hz long session profile")
    )
}

@Immutable
data class ReadinessScore(
    val scorePct: Int,
    val tierLabel: String,
    val primaryTip: String
)

/**
 * Pure Kotlin readiness estimator based on live device telemetry and active Game Space optimizations.
 * Honest local estimate — does not read private game server data.
 */
object WinRatePredictor {
    fun estimate(
        telemetry: DeviceTelemetry,
        mode: PerformanceMode,
        netGuardActive: Boolean,
        dndActive: Boolean,
        footstepBoostLevel: Int,
        gameGenre: String
    ): ReadinessScore {
        var score = 62
        // RAM headroom
        val freeRatio = telemetry.freeRamMb.toFloat() / telemetry.totalRamMb.coerceAtLeast(1024).toFloat()
        score += when {
            freeRatio >= 0.45f -> 12
            freeRatio >= 0.30f -> 7
            freeRatio >= 0.18f -> 2
            else -> -10
        }
        // Thermal stability
        score += when {
            telemetry.batteryTempC < 36f -> 10
            telemetry.batteryTempC < 39.5f -> 5
            telemetry.batteryTempC < 42f -> -6
            else -> -16
        }
        if (telemetry.thermalSeverity >= 2) score -= 8
        // Ping stability
        score += when {
            telemetry.pingMs in 1..45 -> 10
            telemetry.pingMs in 46..85 -> 5
            telemetry.pingMs in 86..120 -> -4
            telemetry.pingMs > 120 -> -12
            else -> 0
        }
        // Mode & active tactical assists
        score += when (mode) {
            PerformanceMode.RISE -> 5
            PerformanceMode.DIABLO -> if (telemetry.batteryTempC >= 41f) -4 else 7
            PerformanceMode.GT_PRO -> 3
            PerformanceMode.ECO -> -2
        }
        if (netGuardActive) score += 3
        if (dndActive) score += 2
        if (footstepBoostLevel > 0 && (gameGenre.contains("ROYALE", true) || gameGenre.contains("SHOOTER", true) || gameGenre.contains("FPS", true))) {
            score += 3
        }

        val finalScore = score.coerceIn(18, 99)
        val tier = when {
            finalScore >= 85 -> "PEAK READY"
            finalScore >= 70 -> "MATCH READY"
            finalScore >= 52 -> "TUNABLE"
            else -> "COOL FIRST"
        }
        val tip = when {
            telemetry.batteryTempC >= 41.5f -> "Temp ${"%.1f".format(telemetry.batteryTempC)}°C — Switch to ECO or cool phone 2 min."
            telemetry.pingMs > 110 -> "High ping ${telemetry.pingMs}ms — Enable Net Guard VPN before ranked."
            freeRatio < 0.20f -> "Low free RAM (${telemetry.freeRamMb}MB) — Clear background apps."
            !dndActive -> "Turn on Bullet Shield (DND) to block clutch pop-ups."
            mode == PerformanceMode.ECO -> "Ready for low-heat grind; switch to RISE for max FPS."
            else -> "Thermals, RAM & link look solid — lock in!"
        }
        return ReadinessScore(finalScore, tier, tip)
    }
}

object GameSpaceHelpers {
    fun formatPlaytime(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun mergeFiberNote(existing: String, incoming: String, maxChars: Int = 240): String {
        val cleanIn = incoming.trim().replace(Regex("\\s+"), " ")
        if (cleanIn.isBlank()) return existing
        val lines = existing.lines().map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        if (lines.any { it.equals(cleanIn, ignoreCase = true) }) return lines.joinToString("\n")
        lines.add(0, cleanIn.take(120))
        return lines.take(6).joinToString("\n").take(maxChars)
    }
}
