package com.focusdrive.app.gl

import android.opengl.GLES20

/**
 * Safe GLES 2.0 offscreen Framebuffer Object (RGBA color texture + 16-bit depth renderbuffer)
 * used for Depth of Field, Bloom, ACES Tone Mapping, and Color Grading post-processing.
 * Gracefully marks itself unavailable if any GPU/emulator rejects FBO creation.
 */
class PostProcessFbo {
    var fboId: Int = 0
        private set
    var colorTexId: Int = 0
        private set
    private var depthRbId: Int = 0
    var width: Int = 0
        private set
    var height: Int = 0
        private set
    var isReady: Boolean = false
        private set

    fun ensureSize(targetW: Int, targetH: Int) {
        if (targetW <= 0 || targetH <= 0) return
        if (isReady && width == targetW && height == targetH) return
        dispose()

        width = targetW
        height = targetH

        val fbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        fboId = fbos[0]

        val texs = IntArray(1)
        GLES20.glGenTextures(1, texs, 0)
        colorTexId = texs[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, colorTexId)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val rbs = IntArray(1)
        GLES20.glGenRenderbuffers(1, rbs, 0)
        depthRbId = rbs[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depthRbId)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, width, height)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, colorTexId, 0
        )
        GLES20.glFramebufferRenderbuffer(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT,
            GLES20.GL_RENDERBUFFER, depthRbId
        )

        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        isReady = (status == GLES20.GL_FRAMEBUFFER_COMPLETE)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)

        if (!isReady) {
            dispose()
        }
    }

    fun bind() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
    }

    fun unbind(screenW: Int, screenH: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, screenW, screenH)
    }

    fun dispose() {
        if (fboId != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            fboId = 0
        }
        if (colorTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(colorTexId), 0)
            colorTexId = 0
        }
        if (depthRbId != 0) {
            GLES20.glDeleteRenderbuffers(1, intArrayOf(depthRbId), 0)
            depthRbId = 0
        }
        isReady = false
        width = 0
        height = 0
    }
}
