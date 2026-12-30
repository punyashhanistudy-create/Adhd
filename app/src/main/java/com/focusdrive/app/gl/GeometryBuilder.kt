package com.focusdrive.app.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex buffer: position (3) + normal (3) + texCoord (2) = 8 floats / 32 bytes.
 */
class MeshData(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 8
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun draw(aPosition: Int, aNormal: Int, aTexCoord: Int) {
        val stride = 32
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, stride, buffer)

        if (aNormal >= 0) {
            buffer.position(3)
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buffer)
        }

        if (aTexCoord >= 0) {
            buffer.position(6)
            GLES20.glEnableVertexAttribArray(aTexCoord)
            GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, stride, buffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    fun drawPosUv(aPosition: Int, aTexCoord: Int) = draw(aPosition, -1, aTexCoord)
}

object GeometryBuilder {
    private fun pushVert(
        out: MutableList<Float>,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float
    ) {
        out.add(x); out.add(y); out.add(z)
        out.add(nx); out.add(ny); out.add(nz)
        out.add(u); out.add(v)
    }

    private fun pushQuad(
        out: MutableList<Float>,
        ax: Float, ay: Float, az: Float, au: Float, av: Float,
        bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
        cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
        dx: Float, dy: Float, dz: Float, du: Float, dv: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        pushVert(out, ax, ay, az, nx, ny, nz, au, av)
        pushVert(out, bx, by, bz, nx, ny, nz, bu, bv)
        pushVert(out, cx, cy, cz, nx, ny, nz, cu, cv)
        pushVert(out, ax, ay, az, nx, ny, nz, au, av)
        pushVert(out, cx, cy, cz, nx, ny, nz, cu, cv)
        pushVert(out, dx, dy, dz, nx, ny, nz, du, dv)
    }

    fun createBox(): MeshData {
        val out = mutableListOf<Float>()
        val s = 0.5f
        pushQuad(out, -s, -s, s, 0f, 0f, s, -s, s, 1f, 0f, s, s, s, 1f, 1f, -s, s, s, 0f, 1f, 0f, 0f, 1f)
        pushQuad(out, s, -s, -s, 0f, 0f, -s, -s, -s, 1f, 0f, -s, s, -s, 1f, 1f, s, s, -s, 0f, 1f, 0f, 0f, -1f)
        pushQuad(out, -s, s, s, 0f, 0f, s, s, s, 1f, 0f, s, s, -s, 1f, 1f, -s, s, -s, 0f, 1f, 0f, 1f, 0f)
        pushQuad(out, -s, -s, -s, 0f, 0f, s, -s, -s, 1f, 0f, s, -s, s, 1f, 1f, -s, -s, s, 0f, 1f, 0f, -1f, 0f)
        pushQuad(out, s, -s, s, 0f, 0f, s, -s, -s, 1f, 0f, s, s, -s, 1f, 1f, s, s, s, 0f, 1f, 1f, 0f, 0f)
        pushQuad(out, -s, -s, -s, 0f, 0f, -s, -s, s, 1f, 0f, -s, s, s, 1f, 1f, -s, s, -s, 0f, 1f, -1f, 0f, 0f)
        return MeshData(out.toFloatArray())
    }

    /** Subdivided road deck plane in XZ centered at origin so vertex displacement ripples smoothly. */
    fun createTrackDeck(segmentsX: Int = 14, segmentsZ: Int = 36): MeshData {
        val out = mutableListOf<Float>()
        for (iz in 0 until segmentsZ) {
            val v0 = iz.toFloat() / segmentsZ
            val v1 = (iz + 1).toFloat() / segmentsZ
            val z0 = -0.5f + v0
            val z1 = -0.5f + v1
            for (ix in 0 until segmentsX) {
                val u0 = ix.toFloat() / segmentsX
                val u1 = (ix + 1).toFloat() / segmentsX
                val x0 = -0.5f + u0
                val x1 = -0.5f + u1
                pushQuad(
                    out,
                    x0, 0f, z1, u0 * 2f, v1 * 12f,
                    x1, 0f, z1, u1 * 2f, v1 * 12f,
                    x1, 0f, z0, u1 * 2f, v0 * 12f,
                    x0, 0f, z0, u0 * 2f, v0 * 12f,
                    0f, 1f, 0f
                )
            }
        }
        return MeshData(out.toFloatArray())
    }

    fun createSphere(radius: Float = 0.58f, stacks: Int = 14, slices: Int = 22): MeshData {
        val out = mutableListOf<Float>()
        for (i in 0 until stacks) {
            val v1 = i.toFloat() / stacks
            val v2 = (i + 1).toFloat() / stacks
            val phi1 = v1 * PI
            val phi2 = v2 * PI
            for (j in 0 until slices) {
                val u1 = j.toFloat() / slices
                val u2 = (j + 1).toFloat() / slices
                val th1 = u1 * 2.0 * PI
                val th2 = u2 * 2.0 * PI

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

                pushVert(out, p1x * radius, p1y * radius, p1z * radius, p1x, p1y, p1z, u1, v1)
                pushVert(out, p2x * radius, p2y * radius, p2z * radius, p2x, p2y, p2z, u1, v2)
                pushVert(out, p3x * radius, p3y * radius, p3z * radius, p3x, p3y, p3z, u2, v2)

                pushVert(out, p1x * radius, p1y * radius, p1z * radius, p1x, p1y, p1z, u1, v1)
                pushVert(out, p3x * radius, p3y * radius, p3z * radius, p3x, p3y, p3z, u2, v2)
                pushVert(out, p4x * radius, p4y * radius, p4z * radius, p4x, p4y, p4z, u2, v1)
            }
        }
        return MeshData(out.toFloatArray())
    }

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
            val u0 = i.toFloat() / sides
            val u1 = (i + 1).toFloat() / sides

            val am = (a1 + a2) / 2.0
            val nx = cos(am).toFloat()
            val nz = sin(am).toFloat()
            pushQuad(out, x1, -hy, z1, u0, 0f, x2, -hy, z2, u1, 0f, x2, hy, z2, u1, 1f, x1, hy, z1, u0, 1f, nx, 0f, nz)
            pushVert(out, 0f, hy, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            pushVert(out, x1, hy, z1, 0f, 1f, 0f, 0.5f + cos(a1).toFloat() * 0.5f, 0.5f + sin(a1).toFloat() * 0.5f)
            pushVert(out, x2, hy, z2, 0f, 1f, 0f, 0.5f + cos(a2).toFloat() * 0.5f, 0.5f + sin(a2).toFloat() * 0.5f)

            pushVert(out, 0f, -hy, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            pushVert(out, x2, -hy, z2, 0f, -1f, 0f, 0.5f + cos(a2).toFloat() * 0.5f, 0.5f + sin(a2).toFloat() * 0.5f)
            pushVert(out, x1, -hy, z1, 0f, -1f, 0f, 0.5f + cos(a1).toFloat() * 0.5f, 0.5f + sin(a1).toFloat() * 0.5f)
        }
        return MeshData(out.toFloatArray())
    }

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
            pushVert(out, top[0], top[1], top[2], nx / lenTop, 0.5f / lenTop, nz / lenTop, 0.5f, 1f)
            pushVert(out, b[0], b[1], b[2], nx / lenTop, 0.5f / lenTop, nz / lenTop, 1f, 0f)
            pushVert(out, a[0], a[1], a[2], nx / lenTop, 0.5f / lenTop, nz / lenTop, 0f, 0f)

            pushVert(out, bot[0], bot[1], bot[2], nx / lenTop, -0.5f / lenTop, nz / lenTop, 0.5f, 0f)
            pushVert(out, a[0], a[1], a[2], nx / lenTop, -0.5f / lenTop, nz / lenTop, 0f, 1f)
            pushVert(out, b[0], b[1], b[2], nx / lenTop, -0.5f / lenTop, nz / lenTop, 1f, 1f)
        }
        return MeshData(out.toFloatArray())
    }

    fun createNoseCone(): MeshData {
        val out = mutableListOf<Float>()
        val tip = floatArrayOf(0f, 0.08f, -1.55f)
        val bl = floatArrayOf(-0.62f, -0.18f, 0.65f)
        val br = floatArrayOf(0.62f, -0.18f, 0.65f)
        val tr = floatArrayOf(0.42f, 0.28f, 0.65f)
        val tl = floatArrayOf(-0.42f, 0.28f, 0.65f)

        pushVert(out, tip[0], tip[1], tip[2], 0f, 0.92f, -0.35f, 0.5f, 1f)
        pushVert(out, tr[0], tr[1], tr[2], 0f, 0.92f, -0.35f, 1f, 0f)
        pushVert(out, tl[0], tl[1], tl[2], 0f, 0.92f, -0.35f, 0f, 0f)

        pushVert(out, tip[0], tip[1], tip[2], 0.92f, 0.25f, -0.2f, 0.5f, 1f)
        pushVert(out, br[0], br[1], br[2], 0.92f, 0.25f, -0.2f, 1f, 0f)
        pushVert(out, tr[0], tr[1], tr[2], 0.92f, 0.25f, -0.2f, 0f, 0f)

        pushVert(out, tip[0], tip[1], tip[2], -0.92f, 0.25f, -0.2f, 0.5f, 1f)
        pushVert(out, tl[0], tl[1], tl[2], -0.92f, 0.25f, -0.2f, 1f, 0f)
        pushVert(out, bl[0], bl[1], bl[2], -0.92f, 0.25f, -0.2f, 0f, 0f)

        pushVert(out, tip[0], tip[1], tip[2], 0f, -0.95f, -0.2f, 0.5f, 1f)
        pushVert(out, bl[0], bl[1], bl[2], 0f, -0.95f, -0.2f, 0f, 0f)
        pushVert(out, br[0], br[1], br[2], 0f, -0.95f, -0.2f, 1f, 0f)

        pushQuad(out, bl[0], bl[1], bl[2], 0f, 0f, tl[0], tl[1], tl[2], 0f, 1f, tr[0], tr[1], tr[2], 1f, 1f, br[0], br[1], br[2], 1f, 0f, 0f, 0f, 1f)
        return MeshData(out.toFloatArray())
    }

    /** Fullscreen NDC quad for HDRI Sky dome and Post-Processing passes. */
    fun createFullscreenQuad(): MeshData {
        val out = mutableListOf<Float>()
        pushQuad(
            out,
            -1f, -1f, 0f, 0f, 0f,
            1f, -1f, 0f, 1f, 0f,
            1f, 1f, 0f, 1f, 1f,
            -1f, 1f, 0f, 0f, 1f,
            0f, 0f, 1f
        )
        return MeshData(out.toFloatArray())
    }

    /** Flat XY quad for additive soft particles, volumetric gate cones, and billboards. */
    fun createBillboardQuad(): MeshData {
        val out = mutableListOf<Float>()
        pushQuad(
            out,
            -0.5f, -0.5f, 0f, 0f, 0f,
            0.5f, -0.5f, 0f, 1f, 0f,
            0.5f, 0.5f, 0f, 1f, 1f,
            -0.5f, 0.5f, 0f, 0f, 1f,
            0f, 0f, 1f
        )
        return MeshData(out.toFloatArray())
    }

    /** Flat XZ quad for contact AO shadow discs under hovercraft & entities. */
    fun createGroundQuad(): MeshData {
        val out = mutableListOf<Float>()
        pushQuad(
            out,
            -0.5f, 0f, 0.5f, 0f, 1f,
            0.5f, 0f, 0.5f, 1f, 1f,
            0.5f, 0f, -0.5f, 1f, 0f,
            -0.5f, 0f, -0.5f, 0f, 0f,
            0f, 1f, 0f
        )
        return MeshData(out.toFloatArray())
    }

    /** Horizontal XZ ring for rule-switch & target-collection shockwaves. */
    fun createRing(innerR: Float = 0.72f, outerR: Float = 1.0f, segments: Int = 32): MeshData {
        val out = mutableListOf<Float>()
        for (i in 0 until segments) {
            val a1 = (i.toDouble() / segments) * 2.0 * PI
            val a2 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val c2 = cos(a2).toFloat(); val s2 = sin(a2).toFloat()
            pushQuad(
                out,
                c1 * innerR, 0f, s1 * innerR, 0.5f, 0.5f,
                c1 * outerR, 0f, s1 * outerR, 0.5f, 0.5f,
                c2 * outerR, 0f, s2 * outerR, 0.5f, 0.5f,
                c2 * innerR, 0f, s2 * innerR, 0.5f, 0.5f,
                0f, 1f, 0f
            )
        }
        return MeshData(out.toFloatArray())
    }
}
