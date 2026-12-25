package com.mika.ai.os

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.cos
import kotlin.math.sin

fun extractDominantIconColor(drawable: Drawable?, fallback: Color): Color {
    if (drawable == null) return fallback
    return runCatching {
        val bmp = drawable.toBitmap(width = 16, height = 16, config = Bitmap.Config.ARGB_8888)
        var bestR = 0; var bestG = 0; var bestB = 0; var bestScore = -1f
        for (y in 2 until 14) {
            for (x in 2 until 14) {
                val px = bmp.getPixel(x, y)
                if (((px ushr 24) and 0xFF) < 180) continue
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
                val lum = (r * 0.299f + g * 0.587f + b * 0.114f) / 255f
                val score = sat * 1.6f + (if (lum in 0.22f..0.85f) 0.7f else 0.1f)
                if (score > bestScore) {
                    bestScore = score; bestR = r; bestG = g; bestB = b
                }
            }
        }
        if (bestScore > 0.35f) Color(bestR, bestG, bestB) else fallback
    }.getOrDefault(fallback)
}

fun pcbPanelShape(themeStyle: UiThemeStyle, radiusDp: Dp = 18.dp): Shape = when (themeStyle) {
    UiThemeStyle.PCB_GLOSSY, UiThemeStyle.MECHA_OVERDRIVE -> CutCornerShape(topStart = radiusDp, topEnd = 6.dp, bottomEnd = radiusDp, bottomStart = 6.dp)
    UiThemeStyle.LIQUID_GLASS -> RoundedCornerShape(radiusDp)
    UiThemeStyle.STEALTH_OLED -> RoundedCornerShape(10.dp)
}

@Composable
fun PcbFuturisticBackdrop(
    themeStyle: UiThemeStyle,
    accent: Color,
    glow: Color,
    activeWireTarget: String,
    ambientParticles: Boolean,
    lowPowerFreeze: Boolean
) {
    val phase = if (lowPowerFreeze || !ambientParticles) {
        0.3f
    } else {
        val tr = rememberInfiniteTransition(label = "pcb_pulse")
        val a by tr.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "signal_packet"
        )
        a
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val bgBrush = when (themeStyle) {
            UiThemeStyle.PCB_GLOSSY, UiThemeStyle.MECHA_OVERDRIVE -> Brush.linearGradient(listOf(Color(0xFF030712), Color(0xFF071326), Color(0xFF03060E)))
            UiThemeStyle.LIQUID_GLASS -> Brush.linearGradient(listOf(Color(0xFF050816), Color(0xFF0F1A36), Color(0xFF060A18)))
            UiThemeStyle.STEALTH_OLED -> Brush.linearGradient(listOf(Color(0xFF010204), Color(0xFF030508)))
        }
        Box(modifier = Modifier.fillMaxSize().background(bgBrush))

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val cy = h * 0.50f

            // Glossy ambient radial aura behind Center-Stage 3D Mika
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.24f), glow.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.maxDimension * 0.42f
                ),
                radius = size.maxDimension * 0.42f,
                center = Offset(cx, cy)
            )

            // Futuristic PCB Circuit Traces radiating from Center-Stage Mika to Left, Right, and Bottom feature docks!
            val traceColor = accent.copy(alpha = if (themeStyle == UiThemeStyle.PCB_GLOSSY) 0.30f else 0.16f)
            val strokeW = 1.6.dp.toPx()

            val traces = listOf(
                // Left Wing Traces
                listOf(Offset(cx - w * 0.14f, cy - h * 0.18f), Offset(w * 0.28f, cy - h * 0.18f), Offset(w * 0.22f, h * 0.24f), Offset(w * 0.04f, h * 0.24f)),
                listOf(Offset(cx - w * 0.15f, cy), Offset(w * 0.24f, cy), Offset(w * 0.18f, h * 0.54f), Offset(w * 0.04f, h * 0.54f)),
                listOf(Offset(cx - w * 0.14f, cy + h * 0.18f), Offset(w * 0.26f, cy + h * 0.18f), Offset(w * 0.20f, h * 0.78f), Offset(w * 0.06f, h * 0.78f)),
                // Right Wing Traces
                listOf(Offset(cx + w * 0.14f, cy - h * 0.18f), Offset(w * 0.72f, cy - h * 0.18f), Offset(w * 0.78f, h * 0.24f), Offset(w * 0.96f, h * 0.24f)),
                listOf(Offset(cx + w * 0.15f, cy), Offset(w * 0.76f, cy), Offset(w * 0.82f, h * 0.54f), Offset(w * 0.96f, h * 0.54f)),
                listOf(Offset(cx + w * 0.14f, cy + h * 0.18f), Offset(w * 0.74f, cy + h * 0.18f), Offset(w * 0.80f, h * 0.78f), Offset(w * 0.94f, h * 0.78f)),
                // Bottom Dock Traces
                listOf(Offset(cx - w * 0.05f, cy + h * 0.26f), Offset(cx - w * 0.05f, h * 0.92f)),
                listOf(Offset(cx + w * 0.05f, cy + h * 0.26f), Offset(cx + w * 0.05f, h * 0.92f))
            )

            traces.forEachIndexed { idx, pts ->
                val isHot = (activeWireTarget == "LEFT" && idx < 3) ||
                    (activeWireTarget == "RIGHT" && idx in 3..5) ||
                    (activeWireTarget == "DOWN" && idx >= 6)
                val p = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(
                    path = p,
                    color = if (isHot) accent.copy(alpha = 0.85f) else traceColor,
                    style = Stroke(width = if (isHot) strokeW * 1.8f else strokeW, cap = StrokeCap.Round)
                )
                // Solder pads at ends
                drawCircle(color = if (isHot) Color.White else accent.copy(alpha = 0.55f), radius = 3.dp.toPx(), center = pts.first())
                drawCircle(color = if (isHot) accent else accent.copy(alpha = 0.45f), radius = 3.dp.toPx(), center = pts.last())

                // Animated neon data pulse traveling along each PCB trace!
                if (pts.size >= 2) {
                    val segIdx = ((phase * (pts.size - 1)).toInt()).coerceIn(0, pts.size - 2)
                    val localT = (phase * (pts.size - 1)) - segIdx
                    val a = pts[segIdx]
                    val b = pts[segIdx + 1]
                    val px = a.x + (b.x - a.x) * localT
                    val py = a.y + (b.y - a.y) * localT
                    drawCircle(
                        color = if (isHot) Color.White else accent.copy(alpha = 0.75f),
                        radius = if (isHot) 4.dp.toPx() else 2.4.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

@Composable
fun PcbGlassPanel(
    modifier: Modifier = Modifier,
    themeStyle: UiThemeStyle = UiThemeStyle.PCB_GLOSSY,
    accentColor: Color = Color(0xFF00F0FF),
    glassOpacity: Float = 0.74f,
    radiusDp: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = pcbPanelShape(themeStyle, radiusDp)
    val bgBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (themeStyle == UiThemeStyle.STEALTH_OLED) 0.04f else 0.14f),
            Color(0xFF0B162C).copy(alpha = glassOpacity.coerceIn(0.45f, 0.96f)),
            Color(0xFF040914).copy(alpha = (glassOpacity + 0.14f).coerceAtMost(0.98f))
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.45f),
            accentColor.copy(alpha = 0.75f),
            Color.White.copy(alpha = 0.10f),
            accentColor.copy(alpha = 0.80f)
        )
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(1.2.dp, borderBrush, shape)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.60f)
                .height(1.8.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, accentColor, Color.Transparent)))
        )
        content()
    }
}

@Composable
fun PcbFeatureRowChip(
    title: String,
    status: String,
    active: Boolean,
    accent: Color,
    themeStyle: UiThemeStyle,
    onToggle: () -> Unit,
    onHelp: () -> Unit
) {
    val shape = pcbPanelShape(themeStyle, 12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (active) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.32f), Color(0xCC091324)))
                else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.07f), Color(0xBB060B16)))
            )
            .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.16f), shape)
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else Color(0xFF475569))
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(title, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(status, color = if (active) accent else Color(0xFF94A3B8), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        // Tiny (?) Feature Explainer button!
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(0.8.dp, accent.copy(alpha = 0.65f), CircleShape)
                .clickable(onClick = onHelp),
            contentAlignment = Alignment.Center
        ) {
            Text("?", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun NeonReactorGauge(
    progress: Float,
    label: String,
    valueText: String,
    accent: Color,
    themeStyle: UiThemeStyle = UiThemeStyle.PCB_GLOSSY
) {
    val shape = pcbPanelShape(themeStyle, 10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(Color(0xCC071020))
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Canvas(modifier = Modifier.size(17.dp)) {
            val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color.White.copy(alpha = 0.14f), 130f, 280f, false, style = stroke, size = Size(size.width, size.height))
            drawArc(accent, 130f, 280f * progress.coerceIn(0.06f, 1f), false, style = stroke, size = Size(size.width, size.height))
        }
        Spacer(Modifier.width(5.dp))
        Column {
            Text(label, color = Color(0xFF94A3B8), fontSize = 6.8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(valueText, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun LiveThermalSparkline(temps: List<Float>, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (temps.size < 2) return@Canvas
        val stepX = size.width / (temps.size - 1).coerceAtLeast(1)
        val path = Path()
        val fill = Path()
        temps.forEachIndexed { i, t ->
            val x = i * stepX
            val norm = ((t - 28f) / 20f).coerceIn(0.06f, 0.94f)
            val y = size.height * (1f - norm)
            if (i == 0) {
                path.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y)
            } else {
                path.lineTo(x, y); fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, size.height); fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(path, accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}
