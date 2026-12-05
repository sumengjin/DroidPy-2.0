package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

/**
 * Distant low-contrast mist ribbons. The soft shader edges blend into the
 * mountain/water horizon instead of drawing hard-edged fog sprites.
 */
internal class NativeMistLayer {
    private val ribbonCount = 10
    private val stride = 4 // clip x/y, uv x/y
    private val data = FloatArray(ribbonCount * 6 * stride)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var timeHandle = -1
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
            android.util.Log.e("DroidPyMist", "Mist program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
        seasonHandle = GLES20.glGetUniformLocation(program, "uSeason")
    }

    fun draw(time: Float, aspect: Float, season: Int) {
        if (program == 0) return
        var offset = 0
        for (i in 0 until ribbonCount) {
            val seed = fract(i * 0.6180339f + 0.27f)
            val phase = i * 1.37f
            val centerX = fract(seed + time * (0.004f + seed * 0.003f)) * 2f - 1f
            val centerY = -0.48f + seed * 0.30f + sin(time * 0.16f + phase) * 0.012f
            val halfWidth = (0.20f + seed * 0.46f) / maxOf(aspect, 0.65f)
            val halfHeight = 0.018f + seed * 0.027f
            offset = vertex(offset, centerX - halfWidth, centerY - halfHeight, 0f, 0f)
            offset = vertex(offset, centerX + halfWidth, centerY - halfHeight, 1f, 0f)
            offset = vertex(offset, centerX - halfWidth, centerY + halfHeight, 0f, 1f)
            offset = vertex(offset, centerX + halfWidth, centerY - halfHeight, 1f, 0f)
            offset = vertex(offset, centerX + halfWidth, centerY + halfHeight, 1f, 1f)
            offset = vertex(offset, centerX - halfWidth, centerY + halfHeight, 0f, 1f)
        }
        buffer.clear()
        buffer.put(data, 0, offset)
        buffer.position(0)
        GLES20.glUseProgram(program)
        GLES20.glUniform1f(timeHandle, time)
        GLES20.glUniform1f(seasonHandle, season.toFloat())
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val byteStride = stride * 4
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
    }

    private fun vertex(start: Int, x: Float, y: Float, u: Float, v: Float): Int {
        data[start] = x
        data[start + 1] = y
        data[start + 2] = u
        data[start + 3] = v
        return start + stride
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyMist", "Mist shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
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
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform float uTime;
            uniform float uSeason;
            void main() {
                float vertical = abs(vUv.y - 0.5) * 2.0;
                float softEdge = exp(-vertical * vertical * 5.5);
                float horizontal = smoothstep(0.0, 0.22, vUv.x) * (1.0 - smoothstep(0.78, 1.0, vUv.x));
                float drift = 0.82 + 0.18 * sin(uTime * 0.24 + vUv.x * 5.0);
                float alpha = softEdge * horizontal * drift * 0.105;
                vec3 mistColor = uSeason == 1.0 ? vec3(0.86, 0.66, 0.80) :
                                 uSeason == 3.0 ? vec3(0.91, 0.67, 0.48) :
                                 uSeason == 4.0 ? vec3(0.66, 0.78, 0.96) :
                                 vec3(0.62, 0.84, 0.88);
                gl_FragColor = vec4(mistColor, alpha);
            }
        """
    }
}
