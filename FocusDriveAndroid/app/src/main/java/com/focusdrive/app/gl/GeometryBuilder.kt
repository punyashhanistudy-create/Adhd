package com.focusdrive.app.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshData(positionsAndNormals: FloatArray) {
    val vertexCount: Int = positionsAndNormals.size / 6
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(positionsAndNormals.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(positionsAndNormals)
            position(0)
        }

    fun draw(shader: ShaderProgram) {
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, 24, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, 24, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

object GeometryBuilder {
    private fun pushTri(
        out: MutableList<Float>,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        out.add(ax); out.add(ay); out.add(az); out.add(nx); out.add(ny); out.add(nz)
        out.add(bx); out.add(by); out.add(bz); out.add(nx); out.add(ny); out.add(nz)
        out.add(cx); out.add(cy); out.add(cz); out.add(nx); out.add(ny); out.add(nz)
    }

    private fun pushQuad(
        out: MutableList<Float>,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        pushTri(out, ax, ay, az, bx, by, bz, cx, cy, cz, nx, ny, nz)
        pushTri(out, ax, ay, az, cx, cy, cz, dx, dy, dz, nx, ny, nz)
    }

    /** Unit cube centered at origin with outward face normals. */
    fun createBox(): MeshData {
        val out = mutableListOf<Float>()
        val s = 0.5f
        // Front (+Z)
        pushQuad(out, -s, -s, s, s, -s, s, s, s, s, -s, s, s, 0f, 0f, 1f)
        // Back (-Z)
        pushQuad(out, s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s, 0f, 0f, -1f)
        // Top (+Y)
        pushQuad(out, -s, s, s, s, s, s, s, s, -s, -s, s, -s, 0f, 1f, 0f)
        // Bottom (-Y)
        pushQuad(out, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, 0f, -1f, 0f)
        // Right (+X)
        pushQuad(out, s, -s, s, s, -s, -s, s, s, -s, s, s, s, 1f, 0f, 0f)
        // Left (-X)
        pushQuad(out, -s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -1f, 0f, 0f)
        return MeshData(out.toFloatArray())
    }

    /** Smooth low-poly sphere for target/distractor orbs and canopy. */
    fun createSphere(radius: Float = 0.58f, stacks: Int = 10, slices: Int = 16): MeshData {
        val out = mutableListOf<Float>()
        for (i in 0 until stacks) {
            val phi1 = (i.toDouble() / stacks) * PI
            val phi2 = ((i + 1).toDouble() / stacks) * PI
            for (j in 0 until slices) {
                val th1 = (j.toDouble() / slices) * 2.0 * PI
                val th2 = ((j + 1).toDouble() / slices) * 2.0 * PI

                val p1x = (sin(phi1) * cos(th1)).toFloat()
                val p1y = cos(phi1).toFloat()
                val p1z = (sin(phi1) * sin(th1)).toFloat()

                val p2x = (sin(phi2) * cos(th1)).toFloat()
                val p2y = cos(phi2).toFloat()
                val p2z = (sin(phi2) * sin(th1)).toFloat()

                val p3x = (sin(phi2) * cos(th2)).toFloat()
                val p3y = cos(phi2).toFloat()
                val p3z = (sin(phi2) * sin(th2)).toFloat()

                val p4x = (sin(phi1) * cos(th2)).toFloat()
                val p4y = cos(phi1).toFloat()
                val p4z = (sin(phi1) * sin(th2)).toFloat()

                out.add(p1x * radius); out.add(p1y * radius); out.add(p1z * radius); out.add(p1x); out.add(p1y); out.add(p1z)
                out.add(p2x * radius); out.add(p2y * radius); out.add(p2z * radius); out.add(p2x); out.add(p2y); out.add(p2z)
                out.add(p3x * radius); out.add(p3y * radius); out.add(p3z * radius); out.add(p3x); out.add(p3y); out.add(p3z)

                out.add(p1x * radius); out.add(p1y * radius); out.add(p1z * radius); out.add(p1x); out.add(p1y); out.add(p1z)
                out.add(p3x * radius); out.add(p3y * radius); out.add(p3z * radius); out.add(p3x); out.add(p3y); out.add(p3z)
                out.add(p4x * radius); out.add(p4y * radius); out.add(p4z * radius); out.add(p4x); out.add(p4y); out.add(p4z)
            }
        }
        return MeshData(out.toFloatArray())
    }

    /** N-sided prism (6 = hex prism, 8 = No-Go octagon). */
    fun createPrism(sides: Int, radius: Float, height: Float): MeshData {
        val out = mutableListOf<Float>()
        val hy = height / 2f
        for (i in 0 until sides) {
            val a1 = (i.toDouble() / sides) * 2.0 * PI
            val a2 = ((i + 1).toDouble() / sides) * 2.0 * PI
            val x1 = (cos(a1) * radius).toFloat()
            val z1 = (sin(a1) * radius).toFloat()
            val x2 = (cos(a2) * radius).toFloat()
            val z2 = (sin(a2) * radius).toFloat()

            // Side face normal
            val am = (a1 + a2) / 2.0
            val nx = cos(am).toFloat()
            val nz = sin(am).toFloat()
            pushQuad(out, x1, -hy, z1, x2, -hy, z2, x2, hy, z2, x1, hy, z1, nx, 0f, nz)
            // Top & bottom caps
            pushTri(out, 0f, hy, 0f, x1, hy, z1, x2, hy, z2, 0f, 1f, 0f)
            pushTri(out, 0f, -hy, 0f, x2, -hy, z2, x1, -hy, z1, 0f, -1f, 0f)
        }
        return MeshData(out.toFloatArray())
    }

    /** Octahedron diamond shape for Amber Diamond stimuli and particles. */
    fun createOctahedron(radius: Float = 0.65f, heightScale: Float = 1.25f): MeshData {
        val out = mutableListOf<Float>()
        val top = floatArrayOf(0f, radius * heightScale, 0f)
        val bot = floatArrayOf(0f, -radius * heightScale, 0f)
        val ring = arrayOf(
            floatArrayOf(radius, 0f, 0f),
            floatArrayOf(0f, 0f, radius),
            floatArrayOf(-radius, 0f, 0f),
            floatArrayOf(0f, 0f, -radius)
        )
        for (i in 0 until 4) {
            val a = ring[i]
            val b = ring[(i + 1) % 4]
            val nx = (a[0] + b[0]) * 0.5f
            val nz = (a[2] + b[2]) * 0.5f
            val lenTop = sqrt(nx * nx + 0.5f * 0.5f + nz * nz).coerceAtLeast(0.001f)
            pushTri(out, top[0], top[1], top[2], b[0], b[1], b[2], a[0], a[1], a[2], nx / lenTop, 0.5f / lenTop, nz / lenTop)
            pushTri(out, bot[0], bot[1], bot[2], a[0], a[1], a[2], b[0], b[1], b[2], nx / lenTop, -0.5f / lenTop, nz / lenTop)
        }
        return MeshData(out.toFloatArray())
    }

    /** Forward-pointing (-Z) cone/nose for player hover-vehicle. */
    fun createNoseCone(): MeshData {
        val out = mutableListOf<Float>()
        val tip = floatArrayOf(0f, 0.08f, -1.55f)
        val bl = floatArrayOf(-0.62f, -0.18f, 0.65f)
        val br = floatArrayOf(0.62f, -0.18f, 0.65f)
        val tr = floatArrayOf(0.42f, 0.28f, 0.65f)
        val tl = floatArrayOf(-0.42f, 0.28f, 0.65f)

        pushTri(out, tip[0], tip[1], tip[2], tr[0], tr[1], tr[2], tl[0], tl[1], tl[2], 0f, 0.92f, -0.35f)
        pushTri(out, tip[0], tip[1], tip[2], br[0], br[1], br[2], tr[0], tr[1], tr[2], 0.92f, 0.25f, -0.2f)
        pushTri(out, tip[0], tip[1], tip[2], tl[0], tl[1], tl[2], bl[0], bl[1], bl[2], -0.92f, 0.25f, -0.2f)
        pushTri(out, tip[0], tip[1], tip[2], bl[0], bl[1], bl[2], br[0], br[1], br[2], 0f, -0.95f, -0.2f)
        pushQuad(out, bl[0], bl[1], bl[2], tl[0], tl[1], tl[2], tr[0], tr[1], tr[2], br[0], br[1], br[2], 0f, 0f, 1f)
        return MeshData(out.toFloatArray())
    }
}
