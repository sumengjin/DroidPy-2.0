package org.droidpy.next.ui.scene

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

/**
 * Lightweight animated water highlights. Geometry is rebuilt into a fixed
 * buffer each frame; no per-frame objects or texture uploads are required.
 */
internal class NativeWaterLayer {
    private val waveCount = 24
    private val stride = 5 // clip x/y, along/across UV, opacity
    private val verticesPerWave = 6
    private val data = FloatArray(waveCount * verticesPerWave * stride)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program = 0
    private var positionHandle = -1
    private var uvHandle = -1
    private var opacityHandle = -1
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
            android.util.Log.e("DroidPyWater", "Water program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        opacityHandle = GLES20.glGetAttribLocation(program, "aOpacity")
        seasonHandle = GLES20.glGetUniformLocation(program, "uSeason")
    }

    fun draw(time: Float, aspect: Float, season: Int) {
        if (program == 0) return
        var offset = 0
        for (i in 0 until waveCount) {
            val seed = fract(i * 0.6180339f + 0.13f)
            val phase = i * 1.731f
            val centerX = fract(i * 0.4142135f + time * (0.006f + seed * 0.004f)) * 2f - 1f
            val centerY = -0.67f - seed * 0.27f + sin(time * 0.42f + phase) * 0.006f
            val halfWidth = (0.025f + seed * 0.13f) / maxOf(aspect, 0.65f)
            val halfHeight = 0.0012f + seed * 0.0028f
            val slope = sin(time * 0.31f + phase) * 0.006f
            val opacity = 0.12f + seed * 0.25f
            offset = vertex(offset, centerX - halfWidth, centerY - halfHeight, 0f, 0f, opacity)
            offset = vertex(offset, centerX + halfWidth, centerY + slope - halfHeight, 1f, 0f, opacity)
            offset = vertex(offset, centerX - halfWidth, centerY + halfHeight, 0f, 1f, opacity)
            offset = vertex(offset, centerX + halfWidth, centerY + slope - halfHeight, 1f, 0f, opacity)
            offset = vertex(offset, centerX + halfWidth, centerY + slope + halfHeight, 1f, 1f, opacity)
            offset = vertex(offset, centerX - halfWidth, centerY + halfHeight, 0f, 1f, opacity)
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
        GLES20.glEnableVertexAttribArray(opacityHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(2)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, buffer)
        buffer.position(4)
        GLES20.glVertexAttribPointer(opacityHandle, 1, GLES20.GL_FLOAT, false, byteStride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, offset / stride)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(opacityHandle)
    }

    private fun vertex(start: Int, x: Float, y: Float, u: Float, v: Float, opacity: Float): Int {
        data[start] = x
        data[start + 1] = y
        data[start + 2] = u
        data[start + 3] = v
        data[start + 4] = opacity
        return start + stride
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("DroidPyWater", "Water shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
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
            attribute float aOpacity;
            varying vec2 vUv;
            varying float vOpacity;
            uniform float uSeason;
            void main() {
                vUv = aUv;
                vOpacity = aOpacity;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform float uSeason;
            varying vec2 vUv;
            varying float vOpacity;
            void main() {
                float ends = smoothstep(0.0, 0.24, vUv.x) * (1.0 - smoothstep(0.76, 1.0, vUv.x));
                float core = 1.0 - smoothstep(0.05, 0.50, abs(vUv.y - 0.5));
                float shimmer = 0.72 + 0.28 * sin(vUv.x * 18.0);
                float alpha = ends * core * shimmer * vOpacity;
                vec3 glint = uSeason == 1.0 ? vec3(1.0, 0.76, 0.85) :
                             uSeason == 3.0 ? vec3(1.0, 0.70, 0.40) :
                             uSeason == 4.0 ? vec3(0.72, 0.86, 1.0) :
                             vec3(0.55, 0.91, 0.94);
                gl_FragColor = vec4(glint, alpha);
            }
        """
    }
}
