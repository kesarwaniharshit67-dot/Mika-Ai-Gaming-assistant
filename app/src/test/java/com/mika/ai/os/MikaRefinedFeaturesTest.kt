package com.mika.ai.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MikaRefinedFeaturesTest {

    @Test
    fun stereoAudioAnalyzerDetectsLeftRightCenterAndQuiet() {
        val quiet = ShortArray(200) { 0 }
        val rQuiet = TacticalAudioAnalyzer.analyzeStereoPcm16(quiet, "Harshit")
        assertEquals(AudioDirection.QUIET, rQuiet.direction)
        assertEquals(AudioProximity.SILENT, rQuiet.proximity)

        val leftLoud = ShortArray(400) { i -> if (i % 2 == 0) 14000 else 1000 }
        val rLeft = TacticalAudioAnalyzer.analyzeStereoPcm16(leftLoud, "Harshit")
        assertEquals(AudioDirection.LEFT, rLeft.direction)
        assertEquals(AudioProximity.NEAR, rLeft.proximity)
        assertTrue(rLeft.hintText.contains("Harshit"))

        val rightMid = ShortArray(400) { i -> if (i % 2 == 1) 4500 else 500 }
        val rRight = TacticalAudioAnalyzer.analyzeStereoPcm16(rightMid, "Harshit")
        assertEquals(AudioDirection.RIGHT, rRight.direction)
        assertEquals(AudioProximity.MID, rRight.proximity)

        val center = ShortArray(400) { 9000 }
        val rCenter = TacticalAudioAnalyzer.analyzeStereoPcm16(center, "Harshit")
        assertEquals(AudioDirection.CENTER, rCenter.direction)
        assertEquals(AudioProximity.NEAR, rCenter.proximity)
    }

    @Test
    fun affirmativeFilterRepliesAreRecognized() {
        assertTrue(TacticalAudioAnalyzer.isAffirmativeFilterReply("Haan apply kar do"))
        assertTrue(TacticalAudioAnalyzer.isAffirmativeFilterReply("yes"))
        assertTrue(TacticalAudioAnalyzer.isAffirmativeFilterReply("filter laga do"))
        assertFalse(TacticalAudioAnalyzer.isAffirmativeFilterReply("nahi abhi mat karo"))
    }

    @Test
    fun expandedVoiceSettingCommandsParseCorrectly() {
        assertEquals("mode_rise" to true, MikaAiBrain.parseSettingCommand("Rise mode laga do"))
        assertEquals("mode_eco" to true, MikaAiBrain.parseSettingCommand("Eco mode on karo"))
        assertEquals("mode_diablo" to true, MikaAiBrain.parseSettingCommand("Diablo mode chalu"))
        assertEquals("hunt" to true, MikaAiBrain.parseSettingCommand("Hunt filter apply karo"))
        assertEquals("hunt" to false, MikaAiBrain.parseSettingCommand("Night filter off karo"))
        assertEquals("crosshair_hide" to true, MikaAiBrain.parseSettingCommand("Crosshair hide karo"))
        assertEquals("crosshair_hide" to false, MikaAiBrain.parseSettingCommand("Crosshair show karo"))
        assertEquals("aux_line" to true, MikaAiBrain.parseSettingCommand("Range line on karo"))
        assertEquals("counter" to true, MikaAiBrain.parseSettingCommand("Counter start karo"))
        assertEquals("timer" to false, MikaAiBrain.parseSettingCommand("Stopwatch band karo"))
        assertEquals("touch_lock" to true, MikaAiBrain.parseSettingCommand("Touch lock enable"))
        assertEquals("brightness_down" to true, MikaAiBrain.parseSettingCommand("Brightness kam karo"))
        assertEquals("volume_up" to true, MikaAiBrain.parseSettingCommand("Volume badha do"))
        assertEquals("fiber_save" to true, MikaAiBrain.parseSettingCommand("Fiber note save karo"))
        assertNull(MikaAiBrain.parseSettingCommand("aaj mausam kaisa hai"))
    }

    @Test
    fun songParserHandlesHinglishGenres() {
        assertEquals("hindi sad song", MikaAiBrain.parseSongRequest("koi sad song sunao"))
        assertEquals("trending bhojpuri song", MikaAiBrain.parseSongRequest("bhojpuri gaana bajao"))
        assertEquals("trending punjabi song", MikaAiBrain.parseSongRequest("play punjabi music"))
        assertEquals("gaming phonk music", MikaAiBrain.parseSongRequest("gaming phonk laga do"))
        assertNull(MikaAiBrain.parseSongRequest("ping kitna aa raha hai"))
    }
}
