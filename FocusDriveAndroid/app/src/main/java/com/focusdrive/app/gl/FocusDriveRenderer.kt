package com.focusdrive.app.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.focusdrive.app.game.AdaptiveEngine
import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class ThemeColors(
    val bg: FloatArray,
    val deck: FloatArray,
    val rail: FloatArray,
    val monolith: FloatArray
)

private fun themeColorsFor(theme: TrackTheme): ThemeColors = when (theme) {
    TrackTheme.OBSIDIAN -> ThemeColors(
        bg = floatArrayOf(0.024f, 0.043f, 0.078f),
        deck = floatArrayOf(0.09f, 0.14f, 0.21f),
        rail = floatArrayOf(0.13f, 0.83f, 0.93f),
        monolith = floatArrayOf(0.08f, 0.12f, 0.19f)
    )
    TrackTheme.SOLAR -> ThemeColors(
        bg = floatArrayOf(0.09f, 0.04f, 0.05f),
        deck = floatArrayOf(0.15f, 0.11f, 0.13f),
        rail = floatArrayOf(0.96f, 0.62f, 0.04f),
        monolith = floatArrayOf(0.18f, 0.09f, 0.11f)
    )
    TrackTheme.CRYO -> ThemeColors(
        bg = floatArrayOf(0.015f, 0.07f, 0.085f),
        deck = floatArrayOf(0.06f, 0.16f, 0.19f),
        rail = floatArrayOf(0.37f, 0.92f, 0.83f),
        monolith = floatArrayOf(0.06f, 0.14f, 0.17f)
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
    var life: Float = 0f,
    var maxLife: Float = 0.45f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f
)

private class SpeedStreak(
    val x: Float,
    val y: Float,
    var z: Float,
    val len: Float,
    val mult: Float
)

/**
 * Full native OpenGL ES 3D simulation & renderer for FocusDrive Android.
 * Runs continuous real-time Rotation Vector tilt, analog touch/drag steering,
 * adaptive difficulty 1.0–10.0, double waves, swaying stimuli, speed lines,
 * dual-task Go/No-Go tap prompts, particles, and trauma camera shake.
 */
class FocusDriveRenderer(
    private val tiltController: RotationVectorTiltController,
    private val soundHaptics: SoundHaptics,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onSessionComplete: (SessionRecord) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var boxMesh: MeshData
    private lateinit var sphereMesh: MeshData
    private lateinit var prismMesh: MeshData
    private lateinit var nogoMesh: MeshData
    private lateinit var diamondMesh: MeshData
    private lateinit var noseMesh: MeshData

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspectRatio = 16f / 9f
    private var currentFov = 60f
    private var lastFrameNs = 0L
    private var lastHudEmitMs = 0L
    private var lastSpawnMs = 0L

    // Game state (guarded lightly via @Volatile / synchronized queue)
    @Volatile private var mode = "title" // "title" | "playing" | "paused"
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
    private var dashOffset = 0f
    private var gateOffset = 0f
    private var elapsedSec = 0f
    private var difficulty = 1.0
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
    private val particles = Array(48) { Particle() }
    private var particleCursor = 0
    private val streaks = Array(28) { i ->
        val side = if (i % 2 == 0) -1f else 1f
        SpeedStreak(
            x = side * (7.2f + (i % 6) * 0.95f),
            y = 0.9f + (i % 5) * 1.15f,
            z = -Random.nextFloat() * 110f + 10f,
            len = 2.0f + (i % 4) * 0.85f,
            mult = 1.1f + (i % 3) * 0.25f
        )
    }

    private val monoliths = List(30) { i ->
        val side = if (i % 2 == 0) -1f else 1f
        val x = side * (11f + (i * 7 % 20))
        val h = 7f + (i * 11 % 22)
        val w = 2.2f + (i % 4) * 1.2f
        val z = -((i * 13) % 120) + 10f
        floatArrayOf(x, h / 2f - 1.5f, z, w, h, w)
    }

    private val laneWidth = 2.45f
    private val spawnZ = -96f
    private val despawnZ = 14f

    private fun laneToX(lane: Int): Float = (lane - (lanes - 1) / 2f) * laneWidth
    private fun maxSteerX(): Float = (lanes * laneWidth) / 2f - 1.85f
    private fun xToNearestLane(x: Float): Int =
        (x / laneWidth + (lanes - 1) / 2f).roundToInt().coerceIn(0, lanes - 1)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shader = ShaderProgram()
        boxMesh = GeometryBuilder.createBox()
        sphereMesh = GeometryBuilder.createSphere()
        prismMesh = GeometryBuilder.createPrism(6, 0.56f, 0.95f)
        nogoMesh = GeometryBuilder.createPrism(8, 0.62f, 0.34f)
        diamondMesh = GeometryBuilder.createOctahedron()
        noseMesh = GeometryBuilder.createNoseCone()

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / max(1, height).toFloat()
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
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.2f, 175f)
    }

    // --- Control API called from ViewModel / Compose ---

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
            difficulty = config.startingDifficulty.toDouble().coerceIn(1.0, 3.0)
            activeRule = TARGET_RULES[0]
            nextRuleSwitchSec = if (config.durationSec <= 90) 22.0 else 30.0
            val nowMs = System.currentTimeMillis()
            ruleBannerText = "Warm-up: Collect ${activeRule.label} ${activeRule.symbol}"
            ruleBannerUntilMs = nowMs + 3400L
            nextTapPromptSec = if (config.durationSec <= 90) 12.0 else 24.0
            activePrompt = null
            feedback = null
            trauma = 0f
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
            record = Analytics.buildSessionRecord(
                stats = stats,
                config = cfg,
                elapsedSec = max(1.0, elapsedSec.toDouble()),
                endingDifficulty = difficulty,
                timeline = finalTimeline,
                completedFullDuration = completedFull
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
            val rt = max(80, (System.currentTimeMillis() - prompt.spawnedAtMs).toInt())
            activePrompt = null
            if (!prompt.isNoGo) {
                stats.tapHits++
                stats.streak++
                stats.bestStreak = max(stats.bestStreak, stats.streak)
                stats.reactionTimesMs.add(rt)
                winHits++
                winRts.add(rt)
                stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("tap_hit", difficulty, stats.streak))
                pushFeedback(FeedbackKind.HIT, "Target tapped · $rt ms")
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
        val mid = lanes / 2
        val targetX = laneToX(mid)
        entities.add(WorldEntity(entityCounter++, StimulusKind.TARGET, activeRule, targetX, 0f, 0f, 1f, -28f, targetX, nowMs))
        val obsX = laneToX(min(lanes - 1, mid + 1))
        entities.add(WorldEntity(entityCounter++, StimulusKind.OBSTACLE, activeRule, obsX, 0f, 0f, 1f, -44f, obsX, null))
        val distRule = AdaptiveEngine.pickDistractorRule(activeRule)
        val distX = laneToX(max(0, mid - 1))
        entities.add(WorldEntity(entityCounter++, StimulusKind.DISTRACTOR, distRule, distX, 0f, 0f, 1f, -36f, distX, null))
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
            val angle = (2.0 * Math.PI * i / count) + (Random.nextFloat() - 0.5f) * 0.4f
            val spd = 2.6f + Random.nextFloat() * 5.0f
            p.vx = (cos(angle) * spd).toFloat()
            p.vy = 2.0f + Random.nextFloat() * 4.2f
            p.vz = (sin(angle) * spd).toFloat()
            p.life = 0f
            p.maxLife = 0.42f + Random.nextFloat() * 0.22f
            p.r = rgb[0]; p.g = rgb[1]; p.b = rgb[2]
        }
    }

    private fun spawnEntity(nowMs: Long, phase: SessionPhase) {
        val params = AdaptiveEngine.computeDifficultyParams(difficulty, phase)
        val kind = AdaptiveEngine.rollStimulusKind(params)
        val rawLane = Random.nextInt(lanes)
        val sameLane = entities.any { abs(it.baseX - laneToX(rawLane)) < 1.2f && it.z < spawnZ + 12f }
        val chosenLane = if (sameLane) (rawLane + 2) % lanes else rawLane
        addSingleEntity(nowMs, kind, chosenLane, spawnZ, params.swayAmplitude)

        if (params.doubleSpawnChance > 0.0 && Random.nextDouble() < params.doubleSpawnChance) {
            var secondLane = (chosenLane + 1 + Random.nextInt(max(1, lanes - 2))) % lanes
            if (secondLane == chosenLane) secondLane = (chosenLane + 2) % lanes
            var secondKind = AdaptiveEngine.rollStimulusKind(params)
            if (kind == StimulusKind.OBSTACLE && secondKind == StimulusKind.OBSTACLE) {
                secondKind = if (Random.nextBoolean()) StimulusKind.TARGET else StimulusKind.DISTRACTOR
            }
            addSingleEntity(nowMs, secondKind, secondLane, spawnZ - 4f, params.swayAmplitude)
        }
    }

    private fun addSingleEntity(nowMs: Long, kind: StimulusKind, lane: Int, zPos: Float, swayAmp: Float) {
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
                enteredWindowMs = null
            )
        )
    }

    private fun emitHud(nowMs: Long) {
        val cfg = activeConfig ?: return
        val phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
        val maxS = max(1f, maxSteerX())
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
                isPaused = mode == "paused"
            )
        )
    }

    private fun stepSimulation(dt: Float, nowMs: Long) {
        worldTime += dt
        val cfg = activeConfig
        val reduced = cfg?.settings?.reducedMotion == true

        if (mode != "playing" || cfg == null) {
            val spd = if (reduced) 8f else 18f
            dashOffset = (dashOffset + dt * spd) % 6f
            gateOffset = (gateOffset + dt * spd) % 22f
            updateStreaks(dt, spd)
            updateParticles(dt)
            currentX = sin(worldTime * 0.45f) * 1.1f
            bankAngleDeg = cos(worldTime * 0.45f) * -6f
            Matrix.setLookAtM(
                viewMatrix, 0,
                -2.2f + sin(worldTime * 0.35f) * 1.1f, 4.9f, 9.8f,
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
        val steerSens = cfg.settings.steerSensitivity
        val maxS = maxSteerX()

        // Drag steering delta (analog mode)
        if (pendingDragDeltaNorm != 0f) {
            val drag = pendingDragDeltaNorm
            pendingDragDeltaNorm = 0f
            if (cfg.settings.movementMode == MovementMode.ANALOG) {
                targetX = (targetX + drag * maxS * (1.8f + steerSens * 0.14f)).coerceIn(-maxS, maxS)
            }
        }

        // Continuous real-time tilt OR hold button steering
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

        // Smooth damping + aerodynamic banking
        prevX = currentX
        val alpha = 1f - kotlin.math.exp(-(if (cfg.settings.movementMode == MovementMode.ANALOG) 12f + steerSens * 1.3f else 9f + steerSens).toDouble() * dt).toFloat()
        currentX += (targetX - currentX) * alpha
        val vx = (currentX - prevX) / max(0.001f, dt)
        bankAngleDeg += ((-vx * 1.65f).coerceIn(-22f, 22f) - bankAngleDeg) * min(1f, dt * 14f)
        yawAngleDeg += ((-vx * 0.7f).coerceIn(-9f, 9f) - yawAngleDeg) * min(1f, dt * 14f)

        // Rule switching
        if (phase == SessionPhase.TRAINING && elapsedSec >= nextRuleSwitchSec) {
            activeRule = AdaptiveEngine.pickNextTargetRule(activeRule)
            stats.ruleSwitches++
            nextRuleSwitchSec = elapsedSec + params.ruleSwitchIntervalSec
            ruleBannerText = "Rule Change: Collect ${activeRule.label} ${activeRule.symbol}"
            ruleBannerUntilMs = nowMs + 3600L
            pushFeedback(FeedbackKind.RULE_SWITCH, "New rule: ${activeRule.shortLabel}")
            soundHaptics.playRuleSwitch()
        }

        // Dual-task tap prompts
        if (cfg.settings.tapPromptsEnabled && phase == SessionPhase.TRAINING && activePrompt == null && elapsedSec >= nextTapPromptSec) {
            val isNoGo = Random.nextFloat() < 0.28f
            activePrompt = TapPromptState(
                id = promptCounter++,
                isNoGo = isNoGo,
                rule = activeRule,
                sideLeft = Random.nextBoolean(),
                topPct = 0.30f + Random.nextFloat() * 0.14f,
                spawnedAtMs = nowMs,
                expiresAtMs = nowMs + params.promptDurationMs,
                durationMs = params.promptDurationMs
            )
            soundHaptics.playPromptAppear(isNoGo)
            nextTapPromptSec = elapsedSec + params.tapPromptIntervalSec
        }
        activePrompt?.let { prompt ->
            if (nowMs >= prompt.expiresAtMs) {
                activePrompt = null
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

        // Scroll road dashes & gates
        dashOffset = (dashOffset + dt * params.speed) % 6f
        gateOffset = (gateOffset + dt * params.speed) % 22f
        if (nowMs - lastSpawnMs >= params.spawnIntervalMs) {
            lastSpawnMs = nowMs
            spawnEntity(nowMs, phase)
        }

        // Entities update & collisions
        val hitRadius = if (cfg.settings.movementMode == MovementMode.ANALOG) 1.55f else laneWidth * 0.56f
        val iter = entities.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.z += params.speed * dt
            if (e.swayAmp > 0f && !reduced) {
                e.x = (e.baseX + sin(worldTime * e.swaySpeed + e.swayPhase) * e.swayAmp)
                    .coerceIn(-maxS + 0.2f, maxS - 0.2f)
            }
            if (e.enteredWindowMs == null && e.z >= -48f) {
                e.enteredWindowMs = nowMs
            }
            if (!e.checked && e.z >= -1.15f) {
                e.checked = true
                val hit = abs(currentX - e.x) < hitRadius
                resolveEntity(e, hit, nowMs)
            }
            if (e.z > despawnZ) iter.remove()
        }

        // Adaptive difficulty evaluation every 10s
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

        // Hit flash & trauma camera shake
        if (hitFlashTimer > 0f) hitFlashTimer = max(0f, hitFlashTimer - dt)
        trauma = max(0f, trauma - dt * 1.9f)
        val shake = if (reduced) 0f else trauma * trauma * 0.4f
        val sx = (Random.nextFloat() - 0.5f) * shake
        val sy = (Random.nextFloat() - 0.5f) * shake

        val baseSpeedFov = if (reduced) 60f else 60f + (difficulty.toFloat() - 1f) * 1.3f
        val targetFov = computeTargetFov(baseSpeedFov)
        if (abs(currentFov - targetFov) > 0.08f) {
            currentFov += (targetFov - currentFov) * min(1f, dt * 4f)
            updateProjection()
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            currentX * 0.48f + sx, 6.1f + sy, 10.6f,
            currentX * 0.34f, 0.15f, -20f,
            0f, 1f, 0f
        )

        updateStreaks(dt, params.speed)
        updateParticles(dt)

        if (nowMs - lastHudEmitMs >= 100L) {
            lastHudEmitMs = nowMs
            emitHud(nowMs)
        }
    }

    private fun resolveEntity(e: WorldEntity, hit: Boolean, nowMs: Long) {
        when (e.kind) {
            StimulusKind.TARGET -> {
                if (hit) {
                    stats.targetHits++
                    stats.streak++
                    stats.bestStreak = max(stats.bestStreak, stats.streak)
                    winHits++
                    e.enteredWindowMs?.let { start ->
                        val rt = (nowMs - start).toInt().coerceIn(120, 3500)
                        stats.reactionTimesMs.add(rt)
                        winRts.add(rt)
                    }
                    val delta = AdaptiveEngine.computeScoreDelta("target_hit", difficulty, stats.streak)
                    stats.score += delta
                    val rgb = hexToRgb(e.rule.colorHex)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.12f
                    spawnBurst(currentX, 1.0f, 0f, rgb, 12)
                    pushFeedback(FeedbackKind.HIT, "+$delta ${e.rule.shortLabel}")
                    soundHaptics.playTargetHit(stats.streak)
                } else {
                    stats.targetMisses++
                    stats.streak = 0
                    winMisses++
                    pushFeedback(FeedbackKind.MISS, "Target missed")
                }
            }
            StimulusKind.DISTRACTOR -> {
                if (hit) {
                    stats.distractorFalseAlarms++
                    stats.streak = 0
                    winFalseAlarms++
                    stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("distractor_fa", difficulty, 0))
                    val rgb = floatArrayOf(0.96f, 0.62f, 0.04f)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.18f
                    trauma = min(1f, trauma + 0.25f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 10)
                    pushFeedback(FeedbackKind.FALSE_ALARM, "Distractor hit")
                    soundHaptics.playFalseAlarm()
                } else {
                    stats.distractorCorrectRejects++
                    winCorrectRejects++
                }
            }
            StimulusKind.NOGO -> {
                if (hit) {
                    stats.nogoErrors++
                    stats.streak = 0
                    winFalseAlarms++
                    stats.score = max(0, stats.score + AdaptiveEngine.computeScoreDelta("nogo_error", difficulty, 0))
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    hitFlashRgb = rgb
                    hitFlashTimer = 0.25f
                    trauma = min(1f, trauma + 0.50f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 16)
                    pushFeedback(FeedbackKind.NOGO_ERROR, "No-Go collected")
                    soundHaptics.playNoGoError()
                } else {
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
                    hitFlashTimer = 0.30f
                    trauma = min(1f, trauma + 0.72f)
                    spawnBurst(currentX, 1.0f, 0f, rgb, 20)
                    pushFeedback(FeedbackKind.COLLISION, "Obstacle collision")
                    soundHaptics.playCollision()
                } else {
                    stats.obstaclesDodged++
                }
            }
        }
    }

    private fun updateParticles(dt: Float) {
        particles.forEach { p ->
            if (!p.active) return@forEach
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
            } else {
                p.vy -= 11f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
        }
    }

    private fun updateStreaks(dt: Float, speed: Float) {
        streaks.forEach { s ->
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
            val palette = themeColorsFor(previewTheme)
            GLES20.glClearColor(palette.bg[0], palette.bg[1], palette.bg[2], 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            shader.use()
            GLES20.glUniform3f(shader.uFogColor, palette.bg[0], palette.bg[1], palette.bg[2])
            GLES20.glUniform1f(shader.uFogDensity, 0.0135f)
            GLES20.glUniform1f(shader.uAlpha, 1f)

            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            drawTrack(palette)
            drawEntities()
            drawPlayerVehicle(palette)
            drawSpeedStreaks(palette)
            drawParticles()
        }
    }

    private fun drawMesh(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float = 0f, rotZ: Float = 0f,
        rgb: FloatArray,
        emissiveR: Float = 0f, emissiveG: Float = 0f, emissiveB: Float = 0f,
        alpha: Float = 1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(shader.uColor, rgb[0], rgb[1], rgb[2])
        GLES20.glUniform3f(shader.uEmissive, emissiveR, emissiveG, emissiveB)
        GLES20.glUniform1f(shader.uAlpha, alpha)
        mesh.draw(shader)
    }

    private fun drawTrack(p: ThemeColors) {
        val roadW = lanes * laneWidth
        val halfW = roadW / 2f

        // Deck
        drawMesh(boxMesh, 0f, -0.1f, -52f, roadW, 0.2f, 150f, rgb = p.deck)

        // Guardrails + glowing accent strips
        for (side in floatArrayOf(-1f, 1f)) {
            drawMesh(boxMesh, side * (halfW + 0.35f), 0.35f, -52f, 0.45f, 0.7f, 150f, rgb = floatArrayOf(0.06f, 0.09f, 0.16f))
            drawMesh(
                boxMesh, side * (halfW + 0.12f), 0.58f, -52f, 0.14f, 0.14f, 150f,
                rgb = p.rail, emissiveR = p.rail[0] * 0.6f, emissiveG = p.rail[1] * 0.6f, emissiveB = p.rail[2] * 0.6f
            )
        }

        // Scrolling lane divider dashes
        val dashColor = floatArrayOf(p.rail[0] * 0.45f, p.rail[1] * 0.45f, p.rail[2] * 0.45f)
        for (l in 1 until lanes) {
            val lx = -halfW + l * laneWidth
            var z = -108f + dashOffset
            while (z < 10f) {
                drawMesh(boxMesh, lx, 0.02f, z, 0.09f, 0.02f, 2.2f, rgb = dashColor, emissiveR = dashColor[0] * 0.2f, emissiveG = dashColor[1] * 0.2f, emissiveB = dashColor[2] * 0.2f)
                z += 6f
            }
        }

        // Overhead arch gates
        val gateSpan = roadW + 2.4f
        for (i in 0 until 6) {
            val gz = -i * 22f - 12f + gateOffset
            drawMesh(boxMesh, -gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f, rgb = p.monolith)
            drawMesh(boxMesh, gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f, rgb = p.monolith)
            drawMesh(boxMesh, 0f, 7.6f, gz, gateSpan + 0.55f, 0.48f, 0.68f, rgb = p.monolith)
            drawMesh(
                boxMesh, 0f, 7.28f, gz + 0.26f, gateSpan - 1.2f, 0.12f, 0.16f,
                rgb = p.rail, emissiveR = p.rail[0] * 0.45f, emissiveG = p.rail[1] * 0.45f, emissiveB = p.rail[2] * 0.45f
            )
        }

        // Skyline monoliths
        monoliths.forEach { m ->
            drawMesh(boxMesh, m[0], m[1], m[2], m[3], m[4], m[5], rgb = p.monolith)
        }
    }

    private fun drawEntities() {
        val spin = worldTime * 110f
        entities.forEach { e ->
            if (e.checked && e.kind != StimulusKind.OBSTACLE) return@forEach
            val bob = 1.04f + sin(worldTime * 3.2f + e.id) * 0.14f
            when (e.kind) {
                StimulusKind.TARGET, StimulusKind.DISTRACTOR -> {
                    val rgb = hexToRgb(e.rule.colorHex)
                    val glow = if (e.kind == StimulusKind.TARGET) 0.38f else 0.16f
                    val mesh = when (e.rule.shape) {
                        StimulusShape.ORB -> sphereMesh
                        StimulusShape.PRISM -> prismMesh
                        StimulusShape.DIAMOND -> diamondMesh
                    }
                    drawMesh(mesh, e.x, bob, e.z, 1f, 1f, 1f, rotY = spin, rgb = rgb, emissiveR = rgb[0] * glow, emissiveG = rgb[1] * glow, emissiveB = rgb[2] * glow)
                }
                StimulusKind.NOGO -> {
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    drawMesh(nogoMesh, e.x, 1.05f, e.z, 1.05f, 1.05f, 1.05f, rotY = -spin * 0.8f, rgb = rgb, emissiveR = 0.42f, emissiveG = 0.08f, emissiveB = 0.12f)
                }
                StimulusKind.OBSTACLE -> {
                    val base = floatArrayOf(0.18f, 0.20f, 0.26f)
                    val hazard = floatArrayOf(0.96f, 0.32f, 0.38f)
                    drawMesh(boxMesh, e.x, 0.35f, e.z, 1.9f, 0.7f, 0.6f, rgb = base)
                    drawMesh(boxMesh, e.x, 0.85f, e.z, 1.95f, 0.32f, 0.66f, rgb = hazard, emissiveR = 0.35f, emissiveG = 0.06f, emissiveB = 0.08f)
                    drawMesh(boxMesh, e.x - 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard)
                    drawMesh(boxMesh, e.x + 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard)
                }
            }
        }
    }

    private fun drawPlayerVehicle(p: ThemeColors) {
        val hoverY = 0.58f + sin(worldTime * 4.5f) * 0.055f
        val accent = if (hitFlashTimer > 0f) hitFlashRgb else hexToRgb(activeRule.colorHex)
        val bodyColor = floatArrayOf(0.86f, 0.90f, 0.95f)
        val canopyColor = floatArrayOf(0.08f, 0.13f, 0.22f)
        val thrusterColor = floatArrayOf(0.22f, 0.74f, 0.97f)

        // Fuselage nose cone
        drawMesh(noseMesh, currentX, hoverY, 0f, 1f, 1f, 1f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = bodyColor)
        // Canopy dome
        drawMesh(sphereMesh, currentX, hoverY + 0.26f, 0.05f, 0.48f, 0.34f, 0.78f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = canopyColor, emissiveR = 0.04f, emissiveG = 0.12f, emissiveB = 0.20f)
        // Wings
        drawMesh(boxMesh, currentX, hoverY - 0.04f, 0.28f, 2.7f, 0.10f, 0.62f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = floatArrayOf(0.18f, 0.24f, 0.34f))
        // Rule-tinted wingtips
        for (side in floatArrayOf(-1f, 1f)) {
            drawMesh(
                boxMesh, currentX + side * 1.38f, hoverY + 0.06f, 0.25f, 0.18f, 0.34f, 0.85f,
                rotY = yawAngleDeg, rotZ = bankAngleDeg,
                rgb = accent, emissiveR = accent[0] * 0.55f, emissiveG = accent[1] * 0.55f, emissiveB = accent[2] * 0.55f
            )
            // Twin glowing thrusters
            val pulse = 0.75f + sin(worldTime * 26f) * 0.22f
            drawMesh(
                sphereMesh, currentX + side * 0.32f, hoverY - 0.02f, 0.72f + pulse * 0.18f,
                0.22f, 0.22f, 0.52f * pulse,
                rgb = thrusterColor, emissiveR = 0.18f, emissiveG = 0.72f, emissiveB = 0.96f
            )
        }
    }

    private fun drawSpeedStreaks(p: ThemeColors) {
        if (activeConfig?.settings?.reducedMotion == true) return
        val active = mode == "playing"
        val intensity = if (active) ((difficulty.toFloat() - 1f) / 9f).coerceIn(0.15f, 1f) else 0.2f
        val alpha = 0.10f + intensity * 0.42f
        streaks.forEach { s ->
            drawMesh(
                boxMesh, s.x, s.y, s.z, 0.07f, 0.07f, s.len * (0.7f + intensity * 1.4f),
                rgb = p.rail, emissiveR = p.rail[0] * 0.7f, emissiveG = p.rail[1] * 0.7f, emissiveB = p.rail[2] * 0.7f,
                alpha = alpha
            )
        }
    }

    private fun drawParticles() {
        particles.forEach { pt ->
            if (!pt.active) return@forEach
            val s = 0.18f * (1f - pt.life / pt.maxLife)
            val rgb = floatArrayOf(pt.r, pt.g, pt.b)
            drawMesh(diamondMesh, pt.x, pt.y, pt.z, s, s, s, rotY = pt.life * 320f, rgb = rgb, emissiveR = pt.r * 0.7f, emissiveG = pt.g * 0.7f, emissiveB = pt.b * 0.7f)
        }
    }
}
