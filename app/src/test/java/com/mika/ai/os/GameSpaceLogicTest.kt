package com.mika.ai.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSpaceLogicTest {

    @Test
    fun performanceModesExposeAllFourRedMagicModes() {
        val modes = PerformanceMode.entries
        assertEquals(4, modes.size)
        assertEquals(listOf("ECO", "BALANCE", "RISE", "DIABLO"), modes.map { it.title })
        assertEquals(4, modes.map { it.accentHex }.toSet().size)
    }

    @Test
    fun energyCubeClampsOutOfRangeValues() {
        val clamped = EnergyCubeConfig(
            touchSensitivity = 9,
            touchSmoothness = -8,
            touchStabilization = 4,
            msaaLevel = 99,
            afLevel = 32,
            targetRefreshHz = 77,
            chargeLimitPct = 15
        ).clamped()

        assertEquals(2, clamped.touchSensitivity)
        assertEquals(-2, clamped.touchSmoothness)
        assertEquals(2, clamped.touchStabilization)
        assertEquals(2, clamped.msaaLevel)
        assertEquals(4, clamped.afLevel)
        assertEquals(90, clamped.targetRefreshHz)
        assertEquals(60, clamped.chargeLimitPct)
    }

    @Test
    fun pluginCatalogHasUniqueIdsAndValidRatings() {
        val plugins = GameSpacePluginCatalog.all
        assertTrue(plugins.size >= 12)
        assertEquals(plugins.size, plugins.map { it.id }.toSet().size)
        plugins.forEach { p ->
            assertTrue("${p.id} strat", p.stratRating in 1..3)
            assertTrue("${p.id} op", p.opRating in 1..3)
            assertTrue("${p.id} diffc", p.diffcRating in 1..3)
        }
        assertEquals(5, GameSpacePluginCatalog.defaultTriggerProfiles.size)
    }

    @Test
    fun readinessPredictorRewardsCoolLowPingBoostedStateOverHotState() {
        val coolTelemetry = DeviceTelemetry(
            freeRamMb = 4096,
            totalRamMb = 8192,
            ramUsedPercent = 50,
            batteryTempC = 33.5f,
            batteryPct = 85,
            thermalStatusLabel = "COOL",
            thermalSeverity = 0,
            refreshRateHz = 120,
            pingMs = 28
        )
        val hotTelemetry = DeviceTelemetry(
            freeRamMb = 512,
            totalRamMb = 4096,
            ramUsedPercent = 88,
            batteryTempC = 43.2f,
            batteryPct = 18,
            thermalStatusLabel = "CRITICAL",
            thermalSeverity = 3,
            refreshRateHz = 60,
            pingMs = 175
        )

        val peak = WinRatePredictor.estimate(
            coolTelemetry, PerformanceMode.RISE,
            netGuardActive = true, dndActive = true, footstepBoostLevel = 2,
            gameGenre = "BATTLE ROYALE"
        )
        val hot = WinRatePredictor.estimate(
            hotTelemetry, PerformanceMode.DIABLO,
            netGuardActive = false, dndActive = false, footstepBoostLevel = 0,
            gameGenre = "BATTLE ROYALE"
        )

        assertTrue(peak.scorePct in 85..99)
        assertEquals("PEAK READY", peak.tierLabel)
        assertTrue(hot.scorePct < peak.scorePct)
        assertEquals("COOL FIRST", hot.tierLabel)
    }

    @Test
    fun formatPlaytimeAndMergeFiberNoteWorkCorrectly() {
        assertEquals("0m", GameSpaceHelpers.formatPlaytime(-5))
        assertEquals("42m", GameSpaceHelpers.formatPlaytime(42))
        assertEquals("2h 5m", GameSpaceHelpers.formatPlaytime(125))

        val first = GameSpaceHelpers.mergeFiberNote("", "  BGMI gyro 300  ")
        assertEquals("BGMI gyro 300", first)

        val dedup = GameSpaceHelpers.mergeFiberNote(first, "bgmi gyro 300")
        assertEquals("BGMI gyro 300", dedup)

        val second = GameSpaceHelpers.mergeFiberNote(dedup, "Drop Pochinki")
        assertEquals("Drop Pochinki\nBGMI gyro 300", second)
    }
}
