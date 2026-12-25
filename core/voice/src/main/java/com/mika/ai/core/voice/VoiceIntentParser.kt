package com.mika.ai.core.voice

sealed class VoiceIntent {
    data class PoseCommand(val pose: String) : VoiceIntent()
    data class ToggleSetting(val settingKey: String, val enable: Boolean, val requiresConfirmation: Boolean) : VoiceIntent()
    data class PlayMusic(val query: String) : VoiceIntent()
    data class OpenModule(val moduleId: String) : VoiceIntent()
    data object QuietMode : VoiceIntent()
    data object GeneralChat : VoiceIntent()
}

object VoiceIntentParser {
    fun parse(utterance: String): VoiceIntent {
        val q = utterance.lowercase().trim()
        return when {
            q.contains("be quiet") || q.contains("chup") || q.contains("mute") -> VoiceIntent.QuietMode
            q.contains("baith") || q.contains("sit down") -> VoiceIntent.PoseCommand("SIT")
            q.contains("peeche") || q.contains("turn around") -> VoiceIntent.PoseCommand("TURN_BACK")
            q.contains("khadi") || q.contains("stand up") -> VoiceIntent.PoseCommand("STAND")
            q.contains("dance") -> VoiceIntent.PoseCommand("DANCE")
            q.contains("sleep") || q.contains("so jao") -> VoiceIntent.PoseCommand("SLEEPY")
            q.contains("song") || q.contains("gaana") || q.contains("music") -> VoiceIntent.PlayMusic(utterance)
            q.contains("gaming mode") -> VoiceIntent.ToggleSetting("gaming_mode", !q.contains("off"), false)
            q.contains("clear all memory") -> VoiceIntent.ToggleSetting("clear_memory", true, true)
            q.contains("open memory") -> VoiceIntent.OpenModule("memory_timeline")
            q.contains("open hud") || q.contains("show performance") -> VoiceIntent.OpenModule("hud")
            else -> VoiceIntent.GeneralChat
        }
    }
}
