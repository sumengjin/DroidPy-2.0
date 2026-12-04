package org.droidpy.next.ui.scene

import android.graphics.PixelFormat
import android.opengl.GLES20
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/**
 * Native OpenGL ES atmospheric backdrop. Sky scattering, animated cloud noise,
 * solar glow, layered ridges, water shimmer and seasonal weather are rendered
 * in a single GPU pass without a WebView or per-frame Compose recomposition.
 */
@Composable
fun NativeAtmosphereSurface(season: Int, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSeason = rememberUpdatedState(season)
    val renderer = remember { AtmosphereRenderer(season) }
    val viewState = remember { mutableStateOf<GLSurfaceView?>(null) }
    // The backdrop is ambience, not a game renderer: cap it at 30 FPS so
    // Compose, the editor and Android's system transition keep GPU headroom.
    val frameHandler = remember { Handler(Looper.getMainLooper()) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            GLSurfaceView(context).apply {
                setEGLContextClientVersion(2)
                // Tablet GPUs differ in their available EGL framebuffer formats.
                // Prefer RGBA8888, but accept RGB888/RGB565 rather than failing
                // workspace startup when an 8-bit alpha config is unavailable.
                setEGLConfigChooser(CompatibleEglConfigChooser())
                holder.setFormat(PixelFormat.TRANSLUCENT)
                // Keep the atmospheric SurfaceView behind Compose controls.
                // A media-overlay SurfaceView can cover native buttons and steal touch input.
                setZOrderOnTop(false)
                setRenderer(SafeAtmosphereRenderer(renderer))
                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                viewState.value = this
            }
        },
        update = {
            val requested = currentSeason.value
            it.queueEvent { renderer.setSeason(requested) }
        }
    )

    DisposableEffect(lifecycleOwner, viewState.value) {
        val glView = viewState.value
        val ticker = object : Runnable {
            override fun run() {
                val activeView = glView ?: return
                activeView.requestRender()
                frameHandler.postDelayed(this, FRAME_INTERVAL_MS)
            }
        }
        fun startRendering() {
            glView?.onResume()
            frameHandler.removeCallbacks(ticker)
            glView?.requestRender()
            frameHandler.postDelayed(ticker, FRAME_INTERVAL_MS)
        }
        fun stopRendering() {
            frameHandler.removeCallbacks(ticker)
            glView?.onPause()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startRendering()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> stopRendering()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startRendering()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopRendering()
        }
    }
}


/**
 * Chooses the best GLES2 window config available on the device. Some tablet
 * drivers do not expose an RGBA8888 + depth16 config; the old exact chooser
 * could leave GLSurfaceView unable to create its surface during first launch.
 */
/**
 * Prevents an exception in the optional GPU backdrop renderer from taking down
 * the editor/terminal activity. A failed backdrop becomes transparent; native
 * driver process crashes are still reported by CrashDiagnostics on next launch.
 */
private class SafeAtmosphereRenderer(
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
        if (disabled) return
        try {
            delegate.onDrawFrame(gl)
        } catch (error: Throwable) {
            disable("frame rendering", error)
            try {
                GLES20.glClearColor(0f, 0f, 0f, 0f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            } catch (_: Throwable) {
            }
        }
    }

    private fun disable(stage: String, error: Throwable) {
        disabled = true
        android.util.Log.e(
            "DroidPyAtmosphere",
            "Backdrop disabled after $stage failure; workspace remains available.",
            error
        )
    }
}

private class CompatibleEglConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val candidates = arrayOf(
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 0,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RED_SIZE, 5,
                EGL10.EGL_GREEN_SIZE, 6,
                EGL10.EGL_BLUE_SIZE, 5,
                EGL10.EGL_ALPHA_SIZE, 0,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            )
        )
        for (spec in candidates) {
            val count = IntArray(1)
            if (!egl.eglChooseConfig(display, spec, null, 0, count) || count[0] <= 0) continue
            val configs = arrayOfNulls<EGLConfig>(count[0])
            if (!egl.eglChooseConfig(display, spec, configs, configs.size, count) || count[0] <= 0) continue
            configs[0]?.let { return it }
        }
        throw IllegalStateException("No compatible OpenGL ES 2 window configuration is available")
    }
}

private const val FRAME_INTERVAL_MS = 33L // approximately 30 FPS

private class AtmosphereRenderer(initialSeason: Int) : GLSurfaceView.Renderer {
    @Volatile private var season = initialSeason.coerceIn(0, 4)
    private var program = 0
    private var resolutionHandle = 0
    private var timeHandle = 0
    private var seasonHandle = 0
    private var solarHourHandle = 0
    private var startedAt = 0L
    private var lastClockSecond = -1L
    private var cachedSolarHour = 12f
    private var cachedActiveSeason = initialSeason.coerceIn(0, 4)
    private val sakuraLayer = NativeSakuraPetalLayer()
    private val mapleLayer = NativeMapleLeafLayer()
    private val weatherLayer = NativeWeatherLayer()
    private val waterLayer = NativeWaterLayer()
    private val mistLayer = NativeMistLayer()
    private val viewport = IntArray(4)
    private lateinit var vertices: FloatBuffer

    fun setSeason(value: Int) {
        season = value.coerceIn(0, 4)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
            android.util.Log.e("DroidPyAtmosphere", "Atmosphere shaders unavailable; keeping the app usable without the animated backdrop.")
            return
        }
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertex)
            GLES20.glAttachShader(it, fragment)
            GLES20.glLinkProgram(it)
        }
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val error = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            program = 0
            android.util.Log.e("DroidPyAtmosphere", "OpenGL program link failed: $error")
        }
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        resolutionHandle = GLES20.glGetUniformLocation(program, "uResolution")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
        seasonHandle = GLES20.glGetUniformLocation(program, "uSeason")
        solarHourHandle = GLES20.glGetUniformLocation(program, "uSolarHour")
        val data = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        vertices = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(data); position(0) }
        startedAt = System.nanoTime()
        safeLayerInit("sakura") { sakuraLayer.onSurfaceCreated() }
        safeLayerInit("maple") { mapleLayer.onSurfaceCreated() }
        safeLayerInit("weather") { weatherLayer.onSurfaceCreated() }
        safeLayerInit("water") { waterLayer.onSurfaceCreated() }
        safeLayerInit("mist") { mistLayer.onSurfaceCreated() }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return
        GLES20.glUseProgram(program)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, viewport, 0)
        GLES20.glUniform2f(resolutionHandle, viewport[2].toFloat(), viewport[3].toFloat())
        GLES20.glUniform1f(timeHandle, (System.nanoTime() - startedAt) / 1_000_000_000f)
        val clockSecond = System.currentTimeMillis() / 1_000L
        if (clockSecond != lastClockSecond) {
            val localNow = java.time.LocalDateTime.now()
            cachedActiveSeason = if (season == 0) when (localNow.monthValue) {
                in 3..5 -> 1
                in 6..8 -> 2
                in 9..11 -> 3
                else -> 4
            } else season
            cachedSolarHour = localNow.hour + localNow.minute / 60f + localNow.second / 3600f
            lastClockSecond = clockSecond
        }
        GLES20.glUniform1f(seasonHandle, cachedActiveSeason.toFloat())
        GLES20.glUniform1f(solarHourHandle, cachedSolarHour)
        val position = GLES20.glGetAttribLocation(program, "aPosition")
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 8, vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        val elapsed = (System.nanoTime() - startedAt) / 1_000_000_000f
        val aspect = viewport[2].toFloat() / maxOf(viewport[3], 1).toFloat()
        safeLayerDraw("water") { waterLayer.draw(elapsed, aspect) }
        safeLayerDraw("mist") { mistLayer.draw(elapsed, aspect) }
        safeLayerDraw("sakura") { sakuraLayer.draw(elapsed, cachedActiveSeason, aspect) }
        safeLayerDraw("maple") { mapleLayer.draw(elapsed, cachedActiveSeason, aspect) }
        safeLayerDraw("weather") { weatherLayer.draw(elapsed, cachedActiveSeason, aspect) }
    }

    private fun safeLayerInit(name: String, block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            android.util.Log.e("DroidPyAtmosphere", "Optional $name layer initialization failed; keeping workspace available.", error)
        }
    }

    private fun safeLayerDraw(name: String, block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            android.util.Log.e("DroidPyAtmosphere", "Optional $name layer draw failed; skipping this frame.", error)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val error = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            android.util.Log.e("DroidPyAtmosphere", "OpenGL shader compilation failed: $error")
            return 0
        }
        return shader
    }

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vUv;
            void main() {
                vUv = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec2 uResolution;
            uniform float uTime;
            uniform float uSeason;
            uniform float uSolarHour;

            float hash(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }
            float noise(vec2 p) {
                vec2 i = floor(p), f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }
            float fbm(vec2 p) {
                float value = 0.0, amplitude = 0.52;
                for (int i = 0; i < 5; i++) {
                    value += amplitude * noise(p);
                    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.02 + vec2(13.1, 7.7);
                    amplitude *= 0.5;
                }
                return value;
            }
            float ridge(vec2 p) {
                float n = fbm(p);
                return 1.0 - abs(n * 2.0 - 1.0);
            }
            float forestSilhouette(vec2 uv, float baseY, float aspect) {
                float cell = floor(uv.x * 62.0);
                float localX = fract(uv.x * 62.0) - 0.5;
                float seed = hash(vec2(cell, 19.73));
                float height = 0.045 + seed * 0.105;
                float base = baseY + (hash(vec2(cell, 4.17)) - 0.5) * 0.018;
                float y = (uv.y - base) / height;
                float taper = (1.0 - clamp(y, 0.0, 1.0)) * (0.22 + seed * 0.10) + 0.012;
                float trunk = 1.0 - smoothstep(0.012, 0.024, abs(localX));
                float crown = step(0.0, y) * (1.0 - step(1.0, y)) *
                    (1.0 - smoothstep(taper - 0.012, taper + 0.012, abs(localX)));
                float trunkMask = step(0.0, y) * (1.0 - step(0.20, y)) * trunk * 0.42;
                return max(crown, trunkMask);
            }
            void main() {
                vec2 uv = vUv;
                float aspect = uResolution.x / max(uResolution.y, 1.0);
                float hour = uSolarHour;
                float daylight = smoothstep(4.8, 8.2, hour) * (1.0 - smoothstep(16.8, 20.8, hour));
                float dawn = (1.0 - smoothstep(4.8, 8.8, hour)) * smoothstep(3.5, 5.5, hour);
                float dusk = smoothstep(16.2, 20.4, hour) * (1.0 - smoothstep(20.4, 22.0, hour));
                float twilight = max(dawn, dusk);
                float night = 1.0 - daylight;
                float sunHeight = sin((hour - 6.0) * 0.261799);
                vec3 nightZenith = vec3(0.012, 0.022, 0.055);
                vec3 dayZenith = vec3(0.105, 0.285, 0.49);
                vec3 nightHorizon = vec3(0.075, 0.105, 0.18);
                vec3 dayHorizon = vec3(0.70, 0.79, 0.84);
                vec3 zenith = mix(nightZenith, dayZenith, daylight);
                vec3 horizon = mix(nightHorizon, dayHorizon, daylight);
                vec3 color = mix(horizon, zenith, pow(clamp(uv.y, 0.0, 1.0), 0.72));
                vec3 duskTint = uSeason == 3.0 ? vec3(0.92, 0.42, 0.20) : vec3(0.78, 0.42, 0.54);
                color = mix(color, duskTint, twilight * (1.0 - uv.y) * 0.48);

                vec2 cloudUv = vec2(uv.x * 3.2 + uTime * 0.006, uv.y * 5.0 + uTime * 0.0015);
                float cloudBase = fbm(cloudUv);
                float cloudDetail = fbm(cloudUv * 2.7 + vec2(7.3, 2.1));
                float cloudShape = smoothstep(0.48, 0.72, cloudBase + (cloudDetail - 0.5) * 0.16);
                float cloudHeight = smoothstep(0.28, 0.88, uv.y) * (1.0 - smoothstep(0.91, 1.0, uv.y));
                float cloudAlpha = cloudShape * cloudHeight * 0.48;
                vec3 cloudShadow = mix(vec3(0.12, 0.16, 0.23), vec3(0.48, 0.53, 0.58), daylight);
                vec3 cloudLight = mix(vec3(0.42, 0.48, 0.60), vec3(0.98, 0.96, 0.91), daylight);
                float cloudLightFactor = smoothstep(0.43, 0.70, cloudDetail);
                vec3 cloudColor = mix(cloudShadow, cloudLight, cloudLightFactor);
                color = mix(color, cloudColor, cloudAlpha);

                // The sun travels across the horizon during the day; its halo,
                // glare and soft shafts share the same moving light source.
                float solarProgress = clamp((hour - 6.0) / 12.0, 0.0, 1.0);
                vec2 sunPos = vec2(mix(0.08, 0.92, solarProgress),
                    0.16 + max(sunHeight, 0.0) * 0.48);
                float sunDist = length((uv - sunPos) * vec2(aspect, 1.0));
                float solarVisibility = max(daylight, twilight * 0.45);
                float halo = exp(-sunDist * 5.5) * solarVisibility * 0.24;
                float glare = exp(-sunDist * 22.0) * daylight * 0.20;
                float disc = 1.0 - smoothstep(0.018, 0.024, sunDist);
                float rayAngle = atan(uv.y - sunPos.y, (uv.x - sunPos.x) * aspect);
                float rayNoise = noise(vec2(rayAngle * 2.5, sunDist * 5.0 - uTime * 0.012));
                float sunRays = pow(max(0.0, cos(rayAngle * 8.0 + rayNoise * 1.4)), 14.0) *
                    exp(-sunDist * 2.4) * daylight * 0.035;
                color += vec3(1.0, 0.72, 0.48) * (halo + glare + disc * daylight * 0.78 + sunRays);

                // Layered terrain uses low-frequency silhouettes plus fine ridged detail.
                float nFar = fbm(vec2(uv.x * 4.0, 1.7));
                float nMid = fbm(vec2(uv.x * 7.0 + 4.0, 2.3));
                float nNear = fbm(vec2(uv.x * 10.0 + 9.0, 3.1));
                float ridgeFar = 0.39 + 0.085 * (nFar - 0.5) + 0.025 * sin(uv.x * 9.0);
                float ridgeMid = 0.29 + 0.070 * (nMid - 0.5) + 0.020 * sin(uv.x * 14.0 + 1.8);
                float ridgeNear = 0.205 + 0.045 * (nNear - 0.5) + 0.014 * sin(uv.x * 21.0 + 2.4);
                float farMask = 1.0 - smoothstep(ridgeFar - 0.006, ridgeFar + 0.006, uv.y);
                float midMask = 1.0 - smoothstep(ridgeMid - 0.006, ridgeMid + 0.006, uv.y);
                float nearMask = 1.0 - smoothstep(ridgeNear - 0.006, ridgeNear + 0.006, uv.y);
                float slopeFar = ridge(uv * vec2(18.0, 8.0));
                vec3 springRock = vec3(0.20, 0.29, 0.29);
                vec3 summerRock = vec3(0.075, 0.19, 0.16);
                vec3 autumnRock = vec3(0.27, 0.15, 0.12);
                vec3 winterRock = vec3(0.42, 0.49, 0.57);
                vec3 seasonalRock = uSeason == 3.0 ? autumnRock :
                    (uSeason == 4.0 ? winterRock : (uSeason == 2.0 ? summerRock : springRock));
                float rockGrain = fbm(uv * vec2(78.0, 54.0));
                float rockRidge = ridge(uv * vec2(34.0, 18.0));
                vec3 farRock = mix(vec3(0.16, 0.23, 0.31), vec3(0.36, 0.43, 0.48), slopeFar * daylight);
                farRock = mix(farRock, seasonalRock, 0.16);
                vec3 midRock = mix(vec3(0.055, 0.105, 0.16), seasonalRock * 0.72, fbm(uv * 24.0));
                vec3 nearGround = mix(seasonalRock * 0.28, seasonalRock * 0.62, rockGrain);
                nearGround += vec3(0.045, 0.055, 0.06) * rockRidge * 0.18;
                float cloudShadowFactor = smoothstep(0.43, 0.74, cloudBase) * daylight * 0.16;
                farRock *= 1.0 - cloudShadowFactor * 0.72;
                midRock *= 1.0 - cloudShadowFactor;
                nearGround *= 1.0 - cloudShadowFactor * 0.85;
                color = mix(color, farRock, farMask * 0.72);
                color = mix(color, midRock, midMask * 0.88);
                color = mix(color, nearGround, nearMask * 0.98);

                // A continuous near-field conifer line gives the terrain scale,
                // depth and a recognisable forest edge instead of flat silhouettes.
                float forestBase = ridgeNear + 0.008;
                float forest = forestSilhouette(uv, forestBase, aspect);
                vec3 forestGreen = uSeason == 3.0 ? vec3(0.31, 0.12, 0.055) :
                    (uSeason == 4.0 ? vec3(0.16, 0.22, 0.29) :
                    (uSeason == 2.0 ? vec3(0.018, 0.12, 0.075) : vec3(0.055, 0.16, 0.12)));
                float forestLight = fbm(uv * vec2(120.0, 64.0));
                forestGreen *= 0.78 + forestLight * 0.32;
                color = mix(color, forestGreen, forest * smoothstep(0.18, 0.28, uv.y));

                // Atmospheric perspective softens distant terrain at the horizon.
                float haze = exp(-abs(uv.y - ridgeFar) * 18.0) * 0.30;
                color = mix(color, horizon, haze);

                // Winter snow catches light on the exposed upper ridges.
                if (uSeason == 4.0) {
                    float snowLine = ridgeFar + 0.018 + (fbm(uv * 31.0) - 0.5) * 0.035;
                    float snow = farMask * smoothstep(snowLine - 0.012, snowLine + 0.012, uv.y);
                    color = mix(color, vec3(0.78, 0.86, 0.94), snow * 0.58);
                }

                float waterY = 0.155;
                float waterMask = 1.0 - smoothstep(waterY - 0.012, waterY + 0.012, uv.y);
                float waterNoise = fbm(vec2(uv.x * 22.0 + uTime * 0.025, uv.y * 90.0));
                float wave = sin(uv.y * 260.0 + sin(uv.x * 15.0 + uTime * 0.55) * 2.4 + uTime * 1.3);
                float reflectionBand = exp(-abs(uv.x - sunPos.x) * 5.0);
                float specular = pow(max(0.0, wave * 0.5 + 0.5), 8.0) * (0.12 + waterNoise * 0.12);
                vec3 waterColor = mix(vec3(0.018, 0.045, 0.075), vec3(0.13, 0.24, 0.29), daylight);
                waterColor += vec3(0.62, 0.55, 0.43) * specular * reflectionBand;
                color = mix(color, waterColor, waterMask * 0.94);

                float stars = hash(floor(uv * vec2(170.0 * aspect, 170.0)));
                float starVisibility = smoothstep(0.992, 0.999, stars) * night * smoothstep(0.24, 0.72, uv.y);
                color += vec3(0.68, 0.78, 1.0) * starVisibility * (0.45 + 0.55 * sin(uTime * 1.2 + stars * 30.0));

                float vignette = smoothstep(0.0, 0.12, uv.y) * (1.0 - smoothstep(0.84, 1.0, uv.y));
                float alpha = clamp(0.84 + cloudAlpha * 0.08 + waterMask * 0.05, 0.0, 0.94) * vignette;
                gl_FragColor = vec4(color, alpha);
            }
        """
    }
}
