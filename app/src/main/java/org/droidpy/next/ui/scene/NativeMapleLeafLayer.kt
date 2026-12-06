package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native GLES2 autumn maple foliage. Each leaf is a triangulated, five-lobed
 * mesh with a raised central vein, smaller side veins and continuous tumbling.
 */
internal class NativeMapleLeafLayer {
    private val leafCount = 22
    private val segments = 18
    private val stride = 5
    private val vertexCount = leafCount * (segments * 3 + 6)
    private val frameData = FloatArray(vertexCount * stride)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertexCount * stride * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val seeds = Array(leafCount) { i ->
        floatArrayOf(
            seedValue(i, 1.3f),
            seedValue(i, 3.9f),
            seedValue(i, 7.1f),
            seedValue(i, 2.7f)
        )
    }
    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var toneHandle = -1
    private var timeHandle = -1

    fun onSurfaceCreated() {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
            android.util.Log.e("DroidPyMaple", "Maple shader unavailable; skipping autumn foliage.")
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
            android.util.Log.e("DroidPyMaple", "Maple program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        toneHandle = GLES20.glGetAttribLocation(program, "aTone")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
    }

    fun draw(timeSeconds: Float, season: Int, aspect: Float) {
        if (program == 0 || season != 3) return
        var offset = 0
        for (i in 0 until leafCount) {
            val seed = seeds[i]
            // Ported from the original DroidPy leaf geometry and fall motion.
            val phase = timeSeconds * (0.20f + seed[2] * 0.43f) + seed[3] * 6.28318f
            val progress = fract(seed[1] + timeSeconds * (0.014f + seed[2] * 0.038f))
            val gust = sin(timeSeconds * 0.13f + seed[0] * 6.28318f) * (0.045f + seed[3] * 0.09f)
            val flutter = sin(timeSeconds * (0.37f + seed[1] * 0.19f) + seed[2] * 8.7f) * 0.026f
            val cx = seed[0] * 2.45f - 1.22f + gust + flutter + sin(phase * 0.8f) * 0.12f
            val cy = 1.18f - progress * 2.42f + sin(timeSeconds * 0.16f + seed[3] * 6.28318f) * 0.02f
            val size = 0.78f + seed[2] * 0.42f
            val rotX = phase * (0.48f + seed[0] * 0.42f) + sin(phase * 0.71f) * 0.38f
            val rotY = timeSeconds * (0.52f + seed[1] * 0.58f) * (if (seed[0] > 0.5f) 1f else -1f)
            val rotZ = phase * 0.31f + sin(timeSeconds + seed[3] * 6.28318f) * 0.24f
            val tone = seed[3]
            for (segment in 0 until segments) {
                val p0 = MAPLE_OUTLINE[segment]
                val p1 = MAPLE_OUTLINE[(segment + 1) % segments]
                offset = putVertex(offset, cx, cy, 0f, 0f, size, rotX, rotY, rotZ, aspect, tone)
                offset = putVertex(offset, cx, cy, p0[0], p0[1], size, rotX, rotY, rotZ, aspect, tone)
                offset = putVertex(offset, cx, cy, p1[0], p1[1], size, rotX, rotY, rotZ, aspect, tone)
            }
            // Short tapered petiole, aligned with the leaf's lower axis.
            val stemHalfWidth = 0.006f * size
            offset = putStemVertex(offset, cx, cy, -stemHalfWidth, -0.26f * size, rotZ, aspect)
            offset = putStemVertex(offset, cx, cy, stemHalfWidth, -0.26f * size, rotZ, aspect)
            offset = putStemVertex(offset, cx, cy, -stemHalfWidth, -0.12f * size, rotZ, aspect)
            offset = putStemVertex(offset, cx, cy, stemHalfWidth, -0.26f * size, rotZ, aspect)
            offset = putStemVertex(offset, cx, cy, stemHalfWidth, -0.12f * size, rotZ, aspect)
            offset = putStemVertex(offset, cx, cy, -stemHalfWidth, -0.12f * size, rotZ, aspect)
        }
        buffer.clear()
        buffer.put(frameData, 0, offset)
        buffer.position(0)
        GLES20.glUseProgram(program)
        GLES20.glUniform1f(timeHandle, timeSeconds)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val byteStride = stride * 4
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glEnableVertexAttribArray(toneHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(4)
        GLES20.glVertexAttribPointer(toneHandle, 1, GLES20.GL_FLOAT, false, byteStride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(toneHandle)
    }

    private fun putVertex(
        start: Int, cx: Float, cy: Float, x: Float, y: Float,
        size: Float, rotX: Float, rotY: Float, rotZ: Float, aspect: Float, tone: Float
    ): Int {
        // Match the old ShapeGeometry's gentle cupped/curling surface.
        val z = 0.04f * sin(x * 7.5f) + 0.03f * (y * y * 5f)
        val cyX = cos(rotX); val syX = sin(rotX)
        val cyY = cos(rotY); val syY = sin(rotY)
        val cyZ = cos(rotZ); val syZ = sin(rotZ)
        val y1 = y * cyX - z * syX
        val z1 = y * syX + z * cyX
        val x2 = x * cyY + z1 * syY
        val z2 = -x * syY + z1 * cyY
        val x3 = x2 * cyZ - y1 * syZ
        val y3 = x2 * syZ + y1 * cyZ
        val perspective = 1f / (1f + z2 * 0.72f)
        frameData[start] = cx + x3 * size * perspective / maxOf(aspect, 0.5f)
        frameData[start + 1] = cy + y3 * size * perspective
        // Exact UV mapping from the legacy maple ShapeGeometry.
        frameData[start + 2] = (x + 0.28f) / 0.56f
        frameData[start + 3] = (y + 0.27f) / 0.55f
        frameData[start + 4] = tone
        return start + stride
    }

    private fun putStemVertex(
        start: Int, cx: Float, cy: Float, x: Float, y: Float,
        rotZ: Float, aspect: Float
    ): Int {
        val c = cos(rotZ); val s = sin(rotZ)
        frameData[start] = cx + (x * c - y * s) / maxOf(aspect, 0.5f)
        frameData[start + 1] = cy + x * s + y * c
        frameData[start + 2] = 0f
        frameData[start + 3] = 0f
        frameData[start + 4] = -1f
        return start + stride
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyMaple", "Maple shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun seedValue(index: Int, salt: Float): Float =
        fract(sin(index * 127.1f + salt * 311.7f) * 43758.5453f)

    private fun fract(value: Float): Float = value - kotlin.math.floor(value)

    private companion object {
        // Coordinates copied from DroidPy's original createMapleLeafGeometry().
        private val MAPLE_OUTLINE = arrayOf(
            floatArrayOf(0f, -0.26f),
            floatArrayOf(-0.02f, -0.16f),
            floatArrayOf(-0.16f, -0.19f),
            floatArrayOf(-0.12f, -0.10f),
            floatArrayOf(-0.27f, -0.02f),
            floatArrayOf(-0.16f, 0.04f),
            floatArrayOf(-0.22f, 0.16f),
            floatArrayOf(-0.09f, 0.11f),
            floatArrayOf(-0.05f, 0.27f),
            floatArrayOf(0f, 0.19f),
            floatArrayOf(0.05f, 0.27f),
            floatArrayOf(0.09f, 0.11f),
            floatArrayOf(0.22f, 0.16f),
            floatArrayOf(0.16f, 0.04f),
            floatArrayOf(0.27f, -0.02f),
            floatArrayOf(0.12f, -0.10f),
            floatArrayOf(0.16f, -0.19f),
            floatArrayOf(0.02f, -0.16f)
        )
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aUv;
            attribute float aTone;
            varying vec2 vUv;
            varying float vTone;
            void main() {
                vUv = aUv;
                vTone = aTone;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            varying float vTone;
            uniform float uTime;

            float veinLine(vec2 p, vec2 a, vec2 b, float width) {
                vec2 ab = b - a;
                float t = clamp(dot(p - a, ab) / max(dot(ab, ab), 0.0001), 0.0, 1.0);
                return 1.0 - smoothstep(width, width * 2.2, length(p - (a + ab * t)));
            }

            void main() {
                if (vTone < -0.5) {
                    gl_FragColor = vec4(0.30, 0.105, 0.025, 0.98);
                    return;
                }

                // Recreate the radial amber-to-crimson botanical texture
                // used by the original DroidPy Three.js maple leaf.
                float radial = clamp(length(vUv - vec2(0.5, 0.45)) / 0.65, 0.0, 1.0);
                vec3 amber = vec3(0.984, 0.749, 0.141);
                vec3 orange = vec3(0.918, 0.345, 0.047);
                vec3 crimson = vec3(0.745, 0.071, 0.235);
                vec3 darkRed = vec3(0.533, 0.075, 0.216);
                vec3 base = mix(amber, orange, smoothstep(0.05, 0.42, radial));
                base = mix(base, crimson, smoothstep(0.42, 0.82, radial));
                base = mix(base, darkRed, smoothstep(0.82, 1.0, radial));

                // Original five main veins, radiating from the petiole.
                vec2 root = vec2(0.5, 0.85);
                float veins = 0.0;
                veins += veinLine(vUv, root, vec2(0.50, 0.08), 0.009);
                veins += veinLine(vUv, root, vec2(0.20, 0.25), 0.008);
                veins += veinLine(vUv, root, vec2(0.80, 0.25), 0.008);
                veins += veinLine(vUv, root, vec2(0.14, 0.58), 0.007);
                veins += veinLine(vUv, root, vec2(0.86, 0.58), 0.007);

                float fineVeins = 0.0;
                fineVeins += veinLine(vUv, vec2(0.5, 0.70), vec2(0.28, 0.48), 0.0035);
                fineVeins += veinLine(vUv, vec2(0.5, 0.70), vec2(0.72, 0.48), 0.0035);
                fineVeins += veinLine(vUv, vec2(0.5, 0.56), vec2(0.24, 0.36), 0.0030);
                fineVeins += veinLine(vUv, vec2(0.5, 0.56), vec2(0.76, 0.36), 0.0030);
                base += vec3(0.18, 0.12, 0.035) * min(veins, 1.0) * 0.34;
                base += vec3(0.22, 0.13, 0.045) * min(fineVeins, 1.0) * 0.16;

                // Preserve the old per-instance autumn palette variation.
                vec3 tint = mix(vec3(1.0), vec3(1.0, 0.80, 0.70), smoothstep(0.15, 0.42, vTone));
                tint = mix(tint, vec3(1.0, 0.91, 0.60), smoothstep(0.62, 0.92, vTone) * 0.45);
                base *= tint;
                float edgeLight = 0.96 + 0.04 * sin(vUv.y * 18.0 + vUv.x * 7.0);
                gl_FragColor = vec4(base * edgeLight, 0.96);
            }
        """
    }
}
