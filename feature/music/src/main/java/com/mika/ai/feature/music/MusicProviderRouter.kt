package com.mika.ai.feature.music

enum class LegitMusicProvider(val label: String, val packageName: String) {
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("Spotify", "com.spotify.music"),
    JIOSAAVN("JioSaavn", "com.jio.media.jiobeats"),
    YOUTUBE("YouTube", "com.google.android.youtube")
}

object MusicProviderRouter {
    fun resolveMoodQuery(input: String): String {
        val q = input.lowercase()
        return when {
            q.contains("bhojpuri") -> "hit bhojpuri songs"
            q.contains("sad") -> "hindi sad songs playlist"
            q.contains("romantic") -> "bollywood romantic songs"
            q.contains("energetic") || q.contains("gaming") -> "energetic gaming phonk playlist"
            else -> input.trim().ifBlank { "trending hindi songs" }
        }
    }
}
