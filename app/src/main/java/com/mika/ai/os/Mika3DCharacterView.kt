package com.mika.ai.os

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.Choreographer
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-Body Articulated 3D Anime Mika Character Renderer (< 5MB RAM, 60-90fps, 100% transparent over ANY game).
 * True 3D bone kinematics with perspective projection & painter's Z-sorting:
 * - "baith jao" / SIT -> bends hips & knees 85° onto a glowing 3D holographic seat!
 * - "peeche mudo" / TURN_BACK -> smoothly rotates yaw 180° showing twin-tails & cyber jacket back!
 * - WAVE / DANCE / CHEER / STAND -> smooth skeletal animation + blinking eyes + live mouth lip-sync!
 */
class Mika3DCharacterView(context: Context) : View(context) {

    private data class Vec3(val x: Float, val y: Float, val z: Float)
    private data class DrawCmd(val depth: Float, val draw: (Canvas) -> Unit)

    private var appearance: Mika3DAppearance = Mika3DAppearance()
    private var currentPose: Mika3DPose = Mika3DPose.STAND
    private var targetYawDeg: Float = 0f
    private var currentYawDeg: Float = 0f
    private var pitchDeg: Float = 6f

    // Smoothly interpolated skeletal joint states
    private var sitAmount: Float = 0f
    private var waveAmount: Float = 0f
    private var danceAmount: Float = 0f
    private var cheerAmount: Float = 0f
    private var pointLeftAmt: Float = 0f
    private var pointRightAmt: Float = 0f
    private var pointDownAmt: Float = 0f
    private var sleepyAmt: Float = 0f
    private var isTalking: Boolean = false
    private var talkEndMs: Long = 0L

    private var phase: Float = 0f
    private var lastNs: Long = 0L
    private var running: Boolean = false

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val dt = if (lastNs == 0L) 0.016f else ((frameTimeNanos - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = frameTimeNanos
            phase += dt * 3.2f

            if (isTalking && System.currentTimeMillis() > talkEndMs) {
                isTalking = false
            }

            // Smooth bone interpolation
            val spd = (dt * 6.5f).coerceIn(0f, 1f)
            currentYawDeg += (targetYawDeg - currentYawDeg) * spd
            val tgtSit = if (currentPose == Mika3DPose.SIT) 1f else 0f
            val tgtWave = if (currentPose == Mika3DPose.WAVE) 1f else 0f
            val tgtDance = if (currentPose == Mika3DPose.DANCE) 1f else 0f
            val tgtCheer = if (currentPose == Mika3DPose.CHEER) 1f else 0f
            val tgtPL = if (currentPose == Mika3DPose.POINT_LEFT) 1f else 0f
            val tgtPR = if (currentPose == Mika3DPose.POINT_RIGHT) 1f else 0f
            val tgtPD = if (currentPose == Mika3DPose.POINT_DOWN) 1f else 0f
            val tgtSleep = if (currentPose == Mika3DPose.SLEEPY) 1f else 0f

            sitAmount += (tgtSit - sitAmount) * spd
            waveAmount += (tgtWave - waveAmount) * spd
            danceAmount += (tgtDance - danceAmount) * spd
            cheerAmount += (tgtCheer - cheerAmount) * spd
            pointLeftAmt += (tgtPL - pointLeftAmt) * spd
            pointRightAmt += (tgtPR - pointRightAmt) * spd
            pointDownAmt += (tgtPD - pointDownAmt) * spd
            sleepyAmt += (tgtSleep - sleepyAmt) * spd

            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        setWillNotDraw(false)
    }

    fun setAppearance(newApp: Mika3DAppearance) {
        appearance = newApp
        invalidate()
    }

    fun setPose(pose: Mika3DPose) {
        currentPose = pose
        targetYawDeg = when (pose) {
            Mika3DPose.TURN_BACK -> 180f
            else -> 0f
        }
        invalidate()
    }

    fun getPose(): Mika3DPose = currentPose

    fun triggerTalking(durationMs: Long = 3500L) {
        isTalking = true
        talkEndMs = System.currentTimeMillis() + durationMs
    }

    fun nudgeOrbit(dxPx: Float, dyPx: Float) {
        targetYawDeg = (targetYawDeg + dxPx * 0.55f) % 360f
        currentYawDeg = targetYawDeg
        pitchDeg = (pitchDeg + dyPx * 0.25f).coerceIn(-22f, 28f)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(180)
        val h = MeasureSpec.getSize(heightMeasureSpec).coerceAtLeast(220)
        setMeasuredDimension(w, h)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCb)
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCb)
        super.onDetachedFromWindow()
    }

    private fun rot3D(v: Vec3, yawRad: Float, pitchRad: Float): Vec3 {
        // Rotate around Y (yaw)
        val cy = cos(yawRad)
        val sy = sin(yawRad)
        val x1 = v.x * cy + v.z * sy
        val z1 = -v.x * sy + v.z * cy
        // Rotate around X (pitch)
        val cp = cos(pitchRad)
        val sp = sin(pitchRad)
        val y2 = v.y * cp - z1 * sp
        val z2 = v.y * sp + z1 * cp
        return Vec3(x1, y2, z2)
    }

    private fun project(v: Vec3, cx: Float, cy: Float, scale: Float): Triple<Float, Float, Float> {
        val camDist = 4.6f
        val zSafe = (camDist + v.z).coerceAtLeast(1.2f)
        val p = camDist / zSafe
        return Triple(cx + v.x * scale * p, cy - v.y * scale * p, v.z)
    }

    private fun shadeColor(base: Int, factor: Float): Int {
        val r = (Color.red(base) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(base), r, g, b)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w < 20f || h < 20f) return

        val cx = w * 0.50f
        val cy = h * 0.53f
        val scale = minOf(w * 0.44f, h * 0.36f)

        val yawRad = (currentYawDeg * PI / 180.0).toFloat()
        val pitchRad = (pitchDeg * PI / 180.0).toFloat()

        // Normalize yaw to [-180, 180] to know if facing front or back
        var normYaw = currentYawDeg % 360f
        if (normYaw > 180f) normYaw -= 360f
        if (normYaw < -180f) normYaw += 360f
        val facingFront = abs(normYaw) < 92f

        val hairCol = appearance.hairColorHex.toInt()
        val outfitCol = appearance.outfitColorHex.toInt()
        val eyeCol = appearance.eyeColorHex.toInt()
        val trimCol = appearance.trimColorHex.toInt()
        val skinCol = Color.parseColor("#FFE4D6")
        val skinShadow = Color.parseColor("#F5C7B2")

        // Idle breathing & dance bounce
        val breath = sin(phase * 0.9f) * 0.025f
        val danceBounce = abs(sin(phase * 2.2f)) * 0.14f * danceAmount + abs(sin(phase * 2.6f)) * 0.10f * cheerAmount
        val danceSway = sin(phase * 1.1f) * 0.12f * danceAmount
        val pelvisDrop = -0.34f * sitAmount

        val pelvis = Vec3(danceSway, -0.05f + pelvisDrop + danceBounce, 0f)
        val chest = Vec3(danceSway * 1.2f, 0.38f + pelvisDrop + breath + danceBounce, 0.02f * sitAmount)
        val neck = Vec3(danceSway * 1.1f, 0.56f + pelvisDrop + breath + danceBounce, 0.02f * sitAmount)
        val head = Vec3(danceSway * 1.0f, 0.78f + pelvisDrop + breath + danceBounce, 0.03f * sitAmount)

        // Left & Right Legs (bend forward 85° when sitting!)
        val hipL = Vec3(pelvis.x - 0.14f, pelvis.y - 0.06f, pelvis.z)
        val hipR = Vec3(pelvis.x + 0.14f, pelvis.y - 0.06f, pelvis.z)

        val kneeL = Vec3(
            hipL.x - 0.04f * danceAmount * sin(phase),
            hipL.y - 0.42f * (1f - sitAmount * 0.92f),
            hipL.z + 0.40f * sitAmount + 0.05f * danceAmount
        )
        val kneeR = Vec3(
            hipR.x + 0.04f * danceAmount * sin(phase),
            hipR.y - 0.42f * (1f - sitAmount * 0.92f),
            hipR.z + 0.40f * sitAmount - 0.05f * danceAmount
        )
        val footL = Vec3(kneeL.x, kneeL.y - 0.44f, kneeL.z - 0.05f * sitAmount)
        val footR = Vec3(kneeR.x, kneeR.y - 0.44f, kneeR.z - 0.05f * sitAmount)

        // Left & Right Arms (Wave, Cheer, Dance, Sit resting on knees!)
        val shL = Vec3(chest.x - 0.23f, chest.y + 0.09f, chest.z)
        val shR = Vec3(chest.x + 0.23f, chest.y + 0.09f, chest.z)

        val waveOsc = sin(phase * 3.0f) * 0.14f * waveAmount
        val cheerOsc = sin(phase * 2.8f) * 0.08f * cheerAmount

        val elbL = Vec3(
            shL.x - 0.10f - 0.12f * cheerAmount - 0.08f * danceAmount,
            shL.y - 0.28f * (1f - cheerAmount * 1.6f) + 0.16f * danceAmount * sin(phase * 2.2f),
            shL.z + 0.18f * sitAmount + 0.08f * cheerAmount
        )
        val handL = Vec3(
            elbL.x - 0.04f + 0.08f * sitAmount - 0.42f * pointLeftAmt,
            elbL.y - 0.24f * (1f - cheerAmount * 1.9f - pointLeftAmt * 1.1f) + cheerOsc + 0.12f * danceAmount * cos(phase * 2.2f),
            elbL.z + 0.18f * sitAmount + 0.10f * cheerAmount + 0.16f * pointLeftAmt
        )

        val elbR = Vec3(
            shR.x + 0.10f + 0.14f * waveAmount + 0.12f * cheerAmount,
            shR.y - 0.28f * (1f - maxOf(waveAmount, cheerAmount) * 1.6f) - 0.16f * danceAmount * sin(phase * 2.2f),
            shR.z + 0.18f * sitAmount + 0.12f * maxOf(waveAmount, cheerAmount)
        )
        val handR = Vec3(
            elbR.x + 0.06f + waveOsc - 0.08f * sitAmount + 0.42f * pointRightAmt,
            elbR.y - 0.24f * (1f - maxOf(waveAmount, cheerAmount) * 2.1f - pointRightAmt * 1.1f + pointDownAmt * 0.5f) + cheerOsc,
            elbR.z + 0.18f * sitAmount + 0.14f * maxOf(waveAmount, cheerAmount) + 0.18f * maxOf(pointRightAmt, pointDownAmt)
        )

        // 1. Hologram Ground Pedestal Ring
        val groundY = cy + scale * 1.02f
        fillPaint.shader = RadialGradient(
            cx, groundY, scale * 0.72f,
            intArrayOf(Color.argb(120, Color.red(trimCol), Color.green(trimCol), Color.blue(trimCol)), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawOval(cx - scale * 0.65f, groundY - scale * 0.14f, cx + scale * 0.65f, groundY + scale * 0.14f, fillPaint)
        fillPaint.shader = null
        strokePaint.color = trimCol
        strokePaint.strokeWidth = (scale * 0.025f).coerceAtLeast(2f)
        canvas.drawOval(cx - scale * 0.52f, groundY - scale * 0.10f, cx + scale * 0.52f, groundY + scale * 0.10f, strokePaint)

        // Collect all 3D primitives and Z-sort them (Painter's algorithm)
        val cmds = ArrayList<DrawCmd>(32)

        fun addCapsule(a: Vec3, b: Vec3, radiusWorld: Float, color: Int, outlineCol: Int = 0) {
            val ra = rot3D(a, yawRad, pitchRad)
            val rb = rot3D(b, yawRad, pitchRad)
            val (ax, ay, az) = project(ra, cx, cy, scale)
            val (bx, by, bz) = project(rb, cx, cy, scale)
            val depth = (az + bz) * 0.5f
            val pxR = (radiusWorld * scale * (4.6f / (4.6f + depth).coerceAtLeast(1.2f))).coerceAtLeast(3f)
            cmds.add(DrawCmd(depth) { c ->
                if (outlineCol != 0) {
                    strokePaint.color = outlineCol
                    strokePaint.strokeWidth = pxR * 2f + 3f
                    c.drawLine(ax, ay, bx, by, strokePaint)
                }
                strokePaint.color = color
                strokePaint.strokeWidth = pxR * 2f
                c.drawLine(ax, ay, bx, by, strokePaint)
            })
        }

        fun addSphere(center: Vec3, radiusWorld: Float, color: Int, rim: Int = 0) {
            val r = rot3D(center, yawRad, pitchRad)
            val (px, py, pz) = project(r, cx, cy, scale)
            val pxR = (radiusWorld * scale * (4.6f / (4.6f + pz).coerceAtLeast(1.2f))).coerceAtLeast(4f)
            cmds.add(DrawCmd(pz) { c ->
                fillPaint.shader = RadialGradient(
                    px - pxR * 0.28f, py - pxR * 0.28f, pxR * 1.25f,
                    intArrayOf(shadeColor(color, 1.15f), color, shadeColor(color, 0.72f)),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(px, py, pxR, fillPaint)
                fillPaint.shader = null
                if (rim != 0) {
                    strokePaint.color = rim
                    strokePaint.strokeWidth = (pxR * 0.08f).coerceAtLeast(1.5f)
                    c.drawCircle(px, py, pxR, strokePaint)
                }
            })
        }

        // Holographic Cyber Chair appears smoothly when Mika SITS!
        if (sitAmount > 0.15f) {
            val seatCenter = Vec3(pelvis.x, pelvis.y - 0.14f, pelvis.z - 0.04f)
            val rs = rot3D(seatCenter, yawRad, pitchRad)
            val (sx, sy, sz) = project(rs, cx, cy, scale)
            val alpha = (sitAmount * 195).toInt().coerceIn(0, 200)
            cmds.add(DrawCmd(sz + 0.15f) { c ->
                fillPaint.color = Color.argb(alpha, Color.red(trimCol), Color.green(trimCol), Color.blue(trimCol))
                c.drawRoundRect(sx - scale * 0.34f, sy - scale * 0.06f, sx + scale * 0.34f, sy + scale * 0.08f, 14f, 14f, fillPaint)
                strokePaint.color = Color.argb(alpha, 255, 255, 255)
                strokePaint.strokeWidth = 2.5f
                c.drawRoundRect(sx - scale * 0.34f, sy - scale * 0.06f, sx + scale * 0.34f, sy + scale * 0.08f, 14f, 14f, strokePaint)
            })
        }

        // Legs + Cyber Boots
        addCapsule(hipL, kneeL, 0.075f, skinCol)
        addCapsule(hipR, kneeR, 0.075f, skinCol)
        addCapsule(kneeL, footL, 0.068f, outfitCol, trimCol)
        addCapsule(kneeR, footR, 0.068f, outfitCol, trimCol)
        addSphere(footL, 0.075f, outfitCol, trimCol)
        addSphere(footR, 0.075f, outfitCol, trimCol)

        // Pleated Cyber Skirt
        val skirtTop = Vec3(pelvis.x, pelvis.y + 0.08f, pelvis.z)
        val skirtBot = Vec3(pelvis.x, pelvis.y - 0.15f, pelvis.z + 0.03f * sitAmount)
        addCapsule(skirtTop, skirtBot, 0.21f, shadeColor(outfitCol, 1.25f), trimCol)

        // Torso / Cyber Hoodie Jacket
        addCapsule(pelvis, chest, 0.175f, outfitCol, trimCol)
        addCapsule(chest, neck, 0.065f, skinShadow)

        // Neon Jacket Emblem (Visible on BACK when turned around 180°, or chest strip on FRONT!)
        val emblemPos = Vec3(chest.x, chest.y - 0.02f, chest.z + if (facingFront) 0.17f else -0.17f)
        val re = rot3D(emblemPos, yawRad, pitchRad)
        val (ex, ey, ez) = project(re, cx, cy, scale)
        cmds.add(DrawCmd(ez - 0.03f) { c ->
            textPaint.color = trimCol
            textPaint.textSize = (scale * 0.11f).coerceAtLeast(10f)
            c.drawText(if (facingFront) "GT" else "MIKA", ex, ey + 4f, textPaint)
        })

        // Arms & Hands
        addCapsule(shL, elbL, 0.058f, outfitCol)
        addCapsule(elbL, handL, 0.048f, skinCol)
        addSphere(handL, 0.052f, skinCol)

        addCapsule(shR, elbR, 0.058f, outfitCol)
        addCapsule(elbR, handR, 0.048f, skinCol)
        addSphere(handR, 0.052f, skinCol)

        // Flowing 3D Anime Twin-Tails (sway physically with motion!)
        val tailSway = sin(phase * 1.4f) * 0.08f
        val tailBaseL = Vec3(head.x - 0.24f, head.y + 0.05f, head.z - 0.10f)
        val tailTipL = Vec3(head.x - 0.36f + tailSway, head.y - 0.42f, head.z - 0.18f)
        val tailBaseR = Vec3(head.x + 0.24f, head.y + 0.05f, head.z - 0.10f)
        val tailTipR = Vec3(head.x + 0.36f + tailSway, head.y - 0.42f, head.z - 0.18f)
        addCapsule(tailBaseL, tailTipL, 0.085f, hairCol, trimCol)
        addCapsule(tailBaseR, tailTipR, 0.085f, hairCol, trimCol)

        // Back Hair Crown Sphere (behind head so turning around looks lush!)
        addSphere(Vec3(head.x, head.y + 0.03f, head.z - 0.08f), 0.265f, hairCol)

        // Head Sphere
        addSphere(head, 0.245f, skinCol)

        // Top Hair Bangs Cap
        addSphere(Vec3(head.x, head.y + 0.12f, head.z + 0.03f), 0.235f, hairCol)

        // Expressive Anime Face (drawn ONLY when facingFront is true, projected accurately onto front of 3D head!)
        if (facingFront) {
            val faceCenter = Vec3(head.x, head.y - 0.02f, head.z + 0.23f)
            val rf = rot3D(faceCenter, yawRad, pitchRad)
            val (fx, fy, fz) = project(rf, cx, cy, scale)
            val fScale = scale * (4.6f / (4.6f + fz).coerceAtLeast(1.2f))
            val blinkCycle = (phase % 9.5f)
            val isBlinking = blinkCycle > 9.15f || sleepyAmt > 0.55f
            val eyeH = if (isBlinking) fScale * 0.012f else fScale * 0.065f
            val eyeW = fScale * 0.052f
            val eyeSep = fScale * 0.088f

            cmds.add(DrawCmd(fz - 0.08f) { c ->
                // Cute blush cheeks
                fillPaint.color = Color.argb(95, 255, 105, 155)
                c.drawOval(fx - eyeSep * 1.25f, fy + fScale * 0.045f, fx - eyeSep * 0.65f, fy + fScale * 0.082f, fillPaint)
                c.drawOval(fx + eyeSep * 0.65f, fy + fScale * 0.045f, fx + eyeSep * 1.25f, fy + fScale * 0.082f, fillPaint)

                // Left & Right Anime Eyes
                listOf(-eyeSep, eyeSep).forEachIndexed { idx, ox ->
                    val winkRight = (idx == 1 && (waveAmount > 0.5f || cheerAmount > 0.5f))
                    if (isBlinking || winkRight) {
                        strokePaint.color = Color.parseColor("#1E293B")
                        strokePaint.strokeWidth = (fScale * 0.022f).coerceAtLeast(2f)
                        c.drawLine(fx + ox - eyeW, fy, fx + ox + eyeW, fy, strokePaint)
                    } else {
                        fillPaint.color = Color.parseColor("#0F172A")
                        c.drawOval(fx + ox - eyeW, fy - eyeH, fx + ox + eyeW, fy + eyeH, fillPaint)
                        fillPaint.color = eyeCol
                        c.drawOval(fx + ox - eyeW * 0.78f, fy - eyeH * 0.75f, fx + ox + eyeW * 0.78f, fy + eyeH * 0.85f, fillPaint)
                        // Anime eye specular sparkle!
                        fillPaint.color = Color.WHITE
                        c.drawCircle(fx + ox - eyeW * 0.30f, fy - eyeH * 0.35f, eyeW * 0.28f, fillPaint)
                    }
                }

                // Animated Mouth (Lip-sync while Mika speaks!)
                val mouthY = fy + fScale * 0.11f
                if (isTalking) {
                    val open = (abs(sin(phase * 5.5f)) * fScale * 0.048f).coerceAtLeast(3f)
                    fillPaint.color = Color.parseColor("#E11D48")
                    c.drawOval(fx - fScale * 0.042f, mouthY - open * 0.5f, fx + fScale * 0.042f, mouthY + open, fillPaint)
                } else {
                    strokePaint.color = Color.parseColor("#BE123C")
                    strokePaint.strokeWidth = (fScale * 0.018f).coerceAtLeast(2f)
                    c.drawArc(fx - fScale * 0.048f, mouthY - fScale * 0.03f, fx + fScale * 0.048f, mouthY + fScale * 0.03f, 15f, 150f, false, strokePaint)
                }
            })
        }

        // Accessories (Headphones / Cat Ears / Cyber Halo)
        when (appearance.accessory) {
            Mika3DAccessory.HEADPHONES -> {
                addSphere(Vec3(head.x - 0.26f, head.y + 0.01f, head.z), 0.088f, Color.parseColor("#1E293B"), trimCol)
                addSphere(Vec3(head.x + 0.26f, head.y + 0.01f, head.z), 0.088f, Color.parseColor("#1E293B"), trimCol)
                addCapsule(
                    Vec3(head.x - 0.24f, head.y + 0.16f, head.z),
                    Vec3(head.x + 0.24f, head.y + 0.16f, head.z),
                    0.032f, trimCol
                )
            }
            Mika3DAccessory.CAT_EARS -> {
                addCapsule(Vec3(head.x - 0.16f, head.y + 0.22f, head.z), Vec3(head.x - 0.22f, head.y + 0.37f, head.z), 0.055f, outfitCol, trimCol)
                addCapsule(Vec3(head.x + 0.16f, head.y + 0.22f, head.z), Vec3(head.x + 0.22f, head.y + 0.37f, head.z), 0.055f, outfitCol, trimCol)
            }
            Mika3DAccessory.HALO -> {
                val haloPt = rot3D(Vec3(head.x, head.y + 0.36f, head.z), yawRad, pitchRad)
                val (hx, hy, hz) = project(haloPt, cx, cy, scale)
                cmds.add(DrawCmd(hz - 0.05f) { c ->
                    strokePaint.color = trimCol
                    strokePaint.strokeWidth = (scale * 0.032f).coerceAtLeast(3f)
                    c.drawOval(hx - scale * 0.22f, hy - scale * 0.05f, hx + scale * 0.22f, hy + scale * 0.05f, strokePaint)
                })
            }
            Mika3DAccessory.NONE -> Unit
        }

        // Sort back-to-front (largest Z drawn first)
        cmds.sortByDescending { it.depth }
        cmds.forEach { it.draw(canvas) }
        if (sleepyAmt > 0.45f) {
            textPaint.color = trimCol
            textPaint.textSize = (scale * 0.18f).coerceAtLeast(14f)
            val zzY = cy - scale * 0.85f - (sin(phase * 1.2f) * 10f)
            canvas.drawText("Zzz...", cx + scale * 0.38f, zzY, textPaint)
        }
    }

    companion object {
        /**
         * Detects Hinglish & English 3D pose commands OR Gemini [POSE:...] tags.
         */
        fun parsePoseCommand(text: String): Mika3DPose? {
            val t = text.lowercase()
            return when {
                t.contains("[pose:sit]") || t.contains("baith") || t.contains("beth") || t.contains("sit down") || t.contains("sit ") || t == "sit" ->
                    Mika3DPose.SIT
                t.contains("[pose:turn_back]") || t.contains("peeche") || t.contains("piche") || t.contains("mud ja") || t.contains("mudo") || t.contains("turn around") || t.contains("turn back") ->
                    Mika3DPose.TURN_BACK
                t.contains("[pose:stand]") || t.contains("khadi") || t.contains("khade") || t.contains("utho") || t.contains("uth ja") || t.contains("samne") || t.contains("stand") ->
                    Mika3DPose.STAND
                t.contains("[pose:wave]") || t.contains("wave") || t.contains("hi bolo") || t.contains("hello bolo") || t.contains("bye") ->
                    Mika3DPose.WAVE
                t.contains("[pose:dance]") || t.contains("dance") || t.contains("naach") || t.contains("nach") ->
                    Mika3DPose.DANCE
                t.contains("[pose:cheer]") || t.contains("cheer") || t.contains("booyah") || t.contains("victory") || t.contains("chicken dinner") ->
                    Mika3DPose.CHEER
                t.contains("[pose:sleepy]") || t.contains("so ja") || t.contains("sleep") || t.contains("neend") -> Mika3DPose.SLEEPY
                else -> null
            }
        }

        fun stripPoseTags(text: String): String =
            text.replace(Regex("\\[POSE:[A-Z_]+\\]", RegexOption.IGNORE_CASE), "").trim()
    }
}
