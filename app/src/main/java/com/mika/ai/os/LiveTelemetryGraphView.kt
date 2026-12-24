package com.mika.ai.os

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Choreographer
import android.view.View

/**
 * Compact, draggable in-game Live FPS & Ping Sparkline Overlay.
 * Measures actual UI/display frame cadence via Choreographer.FrameCallback and plots live FPS + Ping curves.
 */
class LiveTelemetryGraphView(context: Context) : View(context) {

    private val fpsHistory = ArrayDeque<Float>(30)
    private val pingHistory = ArrayDeque<Float>(30)

    private var currentFps: Int = 90
    private var currentPing: Int = 45
    private var currentTemp: Float = 36.0f
    private var currentRamMb: Int = 1200

    private var frameCount = 0
    private var windowStartNs = 0L
    private var running = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(205, 7, 12, 24)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#38BDF8")
    }
    private val fpsLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#4ADE80")
    }
    private val pingLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.0f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#FBBF24")
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 19f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val bgRect = RectF()
    private val pathFps = Path()
    private val pathPing = Path()

    private val choreographerCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            if (windowStartNs == 0L) windowStartNs = frameTimeNanos
            frameCount++
            val elapsedNs = frameTimeNanos - windowStartNs
            if (elapsedNs >= 700_000_000L) {
                val measured = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceIn(15, 120)
                currentFps = measured
                if (fpsHistory.size >= 26) fpsHistory.removeFirst()
                fpsHistory.addLast(measured.toFloat())
                frameCount = 0
                windowStartNs = frameTimeNanos
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        repeat(10) {
            fpsHistory.addLast(60f)
            pingHistory.addLast(45f)
        }
    }

    fun updateTelemetry(t: DeviceTelemetry, accentHex: Int) {
        currentPing = t.pingMs
        currentTemp = t.batteryTempC
        currentRamMb = t.freeRamMb
        borderPaint.color = accentHex
        if (pingHistory.size >= 26) pingHistory.removeFirst()
        pingHistory.addLast(t.pingMs.toFloat())
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        frameCount = 0
        windowStartNs = 0L
        Choreographer.getInstance().postFrameCallback(choreographerCb)
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(choreographerCb)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 8f || h <= 8f) return

        bgRect.set(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(bgRect, 22f, 22f, bgPaint)
        canvas.drawRoundRect(bgRect, 22f, 22f, borderPaint)

        // Header Metrics
        labelPaint.color = Color.parseColor("#4ADE80")
        canvas.drawText("${currentFps} FPS", 16f, 29f, labelPaint)

        labelPaint.color = if (currentPing > 110) Color.parseColor("#FF3B5C") else Color.parseColor("#FBBF24")
        canvas.drawText("${currentPing}ms", w * 0.50f, 29f, labelPaint)

        // Dual Sparkline Plot Area
        val plotTop = 38f
        val plotBottom = h - 26f
        val plotH = (plotBottom - plotTop).coerceAtLeast(10f)
        val plotLeft = 14f
        val plotW = (w - 28f).coerceAtLeast(10f)

        // FPS Curve (green)
        if (fpsHistory.size >= 2) {
            pathFps.reset()
            val step = plotW / (fpsHistory.size - 1)
            fpsHistory.forEachIndexed { idx, v ->
                val x = plotLeft + idx * step
                val norm = ((v - 15f) / 105f).coerceIn(0.05f, 0.95f)
                val y = plotBottom - norm * plotH
                if (idx == 0) pathFps.moveTo(x, y) else pathFps.lineTo(x, y)
            }
            canvas.drawPath(pathFps, fpsLinePaint)
        }

        // Ping Curve (amber)
        if (pingHistory.size >= 2) {
            pathPing.reset()
            val step = plotW / (pingHistory.size - 1)
            pingHistory.forEachIndexed { idx, v ->
                val x = plotLeft + idx * step
                val norm = (v / 180f).coerceIn(0.05f, 0.95f)
                val y = plotBottom - norm * plotH
                if (idx == 0) pathPing.moveTo(x, y) else pathPing.lineTo(x, y)
            }
            canvas.drawPath(pathPing, pingLinePaint)
        }

        // Bottom Thermal & RAM Strip
        canvas.drawText("${"%.1f".format(currentTemp)}°C  •  ${currentRamMb}MB FREE", 16f, h - 8f, subPaint)
    }
}
