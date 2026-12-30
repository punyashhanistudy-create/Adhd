package com.focusdrive.app.gl

import android.opengl.GLES20

/**
 * Clean GLES 2.0 / 3.0 compatible lighting shader with directional key light,
 * cyan rim light, emissive highlight tint, and exponential atmospheric fog.
 */
class ShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uEmissive: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uAlpha: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("Failed to link FocusDrive shader: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        programId = prog
        aPosition = GLES20.glGetAttribLocation(prog, "aPosition")
        aNormal = GLES20.glGetAttribLocation(prog, "aNormal")
        uMvp = GLES20.glGetUniformLocation(prog, "uMvp")
        uModel = GLES20.glGetUniformLocation(prog, "uModel")
        uColor = GLES20.glGetUniformLocation(prog, "uColor")
        uEmissive = GLES20.glGetUniformLocation(prog, "uEmissive")
        uFogColor = GLES20.glGetUniformLocation(prog, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(prog, "uFogDensity")
        uAlpha = GLES20.glGetUniformLocation(prog, "uAlpha")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    fun dispose() {
        GLES20.glDeleteProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile error: $log")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying float vDist;
            void main() {
                mat3 normalMat = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz);
                vNormal = normalize(normalMat * aNormal);
                vec4 clipPos = uMvp * vec4(aPosition, 1.0);
                vDist = abs(clipPos.z);
                gl_Position = clipPos;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uEmissive;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uAlpha;
            varying vec3 vNormal;
            varying float vDist;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 keyDir = normalize(vec3(0.45, 0.85, 0.50));
                vec3 rimDir = normalize(vec3(-0.55, 0.35, -0.75));
                float keyDiff = max(dot(n, keyDir), 0.0);
                float rimDiff = max(dot(n, rimDir), 0.0);
                float hemi = 0.28 + 0.16 * (n.y * 0.5 + 0.5);
                vec3 lit = uColor * (hemi + keyDiff * 0.72) + vec3(0.14, 0.80, 0.92) * rimDiff * 0.22 + uEmissive;
                float fogArg = vDist * uFogDensity;
                float fogFactor = 1.0 - exp(-(fogArg * fogArg));
                vec3 finalColor = mix(lit, uFogColor, clamp(fogFactor, 0.0, 1.0));
                gl_FragColor = vec4(finalColor, uAlpha);
            }
        """
    }
}
