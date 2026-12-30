package com.focusdrive.app.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.focusdrive.app.game.AdaptiveEngine
import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.AttentionScoring
import com.focusdrive.app.game.FeedbackEvent
import com.focusdrive.app.game.FeedbackKind
import com.focusdrive.app.game.HudSnapshot
import com.focusdrive.app.game.LiveStats
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SessionConfig
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.SoundHaptics
import com.focusdrive.app.game.StimulusKind
import com.focusdrive.app.game.StimulusShape
import com.focusdrive.app.game.TARGET_RULES
import com.focusdrive.app.game.TargetRule
import com.focusdrive.app.game.TapPromptState
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.sensor.RotationVectorTiltController
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class ThemePalette(
    val bg: FloatArray,
    val deck: FloatArray,
    val rail: FloatArray,
    val monolith: FloatArray,
    val zenith: FloatArray,
    val horizon: FloatArray,
    val sunColor: FloatArray,
    val sunDir: FloatArray,
    val shadowTint: FloatArray,
    val highlightTint: FloatArray
)

private fun themePaletteFor(theme: TrackTheme): ThemePalette = when (theme) {
    TrackTheme.OBSIDIAN -> ThemePalette(
        bg = floatArrayOf(0.03f, 0.055f, 0.11f),
        deck = floatArrayOf(0.08f, 0.12f, 0.20f),
        rail = floatArrayOf(0.13f, 0.83f, 0.93f),
        monolith = floatArrayOf(0.09f, 0.13f, 0.22f),
        zenith = floatArrayOf(0.02f, 0.04f, 0.11f),
        horizon = floatArrayOf(0.09f, 0.23f, 0.36f),
        sunColor = floatArrayOf(0.55f, 0.88f, 1.0f),
        sunDir = floatArrayOf(0.28f, 0.24f, -0.92f),
        shadowTint = floatArrayOf(0.84f, 0.93f, 1.08f),
        highlightTint = floatArrayOf(1.06f, 1.04f, 0.96f)
    )
    TrackTheme.SOLAR -> ThemePalette(
        bg = floatArrayOf(0.12f, 0.045f, 0.06f),
        deck = floatArrayOf(0.14f, 0.10f, 0.13f),
        rail = floatArrayOf(0.98f, 0.65f, 0.10f),
        monolith = floatArrayOf(0.18f, 0.09f, 0.12f),
        zenith = floatArrayOf(0.09f, 0.03f, 0.12f),
        horizon = floatArrayOf(0.56f, 0.21f, 0.14f),
        sunColor = floatArrayOf(1.0f, 0.72f, 0.36f),
        sunDir = floatArrayOf(-0.22f, 0.20f, -0.95f),
        shadowTint = floatArrayOf(1.02f, 0.86f, 0.98f),
        highlightTint = floatArrayOf(1.12f, 1.02f, 0.84f)
    )
    TrackTheme.CRYO -> ThemePalette(
        bg = floatArrayOf(0.018f, 0.075f, 0.095f),
        deck = floatArrayOf(0.06f, 0.16f, 0.20f),
        rail = floatArrayOf(0.37f, 0.94f, 0.84f),
        monolith = floatArrayOf(0.07f, 0.15f, 0.19f),
        zenith = floatArrayOf(0.01f, 0.06f, 0.10f),
        horizon = floatArrayOf(0.10f, 0.34f, 0.38f),
        sunColor = floatArrayOf(0.68f, 1.0f, 0.94f),
        sunDir = floatArrayOf(0.18f, 0.30f, -0.93f),
        shadowTint = floatArrayOf(0.84f, 1.00f, 1.06f),
        highlightTint = floatArrayOf(1.02f, 1.08f, 1.02f)
    )
}

private fun hexToRgb(argb: Long): FloatArray = floatArrayOf(
    ((argb shr 16) and 0xFF) / 255f,
    ((argb shr 8) and 0xFF) / 255f,
    (argb and 0xFF) / 255f
)

private class WorldEntity(
    val id: Int,
    val kind: StimulusKind,
    val rule: TargetRule,
    val baseX: Float,
    val swayAmp: Float,
    val swayPhase: Float,
    val swaySpeed: Float,
    var z: Float,
    var x: Float,
    var enteredWindowMs: Long?,
    var enteredWindowNs: Long?,
    var checked: Boolean = false
)

private class Particle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var size: Float = 0.45f,
    var life: Float = 0f,
    var maxLife: Float = 0.55f,
    var gravity: Float = 8f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f
)

private class ShockwaveRing(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0.08f,
    var z: Float = 0f,
    var radius: Float = 0.5f,
    var maxRadius: Float = 7.0f,
    var life: Float = 0f,
    var maxLife: Float = 0.55f,
    var r: Float = 0.13f,
    var g: Float = 0.83f,
    var b: Float = 0.93f
)

private class AmbientDust(
    var x: Float,
    var y: Float,
    var z: Float,
    val size: Float,
    val phase: Float,
    val speedMult: Float
)

private class SpeedStreak(
    val x: Float,
    val y: Float,
    var z: Float,
    val len: Float,
    val mult: Float
)

class FocusDriveRenderer(
    private val tiltController: RotationVectorTiltController,
    private val soundHaptics: SoundHaptics,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onSessionComplete: (SessionRecord) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var skyShader: HdriSkyShader
    private lateinit var pbrShader: ShaderProgram
    private lateinit var spriteShader: SpriteShader
    private lateinit var postShader: PostProcessShader
    private lateinit var textures: ProceduralTextures
    private val fbo = PostProcessFbo()

    private lateinit var boxMesh: MeshData
    private lateinit var trackDeckMesh: MeshData
    private lateinit var sphereMesh: MeshData
    private lateinit var prismMesh: MeshData
    private lateinit var nogoMesh: MeshData
    private lateinit var diamondMesh: MeshData
    private lateinit var noseMesh: MeshData
    private lateinit var fullscreenQuad: MeshData
    private lateinit var billboardQuad: MeshData
    private lateinit var groundQuad: MeshData
    private lateinit var ringMesh: MeshData

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val camPos = floatArrayOf(0f, 5.2f, 10.6f)

    private var viewportW = 1080
    private var viewportH = 1920
    private var aspectRatio = 9f / 16f
    private var currentFov = 60f
    private var lastFrameNs = 0L
    private var lastHudEmitMs = 0L
    private var lastSpawnMs = 0L
    private var exhaustAccum = 0f

    @Volatile private var mode = "title"
    @Volatile private var activeConfig: SessionConfig? = null
    @Volatile private var previewTheme = TrackTheme.OBSIDIAN
    @Volatile private var lanes = 5
    @Volatile private var analogHoldDir = 0
    @Volatile private var pendingDragDeltaNorm = 0f

    private var currentLane = 2
    private var currentX = 0f
    private var targetX = 0f
    private var prevX = 0f
    private var bankAngleDeg = 0f
    private var yawAngleDeg = 0f
    private var worldTime = 0f
    private var trackScroll = 0f
    private var dashOffset = 0f
    private var gateOffset = 0f
    private var elapsedSec = 0f
    private var difficulty = 1.0
    private var currentBlockLevel = 1
    private var activeRule = TARGET_RULES[0]
    private var nextRuleSwitchSec = 30.0
    private var ruleBannerText: String? = null
    private var ruleBannerUntilMs = 0L
    private var nextTapPromptSec = 20.0
    private var activePrompt: TapPromptState? = null
    private var feedback: FeedbackEvent? = null
    private var feedbackCounter = 1
    private var entityCounter = 1
    private var promptCounter = 1
    private var trauma = 0f
    private var hitFlashTimer = 0f
    private var hitFlashRgb = floatArrayOf(0.13f, 0.83f, 0.93f)

    // Go/No-Go AttentionScoring block engine
    private val trialRecorder = AttentionScoring.TrialSessionRecorder()
    private var blockQueue: MutableList<Boolean> = mutableListOf()
    private var trialIndex = 0
    private var currentSpeed = 28f

    private var stats = LiveStats()
    private var winHits = 0
    private var winMisses = 0
    private var winFalseAlarms = 0
    private var winCorrectRejects = 0
    private var winCollisions = 0
    private val winRts = mutableListOf<Int>()
    private var lastAdaptiveEvalSec = 0.0
    private val timeline = mutableListOf<AdaptivePoint>()

    private val entities = mutableListOf<WorldEntity>()
    private val particles = Array(110) { Particle() }
    private var particleCursor = 0
    private val shockwaves = Array(6) { ShockwaveRing() }
    private var shockCursor = 0
    private val ambientDust = Array(42) { i ->
        AmbientDust(
            x = (Random.nextFloat() * 2f - 1f) * 14f,
            y = 0.5f + Random.nextFloat() * 7.5f,
            z = -Random.nextFloat() * 98f + 8f,
            size = 0.14f + (i % 4) * 0.07f,
            phase = Random.nextFloat() * 6.28f,
            speedMult = 0.25f + Random.nextFloat() * 0.4f
        )
    }
    private val streaks = Array(28) { i ->
        val side = if (i % 2 == 0) -1f else 1f
        SpeedStreak(
            x = side * (7.2f + (i % 6) * 0.95f),
            y = 0.9f + (i % 5) * 1.15f,
            z = -Random.nextFloat() * 110f + 10f,
            len = 2.2f + (i % 4) * 0.9f,
            mult = 1.1f + (i % 3) * 0.28f
        )
    }

    private val monoliths = List(30) { i ->
        val side = if (i % 2 == 0) -1f else 1f
        val x = side * (11.5f + (i * 7 % 20))
        val h = 7.5f + (i * 11 % 22)
        val w = 2.2f + (i % 4) * 1.25f
        val z = -((i * 13) % 120) + 10f
        floatArrayOf(x, h / 2f - 1.2f, z, w, h, w)
    }

    private val laneWidth = 2.45f
    private val spawnZ = -96f
    private val despawnZ = 14f

    private fun laneToX(lane: Int): Float = (lane - (lanes - 1) / 2f) * laneWidth
    private fun maxSteerX(): Float = (lanes * laneWidth) / 2f - 1.85f
    private fun xToNearestLane(x: Float): Int =
        (x / laneWidth + (lanes - 1) / 2f).roundToInt().coerceIn(0, lanes - 1)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        skyShader = HdriSkyShader()
        pbrShader = ShaderProgram()
        spriteShader = SpriteShader()
        postShader = PostProcessShader()
        textures = ProceduralTextures()

        boxMesh = GeometryBuilder.createBox()
        trackDeckMesh = GeometryBuilder.createTrackDeck(14, 36)
        sphereMesh = GeometryBuilder.createSphere()
        prismMesh = GeometryBuilder.createPrism(6, 0.56f, 0.95f)
        nogoMesh = GeometryBuilder.createPrism(8, 0.62f, 0.34f)
        diamondMesh = GeometryBuilder.createOctahedron()
        noseMesh = GeometryBuilder.createNoseCone()
        fullscreenQuad = GeometryBuilder.createFullscreenQuad()
        billboardQuad = GeometryBuilder.createBillboardQuad()
        groundQuad = GeometryBuilder.createGroundQuad()
        ringMesh = GeometryBuilder.createRing()

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = max(1, width)
        viewportH = max(1, height)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        aspectRatio = viewportW.toFloat() / viewportH.toFloat()
        fbo.ensureSize(viewportW, viewportH)
        currentFov = computeTargetFov(60f)
        updateProjection()
    }

    private fun computeTargetFov(baseFov: Float): Float {
        return if (aspectRatio < 1f) {
            min(82f, baseFov / max(0.66f, aspectRatio * 0.98f))
        } else {
            baseFov
        }
    }

    private fun updateProjection() {
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.2f, 180f)
    }

    fun setPreviewTheme(theme: TrackTheme, laneCount: Int) {
        previewTheme = theme
        if (mode != "playing") lanes = laneCount
    }

    fun startSession(config: SessionConfig) {
        synchronized(this) {
            activeConfig = config
            previewTheme = config.theme
            lanes = config.lanes
            soundHaptics.soundEnabled = config.settings.soundEnabled
            soundHaptics.hapticsEnabled = config.settings.hapticsEnabled

            currentLane = lanes / 2
            currentX = laneToX(currentLane)
            targetX = currentX
            prevX = currentX
            analogHoldDir = 0
            pendingDragDeltaNorm = 0f
            bankAngleDeg = 0f
            yawAngleDeg = 0f
            elapsedSec = 0f
            currentBlockLevel = config.startingDifficulty.coerceIn(1, 10)
            difficulty = currentBlockLevel.toDouble()
            currentSpeed = AttentionScoring.speedForLevel(currentBlockLevel)
            activeRule = TARGET_RULES[0]
            nextRuleSwitchSec = if (config.durationSec <= 90) 22.0 else 30.0
            val nowMs = System.currentTimeMillis()
            val lvlCfg = AttentionScoring.levelSettings(currentBlockLevel)
            ruleBannerText = "Lv $currentBlockLevel · ${lvlCfg.showMs}ms · Collect ${activeRule.label} ${activeRule.symbol}"
            ruleBannerUntilMs = nowMs + 3400L
            nextTapPromptSec = if (config.durationSec <= 90) 12.0 else 24.0
            activePrompt = null
            feedback = null
            trauma = 0f
            hitFlashTimer = 0f

            trialRecorder.reset()
            blockQueue = AttentionScoring.makeBlock(currentBlockLevel, AttentionScoring.BLOCK_TRIALS).toMutableList()
            trialIndex = 0

            stats = LiveStats()
            winHits = 0
            winMisses = 0
            winFalseAlarms = 0
            winCorrectRejects = 0
            winCollisions = 0
            winRts.clear()
            lastAdaptiveEvalSec = 0.0
            timeline.clear()
            timeline.add(AdaptivePoint(0, difficulty, 100, SessionPhase.WARMUP))
            entities.clear()
            lastSpawnMs = nowMs
            seedInitialEntities(nowMs)
            tiltController.recenter()
            mode = "playing"
            emitHud(nowMs)
        }
    }

    fun updateSettings(settings: AppSettings) {
        synchronized(this) {
            activeConfig = activeConfig?.copy(settings = settings)
            soundHaptics.soundEnabled = settings.soundEnabled
            soundHaptics.hapticsEnabled = settings.hapticsEnabled
        }
    }

    fun pause() {
        if (mode == "playing") {
            mode = "paused"
            analogHoldDir = 0
            emitHud(System.currentTimeMillis())
        }
    }

    fun resume() {
        if (mode == "paused") {
            lastFrameNs = System.nanoTime()
            mode = "playing"
            emitHud(System.currentTimeMillis())
        }
    }

    fun returnToTitle() {
        synchronized(this) {
            mode = "title"
            activePrompt = null
            entities.clear()
            analogHoldDir = 0
        }
    }

    fun finishSession(completedFull: Boolean) {
        val cfg = activeConfig ?: return
        val record: SessionRecord
        synchronized(this) {
            if (mode == "title") return
            val finalTimeline = timeline + AdaptivePoint(
                tSec = elapsedSec.roundToInt(),
                level = (difficulty * 100.0).roundToInt() / 100.0,
                accuracy = AdaptiveEngine.computeOverallAccuracyPct(stats),
                phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
            )
            val scored = trialRecorder.finish(
                baseline = cfg.baselineScore,
                ref = cfg.selfReferenceNorms
            )
            record = Analytics.buildSessionRecord(
                stats = stats,
                config = cfg,
                elapsedSec = max(1.0, elapsedSec.toDouble()),
                endingDifficulty = difficulty,
                timeline = finalTimeline,
                completedFullDuration = completedFull,
                scored = scored
            )
            mode = "title"
            activePrompt = null
            entities.clear()
        }
        soundHaptics.playSessionComplete()
        onSessionComplete(record)
    }

    fun steer(direction: Int) {
        synchronized(this) {
            if (mode != "playing") return
            val isAnalog = activeConfig?.settings?.movementMode == MovementMode.ANALOG
            if (direction == 0) {
                currentLane = lanes / 2
                targetX = 0f
                soundHaptics.playSteer()
                return
            }
            if (isAnalog) {
                targetX = (targetX + direction * laneWidth * 0.9f).coerceIn(-maxSteerX(), maxSteerX())
                currentLane = xToNearestLane(targetX)
            } else {
                val prev = currentLane
                currentLane = (currentLane + direction).coerceIn(0, lanes - 1)
                targetX = laneToX(currentLane)
                if (currentLane == prev) return
            }
            soundHaptics.playSteer()
        }
    }

    fun setSteerHold(dir: Int) {
        analogHoldDir = dir
        if (dir != 0 && activeConfig?.settings?.movementMode == MovementMode.LANES) {
            steer(dir)
        }
    }

    fun addDragDeltaNorm(deltaNorm: Float) {
        pendingDragDeltaNorm += deltaNorm
    }

    fun handleTapPrompt() {
        synchronized(this) {
            val prompt = activePrompt ?: return
            if (mode != "playing") return
            val rawRtMs = max(0L, System.currentTimeMillis() - prompt.spawnedAtMs).toDouble()
            val rt = rawRtMs.roundToInt().coerceAtLeast(80)
            activePrompt = null
            trialRecorder.recordCompletedTrial(isTarget = !prompt.isNoGo, rtMs = rawRtMs)
            trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)

            if (!prompt.isNoGo) {
                stats.tapHits++
                stats.streak++
                stats.bestStreak = max(stats.bestStreak, stats.streak)
                if (rawRtMs >= AttentionScoring.MIN_RT_MS) {
                    stats.reactionTimesMs.add(rt)
                    winRts.add(rt)
                }
                winHits++
                stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("tap_hit", difficulty, stats.streak))
                val rgb = hexToRgb(prompt.rule.colorHex)
                spawnShockwave(currentX, 0.1f, 0f, rgb, 5.5f)
                pushFeedback(
                    FeedbackKind.HIT,
                    if (rawRtMs < AttentionScoring.MIN_RT_MS) "Early tap (guess filtered)" else "Target tapped · $rt ms"
                )
                soundHaptics.playTapHit()
            } else {
                stats.tapFalseAlarms++
                stats.nogoErrors++
                stats.streak = 0
                winFalseAlarms++
                stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("nogo_error", difficulty, 0))
                pushFeedback(FeedbackKind.NOGO_ERROR, "No-Go tapped")
                trauma = min(1f, trauma + 0.35f)
                soundHaptics.playNoGoError()
            }
            emitHud(System.currentTimeMillis())
        }
    }

    private fun seedInitialEntities(nowMs: Long) {
        val nowNs = System.nanoTime()
        val mid = lanes / 2
        val targetX = laneToX(mid)
        entities.add(WorldEntity(entityCounter++, StimulusKind.TARGET, activeRule, targetX, 0f, 0f, 1f, -28f, targetX, nowMs, nowNs))
        val obsX = laneToX(min(lanes - 1, mid + 1))
        entities.add(WorldEntity(entityCounter++, StimulusKind.OBSTACLE, activeRule, obsX, 0f, 0f, 1f, -44f, obsX, null, null))
        val distRule = AdaptiveEngine.pickDistractorRule(activeRule)
        val distX = laneToX(max(0, mid - 1))
        entities.add(WorldEntity(entityCounter++, StimulusKind.DISTRACTOR, distRule, distX, 0f, 0f, 1f, -36f, distX, nowMs, nowNs))
    }

    private fun pushFeedback(kind: FeedbackKind, text: String) {
        feedback = FeedbackEvent(feedbackCounter++, kind, text, System.currentTimeMillis())
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, rgb: FloatArray, count: Int) {
        repeat(count) { i ->
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            p.active = true
            p.x = x; p.y = y; p.z = z
            val angle = (2.0 * Math.PI * i / count) + (Random.nextFloat() - 0.5f) * 0.45f
            val spd = 2.8f + Random.nextFloat() * 5.8f
            p.vx = (cos(angle) * spd).toFloat()
            p.vy = 1.6f + Random.nextFloat() * 4.8f
            p.vz = (sin(angle) * spd).toFloat() - 2.0f
            p.size = 0.42f + Random.nextFloat() * 0.45f
            p.gravity = 9.5f
            p.life = 0f
            p.maxLife = 0.48f + Random.nextFloat() * 0.30f
            p.r = rgb[0]; p.g = rgb[1]; p.b = rgb[2]
        }
    }

    private fun spawnThrusterExhaust(x: Float, y: Float, z: Float, rgb: FloatArray) {
        for (side in floatArrayOf(-1f, 1f)) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            p.active = true
            p.x = x + side * 0.32f + (Random.nextFloat() - 0.5f) * 0.08f
            p.y = y - 0.02f + (Random.nextFloat() - 0.5f) * 0.06f
            p.z = z + 0.96f
            p.vx = (Random.nextFloat() - 0.5f) * 0.6f
            p.vy = (Random.nextFloat() - 0.3f) * 0.4f
            p.vz = 14f + currentSpeed * 0.25f
            p.size = 0.34f + Random.nextFloat() * 0.16f
            p.gravity = 0f
            p.life = 0f
            p.maxLife = 0.22f + Random.nextFloat() * 0.10f
            p.r = rgb[0]; p.g = rgb[1]; p.b = rgb[2]
        }
    }

    private fun spawnShockwave(x: Float, y: Float, z: Float, rgb: FloatArray, maxRadius: Float = 6.5f) {
        val ring = shockwaves[shockCursor]
        shockCursor = (shockCursor + 1) % shockwaves.size
        ring.active = true
        ring.x = x
        ring.y = y
        ring.z = z
        ring.radius = 0.5f
        ring.maxRadius = maxRadius
        ring.life = 0f
        ring.maxLife = 0.52f
        ring.r = rgb[0]
        ring.g = rgb[1]
        ring.b = rgb[2]
    }

    private fun popNextBlockIsTarget(): Boolean {
        if (blockQueue.isEmpty()) {
            blockQueue = AttentionScoring.makeBlock(currentBlockLevel, AttentionScoring.BLOCK_TRIALS).toMutableList()
            trialIndex = 0
        }
        return blockQueue.removeAt(0)
    }

    private fun spawnEntity(phase: SessionPhase) {
        val params = AdaptiveEngine.computeDifficultyParams(difficulty, phase)
        val wantTarget = popNextBlockIsTarget()
        val kind = when {
            wantTarget -> StimulusKind.TARGET
            Random.nextDouble() < 0.26 -> StimulusKind.OBSTACLE
            Random.nextDouble() < 0.42 -> StimulusKind.NOGO
            else -> StimulusKind.DISTRACTOR
        }
        val rawLane = Random.nextInt(lanes)
        val sameLane = entities.any { abs(it.baseX - laneToX(rawLane)) < 1.2f && it.z < spawnZ + 12f }
        val chosenLane = if (sameLane) (rawLane + 2) % lanes else rawLane
        addSingleEntity(kind, chosenLane, spawnZ, params.swayAmplitude)

        if (params.doubleSpawnChance > 0.0 && Random.nextDouble() < params.doubleSpawnChance) {
            var secondLane = (chosenLane + 1 + Random.nextInt(max(1, lanes - 2))) % lanes
            if (secondLane == chosenLane) secondLane = (chosenLane + 2) % lanes
            var secondKind = AdaptiveEngine.rollStimulusKind(params)
            if (kind == StimulusKind.OBSTACLE && secondKind == StimulusKind.OBSTACLE) {
                secondKind = if (Random.nextBoolean()) StimulusKind.TARGET else StimulusKind.DISTRACTOR
            }
            addSingleEntity(secondKind, secondLane, spawnZ - 4f, params.swayAmplitude)
        }
    }

    private fun addSingleEntity(kind: StimulusKind, lane: Int, zPos: Float, swayAmp: Float) {
        val rule = if (kind == StimulusKind.DISTRACTOR) {
            AdaptiveEngine.pickDistractorRule(activeRule)
        } else {
            activeRule
        }
        val bx = laneToX(lane)
        val sway = if (kind != StimulusKind.OBSTACLE && swayAmp > 0.05f && Random.nextFloat() < 0.65f) swayAmp else 0f
        entities.add(
            WorldEntity(
                id = entityCounter++,
                kind = kind,
                rule = rule,
                baseX = bx,
                swayAmp = sway,
                swayPhase = Random.nextFloat() * 6.28f,
                swaySpeed = 1.4f + Random.nextFloat() * 1.1f,
                z = zPos,
                x = bx,
                enteredWindowMs = null,
                enteredWindowNs = null
            )
        )
    }

    private fun emitHud(nowMs: Long) {
        val cfg = activeConfig ?: return
        val phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
        val maxS = max(1f, maxSteerX())
        val lvlCfg = AttentionScoring.levelSettings(currentBlockLevel)
        onHudUpdate(
            HudSnapshot(
                phase = phase,
                elapsedSec = elapsedSec,
                remainingSec = max(0f, cfg.durationSec - elapsedSec),
                score = stats.score,
                streak = stats.streak,
                difficulty = difficulty,
                accuracy = AdaptiveEngine.computeOverallAccuracyPct(stats),
                activeRule = activeRule,
                ruleBannerText = if (nowMs < ruleBannerUntilMs) ruleBannerText else null,
                activePrompt = activePrompt,
                targetHits = stats.targetHits + stats.tapHits,
                targetMisses = stats.targetMisses + stats.tapMisses,
                falseAlarms = stats.distractorFalseAlarms + stats.tapFalseAlarms,
                nogoErrors = stats.nogoErrors,
                collisions = stats.collisions,
                avgRtMs = AdaptiveEngine.computeMean(stats.reactionTimesMs),
                feedback = feedback?.takeIf { nowMs - it.timestampMs < 1300L },
                lane = currentLane,
                lanes = lanes,
                lateralNorm = (currentX / maxS).coerceIn(-1f, 1f),
                tiltActive = tiltController.isRunning,
                tiltMessage = tiltController.activeSensorLabel,
                isPaused = mode == "paused",
                currentBlockLevel = currentBlockLevel,
                trialIndex = trialIndex,
                blockTrialCount = AttentionScoring.BLOCK_TRIALS,
                speedMsLabel = "${lvlCfg.showMs}ms / ${lvlCfg.windowMs}ms"
            )
        )
    }

    private fun stepSimulation(dt: Float, nowMs: Long) {
        worldTime += dt
        val cfg = activeConfig
        val reduced = cfg?.settings?.reducedMotion == true
        val palette = themePaletteFor(previewTheme)

        if (mode != "playing" || cfg == null) {
            val spd = if (reduced) 9f else 20f
            currentSpeed = spd
            trackScroll = (trackScroll + dt * spd * 0.08f) % 1000f
            dashOffset = (dashOffset + dt * spd) % 6f
            gateOffset = (gateOffset + dt * spd) % 22f
            updateStreaks(dt, spd)
            updateAmbientDust(dt, spd)
            updateParticles(dt)
            updateShockwaves(dt)
            currentX = sin(worldTime * 0.45f) * 1.1f
            bankAngleDeg = cos(worldTime * 0.45f) * -6f
            if (!reduced) {
                exhaustAccum += dt
                if (exhaustAccum >= 0.045f) {
                    exhaustAccum = 0f
                    spawnThrusterExhaust(currentX, 0.58f, 0f, palette.rail)
                }
            }
            camPos[0] = -2.2f + sin(worldTime * 0.35f) * 1.1f
            camPos[1] = 4.9f
            camPos[2] = 9.8f
            Matrix.setLookAtM(
                viewMatrix, 0,
                camPos[0], camPos[1], camPos[2],
                -0.8f, 0.8f, -22f,
                0f, 1f, 0f
            )
            return
        }

        elapsedSec += dt
        val phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
        if (elapsedSec >= cfg.durationSec) {
            finishSession(true)
            return
        }

        val params = AdaptiveEngine.computeDifficultyParams(difficulty, phase)
        val lvlCfg = AttentionScoring.levelSettings(currentBlockLevel)
        val levelSpeed = AttentionScoring.speedForLevel(currentBlockLevel)
        currentSpeed = (levelSpeed * 0.65f + params.speed * 0.35f)
        val dynamicSpawnMs = max(
            520L,
            ((lvlCfg.showMs + lvlCfg.gapMs) * 0.62f).toLong().coerceAtMost(params.spawnIntervalMs)
        )

        val steerSens = cfg.settings.steerSensitivity
        val maxS = maxSteerX()

        if (pendingDragDeltaNorm != 0f) {
            val drag = pendingDragDeltaNorm
            pendingDragDeltaNorm = 0f
            if (cfg.settings.movementMode == MovementMode.ANALOG) {
                targetX = (targetX + drag * maxS * (1.8f + steerSens * 0.14f)).coerceIn(-maxS, maxS)
            }
        }

        if (cfg.settings.movementMode == MovementMode.ANALOG) {
            if (analogHoldDir != 0) {
                val steerSpeed = 8.5f + steerSens * 1.45f
                targetX = (targetX + analogHoldDir * steerSpeed * dt).coerceIn(-maxS, maxS)
            } else if (tiltController.isRunning) {
                val norm = tiltController.getNormalizedSteer(cfg.settings.tiltSensitivity)
                targetX = norm * maxS
            }
            currentLane = xToNearestLane(targetX)
        } else {
            targetX = laneToX(currentLane)
        }

        prevX = currentX
        val alpha = 1f - exp(
            -(if (cfg.settings.movementMode == MovementMode.ANALOG) 12f + steerSens * 1.3f else 9f + steerSens).toDouble() * dt
        ).toFloat()
        currentX += (targetX - currentX) * alpha
        val vx = (currentX - prevX) / max(0.001f, dt)
        bankAngleDeg += ((-vx * 1.65f).coerceIn(-22f, 22f) - bankAngleDeg) * min(1f, dt * 14f)
        yawAngleDeg += ((-vx * 0.7f).coerceIn(-9f, 9f) - yawAngleDeg) * min(1f, dt * 14f)

        if (!reduced) {
            exhaustAccum += dt
            if (exhaustAccum >= 0.032f) {
                exhaustAccum = 0f
                val exhaustCol = if (hitFlashTimer > 0f) hitFlashRgb else floatArrayOf(0.24f, 0.80f, 1.0f)
                spawnThrusterExhaust(currentX, 0.58f + sin(worldTime * 4.5f) * 0.055f, 0f, exhaustCol)
            }
        }

        if (phase == SessionPhase.TRAINING && elapsedSec >= nextRuleSwitchSec) {
            activeRule = AdaptiveEngine.pickNextTargetRule(activeRule)
            stats.ruleSwitches++
            nextRuleSwitchSec = elapsedSec.toDouble() + params.ruleSwitchIntervalSec
            ruleBannerText = "Rule Change: Collect ${activeRule.label} ${activeRule.symbol}"
            ruleBannerUntilMs = nowMs + 3600L
            spawnShockwave(currentX, 0.12f, 0f, hexToRgb(activeRule.colorHex), 9.5f)
            pushFeedback(FeedbackKind.RULE_SWITCH, "New rule: ${activeRule.shortLabel}")
            soundHaptics.playRuleSwitch()
        }

        if (cfg.settings.tapPromptsEnabled && phase == SessionPhase.TRAINING && activePrompt == null && elapsedSec >= nextTapPromptSec) {
            val isNoGo = Random.nextFloat() < 0.28f
            val promptDur = lvlCfg.windowMs.coerceIn(720L, 1600L)
            activePrompt = TapPromptState(
                id = promptCounter++,
                isNoGo = isNoGo,
                rule = activeRule,
                sideLeft = Random.nextBoolean(),
                topPct = 0.30f + Random.nextFloat() * 0.14f,
                spawnedAtMs = nowMs,
                expiresAtMs = nowMs + promptDur,
                durationMs = promptDur
            )
            soundHaptics.playPromptAppear(isNoGo)
            nextTapPromptSec = elapsedSec.toDouble() + params.tapPromptIntervalSec
        }
        activePrompt?.let { prompt ->
            if (nowMs >= prompt.expiresAtMs) {
                activePrompt = null
                trialRecorder.recordCompletedTrial(isTarget = !prompt.isNoGo, rtMs = null)
                trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                if (!prompt.isNoGo) {
                    stats.tapMisses++
                    stats.streak = 0
                    winMisses++
                    pushFeedback(FeedbackKind.MISS, "Tap target missed")
                } else {
                    stats.nogoCorrectRejects++
                    winCorrectRejects++
                }
            }
        }

        trackScroll = (trackScroll + dt * currentSpeed * 0.08f) % 1000f
        dashOffset = (dashOffset + dt * currentSpeed) % 6f
        gateOffset = (gateOffset + dt * currentSpeed) % 22f
        if (nowMs - lastSpawnMs >= dynamicSpawnMs) {
            lastSpawnMs = nowMs
            spawnEntity(phase)
        }

        val hitRadius = if (cfg.settings.movementMode == MovementMode.ANALOG) 1.55f else laneWidth * 0.56f
        val nowNs = System.nanoTime()
        val iter = entities.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.z += currentSpeed * dt
            if (e.swayAmp > 0f && !reduced) {
                e.x = (e.baseX + sin(worldTime * e.swaySpeed + e.swayPhase) * e.swayAmp)
                    .coerceIn(-maxS + 0.2f, maxS - 0.2f)
            }
            if (e.enteredWindowMs == null && e.z >= -48f) {
                e.enteredWindowMs = nowMs
                e.enteredWindowNs = nowNs
            }
            if (!e.checked && e.z >= -1.15f) {
                e.checked = true
                val hit = abs(currentX - e.x) < hitRadius
                resolveEntity(e, hit, nowMs, nowNs)
            }
            if (e.z > despawnZ) iter.remove()
        }

        if (phase == SessionPhase.TRAINING && elapsedSec - lastAdaptiveEvalSec >= 10.0) {
            lastAdaptiveEvalSec = elapsedSec.toDouble()
            val dec = AdaptiveEngine.evaluateAdaptiveDifficulty(
                difficulty,
                AdaptiveEngine.AdaptiveWindow(
                    hits = winHits,
                    misses = winMisses,
                    falseAlarms = winFalseAlarms,
                    correctRejects = winCorrectRejects,
                    collisions = winCollisions,
                    avgReactionMs = AdaptiveEngine.computeMean(winRts),
                    elapsedSec = elapsedSec.toDouble()
                )
            )
            difficulty = dec.nextLevel
            currentBlockLevel = difficulty.roundToInt().coerceIn(1, 10)
            timeline.add(
                AdaptivePoint(
                    tSec = elapsedSec.roundToInt(),
                    level = (difficulty * 100.0).roundToInt() / 100.0,
                    accuracy = AdaptiveEngine.computeOverallAccuracyPct(stats),
                    phase = phase
                )
            )
            winHits = 0; winMisses = 0; winFalseAlarms = 0; winCorrectRejects = 0; winCollisions = 0
            winRts.clear()
        }

        if (hitFlashTimer > 0f) hitFlashTimer = max(0f, hitFlashTimer - dt)
        trauma = max(0f, trauma - dt * 1.9f)
        val shake = if (reduced) 0f else trauma * trauma * 0.42f
        val sx = (Random.nextFloat() - 0.5f) * shake
        val sy = (Random.nextFloat() - 0.5f) * shake

        val baseSpeedFov = if (reduced) 60f else 60f + (currentBlockLevel - 1) * 1.45f
        val targetFov = computeTargetFov(baseSpeedFov)
        if (abs(currentFov - targetFov) > 0.08f) {
            currentFov += (targetFov - currentFov) * min(1f, dt * 4f)
            updateProjection()
        }

        camPos[0] = currentX * 0.48f + sx
        camPos[1] = 5.9f + sy
        camPos[2] = 10.6f
        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos[0], camPos[1], camPos[2],
            currentX * 0.34f, 0.2f, -21f,
            0f, 1f, 0f
        )

        updateStreaks(dt, currentSpeed)
        updateAmbientDust(dt, currentSpeed)
        updateParticles(dt)
        updateShockwaves(dt)

        if (nowMs - lastHudEmitMs >= 100L) {
            lastHudEmitMs = nowMs
            emitHud(nowMs)
        }
    }

    private fun resolveEntity(e: WorldEntity, hit: Boolean, nowMs: Long, nowNs: Long) {
        val rtMsExact: Double? = e.enteredWindowNs?.let { start ->
            max(0.0, (nowNs - start) / 1_000_000.0)
        } ?: e.enteredWindowMs?.let { start ->
            max(0.0, (nowMs - start).toDouble())
        }

        when (e.kind) {
            StimulusKind.TARGET -> {
                if (hit) {
                    trialRecorder.recordCompletedTrial(isTarget = true, rtMs = rtMsExact)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.targetHits++
                    stats.streak++
                    stats.bestStreak = max(stats.bestStreak, stats.streak)
                    winHits++
                    if (rtMsExact != null && rtMsExact >= AttentionScoring.MIN_RT_MS) {
                        val rt = rtMsExact.roundToInt().coerceIn(150, 3500)
                        stats.reactionTimesMs.add(rt)
                        winRts.add(rt)
                    }
                    val delta = AdaptiveEngine.computeScoreDelta("target_hit", difficulty, stats.streak)
                    stats.score += delta
                    val rgb = hexToRgb(e.rule.colorHex)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.14f
                    spawnBurst(currentX, 1.0f, 0f, rgb, 18)
                    spawnShockwave(currentX, 0.12f, 0f, rgb, 5.8f)
                    pushFeedback(FeedbackKind.HIT, "+$delta ${e.rule.shortLabel}")
                    soundHaptics.playTargetHit(stats.streak)
                } else {
                    trialRecorder.recordCompletedTrial(isTarget = true, rtMs = null)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.targetMisses++
                    stats.streak = 0
                    winMisses++
                    pushFeedback(FeedbackKind.MISS, "Target missed")
                }
            }
            StimulusKind.DISTRACTOR -> {
                if (hit) {
                    trialRecorder.recordCompletedTrial(isTarget = false, rtMs = rtMsExact)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.distractorFalseAlarms++
                    stats.streak = 0
                    winFalseAlarms++
                    stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("distractor_fa", difficulty, 0))
                    val rgb = floatArrayOf(0.96f, 0.62f, 0.04f)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.20f
                    trauma = min(1f, trauma + 0.25f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 14)
                    pushFeedback(FeedbackKind.FALSE_ALARM, "Distractor hit")
                    soundHaptics.playFalseAlarm()
                } else {
                    trialRecorder.recordCompletedTrial(isTarget = false, rtMs = null)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.distractorCorrectRejects++
                    winCorrectRejects++
                }
            }
            StimulusKind.NOGO -> {
                if (hit) {
                    trialRecorder.recordCompletedTrial(isTarget = false, rtMs = rtMsExact)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.nogoErrors++
                    stats.streak = 0
                    winFalseAlarms++
                    stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("nogo_error", difficulty, 0))
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.28f
                    trauma = min(1f, trauma + 0.50f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 22)
                    spawnShockwave(currentX, 0.14f, 0f, rgb, 6.2f)
                    pushFeedback(FeedbackKind.NOGO_ERROR, "No-Go collected")
                    soundHaptics.playNoGoError()
                } else {
                    trialRecorder.recordCompletedTrial(isTarget = false, rtMs = null)
                    trialIndex = min(AttentionScoring.BLOCK_TRIALS, trialIndex + 1)
                    stats.nogoCorrectRejects++
                    winCorrectRejects++
                }
            }
            StimulusKind.OBSTACLE -> {
                if (hit) {
                    stats.collisions++
                    stats.streak = 0
                    winCollisions++
                    stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("collision", difficulty, 0))
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.34f
                    trauma = min(1f, trauma + 0.72f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 26)
                    spawnShockwave(currentX, 0.14f, 0f, rgb, 7.2f)
                    pushFeedback(FeedbackKind.COLLISION, "Obstacle collision")
                    soundHaptics.playCollision()
                } else {
                    stats.obstaclesDodged++
                }
            }
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
            } else {
                p.vy -= p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
        }
    }

    private fun updateShockwaves(dt: Float) {
        for (r in shockwaves) {
            if (!r.active) continue
            r.life += dt
            if (r.life >= r.maxLife) {
                r.active = false
            } else {
                val t = r.life / r.maxLife
                r.radius = 0.5f + (r.maxRadius - 0.5f) * (1f - (1f - t) * (1f - t))
            }
        }
    }

    private fun updateAmbientDust(dt: Float, speed: Float) {
        for (d in ambientDust) {
            d.z += dt * speed * d.speedMult
            if (d.z > 12f) d.z -= 110f
        }
    }

    private fun updateStreaks(dt: Float, speed: Float) {
        for (s in streaks) {
            s.z += dt * speed * s.mult
            if (s.z > 14f) s.z -= 124f
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        val nowMs = System.currentTimeMillis()

        synchronized(this) {
            if (mode != "paused") {
                stepSimulation(dt, nowMs)
            }
            val cfg = activeConfig
            val settings = cfg?.settings ?: AppSettings()
            val palette = themePaletteFor(previewTheme)
            val reduced = settings.reducedMotion
            val useFbo = fbo.isReady && (settings.depthOfFieldEnabled || settings.colorGradingEnabled || settings.volumetricFogEnabled)

            if (useFbo) {
                fbo.bind()
            } else {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                GLES20.glViewport(0, 0, viewportW, viewportH)
            }

            GLES20.glClearColor(palette.bg[0], palette.bg[1], palette.bg[2], 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            // 1. HDRI Sky Dome Pass
            drawHdriSky(palette, if (settings.volumetricFogEnabled) 1f else 0.15f)

            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            // Prepare PBR shader uniforms & bind procedural textures (roughness / displacement / AO)
            bindPbrCommon(palette, settings.volumetricFogEnabled)

            // 2. Planar Reflection Pass (inverted geometry beneath glossy translucent track deck)
            if (settings.planarReflectionsEnabled) {
                GLES20.glDepthMask(false)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glUniform1f(pbrShader.uIsMirrorPass, 1f)
                drawGatesAndMonoliths(palette, mirrored = true)
                drawEntities(mirrored = true)
                drawPlayerVehicle(mirrored = true)
                GLES20.glUniform1f(pbrShader.uIsMirrorPass, 0f)
                GLES20.glDepthMask(true)
            }

            // 3. Displaced PBR Track Deck (clear-coat wet reflections + roughness + displacement + AO maps)
            drawTrackDeckAndRails(palette, translucent = settings.planarReflectionsEnabled)

            // 4. Contact AO Shadow Discs under vehicle, stimuli & obstacles
            drawContactShadows()

            // 5. Opaque PBR Scene Pass (gates, skyline monoliths, stimuli, clear-coat player hovercraft)
            bindPbrCommon(palette, settings.volumetricFogEnabled)
            GLES20.glUniform1f(pbrShader.uIsMirrorPass, 0f)
            drawGatesAndMonoliths(palette, mirrored = false)
            drawEntities(mirrored = false)
            drawPlayerVehicle(mirrored = false)

            // 6. Volumetric Gate Light Cones + Upgraded Particle System + Shockwaves + Streaks
            if (settings.volumetricFogEnabled) {
                drawVolumetricGateCones(palette)
            }
            if (!reduced) {
                drawSpeedStreaks(palette)
            }
            drawParticlesAndDust(palette, reduced)
            drawShockwaves()

            // 7. Fullscreen Post-Processing (Depth of Field, Bloom, ACES Tone Mapping, Color Grading)
            if (useFbo) {
                fbo.unbind(viewportW, viewportH)
                drawPostProcess(palette, settings, reduced)
            }
        }
    }

    private fun drawHdriSky(p: ThemePalette, volumetricAmt: Float) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        skyShader.use()
        GLES20.glUniform1f(skyShader.uTime, worldTime)
        GLES20.glUniform1f(skyShader.uAspect, aspectRatio)
        GLES20.glUniform3f(skyShader.uZenith, p.zenith[0], p.zenith[1], p.zenith[2])
        GLES20.glUniform3f(skyShader.uHorizon, p.horizon[0], p.horizon[1], p.horizon[2])
        GLES20.glUniform3f(skyShader.uSunColor, p.sunColor[0], p.sunColor[1], p.sunColor[2])
        GLES20.glUniform3f(skyShader.uSunDir, p.sunDir[0], p.sunDir[1], p.sunDir[2])
        GLES20.glUniform1f(skyShader.uCamYaw, currentX * 0.08f)
        GLES20.glUniform1f(skyShader.uVolumetric, volumetricAmt)
        fullscreenQuad.drawPosUv(skyShader.aPosition, skyShader.aTexCoord)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun bindPbrCommon(p: ThemePalette, volumetricFog: Boolean) {
        pbrShader.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.roughnessTexId)
        GLES20.glUniform1i(pbrShader.uRoughnessMap, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.displacementTexId)
        GLES20.glUniform1i(pbrShader.uDispMap, 1)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.aoTexId)
        GLES20.glUniform1i(pbrShader.uAoMap, 2)

        GLES20.glUniform3f(pbrShader.uCamPos, camPos[0], camPos[1], camPos[2])
        GLES20.glUniform1f(pbrShader.uTime, worldTime)
        GLES20.glUniform3f(pbrShader.uFogColor, p.horizon[0] * 0.65f, p.horizon[1] * 0.65f, p.horizon[2] * 0.65f)
        GLES20.glUniform1f(pbrShader.uFogDensity, if (volumetricFog) 0.0155f else 0.009f)
        GLES20.glUniform1f(pbrShader.uVolumetric, if (volumetricFog) 1.0f else 0.0f)
        GLES20.glUniform3f(pbrShader.uZenith, p.zenith[0], p.zenith[1], p.zenith[2])
        GLES20.glUniform3f(pbrShader.uHorizon, p.horizon[0], p.horizon[1], p.horizon[2])
        GLES20.glUniform3f(pbrShader.uSunColor, p.sunColor[0], p.sunColor[1], p.sunColor[2])
        GLES20.glUniform3f(pbrShader.uSunDir, p.sunDir[0], p.sunDir[1], p.sunDir[2])
        GLES20.glUniform3f(pbrShader.uAccentColor, p.rail[0], p.rail[1], p.rail[2])
    }

    private fun drawPbrMesh(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float = 0f, rotZ: Float = 0f,
        rgb: FloatArray,
        emissiveR: Float = 0f, emissiveG: Float = 0f, emissiveB: Float = 0f,
        alpha: Float = 1f,
        roughness: Float = 0.42f,
        metallic: Float = 0.25f,
        clearCoat: Float = 0.35f,
        clearCoatRoughness: Float = 0.14f,
        dispStrength: Float = 0f,
        useMaps: Boolean = false,
        uvScaleX: Float = 1f, uvScaleY: Float = 1f,
        uvOffX: Float = 0f, uvOffY: Float = 0f,
        mirrored: Boolean = false
    ) {
        val drawY = if (mirrored) -y else y
        val drawSy = if (mirrored) -sy else sy
        val drawRotZ = if (mirrored) -rotZ else rotZ

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, drawY, z)
        if (drawRotZ != 0f) Matrix.rotateM(modelMatrix, 0, drawRotZ, 0f, 0f, 1f)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, drawSy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(pbrShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(pbrShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(pbrShader.uColor, rgb[0], rgb[1], rgb[2])
        GLES20.glUniform3f(pbrShader.uEmissive, emissiveR, emissiveG, emissiveB)
        GLES20.glUniform1f(pbrShader.uAlpha, alpha)
        GLES20.glUniform1f(pbrShader.uRoughness, roughness)
        GLES20.glUniform1f(pbrShader.uMetallic, metallic)
        GLES20.glUniform1f(pbrShader.uClearCoat, clearCoat)
        GLES20.glUniform1f(pbrShader.uClearCoatRoughness, clearCoatRoughness)
        GLES20.glUniform1f(pbrShader.uDispStrength, dispStrength)
        GLES20.glUniform2f(pbrShader.uUvScale, uvScaleX, uvScaleY)
        GLES20.glUniform2f(pbrShader.uUvOffset, uvOffX, uvOffY)
        GLES20.glUniform1f(pbrShader.uUseMaps, if (useMaps) 1f else 0f)

        mesh.draw(pbrShader.aPosition, pbrShader.aNormal, pbrShader.aTexCoord)
    }

    private fun drawTrackDeckAndRails(p: ThemePalette, translucent: Boolean) {
        val roadW = lanes * laneWidth
        val halfW = roadW / 2f

        // Displaced glossy PBR asphalt deck with roughness, displacement & AO maps + clear-coat puddles
        drawPbrMesh(
            mesh = trackDeckMesh,
            x = 0f, y = 0f, z = -52f,
            sx = roadW, sy = 1f, sz = 150f,
            rgb = p.deck,
            alpha = if (translucent) 0.72f else 1f,
            roughness = 0.48f,
            metallic = 0.18f,
            clearCoat = 0.88f,
            clearCoatRoughness = 0.08f,
            dispStrength = 0.022f,
            useMaps = true,
            uvScaleX = 1.0f, uvScaleY = 1.0f,
            uvOffX = 0f, uvOffY = -trackScroll
        )

        // Metallic guardrails with glowing emissive trim
        for (side in floatArrayOf(-1f, 1f)) {
            drawPbrMesh(
                boxMesh, side * (halfW + 0.35f), 0.35f, -52f, 0.45f, 0.7f, 150f,
                rgb = floatArrayOf(0.06f, 0.09f, 0.16f),
                roughness = 0.35f, metallic = 0.65f, clearCoat = 0.4f,
                useMaps = true, uvScaleX = 1f, uvScaleY = 18f, uvOffY = -trackScroll
            )
            drawPbrMesh(
                boxMesh, side * (halfW + 0.12f), 0.58f, -52f, 0.14f, 0.14f, 150f,
                rgb = p.rail, emissiveR = p.rail[0] * 0.75f, emissiveG = p.rail[1] * 0.75f, emissiveB = p.rail[2] * 0.75f,
                roughness = 0.18f, metallic = 0.3f, clearCoat = 0.9f
            )
        }

        // Lane dashes floating just above displaced road crest
        val dashColor = floatArrayOf(p.rail[0] * 0.58f, p.rail[1] * 0.58f, p.rail[2] * 0.58f)
        for (l in 1 until lanes) {
            val lx = -halfW + l * laneWidth
            var z = -108f + dashOffset
            while (z < 10f) {
                drawPbrMesh(
                    boxMesh, lx, 0.045f, z, 0.09f, 0.02f, 2.2f,
                    rgb = dashColor,
                    emissiveR = dashColor[0] * 0.35f, emissiveG = dashColor[1] * 0.35f, emissiveB = dashColor[2] * 0.35f,
                    roughness = 0.25f, clearCoat = 0.5f
                )
                z += 6f
            }
        }
    }

    private fun drawGatesAndMonoliths(p: ThemePalette, mirrored: Boolean) {
        val roadW = lanes * laneWidth
        val gateSpan = roadW + 2.4f
        for (i in 0 until 6) {
            val gz = -i * 22f - 12f + gateOffset
            drawPbrMesh(
                boxMesh, -gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f,
                rgb = p.monolith, roughness = 0.38f, metallic = 0.55f, clearCoat = 0.45f,
                useMaps = !mirrored, mirrored = mirrored
            )
            drawPbrMesh(
                boxMesh, gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f,
                rgb = p.monolith, roughness = 0.38f, metallic = 0.55f, clearCoat = 0.45f,
                useMaps = !mirrored, mirrored = mirrored
            )
            drawPbrMesh(
                boxMesh, 0f, 7.6f, gz, gateSpan + 0.55f, 0.48f, 0.68f,
                rgb = p.monolith, roughness = 0.38f, metallic = 0.55f, clearCoat = 0.45f,
                mirrored = mirrored
            )
            drawPbrMesh(
                boxMesh, 0f, 7.28f, gz + 0.26f, gateSpan - 1.2f, 0.14f, 0.18f,
                rgb = p.rail,
                emissiveR = p.rail[0] * 0.85f, emissiveG = p.rail[1] * 0.85f, emissiveB = p.rail[2] * 0.85f,
                roughness = 0.15f, clearCoat = 0.9f, mirrored = mirrored
            )
        }

        for (m in monoliths) {
            drawPbrMesh(
                boxMesh, m[0], m[1], m[2], m[3], m[4], m[5],
                rgb = p.monolith, roughness = 0.44f, metallic = 0.48f, clearCoat = 0.35f,
                useMaps = !mirrored, uvScaleX = 1f, uvScaleY = 2.5f, mirrored = mirrored
            )
        }
    }

    private fun drawEntities(mirrored: Boolean) {
        val spin = worldTime * 110f
        for (e in entities) {
            if (e.checked && e.kind != StimulusKind.OBSTACLE) continue
            val bob = 1.04f + sin(worldTime * 3.2f + e.id) * 0.14f
            when (e.kind) {
                StimulusKind.TARGET, StimulusKind.DISTRACTOR -> {
                    val rgb = hexToRgb(e.rule.colorHex)
                    val glow = if (e.kind == StimulusKind.TARGET) 0.52f else 0.20f
                    val mesh = when (e.rule.shape) {
                        StimulusShape.ORB -> sphereMesh
                        StimulusShape.PRISM -> prismMesh
                        StimulusShape.DIAMOND -> diamondMesh
                    }
                    drawPbrMesh(
                        mesh, e.x, bob, e.z, 1f, 1f, 1f, rotY = spin,
                        rgb = rgb,
                        emissiveR = rgb[0] * glow, emissiveG = rgb[1] * glow, emissiveB = rgb[2] * glow,
                        roughness = 0.16f, metallic = 0.38f, clearCoat = 1.0f, clearCoatRoughness = 0.06f,
                        dispStrength = if (e.kind == StimulusKind.TARGET && !mirrored) 0.015f else 0f,
                        useMaps = !mirrored, mirrored = mirrored
                    )
                }
                StimulusKind.NOGO -> {
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    drawPbrMesh(
                        nogoMesh, e.x, 1.05f, e.z, 1.05f, 1.05f, 1.05f, rotY = -spin * 0.8f,
                        rgb = rgb, emissiveR = 0.52f, emissiveG = 0.08f, emissiveB = 0.14f,
                        roughness = 0.22f, metallic = 0.45f, clearCoat = 0.92f, mirrored = mirrored
                    )
                }
                StimulusKind.OBSTACLE -> {
                    val base = floatArrayOf(0.18f, 0.20f, 0.26f)
                    val hazard = floatArrayOf(0.96f, 0.32f, 0.38f)
                    drawPbrMesh(
                        boxMesh, e.x, 0.35f, e.z, 1.9f, 0.7f, 0.6f,
                        rgb = base, roughness = 0.52f, metallic = 0.58f, clearCoat = 0.3f,
                        useMaps = !mirrored, mirrored = mirrored
                    )
                    drawPbrMesh(
                        boxMesh, e.x, 0.85f, e.z, 1.95f, 0.32f, 0.66f,
                        rgb = hazard, emissiveR = 0.48f, emissiveG = 0.07f, emissiveB = 0.09f,
                        roughness = 0.28f, clearCoat = 0.72f, mirrored = mirrored
                    )
                    drawPbrMesh(boxMesh, e.x - 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard, roughness = 0.28f, clearCoat = 0.6f, mirrored = mirrored)
                    drawPbrMesh(boxMesh, e.x + 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard, roughness = 0.28f, clearCoat = 0.6f, mirrored = mirrored)
                }
            }
        }
    }

    private fun drawPlayerVehicle(mirrored: Boolean) {
        val hoverY = 0.58f + sin(worldTime * 4.5f) * 0.055f
        val accent = if (hitFlashTimer > 0f) hitFlashRgb else hexToRgb(activeRule.colorHex)
        val bodyColor = floatArrayOf(0.86f, 0.90f, 0.95f)
        val canopyColor = floatArrayOf(0.06f, 0.12f, 0.22f)
        val thrusterColor = floatArrayOf(0.22f, 0.78f, 1.0f)

        // Clear-coat metallic hero fuselage
        drawPbrMesh(
            noseMesh, currentX, hoverY, 0f, 1f, 1f, 1f, rotY = yawAngleDeg, rotZ = bankAngleDeg,
            rgb = bodyColor, roughness = 0.18f, metallic = 0.62f, clearCoat = 1.0f, clearCoatRoughness = 0.05f,
            useMaps = !mirrored, mirrored = mirrored
        )
        // High-gloss dark glass cockpit canopy reflecting HDRI sky
        drawPbrMesh(
            sphereMesh, currentX, hoverY + 0.26f, 0.05f, 0.48f, 0.34f, 0.78f,
            rotY = yawAngleDeg, rotZ = bankAngleDeg,
            rgb = canopyColor, emissiveR = 0.03f, emissiveG = 0.10f, emissiveB = 0.18f,
            roughness = 0.06f, metallic = 0.35f, clearCoat = 1.0f, clearCoatRoughness = 0.04f,
            mirrored = mirrored
        )
        drawPbrMesh(
            boxMesh, currentX, hoverY - 0.04f, 0.28f, 2.7f, 0.10f, 0.62f,
            rotY = yawAngleDeg, rotZ = bankAngleDeg,
            rgb = floatArrayOf(0.16f, 0.22f, 0.32f), roughness = 0.28f, metallic = 0.72f, clearCoat = 0.85f,
            mirrored = mirrored
        )
        for (side in floatArrayOf(-1f, 1f)) {
            drawPbrMesh(
                boxMesh, currentX + side * 1.38f, hoverY + 0.06f, 0.25f, 0.18f, 0.34f, 0.85f,
                rotY = yawAngleDeg, rotZ = bankAngleDeg,
                rgb = accent, emissiveR = accent[0] * 0.72f, emissiveG = accent[1] * 0.72f, emissiveB = accent[2] * 0.72f,
                roughness = 0.16f, metallic = 0.25f, clearCoat = 1.0f, mirrored = mirrored
            )
            val pulse = 0.78f + sin(worldTime * 28f) * 0.22f
            drawPbrMesh(
                sphereMesh, currentX + side * 0.32f, hoverY - 0.02f, 0.72f + pulse * 0.18f,
                0.22f, 0.22f, 0.56f * pulse,
                rgb = thrusterColor, emissiveR = 0.26f, emissiveG = 0.82f, emissiveB = 1.0f,
                roughness = 0.10f, clearCoat = 0.5f, mirrored = mirrored
            )
        }
    }

    private fun drawContactShadows() {
        spriteShader.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.contactShadowTexId)
        GLES20.glUniform1i(spriteShader.uTex, 0)
        GLES20.glUniform1f(spriteShader.uUseTex, 1f)
        GLES20.glUniform3f(spriteShader.uColor, 1f, 1f, 1f)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        // Player contact AO disc
        drawSprite(groundQuad, currentX, 0.03f, 0.1f, 3.2f, 1f, 3.2f, alpha = 0.78f)

        // Entity & obstacle contact AO discs
        for (e in entities) {
            if (e.checked && e.kind != StimulusKind.OBSTACLE) continue
            val sx = if (e.kind == StimulusKind.OBSTACLE) 2.8f else 1.75f
            val sz = if (e.kind == StimulusKind.OBSTACLE) 1.55f else 1.75f
            drawSprite(groundQuad, e.x, 0.03f, e.z, sx, 1f, sz, alpha = 0.65f)
        }

        GLES20.glDepthMask(true)
    }

    private fun drawVolumetricGateCones(p: ThemePalette) {
        spriteShader.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.particleGlowTexId)
        GLES20.glUniform1i(spriteShader.uTex, 0)
        GLES20.glUniform1f(spriteShader.uUseTex, 1f)
        GLES20.glUniform3f(spriteShader.uColor, p.rail[0], p.rail[1], p.rail[2])
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        val roadW = lanes * laneWidth
        for (i in 0 until 6) {
            val gz = -i * 22f - 12f + gateOffset
            drawSprite(billboardQuad, 0f, 3.8f, gz + 0.25f, roadW + 3.2f, 7.2f, 1f, alpha = 0.13f)
        }

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawSpeedStreaks(p: ThemePalette) {
        spriteShader.use()
        GLES20.glUniform1f(spriteShader.uUseTex, 0f)
        GLES20.glUniform3f(spriteShader.uColor, p.rail[0], p.rail[1], p.rail[2])
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        val active = mode == "playing"
        val intensity = if (active) ((currentBlockLevel - 1) / 9f).coerceIn(0.18f, 1f) else 0.22f
        val alpha = 0.14f + intensity * 0.44f
        for (s in streaks) {
            drawSprite(boxMesh, s.x, s.y, s.z, 0.06f, 0.06f, s.len * (0.75f + intensity * 1.4f), alpha = alpha)
        }

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawParticlesAndDust(p: ThemePalette, reduced: Boolean) {
        spriteShader.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.particleGlowTexId)
        GLES20.glUniform1i(spriteShader.uTex, 0)
        GLES20.glUniform1f(spriteShader.uUseTex, 1f)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        // Glowing burst sparks + twin thruster exhaust trails
        for (pt in particles) {
            if (!pt.active) continue
            val t = (1f - pt.life / pt.maxLife).coerceIn(0f, 1f)
            val s = pt.size * (0.35f + 0.75f * t)
            GLES20.glUniform3f(spriteShader.uColor, pt.r, pt.g, pt.b)
            drawSprite(billboardQuad, pt.x, pt.y, pt.z, s, s, 1f, alpha = t * 0.9f)
        }

        // Ambient floating atmospheric motes
        if (!reduced) {
            GLES20.glUniform3f(spriteShader.uColor, p.sunColor[0], p.sunColor[1], p.sunColor[2])
            for (d in ambientDust) {
                val bobY = d.y + sin(worldTime * 1.4f + d.phase) * 0.35f
                val alpha = 0.22f + 0.14f * sin(worldTime * 2.2f + d.phase)
                drawSprite(billboardQuad, d.x, bobY, d.z, d.size, d.size, 1f, alpha = alpha)
            }
        }

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawShockwaves() {
        spriteShader.use()
        GLES20.glUniform1f(spriteShader.uUseTex, 0f)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        for (ring in shockwaves) {
            if (!ring.active) continue
            val fade = (1f - ring.life / ring.maxLife).coerceIn(0f, 1f)
            GLES20.glUniform3f(spriteShader.uColor, ring.r, ring.g, ring.b)
            drawSprite(ringMesh, ring.x, ring.y, ring.z, ring.radius, 1f, ring.radius, alpha = fade * 0.72f)
        }

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawSprite(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(spriteShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(spriteShader.uAlpha, alpha)
        mesh.drawPosUv(spriteShader.aPosition, spriteShader.aTexCoord)
    }

    private fun drawPostProcess(p: ThemePalette, settings: AppSettings, reduced: Boolean) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        postShader.use()

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fbo.colorTexId)
        GLES20.glUniform1i(postShader.uSceneTex, 0)
        GLES20.glUniform2f(postShader.uTexelSize, 1f / max(1, viewportW), 1f / max(1, viewportH))

        val dofAmt = if (settings.depthOfFieldEnabled && !reduced) 0.85f else 0f
        val bloomAmt = if (settings.volumetricFogEnabled) 0.42f else 0.14f
        val speedNorm = if (mode == "playing") ((currentBlockLevel - 1) / 9f).coerceIn(0f, 1f) else 0f
        val chromaAmt = if (reduced) 0f else 0.0012f + speedNorm * 0.0026f

        GLES20.glUniform1f(postShader.uDofStrength, dofAmt)
        GLES20.glUniform1f(postShader.uBloomStrength, bloomAmt)
        GLES20.glUniform1f(postShader.uColorGradeEnabled, if (settings.colorGradingEnabled) 1f else 0f)
        GLES20.glUniform3f(postShader.uShadowTint, p.shadowTint[0], p.shadowTint[1], p.shadowTint[2])
        GLES20.glUniform3f(postShader.uHighlightTint, p.highlightTint[0], p.highlightTint[1], p.highlightTint[2])
        GLES20.glUniform1f(postShader.uChromaStrength, chromaAmt)
        GLES20.glUniform3f(postShader.uHitFlashColor, hitFlashRgb[0], hitFlashRgb[1], hitFlashRgb[2])
        GLES20.glUniform1f(postShader.uHitFlashAmt, (hitFlashTimer / 0.34f).coerceIn(0f, 1f))

        fullscreenQuad.drawPosUv(postShader.aPosition, postShader.aTexCoord)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }
}
