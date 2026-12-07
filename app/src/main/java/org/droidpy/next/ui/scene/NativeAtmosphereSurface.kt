package org.droidpy.next.ui.scene

import android.graphics.PixelFormat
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

private const val FRAME_INTERVAL_MS = 33L
