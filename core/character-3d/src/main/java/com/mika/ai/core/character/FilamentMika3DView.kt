package com.mika.ai.core.character

import android.content.Context
import android.graphics.PixelFormat
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.LightManager
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.io.File
import java.nio.ByteBuffer

object FilamentModelStore {
    private const val MODEL_FILENAME = "mika_custom_avatar.glb"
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
    }
}

/**
 * Hardware-accelerated Google Filament 1.57.1 glTF 2.0 / VRM 3D Viewer.
 * Supports 360-degree touch orbit, pinch zoom, directional studio lighting, and real-time skeletal animations.
 */
@Composable
fun FilamentMika3DView(
    modelFile: File,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    FilamentModelStore.ensureInit()

    val surfaceView = remember(modelFile.absolutePath, modelFile.lastModified()) {
        SurfaceView(ctx).apply {
            setZOrderOnTop(false)
            holder.setFormat(PixelFormat.TRANSLUCENT)
        }
    }

    val viewer = remember(surfaceView) {
        ModelViewer(surfaceView).also { mv ->
            mv.view.blendMode = com.google.android.filament.View.BlendMode.TRANSLUCENT
            mv.renderer.clearOptions = mv.renderer.clearOptions.apply { clear = true }
            // Studio directional key light for crisp anime shading
            val lightEntity = com.google.android.filament.EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(1.0f, 0.96f, 0.98f)
                .intensity(95_000f)
                .direction(-0.35f, -0.65f, -0.8f)
                .castShadows(false)
                .build(mv.engine, lightEntity)
            mv.scene.addEntity(lightEntity)

            runCatching {
                val bytes = modelFile.readBytes()
                val buf = ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    rewind()
                }
                mv.loadModelGlb(buf)
                mv.transformToUnitCube()
            }

            surfaceView.setOnTouchListener { _, event: MotionEvent ->
                mv.onTouchEvent(event)
                true
            }
        }
    }

    DisposableEffect(viewer) {
        val startNs = System.nanoTime()
        val choreographer = Choreographer.getInstance()
        var active = true
        val frameCb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!active) return
                choreographer.postFrameCallback(this)
                val elapsedSec = ((frameTimeNanos - startNs) / 1_000_000_000.0).toFloat()
                viewer.animator?.let { anim ->
                    if (anim.animationCount > 0) {
                        anim.applyAnimation(0, elapsedSec)
                        anim.updateBoneMatrices()
                    }
                }
                viewer.render(frameTimeNanos)
            }
        }
        choreographer.postFrameCallback(frameCb)
        onDispose {
            active = false
            choreographer.removeFrameCallback(frameCb)
        }
    }

    AndroidView(factory = { surfaceView }, modifier = modifier)
}
