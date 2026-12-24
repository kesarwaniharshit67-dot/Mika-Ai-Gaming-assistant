package com.mika.ai.os

import android.app.ActivityManager
import android.content.Context
import android.os.Build

object DeviceAutoOptimizer {

    fun detectAndOptimize(ctx: Context): DeviceHardwareProfile {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalGb = ((mi.totalMem / (1024L * 1024L * 1024L)) + 1L).toInt().coerceIn(2, 24)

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
        val vendor = when {
            upper.contains("QUALCOMM") || upper.contains("SM") || upper.contains("QCOM") -> "Snapdragon"
            upper.contains("MEDIATEK") || upper.contains("MT") || upper.contains("DIMENSITY") -> "MediaTek"
            upper.contains("EXYNOS") || upper.contains("SAMSUNG") || upper.contains("S5E") -> "Exynos"
            upper.contains("UNISOC") || upper.contains("SPREADTRUM") || upper.contains("UMS") -> "Unisoc"
            upper.contains("GOOGLE") || upper.contains("TENSOR") -> "Tensor"
            else -> rawSoc.ifBlank { Build.MODEL ?: "Android SoC" }
        }

        val socLabel = if (rawSoc.isNotBlank() && !rawSoc.equals(vendor, true)) "$vendor ($rawSoc)".take(28) else vendor

        val (tier, recMode, recText) = when {
            totalGb <= 4 -> Triple(
                "ENTRY 4GB OPTIMIZED",
                PerformanceMode.GT_PRO,
                "$socLabel • ${totalGb}GB RAM detected: Lightweight 3D Mika + Thermal Guard 41°C + Safe Net Guard auto-tuned!"
            )
            totalGb <= 8 -> Triple(
                "MID-RANGE PRO",
                PerformanceMode.GT_PRO,
                "$socLabel • ${totalGb}GB RAM detected: High-FPS PCB Gloss + Live FPS Graph + 3D Mika auto-tuned!"
            )
            else -> Triple(
                "FLAGSHIP OVERDRIVE",
                PerformanceMode.DIABLO,
                "$socLabel • ${totalGb}GB RAM detected: Full Overdrive Mode + Max Visual Effects + Vision Coach unlocked!"
            )
        }

        // First-launch automatic default optimization
        if (!PrefsStore.hasAutoOptimizedOnce(ctx)) {
            PrefsStore.setMode(ctx, recMode)
            PrefsStore.setGlassOpacity(ctx, if (totalGb <= 4) 0.78f else 0.68f)
            PrefsStore.setAmbientParticlesEnabled(ctx, true)
            PrefsStore.markAutoOptimizedOnce(ctx)
        }

        return DeviceHardwareProfile(
            socLabel = socLabel,
            tierLabel = tier,
            totalRamGb = totalGb,
            maxHz = 90,
            recommendation = recText
        )
    }
}
