package com.mika.ai.feature.ecosystem

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

data class MoraCareConfig(
    val lowBatteryAlertPct: Int = 20,
    val fullChargeVoiceAlert: Boolean = true,
    val chargingPodEnabled: Boolean = true,
    val longSessionMinutes: Int = 90
)

object MoraCareAlertsEngine {
    private const val PREF = "mika_mora_care_prefs"

    fun load(ctx: Context): MoraCareConfig {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return MoraCareConfig(
            lowBatteryAlertPct = p.getInt("lowBat", 20),
            fullChargeVoiceAlert = p.getBoolean("fullChg", true),
            chargingPodEnabled = p.getBoolean("chgPod", true),
            longSessionMinutes = p.getInt("longSess", 90)
        )
    }

    fun save(ctx: Context, cfg: MoraCareConfig) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("lowBat", cfg.lowBatteryAlertPct)
            .putBoolean("fullChg", cfg.fullChargeVoiceAlert)
            .putBoolean("chgPod", cfg.chargingPodEnabled)
            .putInt("longSess", cfg.longSessionMinutes)
            .apply()
    }

    fun evaluateCareMessage(batteryPct: Int, isCharging: Boolean, sessionMinutes: Int, cfg: MoraCareConfig, userName: String): String? {
        return when {
            isCharging && batteryPct >= 100 && cfg.fullChargeVoiceAlert ->
                "$userName, Energy Replenishment 100% complete! Charger nikaal sakte ho."
            !isCharging && batteryPct <= cfg.lowBatteryAlertPct ->
                "$userName, battery $batteryPct% bachi hai — Mini Mode ON kar lo ya charger lagao!"
            sessionMinutes >= cfg.longSessionMinutes ->
                "$userName, $sessionMinutes minutes se continuous gaming chal rahi hai — 5 minute eyes ko rest de do!"
            else -> null
        }
    }
}

class ChargingPodReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_POWER_CONNECTED) {
            val cfg = MoraCareAlertsEngine.load(context)
            if (cfg.chargingPodEnabled) {
                val launch = Intent().setClassName(context.packageName, "com.mika.ai.os.EnergyChargingPodActivity").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(launch) }
            }
        }
    }
}

class MikaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val launch = Intent().setClassName(context.packageName, "com.mika.ai.os.MikaAwakeningAlarmActivity").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { context.startActivity(launch) }
    }
}
