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
        val data = FloatArray(vertices.size * STRIDE)
        var p = 0
        vertices.forEach {
            data[p++] = it.x; data[p++] = it.y; data[p++] = it.z
            data[p++] = it.r; data[p++] = it.g; data[p++] = it.b; data[p++] = it.wind
        }
        buffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(data); position(0) }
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
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertices.size)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(color)
        GLES20.glDisableVertexAttribArray(wind)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun buildWorld() {
        // Water plane and shoreline use real depth and perspective, not screen-space art.
        waterSurface(-8f, 8f, -3.2f, 4.5f, 0.12f)
        quad(-8f, 8f, -3.5f, -3.0f, 0.18f, 0.24f, 0.20f, 0.34f, 0f)
        // Two depth-separated, irregular terrain meshes replace the repeated cones.
        // Each ridge is a triangulated height field with several offset peaks,
        // erosion-like cuts and baked slope lighting.
        mountainRange(0f, 0.12f, -7.0f, 15.5f, 3.45f, 2.5f, 1.7f, 0.22f, 0.19f, 0.39f)
        mountainRange(-0.3f, 0.10f, -4.6f, 12.8f, 2.25f, 1.8f, 4.1f, 0.16f, 0.15f, 0.31f)
        // Low rolling banks.
        hill(-7f, -1.5f, -1.8f, 4.4f, 1.8f, 0.19f, 0.24f, 0.29f)
        hill(6.4f, -1.3f, -1.2f, 4.0f, 1.6f, 0.22f, 0.25f, 0.31f)
        // Two asymmetric foreground trees frame the view without covering its centre.
        tree(-5.1f, -0.3f, 0.2f, 2.7f, 0.68f)
        tree(5.0f, -0.4f, -0.2f, 2.4f, 0.54f)
        // Layered shoreline grove: small silhouettes recede into the scene.
        tree(-6.4f, -0.55f, -1.7f, 1.45f, 0.34f)
        tree(-4.0f, -0.48f, -2.2f, 1.20f, 0.29f)
        tree(-2.2f, -0.58f, -1.9f, 1.05f, 0.25f)
        tree(1.9f, -0.56f, -2.1f, 1.12f, 0.27f)
        tree(4.0f, -0.50f, -2.3f, 1.28f, 0.30f)
        tree(6.3f, -0.54f, -1.6f, 1.50f, 0.35f)
        // Sparse garden shrubs add depth; wind is applied only to foliage vertices.
        shrub(-3.7f, -0.2f, 1.1f, 0.48f)
        shrub(3.6f, -0.1f, 1.3f, 0.52f)
    }

    private fun waterSurface(x0: Float, x1: Float, z0: Float, z1: Float, baseY: Float) {
        // Static low-poly water facets: depth bands and broken highlights give
        // the lake a late-90s textured-polygon feel without a costly shader.
        val columns = 32
        val rows = 14
        val dx = (x1 - x0) / columns
        val dz = (z1 - z0) / rows
        fun point(ix: Int, iz: Int): FloatArray {
            val x = x0 + ix * dx
            val z = z0 + iz * dz
            val wave = sin(ix * 0.73f + iz * 0.41f) * 0.012f +
                cos(ix * 0.19f - iz * 0.67f) * 0.008f
            return floatArrayOf(x, baseY + wave, z)
        }
        for (ix in 0 until columns) {
            for (iz in 0 until rows) {
                val a = point(ix, iz)
                val b = point(ix + 1, iz)
                val d = point(ix, iz + 1)
                val e = point(ix + 1, iz + 1)
                val band = iz.toFloat() / rows
                val glint = (0.5f + 0.5f * sin(ix * 1.37f + iz * 0.83f)).coerceIn(0f, 1f)
                val r = 0.075f + band * 0.045f + glint * 0.025f
                val g = 0.095f + band * 0.055f + glint * 0.045f
                val blue = 0.19f + band * 0.10f + glint * 0.075f
                tri(a[0],a[1],a[2], b[0],b[1],b[2], e[0],e[1],e[2],
                    r, g, blue, 0f)
                tri(a[0],a[1],a[2], e[0],e[1],e[2], d[0],d[1],d[2],
                    r * 0.90f, g * 0.94f, blue * 1.04f, 0f)
            }
        }
    }

    private fun tree(x: Float, y: Float, z: Float, h: Float, radius: Float) {
        // Angular, layered crowns evoke late-90s real-time 3D art rather than
        // smooth toy-like spheres. Separate overlapping facets create depth.
        cylinder(x, y, z, radius * 0.13f, h * 0.62f, 0.29f, 0.18f, 0.16f)
        val crownY = y + h * 0.38f
        cone(x, crownY, z, radius * 0.86f, h * 0.48f, 0.22f, 0.39f, 0.29f, 0.9f)
        cone(x - radius * 0.42f, crownY + h * 0.10f, z + radius * 0.12f,
            radius * 0.57f, h * 0.38f, 0.31f, 0.46f, 0.34f, 0.9f)
        cone(x + radius * 0.40f, crownY + h * 0.08f, z - radius * 0.14f,
            radius * 0.60f, h * 0.40f, 0.27f, 0.42f, 0.33f, 0.9f)
        // Small faceted side boughs keep the silhouette irregular.
        cone(x - radius * 0.62f, crownY + h * 0.03f, z + radius * 0.10f,
            radius * 0.30f, h * 0.25f, 0.34f, 0.47f, 0.35f, 0.9f)
        cone(x + radius * 0.61f, crownY + h * 0.02f, z - radius * 0.12f,
            radius * 0.31f, h * 0.27f, 0.30f, 0.44f, 0.33f, 0.9f)
    }

    private fun shrub(x: Float, y: Float, z: Float, r: Float) {
        // Small angular foliage clumps; keep the silhouette low-poly at every scale.
        cone(x, y, z, r, r * 1.05f, 0.25f, 0.34f, 0.37f, 0.45f)
        cone(x + r * 0.55f, y + r * 0.10f, z + 0.10f,
            r * 0.70f, r * 0.82f, 0.34f, 0.39f, 0.43f, 0.45f)
    }

    private fun hill(x: Float, y: Float, z: Float, w: Float, h: Float, r: Float, g: Float, b: Float) {
        // Faceted, asymmetrical bank geometry: deliberately angular like a
        // late-90s game landscape, not a smooth inflated sphere.
        val sides = 10
        val rings = 3
        val ringScale = floatArrayOf(1.0f, 0.76f, 0.38f)
        val ringHeight = floatArrayOf(0.10f, 0.43f, 0.78f)
        val phase = x * 0.37f + z * 0.21f
        for (ring in 0 until rings) {
            val nextScale = if (ring == rings - 1) 0f else ringScale[ring + 1]
            val nextHeight = if (ring == rings - 1) 0.98f else ringHeight[ring + 1]
            for (i in 0 until sides) {
                val a0 = i * 6.2831853f / sides + phase
                val a1 = (i + 1) * 6.2831853f / sides + phase
                val wobble0 = 0.88f + 0.12f * sin(i * 2.17f + phase)
                val wobble1 = 0.88f + 0.12f * sin((i + 1) * 2.17f + phase)
                val x0 = x + cos(a0) * w * 0.5f * ringScale[ring] * wobble0
                val z0 = z + sin(a0) * w * 0.31f * ringScale[ring] * wobble0
                val x1 = x + cos(a1) * w * 0.5f * ringScale[ring] * wobble1
                val z1 = z + sin(a1) * w * 0.31f * ringScale[ring] * wobble1
                val nx0 = x + cos(a0) * w * 0.5f * nextScale * wobble0
                val nz0 = z + sin(a0) * w * 0.31f * nextScale * wobble0
                val nx1 = x + cos(a1) * w * 0.5f * nextScale * wobble1
                val nz1 = z + sin(a1) * w * 0.31f * nextScale * wobble1
                val y0 = y + h * ringHeight[ring]
                val y1 = y + h * nextHeight
                val facet = 0.78f + 0.20f * sin(i * 1.91f + phase)
                tri(x0,y0,z0,x1,y0,z1,nx1,y1,nz1,r*facet,g*facet,b*facet,0f)
                tri(x0,y0,z0,nx1,y1,nz1,nx0,y1,nz0,r*facet*1.06f,g*facet*1.04f,b*facet,0f)
            }
        }
    }

    private fun cone(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, r: Float, g: Float, b: Float, windAmount: Float = 0f) {
        val sides = 8
        for (i in 0 until sides) {
            val a = i * 6.2831853f / sides
            val n = (i + 1) * 6.2831853f / sides
            tri(cx, baseY, cz, cx + cos(a) * radius, baseY, cz + sin(a) * radius,
                cx + cos(n) * radius, baseY, cz + sin(n) * radius, r * 0.72f, g * 0.72f, b * 0.78f, windAmount)
            tri(cx, baseY, cz, cx + cos(n) * radius, baseY, cz + sin(n) * radius,
                cx, baseY + height, cz, r * (0.78f + 0.20f * cos(a)), g * (0.78f + 0.20f * cos(a)), b, windAmount)
        }
    }

    private fun mountainRange(
        centerX: Float, baseY: Float, baseZ: Float,
        width: Float, height: Float, depth: Float, seed: Float,
        red: Float, green: Float, blue: Float
    ) {
        val xSteps = 72
        val zSteps = 14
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
        fun faceShade(a: FloatArray, b: FloatArray, c: FloatArray, variation: Float): Float {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val length = kotlin.math.sqrt(nx*nx + ny*ny + nz*nz).coerceAtLeast(0.0001f)
            nx /= length; ny /= length; nz /= length
            if (ny < 0f) { nx = -nx; ny = -ny; nz = -nz }
            val directional = (nx * -0.48f + ny * 0.78f + nz * 0.40f).coerceIn(0f, 1f)
            return (0.54f + directional * 0.42f + variation).coerceIn(0.48f, 1.08f)
        }
        for (ix in 0 until xSteps) {
            for (iz in 0 until zSteps) {
                val a = point(ix, iz)
                val b = point(ix + 1, iz)
                val d = point(ix, iz + 1)
                val e = point(ix + 1, iz + 1)
                val cool = 0.94f + 0.06f * sin(iz * 0.31f + seed)
                val variationA = 0.045f * sin(ix * 0.37f + iz * 0.23f + seed)
                val variationB = 0.045f * cos(ix * 0.29f - iz * 0.31f + seed)
                val shadeA = faceShade(a, b, e, variationA)
                val shadeB = faceShade(a, e, d, variationB)
                tri(a[0],a[1],a[2], b[0],b[1],b[2], e[0],e[1],e[2],
                    red*shadeA,green*shadeA,blue*cool*shadeA,0f)
                tri(a[0],a[1],a[2], e[0],e[1],e[2], d[0],d[1],d[2],
                    red*shadeB,green*shadeB,blue*cool*shadeB,0f)
            }
        }
    }

    private fun cylinder(x: Float, y: Float, z: Float, radius: Float, height: Float, r: Float, g: Float, b: Float) {
        val sides = 9
        for (i in 0 until sides) {
            val a = i * 6.2831853f / sides; val n = (i + 1) * 6.2831853f / sides
            val x1 = x + cos(a) * radius; val z1 = z + sin(a) * radius
            val x2 = x + cos(n) * radius; val z2 = z + sin(n) * radius
            tri(x1,y,z1,x2,y,z2,x2,y+height,z2,r,g,b,0f)
            tri(x1,y,z1,x2,y+height,z2,x1,y+height,z1,r*1.12f,g*1.08f,b,0f)
        }
    }

    private fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float,
                       r: Float, g: Float, b: Float, windAmount: Float) {
        val rings = 7; val slices = 12
        for (v in 0 until rings) {
            val p0 = -1.35f + v * 2.7f / rings
            val p1 = -1.35f + (v + 1) * 2.7f / rings
            for (u in 0 until slices) {
                val a0 = u * 6.2831853f / slices
                val a1 = (u + 1) * 6.2831853f / slices
                val x00 = cx + cos(p0) * cos(a0) * rx; val y00 = cy + sin(p0) * ry; val z00 = cz + cos(p0) * sin(a0) * rz
                val x10 = cx + cos(p0) * cos(a1) * rx; val y10 = y00; val z10 = cz + cos(p0) * sin(a1) * rz
                val x01 = cx + cos(p1) * cos(a0) * rx; val y01 = cy + sin(p1) * ry; val z01 = cz + cos(p1) * sin(a0) * rz
                val x11 = cx + cos(p1) * cos(a1) * rx; val y11 = y01; val z11 = cz + cos(p1) * sin(a1) * rz
                tri(x00,y00,z00,x10,y10,z10,x01,y01,z01,r,g,b,windAmount)
                tri(x10,y10,z10,x11,y11,z11,x01,y01,z01,r*1.04f,g*1.04f,b*1.04f,windAmount)
            }
        }
    }

    private fun quad(x0: Float, x1: Float, z0: Float, z1: Float, y: Float,
                     r: Float, g: Float, b: Float, w: Float) {
        tri(x0,y,z0,x1,y,z0,x1,y,z1,r,g,b,w)
        tri(x0,y,z0,x1,y,z1,x0,y,z1,r*1.08f,g*1.08f,b*1.08f,w)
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
                vec3 spring = vec3(0.56, 0.39, 0.48);
                vec3 summer = vec3(0.24, 0.43, 0.29);
                vec3 autumn = vec3(0.62, 0.34, 0.16);
                vec3 winter = vec3(0.34, 0.39, 0.46);
                vec3 seasonal = uSeason < 1.5 ? spring :
                                uSeason < 2.5 ? summer :
                                uSeason < 3.5 ? autumn : winter;
                foliage = mix(foliage, seasonal * (0.82 + vColor.g * 0.42), clamp(vFoliage, 0.0, 1.0));
                gl_FragColor = vec4(foliage, 0.96);
            }
        """
    }
}
