package org.droidpy.next.ui.scene

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.floor

/**
 * Small, genuine perspective 3D foreground for the dreamy seasonal backdrop.
 *
 * Geometry is built once and uploaded as one interleaved buffer. The scene uses
 * a fixed camera, baked vertex colours and one inexpensive directional light;
 * only the foliage sway uniform changes per frame. It intentionally stays
 * behind Compose workspace controls and does not create or tint UI surfaces.
 */
internal class NativeDreamWorldLayer {
    private data class Vertex(val x: Float, val y: Float, val z: Float,
                              val r: Float, val g: Float, val b: Float, val wind: Float)
    private val vertices = ArrayList<Vertex>(18000)
    private var vertexCount = 0
    private lateinit var buffer: FloatBuffer
    private var program = 0
    private var position = -1
    private var color = -1
    private var wind = -1
    private var timeHandle = -1
    private var seasonHandle = -1
    private var mvpHandle = -1
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val mvp = FloatArray(16)

    fun onSurfaceCreated() {
        buildWorld()
        vertexCount = vertices.size
        val data = FloatArray(vertexCount * STRIDE)
        var p = 0
        vertices.forEach {
            data[p++] = it.x; data[p++] = it.y; data[p++] = it.z
            data[p++] = it.r; data[p++] = it.g; data[p++] = it.b; data[p++] = it.wind
        }
        buffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(data); position(0) }
        // The interleaved GPU buffer is now authoritative; release the large
        // temporary object graph so the backdrop keeps a small CPU footprint.
        vertices.clear()
        vertices.trimToSize()
        val vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES20.glDeleteShader(vs)
            if (fs != 0) GLES20.glDeleteShader(fs)
            return
        }
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs); GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        GLES20.glDeleteShader(vs); GLES20.glDeleteShader(fs)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyDream3D", "3D scene link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program); program = 0; return
        }
        position = GLES20.glGetAttribLocation(program, "aPosition")
        color = GLES20.glGetAttribLocation(program, "aColor")
        wind = GLES20.glGetAttribLocation(program, "aWind")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
        seasonHandle = GLES20.glGetUniformLocation(program, "uSeason")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
    }

    fun draw(width: Int, height: Int, elapsed: Float, season: Int) {
        if (program == 0 || width <= 0 || height <= 0) return
        val aspect = width.toFloat() / height.toFloat()
        Matrix.setIdentityM(projection, 0)
        Matrix.perspectiveM(projection, 0, 43f, aspect, 0.1f, 80f)
        Matrix.setLookAtM(view, 0, 0f, 4.2f, 13.5f, 0f, 1.1f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, projection, 0, view, 0)
        // The full-screen atmosphere pass runs first. Start a fresh depth pass
        // so its screen-space quad cannot occlude every perspective 3D vertex.
        GLES20.glDepthMask(true)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniform1f(timeHandle, elapsed)
        GLES20.glUniform1f(seasonHandle, season.coerceIn(1, 4).toFloat())
        val strideBytes = STRIDE * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)
        buffer.position(3)
        GLES20.glEnableVertexAttribArray(color)
        GLES20.glVertexAttribPointer(color, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)
        buffer.position(6)
        GLES20.glEnableVertexAttribArray(wind)
        GLES20.glVertexAttribPointer(wind, 1, GLES20.GL_FLOAT, false, strideBytes, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(color)
        GLES20.glDisableVertexAttribArray(wind)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun buildWorld() {
        // Water, shoreline and terrain form a continuous natural landscape.
        waterSurface(-8f, 8f, -3.2f, 4.5f, 0.12f)
        quad(-8f, 8f, -3.5f, -3.0f, 0.18f, 0.24f, 0.20f, 0.34f, 0f)
        // Layered terrain uses a dense height field and restrained natural lighting.
        mountainRange(0f, 0.12f, -7.0f, 15.5f, 3.45f, 2.5f, 1.7f, 0.22f, 0.19f, 0.39f)
        mountainRange(-0.3f, 0.10f, -4.6f, 12.8f, 2.25f, 1.8f, 4.1f, 0.16f, 0.15f, 0.31f)
        // Soft, rolling banks blend the mountains into the water.
        hill(-7f, -1.5f, -1.8f, 4.4f, 1.8f, 0.19f, 0.24f, 0.29f)
        hill(6.4f, -1.3f, -1.2f, 4.0f, 1.6f, 0.22f, 0.25f, 0.31f)
        // Organic tree canopies frame the view without covering its centre.
        tree(-5.1f, -0.3f, 0.2f, 2.7f, 0.68f)
        tree(5.0f, -0.4f, -0.2f, 2.4f, 0.54f)
        // Smaller trees recede naturally along the shoreline.
        tree(-6.4f, -0.55f, -1.7f, 1.45f, 0.34f)
        tree(-4.0f, -0.48f, -2.2f, 1.20f, 0.29f)
        tree(-2.2f, -0.58f, -1.9f, 1.05f, 0.25f)
        tree(1.9f, -0.56f, -2.1f, 1.12f, 0.27f)
        tree(4.0f, -0.50f, -2.3f, 1.28f, 0.30f)
        tree(6.3f, -0.54f, -1.6f, 1.50f, 0.35f)
        // Sparse natural shrubs add depth; wind is applied only to foliage vertices.
        shrub(-3.7f, -0.2f, 1.1f, 0.48f)
        shrub(3.6f, -0.1f, 1.3f, 0.52f)
    }

    private fun waterSurface(x0: Float, x1: Float, z0: Float, z1: Float, baseY: Float) {
        // A denser static mesh keeps the lake calm and dimensional without
        // requiring a per-pixel water shader.
        val columns = 48
        val rows = 22
        val dx = (x1 - x0) / columns
        val dz = (z1 - z0) / rows
        fun point(ix: Int, iz: Int): FloatArray {
            val x = x0 + ix * dx
            val z = z0 + iz * dz
            val wave = sin(ix * 0.31f + iz * 0.18f) * 0.006f +
                cos(ix * 0.11f - iz * 0.27f) * 0.004f
            return floatArrayOf(x, baseY + wave, z)
        }
        for (ix in 0 until columns) {
            for (iz in 0 until rows) {
                val a = point(ix, iz)
                val b = point(ix + 1, iz)
                val d = point(ix, iz + 1)
                val e = point(ix + 1, iz + 1)
                val band = iz.toFloat() / rows
                val glint = (0.5f + 0.5f * sin(ix * 0.47f + iz * 0.29f)).coerceIn(0f, 1f)
                val r = 0.075f + band * 0.035f + glint * 0.010f
                val g = 0.105f + band * 0.045f + glint * 0.018f
                val blue = 0.20f + band * 0.08f + glint * 0.028f
                tri(a[0],a[1],a[2], b[0],b[1],b[2], e[0],e[1],e[2],
                    r, g, blue, 0f)
                tri(a[0],a[1],a[2], e[0],e[1],e[2], d[0],d[1],d[2],
                    r * 0.90f, g * 0.94f, blue * 1.04f, 0f)
            }
        }
    }

    private fun tree(x: Float, y: Float, z: Float, h: Float, radius: Float) {
        // Branch structure remains visible beneath an irregular canopy.
        taperedBranch(x, y, z, x, y + h * 0.76f, z,
            radius * 0.12f, radius * 0.045f, 0.25f, 0.17f, 0.15f)
        taperedBranch(x, y + h * 0.31f, z, x - radius * 0.78f, y + h * 0.66f, z + radius * 0.18f,
            radius * 0.060f, radius * 0.018f, 0.27f, 0.18f, 0.15f)
        taperedBranch(x, y + h * 0.40f, z, x + radius * 0.76f, y + h * 0.68f, z - radius * 0.16f,
            radius * 0.055f, radius * 0.018f, 0.27f, 0.18f, 0.15f)
        taperedBranch(x, y + h * 0.48f, z, x + radius * 0.12f, y + h * 0.82f, z + radius * 0.68f,
            radius * 0.043f, radius * 0.014f, 0.29f, 0.19f, 0.16f)
        taperedBranch(x, y + h * 0.46f, z, x - radius * 0.18f, y + h * 0.77f, z - radius * 0.62f,
            radius * 0.040f, radius * 0.013f, 0.29f, 0.19f, 0.16f)

        val crownY = y + h * 0.69f
        // Dark, subdued inner foliage provides depth; visible leaf blades define
        // the silhouette so the tree no longer reads as a stack of smooth balls.
        sphere(x, crownY, z, radius * 0.88f, h * 0.25f, radius * 0.72f,
            0.13f, 0.25f, 0.19f, 0.48f)
        sphere(x - radius * 0.48f, crownY - h * 0.035f, z + radius * 0.10f,
            radius * 0.52f, h * 0.18f, radius * 0.50f,
            0.16f, 0.29f, 0.21f, 0.44f)
        sphere(x + radius * 0.45f, crownY + h * 0.025f, z - radius * 0.12f,
            radius * 0.54f, h * 0.19f, radius * 0.49f,
            0.15f, 0.27f, 0.20f, 0.44f)

        // Individual broadleaf blades are distributed over the crown with
        // deterministic natural variation: no repeated rows or round clumps.
        for (i in 0 until 42) {
            val a = leafRandom(i, 1.7f + x * 0.31f) * 6.2831853f
            val vertical = (leafRandom(i, 4.9f + z * 0.23f) * 2f - 1f)
            val radial = 0.42f + leafRandom(i, 8.3f + h) * 0.66f
            val px = cos(a) * radius * radial
            val pz = sin(a) * radius * radial * 0.78f
            val py = crownY + vertical * h * 0.235f
            val length = radius * (0.25f + leafRandom(i, 12.1f + x) * 0.19f)
            val width = length * (0.24f + leafRandom(i, 16.3f + z) * 0.12f)
            val yaw = a + (leafRandom(i, 20.7f + h) - 0.5f) * 1.65f
            val lift = (leafRandom(i, 24.1f + x) - 0.5f) * 0.72f
            val tone = leafRandom(i, 28.9f + z)
            val red = 0.13f + tone * 0.075f
            val green = 0.29f + tone * 0.13f
            val blue = 0.19f + tone * 0.065f
            leafBlade(x + px, py, z + pz, length, width, yaw, lift, red, green, blue)
        }
    }

    private fun leafRandom(index: Int, salt: Float): Float {
        val value = sin(index * 127.1f + salt * 311.7f) * 43758.5453f
        return value - floor(value.toDouble()).toFloat()
    }

    private fun leafBlade(
        cx: Float, cy: Float, cz: Float,
        length: Float, width: Float, yaw: Float, lift: Float,
        r: Float, g: Float, b: Float
    ) {
        val dx = cos(yaw)
        val dz = sin(yaw)
        val px = -dz
        val pz = dx
        val base = floatArrayOf(cx - dx * length * 0.50f, cy, cz - dz * length * 0.50f)
        val tip = floatArrayOf(cx + dx * length * 0.50f, cy + lift * length, cz + dz * length * 0.50f)
        val left = floatArrayOf(cx - dx * length * 0.12f + px * width,
            cy + lift * length * 0.28f + length * 0.035f, cz - dz * length * 0.12f + pz * width)
        val right = floatArrayOf(cx - dx * length * 0.12f - px * width,
            cy + lift * length * 0.28f + length * 0.035f, cz - dz * length * 0.12f - pz * width)
        val ridge = floatArrayOf(cx + dx * length * 0.10f,
            cy + lift * length * 0.48f + length * 0.075f, cz + dz * length * 0.10f)
        tri(base[0],base[1],base[2], left[0],left[1],left[2], ridge[0],ridge[1],ridge[2],
            r * 0.88f,g * 0.90f,b * 0.88f,0.84f)
        tri(left[0],left[1],left[2], tip[0],tip[1],tip[2], ridge[0],ridge[1],ridge[2],
            r * 1.08f,g * 1.07f,b * 1.04f,0.84f)
        tri(tip[0],tip[1],tip[2], right[0],right[1],right[2], ridge[0],ridge[1],ridge[2],
            r * 0.94f,g * 0.98f,b * 0.92f,0.84f)
        tri(right[0],right[1],right[2], base[0],base[1],base[2], ridge[0],ridge[1],ridge[2],
            r * 0.82f,g * 0.87f,b * 0.82f,0.84f)
    }

    private fun shrub(x: Float, y: Float, z: Float, r: Float) {
        sphere(x, y + r * 0.48f, z, r, r * 0.68f, r * 0.78f,
            0.25f, 0.36f, 0.30f, 0.48f)
        sphere(x + r * 0.48f, y + r * 0.37f, z + r * 0.12f,
            r * 0.70f, r * 0.54f, r * 0.58f,
            0.31f, 0.40f, 0.33f, 0.48f)
    }

    private fun hill(x: Float, y: Float, z: Float, w: Float, h: Float, r: Float, g: Float, b: Float) {
        // Rounded terrain banks with a softly irregular silhouette.
        sphere(x, y + h * 0.30f, z, w * 0.52f, h * 0.72f, w * 0.34f,
            r, g, b, 0f)
    }

    private fun mountainRange(
        centerX: Float, baseY: Float, baseZ: Float,
        width: Float, height: Float, depth: Float, seed: Float,
        red: Float, green: Float, blue: Float
    ) {
        val xSteps = 96
        val zSteps = 24
        val dx = width / xSteps
        val dz = depth / zSteps
        fun point(ix: Int, iz: Int): FloatArray {
            val x = centerX - width * 0.5f + ix * dx
            val z = baseZ - depth * 0.5f + iz * dz
            val u = ix.toFloat() / xSteps
            val envelope = (0.22f + 0.78f * sin(Math.PI.toFloat() * u).coerceAtLeast(0f))
            val p1 = exp(-((u - (0.19f + 0.035f * sin(seed))) / 0.105f).let { it * it } * 0.5f)
            val p2 = exp(-((u - (0.48f + 0.045f * cos(seed * 1.7f))) / 0.16f).let { it * it } * 0.5f)
            val p3 = exp(-((u - (0.79f + 0.03f * sin(seed * 2.1f))) / 0.12f).let { it * it } * 0.5f)
            val ridge = max(p1, max(p2 * 0.92f, p3 * 0.84f))
            val rough = 0.78f +
                0.10f * sin(x * 2.7f + seed) +
                0.065f * sin(x * 6.1f - z * 1.9f + seed * 2f) +
                0.035f * cos(x * 12.7f + z * 4.3f)
            val depthT = iz.toFloat() / zSteps
            // Peaks swell through real depth instead of forming a flat vertical wall.
            val depthProfile = 0.48f + 0.52f * sin(depthT * Math.PI.toFloat()).coerceAtLeast(0f)
            val erosion = 0.92f + 0.08f * sin(z * 2.3f + x * 0.71f + seed * 3f)
            return floatArrayOf(x, baseY + height * envelope * ridge * rough * depthProfile * erosion, z)
        }
        fun smoothShade(ix: Int, iz: Int): Float {
            val left = point((ix - 1).coerceAtLeast(0), iz)
            val right = point((ix + 1).coerceAtMost(xSteps), iz)
            val near = point(ix, (iz - 1).coerceAtLeast(0))
            val far = point(ix, (iz + 1).coerceAtMost(zSteps))
            val spanX = ((right[0] - left[0]).coerceAtLeast(0.0001f))
            val spanZ = ((far[2] - near[2]).coerceAtLeast(0.0001f))
            val slopeX = (right[1] - left[1]) / spanX
            val slopeZ = (far[1] - near[1]) / spanZ
            var nx = -slopeX
            var ny = 1f
            var nz = -slopeZ
            val length = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            nx /= length; ny /= length; nz /= length
            val diffuse = (nx * -0.48f + ny * 0.78f + nz * 0.40f).coerceAtLeast(0f)
            val broadShade = 0.66f + diffuse * 0.34f
            val softVariation = 0.012f * sin(ix * 0.13f + iz * 0.09f + seed)
            return (broadShade + softVariation).coerceIn(0.62f, 1.02f)
        }
        fun colorAt(ix: Int, iz: Int): FloatArray {
            val shade = smoothShade(ix, iz)
            val depthTint = 0.965f + 0.035f * sin(iz.toFloat() / zSteps * Math.PI.toFloat())
            return floatArrayOf(red * shade, green * shade, blue * shade * depthTint)
        }
        for (ix in 0 until xSteps) {
            for (iz in 0 until zSteps) {
                val a = point(ix, iz)
                val b = point(ix + 1, iz)
                val d = point(ix, iz + 1)
                val e = point(ix + 1, iz + 1)
                val ca = colorAt(ix, iz)
                val cb = colorAt(ix + 1, iz)
                val cd = colorAt(ix, iz + 1)
                val ce = colorAt(ix + 1, iz + 1)
                triColored(a, ca, b, cb, e, ce, 0f)
                triColored(a, ca, e, ce, d, cd, 0f)
            }
        }
    }

    private fun taperedBranch(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        radius0: Float, radius1: Float,
        r: Float, g: Float, b: Float
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0
        val length = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.0001f)
        val ux = dx / length
        val uy = dy / length
        val uz = dz / length
        val refX = if (kotlin.math.abs(uy) < 0.92f) 0f else 1f
        val refY = if (kotlin.math.abs(uy) < 0.92f) 1f else 0f
        var vx = uy * 0f - uz * refY
        var vy = uz * refX - ux * 0f
        var vz = ux * refY - uy * refX
        val vLength = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(0.0001f)
        vx /= vLength; vy /= vLength; vz /= vLength
        val wx = uy * vz - uz * vy
        val wy = uz * vx - ux * vz
        val wz = ux * vy - uy * vx
        val sides = 9
        for (i in 0 until sides) {
            val a = i * 6.2831853f / sides
            val n = (i + 1) * 6.2831853f / sides
            val c0 = cos(a); val s0 = sin(a)
            val c1 = cos(n); val s1 = sin(n)
            val ax = x0 + (vx * c0 + wx * s0) * radius0
            val ay = y0 + (vy * c0 + wy * s0) * radius0
            val az = z0 + (vz * c0 + wz * s0) * radius0
            val bx = x0 + (vx * c1 + wx * s1) * radius0
            val by = y0 + (vy * c1 + wy * s1) * radius0
            val bz = z0 + (vz * c1 + wz * s1) * radius0
            val cx = x1 + (vx * c0 + wx * s0) * radius1
            val cy = y1 + (vy * c0 + wy * s0) * radius1
            val cz = z1 + (vz * c0 + wz * s0) * radius1
            val ex = x1 + (vx * c1 + wx * s1) * radius1
            val ey = y1 + (vy * c1 + wy * s1) * radius1
            val ez = z1 + (vz * c1 + wz * s1) * radius1
            val shade = 0.90f + 0.10f * c0
            tri(ax,ay,az,bx,by,bz,ex,ey,ez,r*shade,g*shade,b*shade,0f)
            tri(ax,ay,az,ex,ey,ez,cx,cy,cz,r*shade,g*shade,b*shade,0f)
        }
    }

    private fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float,
                       r: Float, g: Float, b: Float, windAmount: Float) {
        val rings = 10
        val slices = 18
        fun point(p: Float, a: Float): FloatArray {
            val organic = 1f + 0.035f * sin(a * 3f + cx * 0.7f) * cos(p * 4f + cz)
            val cp = cos(p)
            return floatArrayOf(
                cx + cp * cos(a) * rx * organic,
                cy + sin(p) * ry * (1f + 0.018f * sin(a * 2f + cz)),
                cz + cp * sin(a) * rz * organic
            )
        }
        for (v in 0 until rings) {
            val p0 = -1.42f + v * 2.84f / rings
            val p1 = -1.42f + (v + 1) * 2.84f / rings
            for (u in 0 until slices) {
                val a0 = u * 6.2831853f / slices
                val a1 = (u + 1) * 6.2831853f / slices
                val q00 = point(p0, a0)
                val q10 = point(p0, a1)
                val q01 = point(p1, a0)
                val q11 = point(p1, a1)
                fun shade(p: Float, a: Float): Float {
                    val nx = cos(p) * cos(a) / rx.coerceAtLeast(0.001f)
                    val ny = sin(p) / ry.coerceAtLeast(0.001f)
                    val nz = cos(p) * sin(a) / rz.coerceAtLeast(0.001f)
                    val length = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                    val diffuse = ((nx / length) * -0.48f + (ny / length) * 0.78f +
                        (nz / length) * 0.40f).coerceAtLeast(0f)
                    return 0.68f + diffuse * 0.32f
                }
                val c00 = shade(p0, a0)
                val c10 = shade(p0, a1)
                val c01 = shade(p1, a0)
                val c11 = shade(p1, a1)
                triColored(q00, floatArrayOf(r*c00,g*c00,b*c00),
                    q10, floatArrayOf(r*c10,g*c10,b*c10),
                    q01, floatArrayOf(r*c01,g*c01,b*c01), windAmount)
                triColored(q10, floatArrayOf(r*c10,g*c10,b*c10),
                    q11, floatArrayOf(r*c11,g*c11,b*c11),
                    q01, floatArrayOf(r*c01,g*c01,b*c01), windAmount)
            }
        }
    }

    private fun quad(x0: Float, x1: Float, z0: Float, z1: Float, y: Float,
                     r: Float, g: Float, b: Float, w: Float) {
        tri(x0,y,z0,x1,y,z0,x1,y,z1,r,g,b,w)
        tri(x0,y,z0,x1,y,z1,x0,y,z1,r*1.08f,g*1.08f,b*1.08f,w)
    }

    private fun triColored(
        a: FloatArray, ca: FloatArray,
        b: FloatArray, cb: FloatArray,
        c: FloatArray, cc: FloatArray,
        w: Float
    ) {
        vertices.add(Vertex(a[0],a[1],a[2],ca[0],ca[1],ca[2],w))
        vertices.add(Vertex(b[0],b[1],b[2],cb[0],cb[1],cb[2],w))
        vertices.add(Vertex(c[0],c[1],c[2],cc[0],cc[1],cc[2],w))
    }

    private fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                    cx: Float, cy: Float, cz: Float, r: Float, g: Float, b: Float, w: Float) {
        vertices.add(Vertex(ax,ay,az,r,g,b,w)); vertices.add(Vertex(bx,by,bz,r,g,b,w)); vertices.add(Vertex(cx,cy,cz,r,g,b,w))
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader)
        val status = IntArray(1); GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyDream3D", "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader); return 0
        }
        return shader
    }

    private companion object {
        const val STRIDE = 7
        const val VERTEX = """
            attribute vec3 aPosition;
            attribute vec3 aColor;
            attribute float aWind;
            uniform mat4 uMvp;
            uniform float uTime;
            varying vec3 vColor;
            varying float vFoliage;
            uniform float uSeason;
            void main() {
                vec3 p = aPosition;
                p.x += sin(uTime * 0.72 + aPosition.x * 1.7 + aPosition.z) * aWind * 0.12;
                p.z += cos(uTime * 0.51 + aPosition.x) * aWind * 0.035;
                vColor = aColor * (0.92 + 0.08 * sin(aPosition.y * 2.0));
                vFoliage = aWind;
                gl_Position = uMvp * vec4(p, 1.0);
            }
        """
        const val FRAGMENT = """
            precision mediump float;
            varying vec3 vColor;
            varying float vFoliage;
            uniform float uSeason;
            void main() {
                vec3 foliage = vColor;
                vec3 spring = vec3(0.72, 0.58, 0.63);
                vec3 summer = vec3(0.42, 0.58, 0.39);
                vec3 autumn = vec3(0.72, 0.48, 0.27);
                vec3 winter = vec3(0.48, 0.57, 0.62);
                vec3 seasonal = uSeason < 1.5 ? spring :
                                uSeason < 2.5 ? summer :
                                uSeason < 3.5 ? autumn : winter;
                foliage = mix(foliage, foliage * (0.62 + seasonal * 0.62), clamp(vFoliage, 0.0, 1.0));
                gl_FragColor = vec4(foliage, 0.96);
            }
        """
    }
}
