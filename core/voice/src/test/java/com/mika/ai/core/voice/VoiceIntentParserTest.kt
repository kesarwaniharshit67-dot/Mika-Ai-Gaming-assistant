package com.mika.ai.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceIntentParserTest {
    @Test
    fun parse_hinglishPoseAndDisruptiveCommands() {
        assertEquals(VoiceIntent.PoseCommand("SIT"), VoiceIntentParser.parse("Mika baith jao"))
        val clearIntent = VoiceIntentParser.parse("Mika clear all memory") as VoiceIntent.ToggleSetting
        assertTrue(clearIntent.requiresConfirmation)
    }
}
