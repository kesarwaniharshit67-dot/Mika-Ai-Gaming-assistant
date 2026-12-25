package com.mika.ai.core.character

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive Mika 3D Cyber-PCB Live Wallpaper.
 * Reacts to home-screen taps with animated neon rings and automatically pauses when screen is off.
 */
class MikaLiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = MikaWallpaperEngine()

    inner class MikaWallpaperEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var phase = 0f
        private var tapX = -1f
        private var tapY = -1f
        private var tapRipple = 0f

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 240, 255)
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 124, 58, 237)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 240, 255)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }

        private val drawLoop = object : Runnable {
            override fun run() {
                if (!visible) return
                drawFrame()
                handler.postDelayed(this, 33L) // Battery-safe 30fps
            }
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            handler.removeCallbacks(drawLoop)
            if (visible) handler.post(drawLoop)
        }

        override fun onTouchEvent(event: MotionEvent?) {
            if (event?.action == MotionEvent.ACTION_DOWN) {
                tapX = event.x
                tapY = event.y
                tapRipple = 1f
            }
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawLoop)
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder: SurfaceHolder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                val w = canvas.width.toFloat()
                val h = canvas.height.toFloat()
                phase += 0.05f

                bgPaint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(4, 8, 20), Color.rgb(12, 20, 48), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, bgPaint)

                // PCB animated circuit lines
                for (i in 1..5) {
                    val y = h * (i / 6f)
                    canvas.drawLine(0f, y, w * 0.3f, y, tracePaint)
                    canvas.drawLine(w * 0.7f, y, w, y, tracePaint)
                }

                // Center glowing Mika Holo-Core
                val cx = w * 0.5f
                val cy = h * 0.45f
                val pulseR = 135f + sin(phase) * 12f
                canvas.drawCircle(cx, cy, pulseR, orbPaint)
                canvas.drawCircle(cx + cos(phase) * 14f, cy + sin(phase) * 10f, pulseR * 0.72f, tracePaint)
                canvas.drawText("MIKA AI", cx, cy + 12f, textPaint)
                canvas.drawText("LIVE COMPANION WALLPAPER", cx, cy + 52f, subPaint)

                // Tap ripple reaction
                if (tapRipple > 0.02f && tapX >= 0f) {
                    val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((tapRipple * 220).toInt(), 0, 240, 255)
                        style = Paint.Style.STROKE
                        strokeWidth = 5f
                    }
                    canvas.drawCircle(tapX, tapY, (1f - tapRipple) * 220f + 20f, rPaint)
                    tapRipple *= 0.90f
                }
            } finally {
                if (canvas != null) runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }
    }
}
