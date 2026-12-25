package com.mika.ai.feature.ecosystem

import org.junit.Assert.assertTrue
import org.junit.Test

class MoraCareAlertsTest {
    @Test
    fun evaluateCareMessage_triggersFullChargeAndLowBatteryAlerts() {
        val cfg = MoraCareConfig(lowBatteryAlertPct = 20, fullChargeVoiceAlert = true, chargingPodEnabled = true, longSessionMinutes = 90)
        val fullMsg = MoraCareAlertsEngine.evaluateCareMessage(100, true, 10, cfg, "Harshit")
        val lowMsg = MoraCareAlertsEngine.evaluateCareMessage(15, false, 10, cfg, "Harshit")
        assertTrue(fullMsg?.contains("100%") == true)
        assertTrue(lowMsg?.contains("15%") == true)
    }
}
