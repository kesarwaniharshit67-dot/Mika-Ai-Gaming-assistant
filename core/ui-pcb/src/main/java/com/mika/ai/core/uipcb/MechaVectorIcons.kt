package com.mika.ai.core.uipcb

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class MechaIconType {
    UNIVERSE_ORB,
    STUDIO_CHIP,
    SIDEBAR_WING,
    AVATAR_3D,
    VOICE_MIC,
    CHAT_PULSE,
    MUSIC_WAVE,
    MEMORY_CORE
}

/**
 * RedMagic / Mora-inspired sharp 45-degree angular neon vector icons rendered via Compose Canvas.
 */
@Composable
fun MechaVectorIcon(
    type: MechaIconType,
    tint: Color,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        val glow = tint.copy(alpha = 0.38f)

        when (type) {
            MechaIconType.UNIVERSE_ORB -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.9f, h * 0.35f)
                    lineTo(w * 0.78f, h * 0.9f)
                    lineTo(w * 0.22f, h * 0.9f)
                    lineTo(w * 0.1f, h * 0.35f)
                    close()
                }
                drawPath(p, glow, style = Stroke(width = w * 0.24f))
                drawPath(p, tint, style = stroke)
                drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.52f))
            }
            MechaIconType.STUDIO_CHIP -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.15f)
                    lineTo(w * 0.85f, h * 0.15f)
                    lineTo(w * 0.85f, h * 0.72f)
                    lineTo(w * 0.72f, h * 0.85f)
                    lineTo(w * 0.15f, h * 0.85f)
                    lineTo(w * 0.15f, h * 0.28f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.35f, h * 0.5f), Offset(w * 0.65f, h * 0.5f), strokeWidth = w * 0.12f)
                drawLine(tint, Offset(w * 0.5f, h * 0.35f), Offset(w * 0.5f, h * 0.65f), strokeWidth = w * 0.12f)
            }
            MechaIconType.SIDEBAR_WING -> {
                drawLine(tint, Offset(w * 0.15f, h * 0.2f), Offset(w * 0.85f, h * 0.2f), strokeWidth = w * 0.14f)
                drawLine(tint, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.65f, h * 0.5f), strokeWidth = w * 0.14f)
                drawLine(tint, Offset(w * 0.15f, h * 0.8f), Offset(w * 0.85f, h * 0.8f), strokeWidth = w * 0.14f)
            }
            MechaIconType.AVATAR_3D -> {
                val hex = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.3f)
                    lineTo(w * 0.88f, h * 0.7f)
                    lineTo(w * 0.5f, h * 0.92f)
                    lineTo(w * 0.12f, h * 0.7f)
                    lineTo(w * 0.12f, h * 0.3f)
                    close()
                }
                drawPath(hex, tint, style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.92f), strokeWidth = w * 0.1f)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.88f, h * 0.3f), strokeWidth = w * 0.1f)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.12f, h * 0.3f), strokeWidth = w * 0.1f)
            }
            MechaIconType.VOICE_MIC -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.15f), Offset(w * 0.5f, h * 0.62f), strokeWidth = w * 0.22f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.25f, h * 0.58f), Offset(w * 0.75f, h * 0.58f), strokeWidth = w * 0.12f)
                drawLine(tint, Offset(w * 0.5f, h * 0.58f), Offset(w * 0.5f, h * 0.88f), strokeWidth = w * 0.12f)
                drawLine(tint, Offset(w * 0.32f, h * 0.88f), Offset(w * 0.68f, h * 0.88f), strokeWidth = w * 0.12f)
            }
            MechaIconType.CHAT_PULSE -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.18f)
                    lineTo(w * 0.88f, h * 0.18f)
                    lineTo(w * 0.88f, h * 0.7f)
                    lineTo(w * 0.42f, h * 0.7f)
                    lineTo(w * 0.22f, h * 0.88f)
                    lineTo(w * 0.22f, h * 0.7f)
                    lineTo(w * 0.12f, h * 0.7f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            MechaIconType.MUSIC_WAVE -> {
                drawLine(tint, Offset(w * 0.2f, h * 0.65f), Offset(w * 0.2f, h * 0.35f), strokeWidth = w * 0.14f)
                drawLine(tint, Offset(w * 0.4f, h * 0.82f), Offset(w * 0.4f, h * 0.18f), strokeWidth = w * 0.14f)
                drawLine(tint, Offset(w * 0.6f, h * 0.72f), Offset(w * 0.6f, h * 0.28f), strokeWidth = w * 0.14f)
                drawLine(tint, Offset(w * 0.8f, h * 0.6f), Offset(w * 0.8f, h * 0.4f), strokeWidth = w * 0.14f)
            }
            MechaIconType.MEMORY_CORE -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
                drawLine(tint, Offset(w * 0.5f, h * 0.05f), Offset(w * 0.5f, h * 0.18f), strokeWidth = w * 0.11f)
                drawLine(tint, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.5f, h * 0.95f), strokeWidth = w * 0.11f)
            }
        }
    }
}
