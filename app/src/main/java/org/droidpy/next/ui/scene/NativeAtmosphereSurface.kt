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

private const val FRAME_INTERVAL_MS = 125L // ~8 FPS: reduce background GPU wakeups while keeping slow ambient motion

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
    private val dreamWorldLayer = NativeDreamWorldLayer()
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
        safeLayerInit("dream world 3D") { dreamWorldLayer.onSurfaceCreated() }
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
        // A real perspective-mesh layer adds depth geometry over the atmospheric base.
        safeLayerDraw("dream world 3D") { dreamWorldLayer.draw(viewport[2], viewport[3], elapsed, cachedActiveSeason) }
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
                float a = 0.56;
                for (int i = 0; i < 2; i++) {
                    v += noise(p) * a;
                    p = p * 2.02 + vec2(13.7, 8.3);
                    a *= 0.47;
                }
                return v;
            }
            float ellipse(vec2 p, vec2 c, vec2 r) {
                return length((p - c) / r);
            }
            float arch(vec2 p, vec2 c, float w, float h) {
                vec2 q = p - c;
                float side = max(abs(q.x) - w, -q.y);
                float roof = length(vec2(q.x, max(q.y - h + w, 0.0))) - w;
                return min(side, roof);
            }
            float leafCluster(vec2 p, vec2 c, float r, float seed) {
                vec2 q = (p - c) / r;
                float n = noise(q * 5.0 + seed);
                return 1.0 - smoothstep(0.72, 1.08, length(q) + (n - 0.5) * 0.34);
            }
            void main() {
                vec2 uv = vUv;
                float aspect = uResolution.x / max(uResolution.y, 1.0);
                float hour = uSolarHour;
                float day = smoothstep(5.0, 7.8, hour) * (1.0 - smoothstep(17.0, 20.0, hour));
                float dawn = (1.0 - smoothstep(5.0, 8.0, hour)) * smoothstep(3.8, 5.8, hour);
                float dusk = smoothstep(16.2, 19.8, hour) * (1.0 - smoothstep(20.0, 22.0, hour));
                float golden = max(dawn, dusk);
                float night = 1.0 - day;

                // Dreamy-violet identity: seasonal accents change, but the purple
                // twilight palette remains recognizably the same world year-round.
                vec3 zenith = uSeason == 3.0 ? vec3(0.16,0.13,0.34) :
                              uSeason == 4.0 ? vec3(0.25,0.29,0.48) :
                              uSeason == 1.0 ? vec3(0.36,0.27,0.58) : vec3(0.22,0.23,0.49);
                vec3 horizon = uSeason == 3.0 ? vec3(0.91,0.48,0.43) :
                               uSeason == 1.0 ? vec3(0.91,0.61,0.77) :
                               uSeason == 4.0 ? vec3(0.62,0.67,0.83) : vec3(0.65,0.53,0.79);
                vec3 skyNight = vec3(0.035,0.018,0.095);
                vec3 sky = mix(skyNight, mix(horizon, zenith, pow(uv.y,0.78)), day);
                sky = mix(sky, vec3(1.0,0.48,0.36), golden * (1.0-smoothstep(0.22,0.95,uv.y)) * 0.50);

                // Broad, slow cloud forms: two inexpensive noise octaves.
                vec2 cloudUv = vec2(uv.x * 2.8 + uTime * 0.0025, uv.y * 4.7);
                float cloud = fbm(cloudUv);
                float cloudMask = smoothstep(0.54,0.77,cloud) *
                    smoothstep(0.25,0.43,uv.y) * (1.0-smoothstep(0.78,0.96,uv.y));
                vec3 cloudColor = mix(vec3(0.22,0.18,0.39), vec3(0.91,0.83,0.96), day);
                sky = mix(sky, cloudColor, cloudMask * 0.34);

                // A luminous sun/moon through the glass roof.
                float sunX = mix(0.12,0.86,clamp((hour-6.0)/12.0,0.0,1.0));
                vec2 sunPos = vec2(sunX,0.60 + max(0.0,sin((hour-6.0)*0.2618))*0.24);
                float sunD = length((uv-sunPos)*vec2(aspect,1.0));
                float glow = exp(-sunD*5.0) * max(day,golden*0.65);
                float disc = 1.0-smoothstep(0.018,0.026,sunD);
                sky += vec3(1.0,0.72,0.43)*(glow*0.20 + disc*day*0.70);

                // Greenhouse silhouette: a high arched conservatory, fine ribs and panes.
                vec2 gp = vec2((uv.x-0.50)*aspect, uv.y);
                float roofY = 0.32 + 0.47*sqrt(max(0.0,1.0-pow(clamp(gp.x/0.94,-1.0,1.0),2.0)));
                float inside = (1.0-smoothstep(0.006,0.018,abs(uv.y-roofY))) *
                               step(abs(gp.x),0.94) * step(0.29,uv.y);
                float frame = 1.0-smoothstep(0.0035,0.008,abs(uv.y-roofY));
                float ribX = 1.0-smoothstep(0.0025,0.006,abs(sin((gp.x+0.94)*8.2)));
                float glassTint = inside * (0.045 + 0.045*noise(uv*vec2(15.0,22.0)));
                sky = mix(sky, sky*vec3(0.78,0.91,0.94)+vec3(0.10,0.16,0.16), glassTint);
                sky += vec3(0.72,0.84,0.82)*frame*0.28;
                sky += vec3(0.70,0.82,0.80)*ribX*inside*0.15;

                // Far garden wall and distant ornamental trees replace the old mountain/lake scene.
                float wallTop = 0.285 + 0.018*sin(uv.x*7.0) + 0.008*sin(uv.x*19.0);
                float wallMask = 1.0-smoothstep(wallTop-0.004,wallTop+0.004,uv.y);
                vec3 wall = mix(vec3(0.12,0.13,0.20),vec3(0.67,0.47,0.34),day);
                wall = mix(wall,vec3(0.42,0.26,0.25),golden*0.48);
                float brick = step(0.92,noise(uv*vec2(42.0,26.0)));
                wall *= 0.91 + brick*0.10;
                sky = mix(sky,wall,wallMask*0.94);

                float trees = 0.0;
                trees = max(trees,leafCluster(uv,vec2(0.08,0.34),0.18,2.1));
                trees = max(trees,leafCluster(uv,vec2(0.19,0.39),0.14,4.2));
                trees = max(trees,leafCluster(uv,vec2(0.88,0.35),0.20,7.1));
                trees = max(trees,leafCluster(uv,vec2(0.76,0.39),0.15,3.7));
                vec3 foliage = uSeason == 3.0 ? vec3(0.63,0.20,0.055) :
                               uSeason == 4.0 ? vec3(0.48,0.57,0.61) :
                               uSeason == 1.0 ? vec3(0.23,0.48,0.25) : vec3(0.045,0.30,0.14);
                foliage = mix(foliage,vec3(0.025,0.045,0.075),night*0.78);
                sky = mix(sky,foliage,trees*0.94);

                // Layered flower beds with distinct seasonal colour and leaf texture.
                float bedLine = 0.205 + 0.018*sin(uv.x*5.2+0.8);
                float bedMask = 1.0-smoothstep(bedLine-0.008,bedLine+0.008,uv.y);
                float bedNoise = noise(uv*vec2(52.0,37.0));
                vec3 bed = uSeason == 3.0 ? vec3(0.48,0.16,0.055) :
                           uSeason == 4.0 ? vec3(0.36,0.43,0.48) :
                           uSeason == 1.0 ? vec3(0.14,0.38,0.19) : vec3(0.025,0.23,0.105);
                bed *= 0.72+bedNoise*0.52;
                sky = mix(sky,bed,bedMask*0.98);

                // Curving pale stone walkway, perspective seams and warm edge lights.
                float pathCenter = 0.50 + 0.055*sin((uv.y-0.08)*5.0);
                float pathWidth = 0.045 + (0.22-0.045)*pow(clamp((0.24-uv.y)/0.24,0.0,1.0),1.45);
                float path = 1.0-smoothstep(0.006,0.018,abs(uv.x-pathCenter)-pathWidth);
                vec3 stone = mix(vec3(0.17,0.18,0.23),vec3(0.78,0.68,0.55),day);
                stone = mix(stone,vec3(0.82,0.49,0.40),golden*0.30);
                float seams = step(0.94,noise(vec2(uv.x*24.0,uv.y*115.0)));
                stone *= 0.94+seams*0.08;
                sky = mix(sky,stone,path*0.94);

                // Foreground clipped planters, moss, sculpted leaves and small blossoms.
                float planter = 1.0-smoothstep(0.008,0.018,abs(uv.y-(0.075+0.014*sin(uv.x*9.0))));
                float planterFill = 1.0-smoothstep(0.01,0.02,uv.y-0.11);
                vec3 ground = mix(vec3(0.018,0.035,0.035),vec3(0.10,0.23,0.11),day);
                ground *= 0.76+noise(uv*vec2(110.0,75.0))*0.48;
                sky = mix(sky,ground,planterFill*0.78);

                float blossoms = 0.0;
                for (int i=0;i<7;i++) {
                    float fi=float(i);
                    vec2 c=vec2(0.08+fi*0.14,0.16+0.025*sin(fi*2.1));
                    float d=length((uv-c)*vec2(aspect,1.0));
                    blossoms=max(blossoms,1.0-smoothstep(0.010,0.021,d));
                }
                vec3 bloom = uSeason == 3.0 ? vec3(1.0,0.34,0.06) :
                             uSeason == 4.0 ? vec3(0.88,0.94,1.0) :
                             uSeason == 1.0 ? vec3(1.0,0.57,0.78) : vec3(1.0,0.72,0.30);
                sky += bloom*blossoms*0.72;

                // Soft foreground branch silhouettes frame the glasshouse.
                float branchL = 1.0 - smoothstep(0.002, 0.014, abs(uv.y - (0.72 - 0.34*uv.x + 0.025*sin(uv.x*11.0))));
                float branchR = 1.0 - smoothstep(0.002, 0.014, abs(uv.y - (0.70 + 0.29*(uv.x-1.0) + 0.02*sin(uv.x*12.0))));
                float canopy = max(branchL,branchR)*step(0.55,uv.y);
                sky = mix(sky,foliage*0.78,canopy*0.72);

                // Fine glass reflections and natural vignette keep the scene dimensional.
                float reflection = exp(-pow((uv.x-0.23)*7.0,2.0))*smoothstep(0.25,0.75,uv.y);
                sky += vec3(0.65,0.82,0.88)*reflection*inside*0.12;
                float vignette = smoothstep(0.02,0.62,length((uv-0.5)*vec2(0.78,0.72)));
                sky *= 1.0-vignette*0.17;

                gl_FragColor = vec4(sky,1.0);
            }
        """
    }
}
