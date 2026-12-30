package com.focusdrive.app.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates seamless procedural PBR texture maps on the GPU:
 * - Roughness map (micro-grain, wet specular streaks, panel joints)
 * - Displacement / height map (multi-octave FBM ridges for normal perturbation & relief)
 * - Ambient occlusion map (edge crevices, lane seam darkening, micro-pitting)
 * - Contact AO shadow disc (soft grounded shadow under vehicle & objects)
 * - Soft radial glow particle sprite (for sparks, thruster plumes, dust motes)
 */
class ProceduralTextures {
    val roughnessTexId: Int
    val displacementTexId: Int
    val aoTexId: Int
    val contactShadowTexId: Int
    val particleGlowTexId: Int

    init {
        roughnessTexId = createRoughnessTexture(256)
        displacementTexId = createDisplacementTexture(256)
        aoTexId = createAoTexture(256)
        contactShadowTexId = createContactShadowTexture(128)
        particleGlowTexId = createParticleGlowTexture(64)
    }

    fun dispose() {
        val ids = intArrayOf(
            roughnessTexId,
            displacementTexId,
            aoTexId,
            contactShadowTexId,
            particleGlowTexId
        )
        GLES20.glDeleteTextures(ids.size, ids, 0)
    }

    private fun hash2(ix: Int, iy: Int, period: Int): Float {
        val x = ((ix % period) + period) % period
        val y = ((iy % period) + period) % period
        var n = x * 374761393 + y * 668265263
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7FFFFFFF).toFloat() / 2147483647f
    }

    private fun tileNoise(u: Float, v: Float, period: Int): Float {
        val x = u * period
        val y = v * period
        val x0 = x.toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val n00 = hash2(x0, y0, period)
        val n10 = hash2(x0 + 1, y0, period)
        val n01 = hash2(x0, y0 + 1, period)
        val n11 = hash2(x0 + 1, y0 + 1, period)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun tileFbm(u: Float, v: Float, baseFreq: Int = 4): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = baseFreq
        var norm = 0f
        repeat(4) {
            sum += tileNoise(u, v, freq) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2
        }
        return sum / norm
    }

    private fun uploadRgba(size: Int, data: ByteArray, repeat: Boolean): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        val id = tex[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        val buf = ByteBuffer.allocateDirect(data.size)
        buf.put(data).position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            size, size, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf
        )
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return id
    }

    private fun toByte(v: Float): Byte = (v.coerceIn(0f, 1f) * 255f).toInt().toByte()

    private fun createRoughnessTexture(size: Int): Int {
        val out = ByteArray(size * size * 4)
        var i = 0
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grain = tileNoise(u, v, 32)
                val puddles = tileFbm(u * 1.0f, v * 0.5f, 4)
                val streak = 0.5f + 0.5f * sin(u * PI.toFloat() * 10f)
                // Glossy wet patches have low roughness (0.09), dry asphalt rougher (0.62)
                val puddleMask = ((puddles - 0.42f) / 0.24f).coerceIn(0f, 1f)
                val rough = (0.56f - puddleMask * 0.44f - streak * 0.08f + grain * 0.14f).coerceIn(0.08f, 0.85f)
                // Subtle transverse panel joints
                val seamU = abs(u - 0.5f)
                val seamV = min(v, 1f - v)
                val joint = if (seamV < 0.015f || abs(seamU - 0.5f) < 0.01f) 0.18f else 0f
                val r = toByte(rough + joint)
                out[i++] = r
                out[i++] = toByte(puddleMask) // Green channel doubles as wetness/clear-coat mask
                out[i++] = toByte(grain)      // Blue channel stores micro-grain sparkle
                out[i++] = 0xFF.toByte()
            }
        }
        return uploadRgba(size, out, repeat = true)
    }

    private fun createDisplacementTexture(size: Int): Int {
        val heights = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val fbm = tileFbm(u, v, 6)
                val ridge = 1f - abs(fbm * 2f - 1f)
                val micro = tileNoise(u, v, 24) * 0.22f
                val panelGroove = if (min(v, 1f - v) < 0.018f) -0.25f else 0f
                heights[y * size + x] = (fbm * 0.55f + ridge * 0.25f + micro + panelGroove).coerceIn(0f, 1f)
            }
        }
        val out = ByteArray(size * size * 4)
        var i = 0
        for (y in 0 until size) {
            val ym = (y - 1 + size) % size
            val yp = (y + 1) % size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val h = heights[y * size + x]
                val dx = (heights[y * size + xp] - heights[y * size + xm]) * 2.2f
                val dy = (heights[yp * size + x] - heights[ym * size + x]) * 2.2f
                // Pack tangent-space normal (RG) + displacement height (B)
                out[i++] = toByte(dx * 0.5f + 0.5f)
                out[i++] = toByte(dy * 0.5f + 0.5f)
                out[i++] = toByte(h)
                out[i++] = 0xFF.toByte()
            }
        }
        return uploadRgba(size, out, repeat = true)
    }

    private fun createAoTexture(size: Int): Int {
        val out = ByteArray(size * size * 4)
        var i = 0
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n = tileFbm(u, v, 8)
                val edgeU = min(u, 1f - u)
                val edgeV = min(v, 1f - v)
                // Darken panel edges and crevices for crisp Ambient Occlusion
                val creviceU = (edgeU / 0.08f).coerceIn(0f, 1f)
                val creviceV = (edgeV / 0.07f).coerceIn(0f, 1f)
                val crevice = 0.62f + 0.38f * min(creviceU, creviceV)
                val cavity = 0.78f + 0.22f * n
                val ao = (crevice * cavity).coerceIn(0.35f, 1f)
                val b = toByte(ao)
                out[i++] = b
                out[i++] = b
                out[i++] = b
                out[i++] = 0xFF.toByte()
            }
        }
        return uploadRgba(size, out, repeat = true)
    }

    private fun createContactShadowTexture(size: Int): Int {
        val out = ByteArray(size * size * 4)
        var i = 0
        for (y in 0 until size) {
            val dy = (y.toFloat() / (size - 1)) * 2f - 1f
            for (x in 0 until size) {
                val dx = (x.toFloat() / (size - 1)) * 2f - 1f
                val r = sqrt(dx * dx + dy * dy)
                val alpha = exp(-r * r * 3.4f) * (1f - (r - 0.85f).coerceIn(0f, 0.15f) / 0.15f)
                out[i++] = 0
                out[i++] = 0
                out[i++] = 0
                out[i++] = toByte(max(0f, alpha) * 0.72f)
            }
        }
        return uploadRgba(size, out, repeat = false)
    }

    private fun createParticleGlowTexture(size: Int): Int {
        val out = ByteArray(size * size * 4)
        var i = 0
        for (y in 0 until size) {
            val dy = (y.toFloat() / (size - 1)) * 2f - 1f
            for (x in 0 until size) {
                val dx = (x.toFloat() / (size - 1)) * 2f - 1f
                val r = sqrt(dx * dx + dy * dy)
                val core = exp(-r * r * 14f)
                val halo = exp(-r * r * 3.6f) * 0.55f
                val intensity = (core + halo) * (1f - (r - 0.8f).coerceIn(0f, 0.2f) / 0.2f)
                val c = toByte(intensity)
                val a = toByte(min(1f, intensity * 1.15f))
                out[i++] = c
                out[i++] = c
                out[i++] = c
                out[i++] = a
            }
        }
        return uploadRgba(size, out, repeat = false)
    }
}
