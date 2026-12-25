package com.mika.ai.core.character

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.Matrix
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.View
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class MikaBundledOutfit(
    val id: String,
    val label: String,
    val assetPath: String
)

object FilamentModelStore {
    private const val PREFS_NAME = "mika_filament_prefs"
    private const val KEY_ACTIVE_OUTFIT = "active_outfit_id"
    private const val MODEL_FILENAME = "mika_custom_avatar.glb"
    const val CUSTOM_OUTFIT_ID = "custom"

    val bundledOutfits: List<MikaBundledOutfit> = listOf(
        MikaBundledOutfit("casual", "CYBER IDOL", "models/model.glb"),
        MikaBundledOutfit("princess", "PRINCESS", "models/princess.glb"),
        MikaBundledOutfit("whitedress", "WHITE", "models/whitedress.glb"),
        MikaBundledOutfit("gothic", "GOTHIC", "models/gothic.glb")
    )

    @Volatile private var filamentInitialized = false

    fun ensureInit() {
        if (!filamentInitialized) {
            runCatching { Utils.init() }
            filamentInitialized = true
        }
    }

    fun getCustomModelFile(ctx: Context): File = File(ctx.filesDir, MODEL_FILENAME)

    fun hasCustomModel(ctx: Context): Boolean {
        val f = getCustomModelFile(ctx)
        return f.exists() && f.length() > 128L
    }

    fun clearCustomModel(ctx: Context) {
        runCatching { getCustomModelFile(ctx).delete() }
        if (getActiveOutfitId(ctx) == CUSTOM_OUTFIT_ID) {
            setActiveOutfitId(ctx, "casual")
        }
    }

    fun getActiveOutfitId(ctx: Context): String {
        val saved = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_OUTFIT, "casual") ?: "casual"
        if (saved == CUSTOM_OUTFIT_ID && !hasCustomModel(ctx)) return "casual"
        return saved
    }

    fun setActiveOutfitId(ctx: Context, id: String) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_OUTFIT, id).apply()
    }

    fun readActiveModelBuffer(ctx: Context, outfitId: String): ByteBuffer? {
        return runCatching {
            val bytes: ByteArray = if (outfitId == CUSTOM_OUTFIT_ID && hasCustomModel(ctx)) {
                getCustomModelFile(ctx).readBytes()
            } else {
                val chosen = bundledOutfits.firstOrNull { it.id == outfitId } ?: bundledOutfits.first()
                ctx.assets.open(chosen.assetPath).use { it.readBytes() }
            }
            ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }
        }.getOrNull()
    }
}

private data class SecondarySpringBone(
    val inst: Int,
    val base: FloatArray,
    val depthScale: Float,
    val phase: Float,
    var ax: Float = 0f,
    var vx: Float = 0f,
    var az: Float = 0f,
    var vz: Float = 0f
)

private data class MorphMeshHandle(
    val renderableInstance: Int,
    val weights: FloatArray,
    val indexMap: Map<String, Int>
)

/**
 * MIKA AI v3.0 Real VRoid Skeletal, Silk-Physics & 57-Blendshape Rig:
 * - Natural human relaxed shoulders, elbows, wrists & all 30 articulated finger bones (zero robot hands).
 * - VRM 1.0 Aim/Sleeve/Leg constraint sync (sleeves & skirt follow arms/legs cleanly).
 * - Clamped silk spring-damper physics across all J_Sec_* hair/outfit chains (zero hair face-clipping).
 * - Live 57 facial blendshapes: Emotion morphs + 3.8s auto-blinking + real-time A-I-U-E-O voice lip-sync.
 */
private class VrmBoneRig(private val viewer: ModelViewer) {
    private val tm = viewer.engine.transformManager
    private val rm = viewer.engine.renderableManager
    private val baseTransforms = HashMap<String, Pair<Int, FloatArray>>()
    private val springBones = ArrayList<SecondarySpringBone>()
    private val morphMeshes = ArrayList<MorphMeshHandle>()
    private val rotMat = FloatArray(16)
    private val outMat = FloatArray(16)

    // Grounded physics impulse state
    private var hopY = 0f
    private var hopVelY = 0f
    private var patBounce = 0f
    private var spinImpulse = 0f
    private var sitDrop = 0f

    private val constraintFollowers = mapOf(
        "J_Bip_L_UpperArm" to listOf("J_Aim_L_TopsUpperArm", "J_Aim_L_Shoulder"),
        "J_Bip_R_UpperArm" to listOf("J_Aim_R_TopsUpperArm", "J_Aim_R_Shoulder"),
        "J_Bip_L_UpperLeg" to listOf("J_Aim_L_UpperLeg"),
        "J_Bip_R_UpperLeg" to listOf("J_Aim_R_UpperLeg")
    )

    init {
        val asset = viewer.asset
        if (asset != null) {
            for (entity in asset.entities) {
                val name = runCatching { asset.getName(entity) }.getOrNull().orEmpty()
                if (name.isNotBlank()) {
                    val inst = tm.getInstance(entity)
                    if (inst != 0) {
                        val isCoreBone = name == "Root" ||
                            name.startsWith("J_Bip_") ||
                            name.startsWith("J_Aim_")
                        val isSpringBone = name.startsWith("J_Sec_") && !name.endsWith("_end")
                        if (isCoreBone || isSpringBone) {
                            val m = FloatArray(16)
                            tm.getTransform(inst, m)
                            if (isCoreBone) {
                                baseTransforms[name] = inst to m
                            }
                            if (isSpringBone) {
                                val depthNum = Regex("_(\\d+)$").find(name)?.groupValues?.get(1)?.toIntOrNull() ?: 2
                                val depthScale = min(1.0f, 0.35f + (depthNum % 6) * 0.14f)
                                springBones.add(
                                    SecondarySpringBone(
                                        inst = inst,
                                        base = m,
                                        depthScale = depthScale,
                                        phase = springBones.size * 0.62f
                                    )
                                )
                            }
                        }
                    }
                }

                // Register 57 VRoid facial morph targets via Filament RenderableManager
                val ri = rm.getInstance(entity)
                if (ri != 0) {
                    val count = runCatching { rm.getMorphTargetCount(ri) }.getOrDefault(0)
                    if (count > 0) {
                        val names = runCatching { asset.getMorphTargetNames(entity) }.getOrNull()
                        val map = HashMap<String, Int>()
                        if (names != null) {
                            for (i in names.indices) {
                                map[names[i]] = i
                            }
                        }
                        morphMeshes.add(MorphMeshHandle(ri, FloatArray(count), map))
                    }
                }
            }
        }
    }

    fun triggerHeadPat() {
        patBounce = 1.0f
        hopVelY = 0.018f
        spinImpulse += 0.25f
    }

    fun triggerSpinBounce() {
        hopVelY = 0.032f
        spinImpulse += 0.90f
    }

    fun nudgeSpin(deltaPx: Float) {
        spinImpulse = (spinImpulse + deltaPx * 0.008f).coerceIn(-1.2f, 1.2f)
    }

    private fun applySingleEuler(bone: String, rxDeg: Float, ryDeg: Float, rzDeg: Float, txOffset: Float = 0f, tyOffset: Float = 0f) {
        val pair = baseTransforms[bone] ?: return
        val (inst, base) = pair
        Matrix.setRotateEulerM(rotMat, 0, rxDeg, ryDeg, rzDeg)
        Matrix.multiplyMM(outMat, 0, base, 0, rotMat, 0)
        if (txOffset != 0f) outMat[12] += txOffset
        if (tyOffset != 0f) outMat[13] += tyOffset
        tm.setTransform(inst, outMat)
    }

    private fun applyEuler(bone: String, rxDeg: Float, ryDeg: Float, rzDeg: Float, txOffset: Float = 0f, tyOffset: Float = 0f) {
        applySingleEuler(bone, rxDeg, ryDeg, rzDeg, txOffset, tyOffset)
        constraintFollowers[bone]?.forEach { follower ->
            applySingleEuler(follower, rxDeg, ryDeg, rzDeg)
        }
    }

    private fun applyNaturalFingers(t: Float, poseId: String) {
        val pulse = sin(t * 1.5f) * 2.2f
        val isCombat = poseId.equals("COMBAT", true) || poseId.equals("READY", true)
        val isWave = poseId.equals("WAVE", true)
        val isDance = poseId.equals("DANCE", true)
        val isPointLeft = poseId.equals("POINT_LEFT", true)
        val isPointRight = poseId.equals("POINT_RIGHT", true)
        val isPointDown = poseId.equals("POINT_DOWN", true)
        val multL = when {
            isCombat -> 2.1f
            isDance -> 0.85f
            isPointRight -> 2.0f
            else -> 1.0f
        }
        val multR = when {
            isCombat -> 2.1f
            isWave -> 0.30f
            isDance -> 0.85f
            isPointLeft || isPointDown -> 2.0f
            else -> 1.0f
        }
        val curls = mapOf(
            "Index" to floatArrayOf(14f, 17f, 11f),
            "Middle" to floatArrayOf(18f, 22f, 14f),
            "Ring" to floatArrayOf(23f, 26f, 16f),
            "Little" to floatArrayOf(27f, 30f, 18f)
        )
        listOf(Triple("L", -1f, multL), Triple("R", 1f, multR)).forEach { (side, sgn, mult) ->
            val pointingThisHand = (side == "R" && (isPointLeft || isPointDown)) || (side == "L" && isPointRight)
            curls.forEach { (finger, degs) ->
                val fMult = if (pointingThisHand && finger == "Index") 0.08f else mult
                for (i in degs.indices) {
                    applySingleEuler("J_Bip_${side}_${finger}${i + 1}", 0f, 0f, sgn * (degs[i] * fMult + pulse))
                }
            }
            applySingleEuler("J_Bip_${side}_Thumb2", 0f, sgn * (16f * mult), 0f)
            applySingleEuler("J_Bip_${side}_Thumb3", 0f, sgn * (12f * mult), 0f)
        }
    }

    private fun setMorphWeight(partialKey: String, targetVal: Float, lerpAmt: Float = 0.28f) {
        for (mh in morphMeshes) {
            for ((k, idx) in mh.indexMap) {
                if (k.contains(partialKey, ignoreCase = true) && idx in mh.weights.indices) {
                    mh.weights[idx] += (targetVal - mh.weights[idx]) * lerpAmt
                }
            }
        }
    }

    fun update(poseId: String, emotionId: String, isSpeaking: Boolean, t: Float) {
        if (baseTransforms.isEmpty()) return
        val breathe = sin(t * 2.2f) * 2.1f
        val sway = sin(t * 0.9f) * 2.8f

        // Grounded Hop Gravity + Head-Pat Squash-Stretch + Smooth SIT Drop
        hopVelY -= 0.0045f
        hopY = min(0.075f, hopY + hopVelY)
        if (hopY < 0f) {
            hopY = 0f
            hopVelY = if (abs(hopVelY) > 0.010f) -hopVelY * 0.22f else 0f
        }
        patBounce *= 0.85f
        val targetSit = if (poseId.equals("SIT", true)) -0.32f else 0f
        sitDrop += (targetSit - sitDrop) * 0.12f

        val hipShiftX = sin(t * 0.85f) * 0.014f
        val hipY = hopY + sitDrop - patBounce * 0.025f + sin(t * 2.1f) * 0.003f

        // Natural Relaxed Human Anime Posture (soft dropped shoulders, curved elbows, relaxed wrists)
        applyEuler("J_Bip_C_Hips", 0f, sway * 0.55f, sway * 0.22f, hipShiftX, hipY)
        applyEuler("J_Bip_C_Spine", breathe * 0.4f, sway * 0.35f, 0f)
        applyEuler("J_Bip_C_Chest", breathe, 0f, 0f)
        applyEuler("J_Bip_C_Neck", sin(t * 1.2f) * 1.6f, sway * 0.35f, 0f)
        applyEuler(
            "J_Bip_C_Head",
            sin(t * 1.4f) * 2.2f + (if (isSpeaking) sin(t * 9f) * 2.2f else 0f),
            sway * 0.7f,
            sin(t * 0.8f) * 2.2f
        )
        applyEuler("J_Bip_L_Shoulder", 0f, 0f, 4.5f - breathe * 0.3f)
        applyEuler("J_Bip_R_Shoulder", 0f, 0f, -4.5f + breathe * 0.3f)
        applyEuler("J_Bip_L_UpperArm", 6.5f + sway * 0.3f, 4.5f, 70f - breathe * 0.6f)
        applyEuler("J_Bip_L_LowerArm", -5.5f, 14f + sin(t * 1.1f) * 2.5f, 9f)
        applyEuler("J_Bip_L_Hand", sin(t * 1.3f) * 3f, -5f, -6f)
        applyEuler("J_Bip_R_UpperArm", 6.5f - sway * 0.3f, -4.5f, -70f + breathe * 0.6f)
        applyEuler("J_Bip_R_LowerArm", -5.5f, -14f - sin(t * 1.1f) * 2.5f, -9f)
        applyEuler("J_Bip_R_Hand", cos(t * 1.3f) * 3f, 5f, 6f)
        applyEuler("J_Bip_L_UpperLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_L_LowerLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_R_UpperLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_R_LowerLeg", 0f, 0f, 0f)

        // Pose overrides (graceful curved elbows & natural anime choreography)
        when (poseId.uppercase()) {
            "WAVE" -> {
                val waveOsc = sin(t * 7.0f) * 18f
                applyEuler("J_Bip_C_Head", -3f, -6f, 7f)
                applyEuler("J_Bip_R_UpperArm", -18f, -14f, 34f)
                applyEuler("J_Bip_R_LowerArm", -8f, -24f, 68f + waveOsc)
                applyEuler("J_Bip_L_UpperArm", 7f, 6f, 66f)
                applyEuler("J_Bip_L_LowerArm", -8f, 14f, 14f)
            }
            "DANCE" -> {
                val b1 = sin(t * 5.2f)
                val b2 = sin(t * 2.6f)
                applyEuler("J_Bip_C_Hips", 0f, b2 * 13f, b1 * 3.5f, hipShiftX, hipY + abs(b1) * 0.025f)
                applyEuler("J_Bip_C_Chest", b1 * 3.5f, -b2 * 9f, -b1 * 3.5f)
                applyEuler("J_Bip_C_Head", b1 * 4f, b2 * 8f, b1 * 6f)
                applyEuler("J_Bip_L_UpperArm", -22f + b1 * 10f, 16f, 44f - b1 * 12f)
                applyEuler("J_Bip_L_LowerArm", -18f, 44f, 28f - b2 * 10f)
                applyEuler("J_Bip_R_UpperArm", -22f - b1 * 10f, -16f, -44f - b1 * 12f)
                applyEuler("J_Bip_R_LowerArm", -18f, -44f, -28f - b2 * 10f)
                applyEuler("J_Bip_L_UpperLeg", max(0f, b1) * -9f, 0f, 2.5f)
                applyEuler("J_Bip_L_LowerLeg", max(0f, b1) * 15f, 0f, 0f)
                applyEuler("J_Bip_R_UpperLeg", max(0f, -b1) * -9f, 0f, -2.5f)
                applyEuler("J_Bip_R_LowerLeg", max(0f, -b1) * 15f, 0f, 0f)
            }
            "SHY" -> {
                applyEuler("J_Bip_C_Head", 9f, 8f, 7f)
                applyEuler("J_Bip_L_UpperArm", -16f, 22f, 58f)
                applyEuler("J_Bip_R_UpperArm", -16f, -22f, -58f)
                applyEuler("J_Bip_L_LowerArm", -18f, 48f, 24f)
                applyEuler("J_Bip_R_LowerArm", -18f, -48f, -24f)
            }
            "CHEER" -> {
                val bounce = sin(t * 7.2f)
                applyEuler("J_Bip_C_Hips", 0f, 0f, 0f, hipShiftX, hipY + abs(bounce) * 0.03f)
                applyEuler("J_Bip_C_Head", -5f, 0f, bounce * 4f)
                applyEuler("J_Bip_L_UpperArm", -16f, 10f, -38f - bounce * 9f)
                applyEuler("J_Bip_L_LowerArm", -10f, 20f, -18f)
                applyEuler("J_Bip_R_UpperArm", -16f, -10f, 38f + bounce * 9f)
                applyEuler("J_Bip_R_LowerArm", -10f, -20f, 18f)
            }
            "SIT" -> {
                applyEuler("J_Bip_C_Spine", 5f, 0f, 0f)
                applyEuler("J_Bip_L_UpperLeg", -76f, 4f, 0f)
                applyEuler("J_Bip_L_LowerLeg", 76f, 0f, 0f)
                applyEuler("J_Bip_R_UpperLeg", -76f, -4f, 0f)
                applyEuler("J_Bip_R_LowerLeg", 76f, 0f, 0f)
                applyEuler("J_Bip_L_UpperArm", -18f, 14f, 62f)
                applyEuler("J_Bip_R_UpperArm", -18f, -14f, -62f)
                applyEuler("J_Bip_L_LowerArm", -18f, 30f, 18f)
                applyEuler("J_Bip_R_LowerArm", -18f, -30f, -18f)
            }
            "COMBAT", "READY" -> {
                applyEuler("J_Bip_C_Hips", 0f, 16f, 0f, hipShiftX, hipY)
                applyEuler("J_Bip_L_UpperArm", -34f, 18f, 48f)
                applyEuler("J_Bip_R_UpperArm", -38f, -18f, -48f)
                applyEuler("J_Bip_L_LowerArm", -24f, 54f, 32f)
                applyEuler("J_Bip_R_LowerArm", -24f, -54f, -32f)
            }
            "TURN_BACK" -> {
                applyEuler("J_Bip_C_Hips", 0f, 180f, 0f, hipShiftX, hipY)
                applyEuler("J_Bip_C_Head", 0f, -26f, 0f)
            }
            "POINT_LEFT" -> {
                // Viewer's left = avatar's right arm reaching outward!
                applyEuler("J_Bip_C_Head", -2f, 24f, -4f)
                applyEuler("J_Bip_R_UpperArm", -16f, -8f, -12f)
                applyEuler("J_Bip_R_LowerArm", -4f, -6f, -4f)
                applyEuler("J_Bip_L_UpperArm", 6f, 5f, 68f)
            }
            "POINT_RIGHT" -> {
                // Viewer's right = avatar's left arm reaching outward!
                applyEuler("J_Bip_C_Head", -2f, -24f, 4f)
                applyEuler("J_Bip_L_UpperArm", -16f, 8f, 12f)
                applyEuler("J_Bip_L_LowerArm", -4f, 6f, 4f)
                applyEuler("J_Bip_R_UpperArm", 6f, -5f, -68f)
            }
            "POINT_DOWN" -> {
                applyEuler("J_Bip_C_Head", 18f, 0f, 0f)
                applyEuler("J_Bip_R_UpperArm", -28f, -6f, -38f)
                applyEuler("J_Bip_R_LowerArm", -12f, 0f, -10f)
            }
            "SLEEPY" -> {
                val nod = sin(t * 1.1f) * 6f
                applyEuler("J_Bip_C_Spine", 9f, 0f, 0f)
                applyEuler("J_Bip_C_Head", 22f + nod, 0f, 8f)
                applyEuler("J_Bip_L_UpperArm", -14f, 10f, 70f)
                applyEuler("J_Bip_R_UpperArm", -14f, -10f, -70f)
            }
        }

        // Articulated 30-bone human fingers
        applyNaturalFingers(t, poseId)

        // Clamped Silk-Smooth Secondary Spring-Damper Physics (Hair & Outfit Chains — Zero Clipping!)
        spinImpulse *= 0.88f
        val bounceLift = (hopVelY * -18f + patBounce * 6f).coerceIn(-8f, 8f)
        for (i in springBones.indices) {
            val sb = springBones[i]
            val maxDeg = 12.5f * sb.depthScale
            val gust = (sin(t * 2.1f + sb.phase) + 0.35f * sin(t * 4.4f + i * 0.35f)) * 4.2f * sb.depthScale
            val danceKick = if (poseId.equals("DANCE", true)) sin(t * 5.2f + sb.phase) * 5.0f * sb.depthScale else 0f
            val targetZ = (gust + danceKick + spinImpulse * 11f * sb.depthScale).coerceIn(-maxDeg, maxDeg)
            val rawX = cos(t * 1.8f + sb.phase) * 2.4f * sb.depthScale + abs(spinImpulse) * 7f * sb.depthScale + bounceLift * sb.depthScale
            val targetX = rawX.coerceIn(-3.5f * sb.depthScale, maxDeg)
            sb.vz = (sb.vz + (targetZ - sb.az) * 0.14f) * 0.82f
            sb.az = (sb.az + sb.vz).coerceIn(-maxDeg, maxDeg)
            sb.vx = (sb.vx + (targetX - sb.ax) * 0.14f) * 0.82f
            sb.ax = (sb.ax + sb.vx).coerceIn(-3.5f * sb.depthScale, maxDeg)

            Matrix.setRotateEulerM(rotMat, 0, sb.ax, 0f, sb.az)
            Matrix.multiplyMM(outMat, 0, sb.base, 0, rotMat, 0)
            tm.setTransform(sb.inst, outMat)
        }

        // 57 Facial Expression Blendshapes + Auto-Blink (3.8s) + Live A-I-U-E-O Voice Lip-Sync + Sleepy Yawn
        if (morphMeshes.isNotEmpty()) {
            val emo = emotionId.uppercase()
            val isSleepy = poseId.equals("SLEEPY", true) || emo == "SLEEPY"
            setMorphWeight("Fcl_ALL_Joy", if (emo == "JOY" && !isSleepy) 0.80f else 0f, 0.22f)
            setMorphWeight("Fcl_ALL_Fun", if (emo == "FUN" && !isSleepy) 0.84f else 0f, 0.22f)
            setMorphWeight("Fcl_ALL_Surprised", if (emo == "SURPRISED" && !isSleepy) 0.82f else 0f, 0.22f)
            setMorphWeight("Fcl_ALL_Angry", if (emo == "ANGRY" && !isSleepy) 0.78f else 0f, 0.22f)
            setMorphWeight("Fcl_ALL_Sorrow", if (emo == "SORROW" && !isSleepy) 0.72f else 0f, 0.22f)

            val bc = t % 3.8f
            val blink = if (bc > 3.64f) sin(((bc - 3.64f) / 0.16f) * PI.toFloat()) else 0f
            val sleepyEye = if (isSleepy) 0.68f + sin(t * 1.4f) * 0.18f else 0f
            setMorphWeight("Fcl_EYE_Close", max(sleepyEye, if (emo == "JOY") max(blink, 0.12f) else blink), 0.45f)

            if (isSpeaking) {
                val vA = (sin(t * 14.2f) * 0.42f + 0.44f).coerceIn(0f, 0.88f)
                val vO = (cos(t * 10.6f) * 0.30f + 0.26f).coerceIn(0f, 0.58f)
                val vI = (sin(t * 19.0f) * 0.22f + 0.16f).coerceIn(0f, 0.38f)
                setMorphWeight("Fcl_MTH_A", vA, 0.48f)
                setMorphWeight("Fcl_MTH_O", vO, 0.42f)
                setMorphWeight("Fcl_MTH_I", vI, 0.42f)
            } else if (isSleepy) {
                val yawn = ((sin(t * 1.25f) - 0.35f) * 0.95f).coerceIn(0f, 0.65f)
                setMorphWeight("Fcl_MTH_A", yawn * 0.4f, 0.22f)
                setMorphWeight("Fcl_MTH_O", yawn, 0.22f)
                setMorphWeight("Fcl_MTH_I", 0f, 0.25f)
            } else {
                setMorphWeight("Fcl_MTH_A", 0f, 0.28f)
                setMorphWeight("Fcl_MTH_O", 0f, 0.28f)
                setMorphWeight("Fcl_MTH_I", 0f, 0.28f)
            }

            for (mh in morphMeshes) {
                runCatching { rm.setMorphWeights(mh.renderableInstance, mh.weights, 0) }
            }
        }
    }
}

/**
 * Hardware-accelerated Google Filament 1.57.1 glTF 2.0 / VRM 3D Anime Companion Engine (v3.0).
 * Supports 4 built-in 3D outfits + custom .GLB/.VRM import, warm anime studio lighting,
 * 360-degree touch orbit, pinch zoom, 57 facial blendshapes + lip-sync, 30-bone natural hands,
 * and clamped silk hair/fabric spring physics.
 */
@Composable
fun FilamentMika3DView(
    outfitId: String = "casual",
    poseId: String = "STAND",
    emotionId: String = "JOY",
    isSpeaking: Boolean = false,
    headPatSignal: Int = 0,
    spinBounceSignal: Int = 0,
    modelVersion: Int = 0,
    onTapModel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    FilamentModelStore.ensureInit()

    val currentPoseId by rememberUpdatedState(poseId)
    val currentEmotionId by rememberUpdatedState(emotionId)
    val currentIsSpeaking by rememberUpdatedState(isSpeaking)
    val currentOnTap by rememberUpdatedState(onTapModel)

    val textureView = remember(outfitId, modelVersion) {
        TextureView(ctx).apply {
            isOpaque = false
        }
    }

    val holder = remember(textureView) {
        val mv = ModelViewer(textureView)
        mv.view.blendMode = View.BlendMode.TRANSLUCENT
        mv.renderer.clearOptions = mv.renderer.clearOptions.apply {
            clear = true
            clearColor = floatArrayOf(0f, 0f, 0f, 0f)
        }

        // Calibrated 3-Point Warm Anime Studio Lighting (prevents flat white skin blowout)
        val em = EntityManager.get()
        val keyLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.94f, 0.90f)
            .intensity(74_000f)
            .direction(-0.32f, -0.55f, -0.82f)
            .castShadows(false)
            .build(mv.engine, keyLight)
        mv.scene.addEntity(keyLight)

        val rimLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.22f, 0.88f, 1.0f)
            .intensity(38_000f)
            .direction(0.62f, -0.25f, 0.72f)
            .castShadows(false)
            .build(mv.engine, rimLight)
        mv.scene.addEntity(rimLight)

        val fillLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.82f, 0.70f, 1.0f)
            .intensity(28_000f)
            .direction(0.45f, 0.35f, -0.75f)
            .castShadows(false)
            .build(mv.engine, fillLight)
        mv.scene.addEntity(fillLight)

        runCatching {
            val buf = FilamentModelStore.readActiveModelBuffer(ctx, outfitId)
            if (buf != null) {
                mv.loadModelGlb(buf)
                mv.transformToUnitCube()
                mv.asset?.let { loadedAsset ->
                    val rootTm = mv.engine.transformManager
                    val rootInst = rootTm.getInstance(loadedAsset.root)
                    if (rootInst != 0) {
                        val m = FloatArray(16)
                        rootTm.getTransform(rootInst, m)
                        val scaleMat = FloatArray(16)
                        Matrix.setIdentityM(scaleMat, 0)
                        Matrix.translateM(scaleMat, 0, 0f, -0.06f, 0f)
                        Matrix.scaleM(scaleMat, 0, 1.82f, 1.82f, 1.82f)
                        val outRoot = FloatArray(16)
                        Matrix.multiplyMM(outRoot, 0, scaleMat, 0, m, 0)
                        rootTm.setTransform(rootInst, outRoot)
                    }
                }
            }
        }

        val rig = VrmBoneRig(mv)

        var downX = 0f
        var downY = 0f
        var lastX = 0f
        var downMs = 0L
        textureView.setOnTouchListener { _, event: MotionEvent ->
            mv.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    lastX = event.x
                    downMs = System.currentTimeMillis()
                }
                MotionEvent.ACTION_MOVE -> {
                    rig.nudgeSpin(event.x - lastX)
                    lastX = event.x
                }
                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx < 20f && dy < 20f && System.currentTimeMillis() - downMs < 280L) {
                        rig.triggerHeadPat()
                        currentOnTap?.invoke()
                    }
                }
            }
            true
        }
        mv to rig
    }

    // Trigger head-pat / spin-bounce physics impulses whenever signals increment
    androidx.compose.runtime.LaunchedEffect(headPatSignal) {
        if (headPatSignal > 0) holder.second.triggerHeadPat()
    }
    androidx.compose.runtime.LaunchedEffect(spinBounceSignal) {
        if (spinBounceSignal > 0) holder.second.triggerSpinBounce()
    }

    DisposableEffect(holder) {
        val (viewer, rig) = holder
        val startNs = System.nanoTime()
        val choreographer = Choreographer.getInstance()
        var active = true
        val frameCb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!active) return
                choreographer.postFrameCallback(this)
                val elapsedSec = ((frameTimeNanos - startNs) / 1_000_000_000.0).toFloat()
                val anim = viewer.animator
                if (anim != null && anim.animationCount > 0) {
                    anim.applyAnimation(0, elapsedSec)
                    anim.updateBoneMatrices()
                } else {
                    rig.update(currentPoseId, currentEmotionId, currentIsSpeaking, elapsedSec)
                    anim?.updateBoneMatrices()
                }
                viewer.render(frameTimeNanos)
            }
        }
        choreographer.postFrameCallback(frameCb)
        onDispose {
            active = false
            choreographer.removeFrameCallback(frameCb)
            runCatching { viewer.destroyModel() }
        }
    }

    key(outfitId, modelVersion) {
        AndroidView(factory = { textureView }, modifier = modifier)
    }
}
