package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight native weather layer shared by all atmosphere presets.
 * Winter uses soft snow motes; other seasons use fine wind-driven rain.
 */
internal class NativeWeatherLayer {
    private val particleCount = 56
    private val stride = 5
    private val verticesPerParticle = 6
    private val vertexCount = particleCount * verticesPerParticle
    private val data = FloatArray(vertexCount * stride)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val seeds = Array(particleCount) { i ->
        floatArrayOf(
            fract(i * 0.6180339f + 0.17f),
            fract(i * 0.7548777f + 0.43f),
            fract(i * 0.5698403f + 0.29f)
        )
    }
    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var typeHandle = -1
    private var seasonHandle = -1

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
            android.util.Log.e("DroidPyWeather", "Weather program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        typeHandle = GLES20.glGetAttribLocation(program, "aType")
        seasonHandle = GLES20.glGetUniformLocation(program, "uSeason")
    }

    fun draw(time: Float, season: Int, aspect: Float) {
        if (program == 0) return
        val snow = season == 4
        var offset = 0
        for (i in 0 until particleCount) {
            val seed = seeds[i]
            val speed = if (snow) 0.035f + seed[2] * 0.055f else 0.42f + seed[2] * 0.48f
            val y = fract(seed[1] - time * speed) * 2f - 1f
            val drift = sin(time * (if (snow) 0.42f else 0.8f) + seed[0] * 6.28318f) *
                (if (snow) 0.045f else 0.018f)
            val x = fract(seed[0] + drift + if (snow) 0f else time * 0.055f) * 2f - 1f
            val size = if (snow) 0.0035f + seed[2] * 0.0035f else 0.0011f + seed[2] * 0.0008f
            val length = if (snow) size * 1.8f else 0.025f + seed[2] * 0.035f
            val slant = if (snow) 0.004f * sin(time + seed[0] * 9f) else -0.012f
            val left = x - size / maxOf(aspect, 0.5f)
            val right = x + size / maxOf(aspect, 0.5f)
            val top = y + length
            val bottom = y - length
            val xShift = slant / maxOf(aspect, 0.5f)
            val type = if (snow) 1f else 0f
            offset = vertex(offset, left, top, 0f, 1f, type)
            offset = vertex(offset, right, top, 1f, 1f, type)
            offset = vertex(offset, left + xShift, bottom, 0f, 0f, type)
            offset = vertex(offset, right, top, 1f, 1f, type)
            offset = vertex(offset, right + xShift, bottom, 1f, 0f, type)
            offset = vertex(offset, left + xShift, bottom, 0f, 0f, type)
        }
        buffer.clear()
        buffer.put(data, 0, offset)
        buffer.position(0)
        GLES20.glUseProgram(program)
        GLES20.glUniform1f(seasonHandle, season.toFloat())
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val byteStride = stride * 4
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glEnableVertexAttribArray(typeHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(4)
        GLES20.glVertexAttribPointer(typeHandle, 1, GLES20.GL_FLOAT, false, byteStride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(typeHandle)
    }

    private fun vertex(start: Int, x: Float, y: Float, u: Float, v: Float, type: Float): Int {
        data[start] = x
        data[start + 1] = y
        data[start + 2] = u
        data[start + 3] = v
        data[start + 4] = type
        return start + stride
    }

    private fun compile(kind: Int, source: String): Int {
        val shader = GLES20.glCreateShader(kind)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyWeather", "Weather shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun fract(value: Float): Float = value - kotlin.math.floor(value)

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aUv;
            attribute float aType;
            varying vec2 vUv;
            varying float vType;
            uniform float uSeason;
            void main() {
                vUv = aUv;
                vType = aType;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform float uSeason;
            varying vec2 vUv;
            varying float vType;
            void main() {
                if (vType > 0.5) {
                    vec2 p = (vUv - 0.5) * 2.0;
                    float d = length(p);
                    float alpha = (1.0 - smoothstep(0.48, 1.0, d)) * 0.72;
                    gl_FragColor = vec4(0.88, 0.94, 1.0, alpha);
                } else {
                    float core = 1.0 - smoothstep(0.18, 0.48, abs(vUv.x - 0.5));
                    float fade = smoothstep(0.0, 0.16, vUv.y) * (1.0 - smoothstep(0.78, 1.0, vUv.y));
                    vec3 rainColor = uSeason == 1.0 ? vec3(0.77, 0.70, 0.88) :
                                     uSeason == 3.0 ? vec3(0.88, 0.68, 0.48) :
                                     uSeason == 4.0 ? vec3(0.70, 0.82, 0.98) :
                                     vec3(0.55, 0.82, 0.94);
                    gl_FragColor = vec4(rainColor, core * fade * 0.28);
                }
            }
        """
    }
}
