package com.mika.ai.os

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

object TelemetryMonitor {

    fun sampleFast(context: Context, lastPingMs: Int): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
        val availMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
        val usedPct = (((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f)
            .roundToInt().coerceIn(0, 100)

        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 340) ?: 340
        val tempC = rawTemp / 10f
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batPct = ((level.toFloat() / scale.coerceAtLeast(1).toFloat()) * 100f).roundToInt()

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.currentThermalStatus
        } else 0

        val thermalLabel = when (thermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> if (tempC >= 41.5f) "WARM" else "COOL"
            PowerManager.THERMAL_STATUS_LIGHT -> "WARM"
            PowerManager.THERMAL_STATUS_MODERATE -> "HOT"
            else -> "CRITICAL"
        }

        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val hz = display?.refreshRate?.roundToInt()?.coerceIn(30, 165) ?: 60

        return DeviceTelemetry(
            freeRamMb = availMb,
            totalRamMb = totalMb,
            ramUsedPercent = usedPct,
            batteryTempC = tempC,
            batteryPct = batPct,
            thermalStatusLabel = thermalLabel,
            thermalSeverity = thermalStatus,
            refreshRateHz = hz,
            pingMs = lastPingMs
        )
    }

    suspend fun measurePingMs(): Int = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 900)
            }
            (System.currentTimeMillis() - start).toInt().coerceIn(5, 999)
        }.getOrDefault(-1)
    }
}
