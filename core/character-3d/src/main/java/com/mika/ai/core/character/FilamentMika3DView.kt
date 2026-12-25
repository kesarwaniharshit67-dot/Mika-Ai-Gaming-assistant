package com.mika.ai.core.character

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.Matrix
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceView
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
        MikaBundledOutfit("casual", "CASUAL", "models/model.glb"),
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

private class VrmBoneRig(viewer: ModelViewer) {
    private val tm = viewer.engine.transformManager
    private val baseTransforms = HashMap<String, Pair<Int, FloatArray>>()
    private val rotMat = FloatArray(16)
    private val outMat = FloatArray(16)

    private val trackedBones = listOf(
        "Root",
        "J_Bip_C_Hips",
        "J_Bip_C_Spine",
        "J_Bip_C_Chest",
        "J_Bip_C_UpperChest",
        "J_Bip_C_Neck",
        "J_Bip_C_Head",
        "J_Bip_L_UpperArm",
        "J_Bip_L_LowerArm",
        "J_Bip_R_UpperArm",
        "J_Bip_R_LowerArm",
        "J_Bip_L_UpperLeg",
        "J_Bip_L_LowerLeg",
        "J_Bip_R_UpperLeg",
        "J_Bip_R_LowerLeg"
    )

    init {
        val asset = viewer.asset
        if (asset != null) {
            for (name in trackedBones) {
                val entity = asset.getFirstEntityByName(name)
                if (entity != 0) {
                    val inst = tm.getInstance(entity)
                    if (inst != 0) {
                        val m = FloatArray(16)
                        tm.getTransform(inst, m)
                        baseTransforms[name] = inst to m
                    }
                }
            }
        }
    }

    private fun applyEuler(bone: String, rxDeg: Float, ryDeg: Float, rzDeg: Float, tyOffset: Float = 0f) {
        val pair = baseTransforms[bone] ?: return
        val (inst, base) = pair
        Matrix.setRotateEulerM(rotMat, 0, rxDeg, ryDeg, rzDeg)
        Matrix.multiplyMM(outMat, 0, base, 0, rotMat, 0)
        if (tyOffset != 0f) {
            outMat[13] += tyOffset
        }
        tm.setTransform(inst, outMat)
    }

    fun update(poseId: String, t: Float) {
        if (baseTransforms.isEmpty()) return
        val breathe = sin(t * 2.4f) * 2.2f
        val sway = sin(t * 1.1f) * 3.0f

        // Reset defaults to a natural relaxed A-pose (arms lowered from T-pose)
        applyEuler("J_Bip_C_Hips", 0f, 0f, 0f, 0f)
        applyEuler("J_Bip_C_Spine", 0f, sway * 0.4f, 0f)
        applyEuler("J_Bip_C_Chest", breathe, 0f, 0f)
        applyEuler("J_Bip_C_Head", sin(t * 1.5f) * 2.5f, sway, sin(t * 0.9f) * 2.0f)
        applyEuler("J_Bip_L_UpperArm", 0f, 0f, -66f + breathe)
        applyEuler("J_Bip_L_LowerArm", 0f, 0f, -10f)
        applyEuler("J_Bip_R_UpperArm", 0f, 0f, 66f - breathe)
        applyEuler("J_Bip_R_LowerArm", 0f, 0f, 10f)
        applyEuler("J_Bip_L_UpperLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_L_LowerLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_R_UpperLeg", 0f, 0f, 0f)
        applyEuler("J_Bip_R_LowerLeg", 0f, 0f, 0f)

        when (poseId.uppercase()) {
            "WAVE" -> {
                val waveOsc = sin(t * 7.5f) * 22f
                applyEuler("J_Bip_C_Head", -4f, -8f, 6f)
                applyEuler("J_Bip_R_UpperArm", -18f, 0f, -45f)
                applyEuler("J_Bip_R_LowerArm", 0f, 0f, -55f + waveOsc)
            }
            "DANCE" -> {
                val beat = sin(t * 6.0f)
                val beat2 = sin(t * 3.0f)
                applyEuler("J_Bip_C_Hips", 0f, beat2 * 16f, beat * 6f, kotlin.math.abs(beat) * 0.03f)
                applyEuler("J_Bip_C_Chest", beat * 5f, -beat2 * 10f, -beat * 6f)
                applyEuler("J_Bip_C_Head", beat * 6f, beat2 * 10f, beat * 8f)
                applyEuler("J_Bip_L_UpperArm", -15f, 0f, -20f + beat * 35f)
                applyEuler("J_Bip_L_LowerArm", 0f, 0f, 35f + beat * 20f)
                applyEuler("J_Bip_R_UpperArm", -15f, 0f, 20f + beat * 35f)
                applyEuler("J_Bip_R_LowerArm", 0f, 0f, -35f + beat * 20f)
            }
            "CHEER" -> {
                val bounce = sin(t * 8.0f)
                applyEuler("J_Bip_C_Hips", 0f, 0f, 0f, kotlin.math.abs(bounce) * 0.04f)
                applyEuler("J_Bip_C_Head", -6f, 0f, bounce * 5f)
                applyEuler("J_Bip_L_UpperArm", -15f, 0f, 55f + bounce * 10f)
                applyEuler("J_Bip_L_LowerArm", 0f, 0f, 20f)
                applyEuler("J_Bip_R_UpperArm", -15f, 0f, -55f - bounce * 10f)
                applyEuler("J_Bip_R_LowerArm", 0f, 0f, -20f)
            }
            "SIT" -> {
                applyEuler("J_Bip_C_Hips", 0f, 0f, 0f, -0.32f)
                applyEuler("J_Bip_C_Spine", 6f, 0f, 0f)
                applyEuler("J_Bip_L_UpperLeg", -82f, 6f, 0f)
                applyEuler("J_Bip_L_LowerLeg", 82f, 0f, 0f)
                applyEuler("J_Bip_R_UpperLeg", -82f, -6f, 0f)
                applyEuler("J_Bip_R_LowerLeg", 82f, 0f, 0f)
                applyEuler("J_Bip_L_UpperArm", 12f, 0f, -58f)
                applyEuler("J_Bip_R_UpperArm", 12f, 0f, 58f)
            }
            "TURN_BACK" -> {
                applyEuler("J_Bip_C_Hips", 0f, 180f, 0f)
                applyEuler("J_Bip_C_Head", 0f, -28f, 0f)
            }
            "POINT_LEFT" -> {
                applyEuler("J_Bip_C_Head", 0f, 24f, 0f)
                applyEuler("J_Bip_L_UpperArm", -10f, 0f, 8f)
                applyEuler("J_Bip_L_LowerArm", 0f, 0f, 0f)
            }
            "POINT_RIGHT" -> {
                applyEuler("J_Bip_C_Head", 0f, -24f, 0f)
                applyEuler("J_Bip_R_UpperArm", -10f, 0f, -8f)
                applyEuler("J_Bip_R_LowerArm", 0f, 0f, 0f)
            }
            "POINT_DOWN" -> {
                applyEuler("J_Bip_C_Head", 18f, 0f, 0f)
                applyEuler("J_Bip_R_UpperArm", -28f, 0f, 38f)
                applyEuler("J_Bip_R_LowerArm", -20f, 0f, 12f)
            }
            "SLEEPY" -> {
                val nod = sin(t * 1.1f) * 6f
                applyEuler("J_Bip_C_Spine", 10f, 0f, 0f)
                applyEuler("J_Bip_C_Head", 22f + nod, 0f, 8f)
                applyEuler("J_Bip_L_UpperArm", 8f, 0f, -72f)
                applyEuler("J_Bip_R_UpperArm", 8f, 0f, 72f)
            }
        }
    }
}

/**
 * Hardware-accelerated Google Filament 1.57.1 glTF 2.0 / VRM 3D Anime Companion Engine.
 * Supports 4 built-in 3D outfits + custom .GLB/.VRM import, 3-point studio lighting,
 * 360-degree touch orbit, pinch zoom, and real-time procedural VRoid humanoid poses.
 */
@Composable
fun FilamentMika3DView(
    outfitId: String = "casual",
    poseId: String = "STAND",
    modelVersion: Int = 0,
    onTapModel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    FilamentModelStore.ensureInit()

    val currentPoseId by rememberUpdatedState(poseId)
    val currentOnTap by rememberUpdatedState(onTapModel)

    val surfaceView = remember(outfitId, modelVersion) {
        SurfaceView(ctx).apply {
            setZOrderOnTop(false)
            holder.setFormat(PixelFormat.TRANSLUCENT)
        }
    }

    val holder = remember(surfaceView) {
        val mv = ModelViewer(surfaceView)
        mv.view.blendMode = View.BlendMode.TRANSLUCENT
        mv.renderer.clearOptions = mv.renderer.clearOptions.apply { clear = true }

        // 3-Point Anime Studio Lighting (Warm Key + Cyan Cyber Rim + Lavender Fill)
        val em = EntityManager.get()
        val keyLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.96f, 0.98f)
            .intensity(95_000f)
            .direction(-0.35f, -0.60f, -0.82f)
            .castShadows(false)
            .build(mv.engine, keyLight)
        mv.scene.addEntity(keyLight)

        val rimLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.20f, 0.90f, 1.0f)
            .intensity(45_000f)
            .direction(0.65f, -0.25f, 0.72f)
            .castShadows(false)
            .build(mv.engine, rimLight)
        mv.scene.addEntity(rimLight)

        val fillLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.75f, 0.64f, 1.0f)
            .intensity(32_000f)
            .direction(0.45f, 0.35f, -0.75f)
            .castShadows(false)
            .build(mv.engine, fillLight)
        mv.scene.addEntity(fillLight)

        runCatching {
            val buf = FilamentModelStore.readActiveModelBuffer(ctx, outfitId)
            if (buf != null) {
                mv.loadModelGlb(buf)
                mv.transformToUnitCube()
            }
        }

        val rig = VrmBoneRig(mv)

        var downX = 0f
        var downY = 0f
        var downMs = 0L
        surfaceView.setOnTouchListener { _, event: MotionEvent ->
            mv.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    downMs = System.currentTimeMillis()
                }
                MotionEvent.ACTION_UP -> {
                    val dx = kotlin.math.abs(event.x - downX)
                    val dy = kotlin.math.abs(event.y - downY)
                    if (dx < 18f && dy < 18f && System.currentTimeMillis() - downMs < 260L) {
                        currentOnTap?.invoke()
                    }
                }
            }
            true
        }
        mv to rig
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
                    rig.update(currentPoseId, elapsedSec)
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
        AndroidView(factory = { surfaceView }, modifier = modifier)
    }
}
