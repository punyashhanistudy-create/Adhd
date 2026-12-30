package com.focusdrive.app.gl

import android.opengl.GLES20

private fun compileShaderProgram(vertexSrc: String, fragmentSrc: String, label: String): Int {
    fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile error ($label): $log")
        }
        return shader
    }

    val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
    val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val linkStatus = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
    if (linkStatus[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(prog)
        GLES20.glDeleteProgram(prog)
        throw RuntimeException("Program link error ($label): $log")
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return prog
}

/**
 * Procedural HDRI sky dome shader with atmospheric scattering, sun corona disk,
 * drifting volumetric nebula/cloud bands, and subtle upper-sky starfield.
 */
class HdriSkyShader {
    val programId = compileShaderProgram(VS, FS, "HdriSky")
    val aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
    val aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
    val uTime = GLES20.glGetUniformLocation(programId, "uTime")
    val uAspect = GLES20.glGetUniformLocation(programId, "uAspect")
    val uZenith = GLES20.glGetUniformLocation(programId, "uZenith")
    val uHorizon = GLES20.glGetUniformLocation(programId, "uHorizon")
    val uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
    val uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
    val uCamYaw = GLES20.glGetUniformLocation(programId, "uCamYaw")
    val uVolumetric = GLES20.glGetUniformLocation(programId, "uVolumetric")

    fun use() = GLES20.glUseProgram(programId)
    fun dispose() = GLES20.glDeleteProgram(programId)

    companion object {
        private const val VS = """
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord;
                gl_Position = vec4(aPosition.xy, 0.999, 1.0);
            }
        """

        private const val FS = """
            precision mediump float;
            varying vec2 vUv;
            uniform float uTime;
            uniform float uAspect;
            uniform vec3 uZenith;
            uniform vec3 uHorizon;
            uniform vec3 uSunColor;
            uniform vec3 uSunDir;
            uniform float uCamYaw;
            uniform float uVolumetric;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                    mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
                    u.y
                );
            }

            float fbm(vec2 p) {
                float s = 0.0;
                float a = 0.5;
                for (int i = 0; i < 3; i++) {
                    s += vnoise(p) * a;
                    p = p * 2.05 + vec2(1.7, 9.2);
                    a *= 0.5;
                }
                return s;
            }

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 dir = normalize(vec3(ndc.x * uAspect * 0.72 + uCamYaw * 0.25, ndc.y * 0.58 + 0.14, -1.0));
                float elev = clamp(dir.y, -0.25, 1.0);
                float hMix = pow(clamp(1.0 - max(elev, 0.0), 0.0, 1.0), 2.1);

                vec3 sky = mix(uZenith, uHorizon, hMix);

                // Equirectangular HDRI cloud / nebula bands
                vec2 skyUv = vec2(atan(dir.x, -dir.z) * 0.95 + uTime * 0.012, max(elev, 0.02) * 3.8);
                float clouds = fbm(skyUv * vec2(1.6, 2.2) + vec2(uTime * 0.018, 0.0));
                float cloudMask = smoothstep(0.42, 0.80, clouds) * smoothstep(0.02, 0.35, elev) * (1.0 - smoothstep(0.75, 1.0, elev));
                sky += mix(uHorizon, uSunColor, 0.35) * cloudMask * 0.28;

                // Crisp upper-sky starfield
                vec2 starCell = floor(vec2(dir.x * 110.0 + uCamYaw * 12.0, dir.y * 95.0));
                float st = hash(starCell);
                float starTwinkle = 0.65 + 0.35 * sin(uTime * 2.4 + st * 40.0);
                float starMask = step(0.9935, st) * smoothstep(0.18, 0.55, elev);
                sky += vec3(0.75, 0.88, 1.0) * starMask * starTwinkle * 0.9;

                // HDRI sun disk + Rayleigh/Mie scattering corona
                vec3 sunN = normalize(uSunDir);
                float sunDot = max(dot(dir, sunN), 0.0);
                float mieGlow = pow(sunDot, 5.0) * 0.42 + pow(sunDot, 28.0) * 0.85;
                float sunDisk = smoothstep(0.992, 0.9975, sunDot) * 2.2;
                sky += uSunColor * (mieGlow * (0.65 + 0.55 * uVolumetric) + sunDisk);

                // Subtle horizon volumetric haze band
                float horizonBand = exp(-abs(dir.y - 0.015) * 13.0);
                sky += mix(uHorizon, uSunColor, pow(sunDot, 2.0) * 0.5) * horizonBand * (0.25 + 0.45 * uVolumetric);

                // Below horizon fade into dark ground reflection floor
                if (dir.y < 0.0) {
                    sky = mix(uHorizon * 0.55, uZenith * 0.25, clamp(-dir.y * 3.0, 0.0, 1.0));
                }

                gl_FragColor = vec4(sky, 1.0);
            }
        """
    }
}

/**
 * Physically-based GGX Cook-Torrance shader with:
 * - Procedural displacement & normal perturbation map
 * - Roughness map modulating specular lobe width & wetness
 * - Ambient occlusion map + analytic ground contact AO
 * - Dual-lobe clear coat specular reflection
 * - Analytic HDRI sky-dome IBL reflections
 * - Height-based volumetric fog with forward Mie sun scattering
 * - Planar reflection pass support (inverted normals + ripple distortion)
 */
class ShaderProgram {
    val programId = compileShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER, "PBR")
    val aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
    val aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
    val aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

    val uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
    val uModel = GLES20.glGetUniformLocation(programId, "uModel")
    val uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
    val uTime = GLES20.glGetUniformLocation(programId, "uTime")

    val uColor = GLES20.glGetUniformLocation(programId, "uColor")
    val uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
    val uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")

    val uRoughness = GLES20.glGetUniformLocation(programId, "uRoughness")
    val uMetallic = GLES20.glGetUniformLocation(programId, "uMetallic")
    val uClearCoat = GLES20.glGetUniformLocation(programId, "uClearCoat")
    val uClearCoatRoughness = GLES20.glGetUniformLocation(programId, "uClearCoatRoughness")
    val uDispStrength = GLES20.glGetUniformLocation(programId, "uDispStrength")
    val uUvScale = GLES20.glGetUniformLocation(programId, "uUvScale")
    val uUvOffset = GLES20.glGetUniformLocation(programId, "uUvOffset")
    val uUseMaps = GLES20.glGetUniformLocation(programId, "uUseMaps")
    val uIsMirrorPass = GLES20.glGetUniformLocation(programId, "uIsMirrorPass")

    val uRoughnessMap = GLES20.glGetUniformLocation(programId, "uRoughnessMap")
    val uDispMap = GLES20.glGetUniformLocation(programId, "uDispMap")
    val uAoMap = GLES20.glGetUniformLocation(programId, "uAoMap")

    val uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
    val uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
    val uVolumetric = GLES20.glGetUniformLocation(programId, "uVolumetric")
    val uZenith = GLES20.glGetUniformLocation(programId, "uZenith")
    val uHorizon = GLES20.glGetUniformLocation(programId, "uHorizon")
    val uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
    val uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
    val uAccentColor = GLES20.glGetUniformLocation(programId, "uAccentColor")

    fun use() = GLES20.glUseProgram(programId)
    fun dispose() = GLES20.glDeleteProgram(programId)

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mediump float uTime;
            uniform float uDispStrength;
            uniform mediump float uIsMirrorPass;
            uniform vec2 uUvScale;
            uniform vec2 uUvOffset;

            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;

            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying float vDist;

            void main() {
                vec3 displacedPos = aPosition;
                vec3 localN = aNormal;

                // Analytic vertex displacement mapping (ripples track deck & energizes hero meshes safely on GLES 2.0)
                if (uDispStrength > 0.0001) {
                    vec2 wp = aPosition.xz + uUvOffset * 0.6;
                    float wave1 = sin(wp.x * 9.0 + uTime * 2.2) * cos(wp.y * 16.0 - uTime * 3.4);
                    float wave2 = sin(wp.x * 21.0 - wp.y * 11.0 + uTime * 1.6) * 0.45;
                    displacedPos += localN * (wave1 + wave2) * uDispStrength;
                }

                vec4 worldPos = uModel * vec4(displacedPos, 1.0);
                // Subtle ripple wobble during planar reflection pass
                if (uIsMirrorPass > 0.5) {
                    worldPos.x += sin(worldPos.z * 0.9 + uTime * 4.2) * 0.035;
                }

                mat3 normalMat = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz);
                vNormal = normalize(normalMat * localN);
                vWorldPos = worldPos.xyz;
                vUv = aTexCoord * uUvScale + uUvOffset;

                vec4 clipPos = uMvp * vec4(displacedPos, 1.0);
                vDist = abs(clipPos.z);
                gl_Position = clipPos;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform sampler2D uRoughnessMap;
            uniform sampler2D uDispMap;
            uniform sampler2D uAoMap;

            uniform vec3 uCamPos;
            uniform float uTime;
            uniform vec3 uColor;
            uniform vec3 uEmissive;
            uniform float uAlpha;

            uniform float uRoughness;
            uniform float uMetallic;
            uniform float uClearCoat;
            uniform float uClearCoatRoughness;
            uniform float uUseMaps;
            uniform float uIsMirrorPass;

            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uVolumetric;
            uniform vec3 uZenith;
            uniform vec3 uHorizon;
            uniform vec3 uSunColor;
            uniform vec3 uSunDir;
            uniform vec3 uAccentColor;

            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying float vDist;

            // Analytic HDRI IBL sampling mirroring the sky dome shader
            vec3 sampleHdri(vec3 r, float rough) {
                float elev = clamp(r.y, -0.3, 1.0);
                float hMix = pow(clamp(1.0 - max(elev, 0.0), 0.0, 1.0), 1.8);
                vec3 sky = mix(uZenith, uHorizon, hMix);
                if (r.y < 0.0) {
                    sky = mix(uHorizon * 0.45, uAccentColor * 0.14, clamp(-r.y * 2.5, 0.0, 1.0));
                }
                vec3 sunN = normalize(uSunDir);
                float specExp = mix(42.0, 3.0, clamp(rough, 0.0, 1.0));
                float sunSpec = pow(max(dot(r, sunN), 0.0), specExp);
                sky += uSunColor * sunSpec * (1.25 - rough * 0.75);
                return sky;
            }

            float ggxDistribution(float NdotH, float alpha) {
                float a2 = max(alpha * alpha, 0.0004);
                float denom = (NdotH * NdotH * (a2 - 1.0) + 1.0);
                return a2 / max(3.14159265 * denom * denom, 0.0004);
            }

            vec3 fresnelSchlick(float cosTheta, vec3 F0) {
                return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 L = normalize(uSunDir);

                float rough = clamp(uRoughness, 0.06, 0.95);
                float wetness = 0.0;
                float ao = 1.0;

                if (uUseMaps > 0.5) {
                    vec3 rSample = texture2D(uRoughnessMap, vUv).rgb;
                    rough = clamp(uRoughness * (0.55 + rSample.r * 0.95), 0.06, 0.96);
                    wetness = rSample.g;

                    // Displacement/normal map perturbation for micro-surface bump relief
                    vec3 dSample = texture2D(uDispMap, vUv).rgb;
                    vec3 perturb = (dSample * 2.0 - 1.0);
                    float bumpScale = mix(0.28, 0.07, wetness);
                    N = normalize(N + vec3(perturb.x * bumpScale, 0.0, perturb.y * bumpScale));

                    // Ambient occlusion texture darkening in crevices & seams
                    ao = mix(0.45, 1.0, texture2D(uAoMap, vUv).r);
                }

                // Height-based contact AO near track deck
                float groundAo = mix(0.68, 1.0, smoothstep(-0.1, 1.4, max(vWorldPos.y, 0.0)));
                ao *= groundAo;

                vec3 H = normalize(L + V);
                float NdotL = max(dot(N, L), 0.0);
                float NdotV = max(dot(N, V), 0.001);
                float NdotH = max(dot(N, H), 0.0);
                float HdotV = max(dot(H, V), 0.0);

                // Base Cook-Torrance specular BRDF
                vec3 F0 = mix(vec3(0.04), uColor, uMetallic);
                float alpha = rough * rough;
                float D = ggxDistribution(NdotH, alpha);
                float k = (rough + 1.0);
                k = (k * k) / 8.0;
                float G = (NdotL / (NdotL * (1.0 - k) + k)) * (NdotV / (NdotV * (1.0 - k) + k));
                vec3 F = fresnelSchlick(HdotV, F0);
                vec3 specular = (D * G * F) / max(4.0 * NdotL * NdotV, 0.001);
                vec3 kD = (1.0 - F) * (1.0 - uMetallic);

                // Dual-lobe Clear Coat specular (boosted on wet track patches & hero craft)
                float ccStrength = clamp(uClearCoat + wetness * 0.45, 0.0, 1.0);
                float ccRough = clamp(uClearCoatRoughness, 0.05, 0.5);
                float ccD = ggxDistribution(NdotH, ccRough * ccRough);
                vec3 ccF = fresnelSchlick(HdotV, vec3(0.04)) * ccStrength;
                vec3 clearCoatSpec = vec3(ccD * 0.25) * ccF;

                // Direct key light + subtle cyan/theme rim fill
                vec3 directLight = (kD * uColor / 3.14159265 + specular) * uSunColor * NdotL * 1.65;
                directLight += clearCoatSpec * uSunColor * NdotL * 1.25;

                // Accent corridor rim bounce
                vec3 rimDir = normalize(vec3(-0.65, 0.42, -0.55));
                float rimDiff = max(dot(N, rimDir), 0.0);
                float rimFresnel = pow(clamp(1.0 - NdotV, 0.0, 1.0), 3.0);
                vec3 rimLight = uAccentColor * (rimDiff * 0.26 + rimFresnel * 0.24);

                // HDRI sky-dome IBL diffuse + specular reflection
                vec3 R = reflect(-V, N);
                vec3 envDiffuse = sampleHdri(N, 0.85) * 0.42;
                vec3 envSpec = sampleHdri(R, rough) * fresnelSchlick(NdotV, F0);
                vec3 ccEnvSpec = sampleHdri(R, ccRough) * fresnelSchlick(NdotV, vec3(0.04)) * ccStrength * 0.85;

                vec3 ambient = (kD * uColor * envDiffuse + envSpec * 0.85 + ccEnvSpec) * ao;
                vec3 lit = ambient + directLight + rimLight + uEmissive;

                // Volumetric height-based exponential fog + forward Mie sun scattering
                float fogHeightFactor = exp(-max(vWorldPos.y, 0.0) * 0.085);
                float baseFog = 1.0 - exp(-pow(vDist * uFogDensity, 1.85));
                float volFog = clamp(baseFog * (0.72 + 0.52 * fogHeightFactor * uVolumetric), 0.0, 1.0);
                vec3 viewDir = normalize(vWorldPos - uCamPos);
                float mie = pow(max(dot(viewDir, L), 0.0), 6.0) * 0.55 * uVolumetric;
                vec3 fogTarget = mix(uFogColor, uSunColor, clamp(mie, 0.0, 0.55));

                vec3 finalColor = mix(lit, fogTarget, volFog);

                float outAlpha = uAlpha;
                if (uIsMirrorPass > 0.5) {
                    // Fade inverted planar reflection smoothly away with height and distance
                    float heightFade = exp(-abs(vWorldPos.y) * 0.16);
                    float distFade = 1.0 - smoothstep(28.0, 92.0, vDist);
                    outAlpha *= 0.48 * heightFade * distFade;
                    finalColor *= 0.78;
                }

                // Dynamic Fresnel boost on glossy road deck when blending over planar mirror
                if (uAlpha < 0.99 && uIsMirrorPass < 0.5) {
                    float fRoad = pow(clamp(1.0 - NdotV, 0.0, 1.0), 3.0);
                    outAlpha = clamp(mix(uAlpha - wetness * 0.18, 0.94, fRoad * 0.55), 0.48, 0.98);
                }

                gl_FragColor = vec4(finalColor, outAlpha);
            }
        """
    }
}

/** Additive/alpha textured shader for glowing particles, contact AO discs, shockwaves, and volumetric light cones. */
class SpriteShader {
    val programId = compileShaderProgram(VS, FS, "Sprite")
    val aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
    val aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
    val uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
    val uColor = GLES20.glGetUniformLocation(programId, "uColor")
    val uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
    val uTex = GLES20.glGetUniformLocation(programId, "uTex")
    val uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")

    fun use() = GLES20.glUseProgram(programId)
    fun dispose() = GLES20.glDeleteProgram(programId)

    companion object {
        private const val VS = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord;
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        private const val FS = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uColor;
            uniform float uAlpha;
            uniform float uUseTex;
            varying vec2 vUv;
            void main() {
                if (uUseTex > 0.5) {
                    vec4 s = texture2D(uTex, vUv);
                    gl_FragColor = vec4(uColor * s.rgb, s.a * uAlpha);
                } else {
                    gl_FragColor = vec4(uColor, uAlpha);
                }
            }
        """
    }
}

/**
 * Fullscreen post-processing pass implementing:
 * - Depth of Field (smooth bokeh focus band protecting center vehicle & target track)
 * - Bloom / bright-pass highlight lift
 * - ACES Filmic Tone Mapping
 * - Theme-calibrated Color Grading (split-tone shadows/highlights, contrast, saturation)
 * - Subtle high-speed chromatic aberration & vignette
 */
class PostProcessShader {
    val programId = compileShaderProgram(VS, FS, "PostProcess")
    val aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
    val aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

    val uSceneTex = GLES20.glGetUniformLocation(programId, "uSceneTex")
    val uTexelSize = GLES20.glGetUniformLocation(programId, "uTexelSize")
    val uDofStrength = GLES20.glGetUniformLocation(programId, "uDofStrength")
    val uBloomStrength = GLES20.glGetUniformLocation(programId, "uBloomStrength")
    val uColorGradeEnabled = GLES20.glGetUniformLocation(programId, "uColorGradeEnabled")
    val uShadowTint = GLES20.glGetUniformLocation(programId, "uShadowTint")
    val uHighlightTint = GLES20.glGetUniformLocation(programId, "uHighlightTint")
    val uChromaStrength = GLES20.glGetUniformLocation(programId, "uChromaStrength")
    val uHitFlashColor = GLES20.glGetUniformLocation(programId, "uHitFlashColor")
    val uHitFlashAmt = GLES20.glGetUniformLocation(programId, "uHitFlashAmt")

    fun use() = GLES20.glUseProgram(programId)
    fun dispose() = GLES20.glDeleteProgram(programId)

    companion object {
        private const val VS = """
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord;
                gl_Position = vec4(aPosition.xy, 0.0, 1.0);
            }
        """

        private const val FS = """
            precision mediump float;
            uniform sampler2D uSceneTex;
            uniform vec2 uTexelSize;
            uniform float uDofStrength;
            uniform float uBloomStrength;
            uniform float uColorGradeEnabled;
            uniform vec3 uShadowTint;
            uniform vec3 uHighlightTint;
            uniform float uChromaStrength;
            uniform vec3 uHitFlashColor;
            uniform float uHitFlashAmt;
            varying vec2 vUv;

            vec3 acesToneMap(vec3 x) {
                float a = 2.51;
                float b = 0.03;
                float c = 2.43;
                float d = 0.59;
                float e = 0.14;
                return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
            }

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            void main() {
                vec2 center = vUv - 0.5;
                float distEdge = length(center);

                // Subtle speed chromatic aberration toward edges
                vec2 caOff = center * uChromaStrength * (0.4 + distEdge * 1.6);
                vec3 baseColor;
                if (uChromaStrength > 0.0001) {
                    baseColor = vec3(
                        texture2D(uSceneTex, clamp(vUv + caOff, 0.0, 1.0)).r,
                        texture2D(uSceneTex, vUv).g,
                        texture2D(uSceneTex, clamp(vUv - caOff, 0.0, 1.0)).b
                    );
                } else {
                    baseColor = texture2D(uSceneTex, vUv).rgb;
                }

                // Depth of Field focus band: razor sharp over gameplay lane & vehicle (y ~ 0.24..0.60),
                // smoothly blurred at far upper horizon and near bottom edge
                float farBlur = smoothstep(0.60, 0.96, vUv.y);
                float nearBlur = smoothstep(0.20, 0.0, vUv.y) * 0.7;
                float sideBlur = smoothstep(0.32, 0.65, abs(center.x)) * 0.45;
                float coc = clamp((farBlur + nearBlur + sideBlur) * uDofStrength, 0.0, 1.0);

                vec3 accum = baseColor;
                vec3 bloom = vec3(0.0);
                vec2 blurStep = uTexelSize * (1.2 + coc * 4.2);

                // 8-tap Poisson-ish disc used for both bokeh DoF and bright-pass bloom halo
                vec2 taps[8];
                taps[0] = vec2( 0.707,  0.707);
                taps[1] = vec2(-0.707,  0.707);
                taps[2] = vec2( 0.707, -0.707);
                taps[3] = vec2(-0.707, -0.707);
                taps[4] = vec2( 1.0,    0.0);
                taps[5] = vec2(-1.0,    0.0);
                taps[6] = vec2( 0.0,    1.0);
                taps[7] = vec2( 0.0,   -1.0);

                vec3 dofSum = baseColor;
                for (int i = 0; i < 8; i++) {
                    vec3 sDof = texture2D(uSceneTex, clamp(vUv + taps[i] * blurStep, 0.0, 1.0)).rgb;
                    dofSum += sDof;
                    vec3 sBloom = texture2D(uSceneTex, clamp(vUv + taps[i] * uTexelSize * 5.0, 0.0, 1.0)).rgb;
                    float bright = smoothstep(0.58, 1.05, luma(sBloom));
                    bloom += sBloom * bright;
                }
                dofSum /= 9.0;
                bloom /= 8.0;

                accum = mix(baseColor, dofSum, coc * 0.85) + bloom * uBloomStrength;

                // Brief impact/collect rim flash
                accum = mix(accum, accum + uHitFlashColor * 0.35, clamp(uHitFlashAmt, 0.0, 1.0));

                if (uColorGradeEnabled > 0.5) {
                    // ACES filmic tone mapping
                    accum = acesToneMap(accum * 1.12);

                    // Split-tone color grading (shadows vs highlights)
                    float lum = luma(accum);
                    vec3 graded = mix(accum * uShadowTint, accum * uHighlightTint, smoothstep(0.18, 0.85, lum));
                    accum = mix(accum, graded, 0.42);

                    // Balanced saturation boost + gentle S-curve contrast
                    float gLum = luma(accum);
                    accum = mix(vec3(gLum), accum, 1.16);
                    accum = clamp((accum - 0.5) * 1.06 + 0.5, 0.0, 1.0);
                }

                // Soft cinematic vignette keeping focus on the center track
                float vig = 1.0 - smoothstep(0.42, 0.96, distEdge * 1.18);
                accum *= mix(0.66, 1.0, vig);

                gl_FragColor = vec4(accum, 1.0);
            }
        """
    }
}
