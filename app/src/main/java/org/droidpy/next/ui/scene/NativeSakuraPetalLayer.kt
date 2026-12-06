package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Native GPU sakura geometry layer.
 *
 * Each blossom fragment is a cupped, double-curved petal mesh. Petals are
 * transformed in 3D on the CPU and submitted together in one GLES2 draw call,
 * keeping the effect compatible with devices without instancing extensions.
 */
internal class NativeSakuraPetalLayer {
    private val petalCount = 38
    private val blossomPetalCount = 35
    private val segments = 20
    private val stride = 5 // clip x/y, uv x/y, lighting
    private val branchVertexCount = 6 * 12 * 6
    private val stamenVertexCount = 7 * 6 * 3
    private val vertexCount = (petalCount + blossomPetalCount) * segments * 3 + branchVertexCount + stamenVertexCount
    private val frameData = FloatArray(vertexCount * stride)
    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertexCount * stride * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var lightHandle = -1
    private var timeHandle = -1
    private var densityHandle = -1

    private val outline = buildOutline()
    private val blossomAnchors = arrayOf(
        floatArrayOf(0.82f, 0.66f), floatArrayOf(0.60f, 0.42f),
        floatArrayOf(0.35f, 0.78f), floatArrayOf(0.10f, 0.53f),
        floatArrayOf(-0.18f, 0.91f), floatArrayOf(-0.42f, 0.67f),
        floatArrayOf(0.96f, 0.98f)
    )
    private val branchPaths = arrayOf(
        floatArrayOf(1.28f, -0.72f, 0.92f, -0.18f, 0.55f, 0.55f, 0.22f, 1.20f),
        floatArrayOf(0.98f, -0.12f, 0.72f, 0.08f, 0.45f, 0.28f, 0.28f, 0.62f),
        floatArrayOf(0.70f, 0.28f, 0.45f, 0.46f, 0.28f, 0.72f, 0.08f, 1.12f),
        floatArrayOf(0.49f, 0.48f, 0.30f, 0.42f, 0.12f, 0.58f, -0.08f, 0.82f),
        floatArrayOf(0.29f, 0.72f, 0.06f, 0.78f, -0.20f, 0.95f, -0.48f, 1.23f),
        floatArrayOf(0.82f, 0.03f, 0.72f, -0.16f, 0.72f, -0.34f, 0.62f, -0.52f)
    )
    private val seeds = Array(petalCount) { i ->
        floatArrayOf(
            seedValue(i, 1.7f),
            seedValue(i, 4.1f),
            seedValue(i, 7.3f),
            seedValue(i, 2.9f)
        )
    }

    fun onSurfaceCreated() {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
            android.util.Log.e("DroidPySakura", "Sakura mesh shader unavailable; skipping petal layer.")
            return
        }
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertex)
        GLES20.glAttachShader(program, fragment)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        if (status[0] == 0) {
            android.util.Log.e("DroidPySakura", "Sakura mesh program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        lightHandle = GLES20.glGetAttribLocation(program, "aLight")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
        densityHandle = GLES20.glGetUniformLocation(program, "uDensity")
    }

    fun draw(timeSeconds: Float, season: Int, aspect: Float) {
        if (program == 0 || season !in 1..2) return
        val summerDensity = if (season == 2) 0.38f else 1f
        val data = frameData
        var offset = 0
        for (i in 0 until petalCount) {
            val seed = seeds[i]
            val phase = timeSeconds * (0.22f + seed[2] * 0.58f) + seed[3] * 6.28318f
            val progress = fract(seed[1] + timeSeconds * (0.022f + seed[2] * 0.078f))
            val broadGust = sin(timeSeconds * 0.17f + seed[0] * 6.28318f) * (0.035f + seed[3] * 0.085f)
            val fineDrift = sin(timeSeconds * (0.39f + seed[1] * 0.22f) + seed[2] * 9.1f) * 0.028f
            val centerX = (seed[0] * 2.28f - 1.14f) +
                broadGust + fineDrift +
                sin(phase * 1.15f) * (0.055f + seed[3] * 0.13f) +
                progress * (0.04f + seed[2] * 0.22f)
            val centerY = 1.18f - progress * 2.42f +
                sin(timeSeconds * 0.19f + seed[3] * 6.28318f) * 0.022f
            val depth = seed[2]
            val size = (0.28f + depth * 0.24f) * if (season == 2) 0.78f else 1f
            val angleX = sin(phase * 0.73f) * 1.18f
            val angleY = cos(phase * 0.61f) * 1.34f
            val angleZ = phase * (0.52f + seed[0] * 0.34f)
            val sx = sin(angleX); val cx = cos(angleX)
            val sy = sin(angleY); val cy = cos(angleY)
            val sz = sin(angleZ); val cz = cos(angleZ)

            for (segment in 0 until segments) {
                val a = outline[segment]
                val b = outline[segment + 1]
                offset = putVertex(data, offset, 0f, 0f, 0f, centerX, centerY, size,
                    sx, cx, sy, cy, sz, cz, aspect, depth)
                offset = putVertex(data, offset, a[0], a[1], a[2], centerX, centerY, size,
                    sx, cx, sy, cy, sz, cz, aspect, depth)
                offset = putVertex(data, offset, b[0], b[1], b[2], centerX, centerY, size,
                    sx, cx, sy, cy, sz, cz, aspect, depth)
            }
        }
        // Branches: tapered, gently curved bark ribbons form a continuous
        // canopy entering from the upper-right edge rather than floating sprites.
        if (season == 1) {
            for (pathIndex in branchPaths.indices) {
                val p = branchPaths[pathIndex]
                var previousX = p[0]
                var previousY = p[1]
                for (step in 1..12) {
                    val t = step / 12f
                    val u = 1f - t
                    val x = u*u*u*p[0] + 3f*u*u*t*p[2] + 3f*u*t*t*p[4] + t*t*t*p[6]
                    val y = u*u*u*p[1] + 3f*u*u*t*p[3] + 3f*u*t*t*p[5] + t*t*t*p[7]
                    val dx = x - previousX
                    val dy = y - previousY
                    val length = sqrt(dx*dx + dy*dy).coerceAtLeast(0.0001f)
                    val width = (0.018f - pathIndex * 0.0015f) * (1f - t * 0.55f)
                    val nx = -dy / length * width
                    val ny = dx / length * width
                    offset = putBranchVertex(data, offset, previousX + nx, previousY + ny, aspect, 0.76f - pathIndex * 0.035f)
                    offset = putBranchVertex(data, offset, previousX - nx, previousY - ny, aspect, 0.76f - pathIndex * 0.035f)
                    offset = putBranchVertex(data, offset, x + nx, y + ny, aspect, 0.76f - pathIndex * 0.035f)
                    offset = putBranchVertex(data, offset, x + nx, y + ny, aspect, 0.76f - pathIndex * 0.035f)
                    offset = putBranchVertex(data, offset, previousX - nx, previousY - ny, aspect, 0.76f - pathIndex * 0.035f)
                    offset = putBranchVertex(data, offset, x - nx, y - ny, aspect, 0.76f - pathIndex * 0.035f)
                    previousX = x
                    previousY = y
                }
            }

            // Five cupped petals per blossom, fanned around a shared center.
            for (cluster in blossomAnchors.indices) {
                val anchor = blossomAnchors[cluster]
                val sway = sin(timeSeconds * 0.42f + cluster * 0.8f) * 0.012f
                for (petal in 0 until 5) {
                    val angle = petal * 1.256637f + cluster * 0.37f
                    val centerX = anchor[0] + cos(angle) * 0.035f + sway
                    val centerY = anchor[1] + sin(angle) * 0.035f
                    val rotation = angle - 1.5708f
                    val sz = sin(rotation); val cz = cos(rotation)
                    for (segment in 0 until segments) {
                        val a = outline[segment]
                        val b = outline[segment + 1]
                        offset = putVertex(data, offset, 0f, 0f, 0f, centerX, centerY, 0.18f,
                            0f, 1f, 0f, 1f, sz, cz, aspect, 0.25f)
                        offset = putVertex(data, offset, a[0], a[1], a[2], centerX, centerY, 0.18f,
                            0f, 1f, 0f, 1f, sz, cz, aspect, 0.25f)
                        offset = putVertex(data, offset, b[0], b[1], b[2], centerX, centerY, 0.18f,
                            0f, 1f, 0f, 1f, sz, cz, aspect, 0.25f)
                    }
                }
                // Fine golden stamens give each five-petal cluster a visible center.
                for (stamen in 0 until 6) {
                    val angle = stamen * 1.047198f + cluster * 0.29f
                    val dx = cos(angle)
                    val dy = sin(angle)
                    val px = -dy * 0.0022f
                    val py = dx * 0.0022f
                    val baseX = anchor[0] + sway
                    val baseY = anchor[1]
                    val tipX = baseX + dx * 0.043f
                    val tipY = baseY + dy * 0.043f
                    offset = putStamenVertex(data, offset, baseX + px, baseY + py, aspect)
                    offset = putStamenVertex(data, offset, baseX - px, baseY - py, aspect)
                    offset = putStamenVertex(data, offset, tipX, tipY, aspect)
                }
            }
        }
        vertexBuffer.clear()
        vertexBuffer.put(data, 0, offset)
        vertexBuffer.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniform1f(timeHandle, timeSeconds)
        GLES20.glUniform1f(densityHandle, summerDensity)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val byteStride = stride * 4
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glEnableVertexAttribArray(lightHandle)
        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, vertexBuffer)
        vertexBuffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, vertexBuffer)
        vertexBuffer.position(4)
        GLES20.glVertexAttribPointer(lightHandle, 1, GLES20.GL_FLOAT, false, byteStride, vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(lightHandle)
    }

    private fun putVertex(
        out: FloatArray, start: Int, x: Float, y: Float, z: Float,
        centerX: Float, centerY: Float, scale: Float,
        sx: Float, cx: Float, sy: Float, cy: Float, sz: Float, cz: Float,
        aspect: Float, depth: Float
    ): Int {
        // Cup the petal along its width and length before 3-axis rotation.
        val px = x * scale
        val py = y * scale
        val pz = z * scale
        val y1 = py * cx - pz * sx
        val z1 = py * sx + pz * cx
        val x2 = px * cy + z1 * sy
        val z2 = -px * sy + z1 * cy
        val x3 = x2 * cz - y1 * sz
        val y3 = x2 * sz + y1 * cz
        val perspective = 1f / (1f + z2 * 0.65f + depth * 0.12f)
        val clipX = centerX + x3 * perspective / maxOf(aspect, 0.5f)
        val clipY = centerY + y3 * perspective
        val light = (0.72f + 0.28f * (0.5f + z2 * 1.8f)).coerceIn(0.42f, 1.12f)
        out[start] = clipX
        out[start + 1] = clipY
        out[start + 2] = (x + 0.2f) / 0.4f
        out[start + 3] = (y + 0.23f) / 0.48f
        out[start + 4] = light
        return start + stride
    }

    private fun putStamenVertex(out: FloatArray, start: Int, x: Float, y: Float, aspect: Float): Int {
        out[start] = x / maxOf(aspect, 0.5f)
        out[start + 1] = y
        out[start + 2] = -2f // shader sentinel: golden blossom stamen
        out[start + 3] = -2f
        out[start + 4] = 1f
        return start + stride
    }

    private fun putBranchVertex(out: FloatArray, start: Int, x: Float, y: Float, aspect: Float, light: Float): Int {
        out[start] = x / maxOf(aspect, 0.5f)
        out[start + 1] = y
        out[start + 2] = -1f // shader sentinel: bark material
        out[start + 3] = -1f
        out[start + 4] = light
        return start + stride
    }

    private fun buildOutline(): Array<FloatArray> {
        val points = ArrayList<FloatArray>(segments + 1)
        fun bezier(p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, steps: Int) {
            for (step in 0 until steps) {
                val t = step.toFloat() / steps
                val u = 1f - t
                val x = u*u*u*p0[0] + 3f*u*u*t*p1[0] + 3f*u*t*t*p2[0] + t*t*t*p3[0]
                val y = u*u*u*p0[1] + 3f*u*u*t*p1[1] + 3f*u*t*t*p2[1] + t*t*t*p3[1]
                val cup = 0.048f * cos((x / 0.19f) * 1.45f) - 0.055f * (y*y*8f)
                points.add(floatArrayOf(x, y, cup))
            }
        }
        val tip = floatArrayOf(0f, -0.22f)
        val left = floatArrayOf(-0.125f, 0.185f)
        val cleft = floatArrayOf(0f, 0.14f)
        val right = floatArrayOf(0.125f, 0.185f)
        bezier(tip, floatArrayOf(-0.135f, -0.14f), floatArrayOf(-0.195f, 0.04f), left, 8)
        bezier(left, floatArrayOf(-0.075f, 0.24f), floatArrayOf(-0.025f, 0.21f), cleft, 8)
        bezier(cleft, floatArrayOf(0.025f, 0.21f), floatArrayOf(0.075f, 0.24f), right, 8)
        bezier(right, floatArrayOf(0.195f, 0.04f), floatArrayOf(0.135f, -0.14f), tip, 8)
        points.add(points.first().copyOf())
        return points.toTypedArray()
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPySakura", "Sakura shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun seedValue(index: Int, salt: Float): Float =
        fract(sin(index * 127.1f + salt * 311.7f) * 43758.5453f)

    private fun fract(value: Float): Float = value - kotlin.math.floor(value)

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aUv;
            attribute float aLight;
            varying vec2 vUv;
            varying float vLight;
            void main() {
                vUv = aUv;
                vLight = aLight;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            varying float vLight;
            uniform float uTime;
            uniform float uDensity;
            void main() {
                if (vUv.x < -1.5) {
                    gl_FragColor = vec4(1.0, 0.78, 0.28, 0.98);
                    return;
                }
                if (vUv.x < 0.0) {
                    vec3 bark = mix(vec3(0.16, 0.075, 0.055), vec3(0.42, 0.23, 0.15), vLight);
                    gl_FragColor = vec4(bark, 0.96);
                    return;
                }
                float edge = smoothstep(0.0, 0.10, vUv.x) *
                             (1.0 - smoothstep(0.90, 1.0, vUv.x)) *
                             smoothstep(0.0, 0.08, vUv.y) *
                             (1.0 - smoothstep(0.92, 1.0, vUv.y));
                float centerGlow = exp(-abs(vUv.x - 0.5) * 5.0) * 0.18;
                float veins = 0.0;
                for (int i = -2; i <= 2; i++) {
                    float target = 0.5 + float(i) * 0.095 * (1.0 - vUv.y);
                    veins += 1.0 - smoothstep(0.006, 0.018, abs(vUv.x - target));
                }
                vec3 base = mix(vec3(0.96, 0.48, 0.67), vec3(1.0, 0.91, 0.94), smoothstep(0.0, 0.95, vUv.y));
                base += vec3(0.12, 0.035, 0.065) * veins * (0.08 + 0.10 * vUv.y);
                base += vec3(1.0, 0.72, 0.82) * centerGlow;
                float alpha = edge * (0.78 + centerGlow) * uDensity;
                gl_FragColor = vec4(base * vLight, alpha);
            }
        """
    }
}
