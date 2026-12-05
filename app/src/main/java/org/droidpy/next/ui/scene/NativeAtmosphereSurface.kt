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
fun NativeAtmosphereSurface(season: Int, modifier: Modifier = Modifier, isVisible: Boolean = true) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSeason = rememberUpdatedState(season)
    val renderer = remember { AtmosphereRenderer(season) }
    val viewState = remember { mutableStateOf<GLSurfaceView?>(null) }
    // The backdrop is ambience, not a game renderer: keep its update cadence
    // deliberately low so Compose, the editor and Android retain GPU headroom.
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
            it.visibility = if (isVisible) android.view.View.VISIBLE else android.view.View.INVISIBLE
            it.queueEvent { renderer.setSeason(requested) }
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
        fun startRendering() {
            if (!isVisible || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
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
        if (isVisible && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startRendering()
        } else {
            stopRendering()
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

private const val FRAME_INTERVAL_MS = 83L // ~12 FPS: subtle ambience with extra GPU headroom for the editor and terminal

private class AtmosphereRenderer(initialSeason: Int) : GLSurfaceView.Renderer {
    @Volatile private var season = initialSeason.coerceIn(0, 4)
    private var program = 0
    private var resolutionHandle = 0
    private var timeHandle = 0
    private var seasonHandle = 0
    private var solarHourHandle = 0
    private var positionHandle = -1
    private var startedAt = 0L
    private var lastClockSecond = -1L
    private var cachedSolarHour = 12f
    private var cachedActiveSeason = initialSeason.coerceIn(0, 4)
    // Keep the existing native 3D-style foreground/weather layers alive. They
    // were accidentally detached from the renderer, leaving only the flat sky pass.
    private val sakuraLayer = NativeSakuraPetalLayer()
    private val mapleLayer = NativeMapleLeafLayer()
    private val weatherLayer = NativeWeatherLayer()
    private val waterLayer = NativeWaterLayer()
    private val mistLayer = NativeMistLayer()
    private val nightSkyLayer = NativeNightSkyLayer()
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
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        val data = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        vertices = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(data); position(0) }
        startedAt = System.nanoTime()
        safeLayerInit("sakura") { sakuraLayer.onSurfaceCreated() }
        safeLayerInit("maple") { mapleLayer.onSurfaceCreated() }
        safeLayerInit("weather") { weatherLayer.onSurfaceCreated() }
        safeLayerInit("water") { waterLayer.onSurfaceCreated() }
        safeLayerInit("mist") { mistLayer.onSurfaceCreated() }
        safeLayerInit("night sky") { nightSkyLayer.onSurfaceCreated() }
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
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 8, vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(positionHandle)

        // Render low-count foreground elements after the atmospheric landscape.
        // At the low ambient frame rate these add depth without a second renderer.
        val elapsed = (System.nanoTime() - startedAt) / 1_000_000_000f
        val aspect = viewport[2].toFloat() / maxOf(viewport[3], 1).toFloat()
        safeLayerDraw("water") { waterLayer.draw(elapsed, aspect, cachedActiveSeason) }
        safeLayerDraw("mist") { mistLayer.draw(elapsed, aspect, cachedActiveSeason) }
        safeLayerDraw("sakura") { sakuraLayer.draw(elapsed, cachedActiveSeason, aspect) }
        safeLayerDraw("maple") { mapleLayer.draw(elapsed, cachedActiveSeason, aspect) }
        safeLayerDraw("weather") { weatherLayer.draw(elapsed, cachedActiveSeason, aspect) }
        safeLayerDraw("night sky") { nightSkyLayer.draw(elapsed, cachedSolarHour, aspect) }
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
                p = fract(p * vec2(127.1, 311.7));
                p += dot(p, p + 34.7);
                return fract(p.x * p.y);
            }
            float noise(vec2 p) {
                vec2 i = floor(p), f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }
            float fbm(vec2 p) {
                float v = 0.0;
                float a = 0.55;
                for (int i = 0; i < 2; i++) {
                    v += noise(p) * a;
                    p = p * 2.03 + vec2(17.1, 9.2);
                    a *= 0.48;
                }
                return v;
            }
            float mountain(float x, float scale, float seed) {
                float broad = noise(vec2(x * scale + seed, seed * 2.7));
                float detail = noise(vec2(x * scale * 3.2 + seed * 7.0, seed));
                return broad * 0.075 + detail * 0.018;
            }
            float canopy(vec2 p, vec2 center, float radius, float seed) {
                vec2 q = (p - center) / radius;
                float n = noise(q * 3.8 + seed);
                float d = length(q) + (n - 0.5) * 0.30;
                return 1.0 - smoothstep(0.78, 1.08, d);
            }
            void main() {
                vec2 uv = vUv;
                float aspect = uResolution.x / max(uResolution.y, 1.0);
                float hour = uSolarHour;
                float day = smoothstep(5.0, 8.0, hour) * (1.0 - smoothstep(17.0, 20.5, hour));
                float dawn = (1.0 - smoothstep(5.0, 8.0, hour)) * smoothstep(3.5, 5.5, hour);
                float dusk = smoothstep(16.5, 20.5, hour) * (1.0 - smoothstep(20.5, 22.0, hour));
                float warm = max(dawn, dusk);
                float night = 1.0 - day;

                // Saturated seasonal palette: preserve distinct natural hues instead
                // of washing every season into the same grey-blue atmosphere.
                vec3 springZenith = vec3(0.30, 0.58, 0.82);
                vec3 summerZenith = vec3(0.12, 0.48, 0.78);
                vec3 autumnZenith = vec3(0.36, 0.43, 0.72);
                vec3 winterZenith = vec3(0.34, 0.48, 0.72);
                vec3 seasonZenith = summerZenith;
                if (uSeason == 1.0) seasonZenith = springZenith;
                if (uSeason == 3.0) seasonZenith = autumnZenith;
                if (uSeason == 4.0) seasonZenith = winterZenith;
                vec3 nightZenith = uSeason == 3.0 ? vec3(0.10, 0.055, 0.19) :
                                   uSeason == 1.0 ? vec3(0.075, 0.055, 0.18) :
                                   vec3(0.018, 0.045, 0.13);
                vec3 zenith = mix(nightZenith, seasonZenith, day);
                vec3 dayHorizon = uSeason == 1.0 ? vec3(0.98, 0.72, 0.79) :
                                  uSeason == 3.0 ? vec3(1.0, 0.61, 0.34) :
                                  uSeason == 4.0 ? vec3(0.73, 0.86, 0.98) :
                                  vec3(0.62, 0.84, 0.98);
                vec3 horizon = mix(vec3(0.12, 0.10, 0.25), dayHorizon, day);
                vec3 sunset = uSeason == 3.0 ? vec3(1.0, 0.30, 0.12) :
                              uSeason == 1.0 ? vec3(1.0, 0.48, 0.68) :
                              vec3(1.0, 0.53, 0.30);
                vec3 sky = mix(horizon, zenith, pow(uv.y, 0.78));
                sky = mix(sky, sunset, warm * (1.0 - smoothstep(0.22, 0.92, uv.y)) * 0.78);

                // Volumetric-looking cloud banks with soft lit edges and shadows.
                vec2 cloudP = vec2(uv.x * 2.6 + uTime * 0.003, uv.y * 5.5);
                float cloudA = noise(cloudP);
                float cloudB = noise(cloudP * 1.9 + vec2(4.2, 8.1));
                float cloudShape = smoothstep(0.49, 0.72, cloudA + (cloudB - 0.5) * 0.18);
                float cloudBand = smoothstep(0.34, 0.52, uv.y) * (1.0 - smoothstep(0.80, 0.96, uv.y));
                float cloudAlpha = cloudShape * cloudBand * 0.46;
                vec3 cloudShade = mix(vec3(0.10, 0.13, 0.20), vec3(0.43, 0.49, 0.52), day);
                vec3 cloudLit = mix(vec3(0.39, 0.43, 0.56), vec3(0.98, 0.96, 0.88), day);
                vec3 clouds = mix(cloudShade, cloudLit, smoothstep(0.48, 0.70, cloudB));
                sky = mix(sky, clouds, cloudAlpha);

                // Low sun / moon light, naturally reflected along the water axis.
                float sunX = mix(0.12, 0.88, clamp((hour - 6.0) / 12.0, 0.0, 1.0));
                vec2 sunPos = vec2(sunX, 0.37 + max(0.0, sin((hour - 6.0) * 0.2618)) * 0.34);
                float sunDist = length((uv - sunPos) * vec2(aspect, 1.0));
                float sunGlow = exp(-sunDist * 6.0) * max(day, warm * 0.55);
                float sunDisc = 1.0 - smoothstep(0.014, 0.021, sunDist);
                sky += vec3(1.0, 0.73, 0.48) * (sunGlow * 0.23 + sunDisc * day * 0.72);

                // Far mountain range: softened by atmospheric perspective.
                float farLine = 0.405 + mountain(uv.x, 3.8, 2.1)
                    + 0.022 * sin(uv.x * 8.0 + 0.7);
                float farMask = 1.0 - smoothstep(farLine - 0.004, farLine + 0.004, uv.y);
                float farGrain = noise(vec2(uv.x * 18.0, uv.y * 28.0));
                vec3 farRock = mix(vec3(0.075, 0.10, 0.16), vec3(0.37, 0.43, 0.44), day);
                farRock = mix(farRock, vec3(0.48, 0.31, 0.29), warm * 0.35);
                farRock *= 0.82 + farGrain * 0.34;

                // Mid hills create a second, darker depth plane and a valley opening.
                float midLine = 0.315 + mountain(uv.x + 0.17, 6.4, 5.7)
                    + 0.018 * sin(uv.x * 13.0 + 2.4);
                float valley = (uv.x - 0.50) * 4.2;
                midLine -= 0.055 * exp(-(valley * valley));
                float midMask = 1.0 - smoothstep(midLine - 0.004, midLine + 0.004, uv.y);
                float midTexture = noise(uv * vec2(42.0, 31.0));
                vec3 midGreen = mix(vec3(0.018, 0.075, 0.065), vec3(0.10, 0.34, 0.17), day);
                vec3 springHill = mix(vec3(0.10, 0.12, 0.19), vec3(0.25, 0.43, 0.22), day);
                vec3 autumnHill = mix(vec3(0.16, 0.055, 0.055), vec3(0.66, 0.25, 0.075), day);
                vec3 winterHill = mix(vec3(0.12, 0.17, 0.27), vec3(0.48, 0.59, 0.68), day);
                if (uSeason == 1.0) midGreen = springHill;
                if (uSeason == 3.0) midGreen = autumnHill;
                if (uSeason == 4.0) midGreen = winterHill;
                midGreen *= 0.82 + midTexture * 0.48;

                vec3 color = sky;
                color = mix(color, farRock, farMask * 0.92);
                color = mix(color, midGreen, midMask * 0.98);

                // Water occupies the valley floor. Fine perspective bands converge
                // toward the horizon; moving highlights give it a glassy 3D surface.
                float waterline = 0.205;
                float waterMask = 1.0 - smoothstep(waterline - 0.006, waterline + 0.006, uv.y);
                float depth = clamp((waterline - uv.y) / waterline, 0.0, 1.0);
                float rippleNoise = noise(vec2(uv.x * 28.0 + uTime * 0.018, uv.y * 115.0));
                float ripplePhase = uv.y * 210.0 + sin(uv.x * 19.0 + uTime * 0.38) * 2.2 + uTime * 0.75;
                float ripple = pow(max(0.0, sin(ripplePhase) * 0.5 + 0.5), 13.0);
                float reflection = exp(-abs(uv.x - sunPos.x) * (3.0 + depth * 12.0));
                float reflectionStreak = ripple * reflection * (0.10 + rippleNoise * 0.18) * day;
                vec3 lakeDay = uSeason == 1.0 ? vec3(0.10, 0.42, 0.52) :
                               uSeason == 3.0 ? vec3(0.40, 0.18, 0.16) :
                               uSeason == 4.0 ? vec3(0.28, 0.48, 0.66) :
                               vec3(0.035, 0.34, 0.48);
                vec3 lake = mix(vec3(0.018, 0.025, 0.095), lakeDay, day);
                lake = mix(lake, midGreen * 0.72, 0.22 + rippleNoise * 0.12);
                lake += (uSeason == 3.0 ? vec3(1.0, 0.36, 0.12) : vec3(1.0, 0.72, 0.42)) * reflectionStreak;
                lake += vec3(0.12, 0.36, 0.52) * ripple * 0.12;
                color = mix(color, lake, waterMask * 0.97);

                // Near bank, moss and stones frame the lake without a flat horizon.
                float bankLine = 0.105 + 0.018 * sin(uv.x * 7.0 + 0.8)
                    + 0.012 * noise(uv * vec2(22.0, 9.0));
                float bankMask = 1.0 - smoothstep(bankLine - 0.005, bankLine + 0.005, uv.y);
                vec3 bank = mix(vec3(0.010, 0.025, 0.025), vec3(0.035, 0.105, 0.060), day);
                float groundGrain = noise(uv * vec2(95.0, 68.0));
                bank *= 0.65 + groundGrain * 0.65;
                color = mix(color, bank, bankMask);

                // Close branches and clustered leaves establish foreground depth.
                float leaves = 0.0;
                leaves = max(leaves, canopy(uv, vec2(0.03, 0.89), 0.25, 1.2));
                leaves = max(leaves, canopy(uv, vec2(0.18, 0.96), 0.22, 3.7));
                leaves = max(leaves, canopy(uv, vec2(0.96, 0.87), 0.29, 6.1));
                leaves = max(leaves, canopy(uv, vec2(0.83, 0.98), 0.24, 8.4));
                float foliageNoise = noise(uv * vec2(125.0, 98.0));
                vec3 foliage = mix(vec3(0.012, 0.055, 0.035), vec3(0.075, 0.34, 0.12), day);
                if (uSeason == 1.0) foliage = mix(vec3(0.13, 0.045, 0.12), vec3(0.82, 0.28, 0.48), day * 0.72);
                if (uSeason == 3.0) foliage = mix(vec3(0.19, 0.035, 0.025), vec3(0.92, 0.25, 0.045), day * 0.82);
                if (uSeason == 4.0) foliage = mix(vec3(0.12, 0.19, 0.31), vec3(0.62, 0.75, 0.86), day * 0.70);
                foliage *= 0.68 + foliageNoise * 0.68;
                color = mix(color, foliage, leaves * 0.96);

                // Soft atmospheric veil separates foreground from distant ridges.
                float haze = exp(-abs(uv.y - 0.39) * 23.0) * 0.24;
                color = mix(color, horizon, haze * (1.0 - midMask));

                // Night sky and moonlit water retain detail instead of becoming black.
                float stars = hash(floor(uv * vec2(190.0 * aspect, 190.0)));
                float starMask = smoothstep(0.993, 0.999, stars) * night *
                    smoothstep(0.48, 0.76, uv.y);
                color += vec3(0.66, 0.76, 1.0) * starMask * (0.55 + 0.45 * sin(uTime + stars * 40.0));
                float moon = exp(-length((uv - vec2(0.78, 0.76)) * vec2(aspect, 1.0)) * 90.0) * night;
                color += vec3(0.48, 0.59, 0.82) * moon * 0.55;

                // Gentle optical falloff; alpha remains translucent for the native
                // paper-on-glass workspace and never paints over the editor controls.
                float vignette = smoothstep(0.0, 0.10, uv.y) * (1.0 - smoothstep(0.88, 1.0, uv.y));
                float alpha = clamp(0.88 + cloudAlpha * 0.06 + waterMask * 0.04, 0.0, 0.96) * vignette;
                gl_FragColor = vec4(color, alpha);
            }
        """
    }
}
