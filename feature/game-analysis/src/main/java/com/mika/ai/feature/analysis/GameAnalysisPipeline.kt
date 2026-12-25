package com.mika.ai.feature.analysis

data class CoachingSignal(
    val summary: String,
    val confidence: Float, // 0.0f..1.0f
    val source: String     // "VISIBLE_SCREEN" or "AUTHORIZED_AUDIO"
)

object GameAnalysisPipeline {
    const val MAX_REPLAY_BUFFER_SECONDS = 30
    const val MIN_CONFIDENCE_THRESHOLD = 0.55f

    fun formatCoachingCallout(signal: CoachingSignal, userName: String): String {
        return if (signal.confidence < MIN_CONFIDENCE_THRESHOLD) {
            "$userName, ${signal.summary} — lekin confidence low hai (${(signal.confidence * 100).toInt()}%), confirm karke hi push karo."
        } else {
            "$userName, ${signal.summary} (${(signal.confidence * 100).toInt()}% confidence)."
        }
    }
}
