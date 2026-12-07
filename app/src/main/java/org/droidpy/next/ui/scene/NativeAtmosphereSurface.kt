package org.droidpy.next.ui.scene

import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Gemini's velvet seasonal renderer, hosted behind the existing Compose workspace.
 * The scene remains a single native GLES 3 surface; the existing paper opacity,
 * theme, navigation and editor/terminal layouts remain owned by Compose.
 *
 * season uses the existing ScenePreset renderer index:
 * 0 = automatic calendar season, 1 = spring, 2 = summer, 3 = autumn, 4 = winter.
 */
@Composable
fun NativeAtmosphereSurface(season: Int, modifier: Modifier = Modifier, isVisible: Boolean = true) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSeason = rememberUpdatedState(season)
    val viewState = remember { mutableStateOf<Velvet3DGLSurfaceView?>(null) }
    val frameHandler = remember { Handler(Looper.getMainLooper()) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            Velvet3DGLSurfaceView(context).apply {
                holder.setFormat(PixelFormat.TRANSLUCENT)
                setZOrderOnTop(false)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                viewState.value = this
            }
        },
        update = { view ->
            view.visibility = if (isVisible) android.view.View.VISIBLE else android.view.View.INVISIBLE
            val preset = currentSeason.value
            view.setOverrideTimeAndSeason(
                season = if (preset == 0) null else (preset - 1).coerceIn(0, 3),
                hour = null
            )
        }
    )

    DisposableEffect(lifecycleOwner, viewState.value, isVisible) {
        val glView = viewState.value
        val ticker = object : Runnable {
            override fun run() {
                val activeView = glView ?: return
                activeView.requestRender()
                frameHandler.postDelayed(this, FRAME_INTERVAL_MS)
            }
        }

        fun stopRendering() {
            frameHandler.removeCallbacks(ticker)
            glView?.onPause()
        }

        fun startRendering() {
            if (!isVisible || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            glView?.onResume()
            frameHandler.removeCallbacks(ticker)
            glView?.requestRender()
            frameHandler.postDelayed(ticker, FRAME_INTERVAL_MS)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startRendering()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> stopRendering()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (isVisible && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startRendering()
        } else {
            stopRendering()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopRendering()
            glView?.releaseResources()
        }
    }
}

internal class SafeVelvetRenderer(
    private val delegate: GLSurfaceView.Renderer
) : GLSurfaceView.Renderer {
    @Volatile private var disabled = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        disabled = false
        try {
            delegate.onSurfaceCreated(gl, config)
        } catch (error: Throwable) {
            disable("surface creation", error)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        if (disabled) return
        try {
            delegate.onSurfaceChanged(gl, width, height)
        } catch (error: Throwable) {
            disable("surface change", error)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        if (disabled) {
            GLES30.glClearColor(0f, 0f, 0f, 0f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }
        try {
            delegate.onDrawFrame(gl)
        } catch (error: Throwable) {
            disable("frame rendering", error)
            GLES30.glClearColor(0f, 0f, 0f, 0f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        }
    }

    private fun disable(stage: String, error: Throwable) {
        disabled = true
        android.util.Log.e(
            "DroidPyVelvet3D",
            "Seasonal backdrop disabled after $stage failure; workspace remains available.",
            error
        )
    }
}

private const val FRAME_INTERVAL_MS = 33L
