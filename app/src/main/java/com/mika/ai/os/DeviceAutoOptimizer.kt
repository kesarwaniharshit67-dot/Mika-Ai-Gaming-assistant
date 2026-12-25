package com.mika.ai.os

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import kotlin.math.roundToInt

object DeviceAutoOptimizer {

    fun detectAndOptimize(ctx: Context): DeviceHardwareProfile {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalGb = ((mi.totalMem / (1024L * 1024L * 1024L)) + 1L).toInt().coerceIn(2, 24)

        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displayHz = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.roundToInt()?.coerceIn(60, 165) ?: 60

        val rawSoc = buildString {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                append(Build.SOC_MANUFACTURER ?: "")
                append(" ")
                append(Build.SOC_MODEL ?: "")
            } else {
                append(Build.HARDWARE ?: "")
                append(" ")
                append(Build.BOARD ?: "")
            }
        }.trim()

        val upper = rawSoc.uppercase()
        val isHelio = upper.contains("HELIO") || Regex("MT67\\d+").containsMatchIn(upper)
        val isDimensity = upper.contains("DIMENSITY") || Regex("MT68\\d+|MT69\\d+").containsMatchIn(upper)
        val vendor = when {
            isDimensity -> "MediaTek Dimensity"
            isHelio -> "MediaTek Helio"
            upper.contains("MEDIATEK") || upper.contains("MT") -> "MediaTek"
            upper.contains("QUALCOMM") || upper.contains("SM") || upper.contains("QCOM") -> "Snapdragon"
            upper.contains("EXYNOS") || upper.contains("SAMSUNG") || upper.contains("S5E") -> "Exynos"
            upper.contains("UNISOC") || upper.contains("SPREADTRUM") || upper.contains("UMS") -> "Unisoc"
            upper.contains("GOOGLE") || upper.contains("TENSOR") -> "Tensor"
            else -> rawSoc.ifBlank { Build.MODEL ?: "Android SoC" }
        }

        val socLabel = if (rawSoc.isNotBlank() && !rawSoc.equals(vendor, true)) "$vendor ($rawSoc)".take(32) else vendor
        val isMediaTek = vendor.startsWith("MediaTek")
        val targetHz = when {
            isHelio || totalGb <= 4 -> minOf(displayHz, 90)
            displayHz >= 120 -> 120
            displayHz >= 90 -> 90
            else -> 60
        }

        val (tier, recMode, recText) = when {
            isHelio || totalGb <= 4 -> Triple(
                if (isHelio) "MEDIATEK HELIO OPT" else "ENTRY 4GB OPT",
                PerformanceMode.GT_PRO,
                "$socLabel • ${totalGb}GB RAM • ${displayHz}Hz: Lightweight 3D + Mali thermal guard (39.5°C) + High touch sampling auto-tuned!"
            )
            isDimensity -> Triple(
                "DIMENSITY PRO OPT",
                if (totalGb >= 8) PerformanceMode.RISE else PerformanceMode.GT_PRO,
                "$socLabel • ${totalGb}GB RAM • ${displayHz}Hz: MediaTek Dimensity frame-pacing + ${targetHz}Hz + Ultra touch + 39.5°C guard auto-tuned!"
            )
            totalGb <= 8 -> Triple(
                "MID-RANGE PRO",
                PerformanceMode.GT_PRO,
                "$socLabel • ${totalGb}GB RAM • ${displayHz}Hz: Balance Gold Mode + ${targetHz}Hz + Live FPS Graph + 3D Mika auto-tuned!"
            )
            else -> Triple(
                "FLAGSHIP OVERDRIVE",
                PerformanceMode.RISE,
                "$socLabel • ${totalGb}GB RAM • ${displayHz}Hz: Rise Crimson Mode + ${targetHz}Hz + Ultra Touch + Vision Coach auto-tuned!"
            )
        }

        // First-launch automatic default optimization tailored to detected SoC & RAM
        if (!PrefsStore.hasAutoOptimizedOnce(ctx)) {
            PrefsStore.setMode(ctx, recMode)
            PrefsStore.setGlassOpacity(ctx, if (totalGb <= 4 || isHelio) 0.84f else 0.72f)
            PrefsStore.setAmbientParticlesEnabled(ctx, !(isHelio && totalGb <= 4))
            val tunedEc = PrefsStore.getEnergyCube(ctx).copy(
                touchSampling = if (totalGb >= 6 && !isHelio) TouchSamplingMode.ULTRA else TouchSamplingMode.HIGH,
                gpuPreset = if (isHelio || totalGb <= 4) GpuPreset.POWER_SAVING else GpuPreset.STANDARD,
                targetRefreshHz = targetHz,
                autoVrs = true,
                wellbeingBreakReminder = true,
                chargeBypassAlert = true,
                chargeLimitPct = if (isMediaTek) 80 else 85,
                infoPillEnabled = true
            ).clamped()
            PrefsStore.saveEnergyCube(ctx, tunedEc)
            PrefsStore.markAutoOptimizedOnce(ctx)
        }

        return DeviceHardwareProfile(
            socLabel = socLabel,
            tierLabel = tier,
            totalRamGb = totalGb,
            maxHz = displayHz,
            recommendation = recText
        )
    }
}
