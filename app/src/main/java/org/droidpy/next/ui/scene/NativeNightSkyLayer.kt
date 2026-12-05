package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native night-sky points and foreground fireflies, restoring the two distinct
 * depth layers used by the legacy atmosphere. One fixed buffer and one draw
 * call keep this inexpensive on GLES2 devices.
 */
internal class NativeNightSkyLayer {
    private val starCount = 72
    private val fireflyCount = 20
    private val particleCount = starCount + fireflyCount
    private val stride = 6 // clip x/y, uv x/y, intensity, particle kind
    private val data = FloatArray(particleCount * 6 * stride)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val seeds = Array(particleCount) { i ->
        floatArrayOf(
            fract(i * 0.6180339f + 0.17f),
            fract(i * 0.7548777f + 0.43f),
            fract(i * 0.5698403f + 0.29f),
            fract(i * 0.438579f + 0.71f)
        )
    }
    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var intensityHandle = -1
    private var kindHandle = -1

    fun onSurfaceCreated() {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
            return
        }
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertex)
        GLES20.glAttachShader(program, fragment)
        GLES20.glLinkProgram(program)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyNightSky", "Night-sky program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        intensityHandle = GLES20.glGetAttribLocation(program, "aIntensity")
        kindHandle = GLES20.glGetAttribLocation(program, "aKind")
    }

    fun draw(time: Float, solarHour: Float, aspect: Float) {
        if (program == 0) return
        val daylight = smooth(5.0f, 8.0f, solarHour) * (1f - smooth(17.0f, 20.5f, solarHour))
        val twilight = maxOf(
            (1f - smooth(5.0f, 8.0f, solarHour)) * smooth(3.5f, 5.5f, solarHour),
            smooth(16.5f, 20.5f, solarHour) * (1f - smooth(20.5f, 22.0f, solarHour))
        )
        val night = (1f - daylight).coerceIn(0f, 1f)
        // Stars and fireflies are invisible in full daylight; skip the whole
        // particle pass instead of rebuilding and submitting 552 vertices.
        if (daylight > 0.96f && twilight < 0.04f) return
        var offset = 0

        for (i in 0 until particleCount) {
            val seed = seeds[i]
            val firefly = i >= starCount
            val phase = seed[3] * 6.28318f
            val x: Float
            val y: Float
            val size: Float
            val intensity: Float
            if (!firefly) {
                // Keep stars above the horizon and let their brightness breathe gently.
                x = seed[0] * 2f - 1f
                y = 0.04f + seed[1] * 0.91f
                size = 0.0022f + seed[2] * 0.0032f
                intensity = night * (0.38f + 0.28f * (0.5f + 0.5f * sin(time * (0.35f + seed[2]) + phase)))
            } else {
                val local = (i - starCount).toFloat()
                val drift = time * (0.10f + seed[2] * 0.12f)
                x = seed[0] * 1.82f - 0.91f + sin(drift + phase) * 0.045f
                y = -0.76f + seed[1] * 1.22f + cos(drift * 0.78f + phase) * 0.055f
                size = 0.010f + seed[2] * 0.012f
                intensity = (0.12f + 0.88f * night) *
                    (0.45f + 0.55f * (0.5f + 0.5f * sin(time * (1.1f + seed[2]) + phase + local * 0.07f))) *
                    (0.28f + twilight * 0.22f + night * 0.70f)
            }
            val halfW = size / maxOf(aspect, 0.5f)
            val halfH = size
            val kind = if (firefly) 1f else 0f
            offset = vertex(offset, x - halfW, y - halfH, 0f, 0f, intensity, kind)
            offset = vertex(offset, x + halfW, y - halfH, 1f, 0f, intensity, kind)
            offset = vertex(offset, x - halfW, y + halfH, 0f, 1f, intensity, kind)
            offset = vertex(offset, x + halfW, y - halfH, 1f, 0f, intensity, kind)
            offset = vertex(offset, x + halfW, y + halfH, 1f, 1f, intensity, kind)
            offset = vertex(offset, x - halfW, y + halfH, 0f, 1f, intensity, kind)
        }

        buffer.clear()
        buffer.put(data, 0, offset)
        buffer.position(0)
        GLES20.glUseProgram(program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        val byteStride = stride * 4
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glEnableVertexAttribArray(intensityHandle)
        GLES20.glEnableVertexAttribArray(kindHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(4)
        GLES20.glVertexAttribPointer(intensityHandle, 1, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(5)
        GLES20.glVertexAttribPointer(kindHandle, 1, GLES20.GL_FLOAT, false, byteStride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(intensityHandle)
        GLES20.glDisableVertexAttribArray(kindHandle)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun vertex(start: Int, x: Float, y: Float, u: Float, v: Float, intensity: Float, kind: Float): Int {
        data[start] = x
        data[start + 1] = y
        data[start + 2] = u
        data[start + 3] = v
        data[start + 4] = intensity
        data[start + 5] = kind
        return start + stride
    }

    private fun smooth(edge0: Float, edge1: Float, value: Float): Float {
        val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun fract(value: Float): Float = value - kotlin.math.floor(value)

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyNightSky", "Night-sky shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aUv;
            attribute float aIntensity;
            attribute float aKind;
            varying vec2 vUv;
            varying float vIntensity;
            varying float vKind;
            void main() {
                vUv = aUv;
                vIntensity = aIntensity;
                vKind = aKind;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            varying float vIntensity;
            varying float vKind;
            void main() {
                vec2 p = (vUv - 0.5) * 2.0;
                float d = length(p);
                float glow = exp(-d * d * (vKind > 0.5 ? 5.0 : 8.0));
                float core = 1.0 - smoothstep(0.05, 0.55, d);
                float alpha = glow * (vKind > 0.5 ? 0.50 : 0.72) * vIntensity;
                vec3 starColor = mix(vec3(0.70, 0.82, 1.0), vec3(1.0, 0.78, 0.68), smoothstep(0.42, 0.66, vIntensity));
                starColor = mix(starColor, vec3(0.86, 0.73, 1.0), smoothstep(0.58, 0.72, vIntensity) * 0.55);
                vec3 color = vKind > 0.5 ? vec3(1.0, 0.78, 0.42) : starColor;
                color += vec3(0.10, 0.08, 0.02) * core;
                gl_FragColor = vec4(color, alpha);
            }
        """
    }
}
