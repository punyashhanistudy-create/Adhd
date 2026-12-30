package com.focusdrive.app.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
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
import com.focusdrive.app.game.WorkingMemoryCue
import com.focusdrive.app.game.WorkingMemoryEngine
import com.focusdrive.app.research.EventType
import com.focusdrive.app.research.SessionLog
import com.focusdrive.app.research.Staircase
import com.focusdrive.app.research.TrialEvent
import com.focusdrive.app.research.seededRandom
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
 * Native OpenGL ES 3D simulation & renderer for FocusDrive Android.
 * Uses a single per-session monotonic [SessionLog], one seeded [Random] for gameplay logic,
 * and the pre-specified 20-trial [Staircase] (0.1 step, range 1.0–10.0, optional fixed lock).
 */
class FocusDriveRenderer(
    private val tiltController: RotationVectorTiltController,
    private val soundHaptics: SoundHaptics,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onSessionComplete: (SessionRecord, List<TrialEvent>) -> Unit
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
    private var lastHudEmitNs = 0L
    private var lastSpawnNs = 0L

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
    private var ruleBannerUntilNs = 0L
    private var nextTapPromptSec = 20.0
    private var activePrompt: TapPromptState? = null
    private var feedback: FeedbackEvent? = null
    private var feedbackCounter = 1
    private var entityCounter = 1
    private var promptCounter = 1
    private var trauma = 0f
    private var calmAccentTimer = 0f
    private var calmAccentRgb = floatArrayOf(0.13f, 0.83f, 0.93f)

    // Research layer (monotonic clock, seeded RNG, 20-trial Staircase)
    private var sessionLog = SessionLog(SystemClock::elapsedRealtimeNanos)
    private var gameRng: Random = seededRandom(0L)
    private var staircase: Staircase = Staircase(1.0)
    private var stats = LiveStats()

    // 20-resolved-trial window counters for Staircase
    private var winTargetHits = 0
    private var winTargetMisses = 0
    private var winNonTargetErrors = 0
    private var winNonTargetAvoids = 0
    private var winResolved = 0

    private val timeline = mutableListOf<AdaptivePoint>()

    // Optional 1-back working memory state
    private var nextWmCueSec = 18.0
    private var activeWmCue: WorkingMemoryCue? = null
    private val wmHistory = mutableListOf<String>()
    private var wmTrialCounter = 0

    // Gentle break prompt milestones (no strobing/flashing)
    private var breakHint5MinShown = false
    private var breakHint10MinShown = false
    private var breakPromptUntilNs = 0L

    private val entities = mutableListOf<WorldEntity>()
    private val particles = Array(48) { Particle() }
    private var particleCursor = 0

    // Visual-only streaks (unseeded)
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
    private val windowEntryZ = -48f

    private fun monoNowNs(): Long = SystemClock.elapsedRealtimeNanos()
    private fun laneToX(lane: Int): Float = (lane - (lanes - 1) / 2f) * laneWidth
    private fun maxSteerX(): Float = (lanes * laneWidth) / 2f - 1.85f
    private fun xToNearestLane(x: Float): Int =
        (x / laneWidth + (lanes - 1) / 2f).roundToInt().coerceIn(0, lanes - 1)

    private fun kindName(kind: StimulusKind): String = when (kind) {
        StimulusKind.TARGET -> "target"
        StimulusKind.DISTRACTOR -> "distractor"
        StimulusKind.NOGO -> "nogo"
        StimulusKind.OBSTACLE -> "obstacle"
    }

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
        lastFrameNs = monoNowNs()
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

            val nowNs = monoNowNs()
            sessionLog = SessionLog(SystemClock::elapsedRealtimeNanos)
            gameRng = seededRandom(config.seed)

            // Allow 1.0–10.0 directly when a fixed/locked level is chosen (no 1.0–3.0 clamp)
            val startLvl = (config.fixedDifficultyLevel ?: config.startingDifficulty).coerceIn(1.0, 10.0)
            staircase = Staircase(
                startLevel = startLvl,
                lockedLevel = config.fixedDifficultyLevel?.coerceIn(1.0, 10.0),
                log = sessionLog
            )
            difficulty = staircase.level

            currentLane = lanes / 2
            currentX = laneToX(currentLane)
            targetX = currentX
            prevX = currentX
            analogHoldDir = 0
            pendingDragDeltaNorm = 0f
            bankAngleDeg = 0f
            yawAngleDeg = 0f
            elapsedSec = 0f
            activeRule = TARGET_RULES[0]
            nextRuleSwitchSec = if (config.durationSec <= 90) 22.0 else 30.0
            wmHistory.clear()
            wmTrialCounter = 0
            activeWmCue = null
            nextWmCueSec = if (config.durationSec <= 90) 10.0 else 18.0
            breakHint5MinShown = false
            breakHint10MinShown = false
            breakPromptUntilNs = 0L

            ruleBannerText = if (config.fixedDifficultyLevel != null) {
                "Fixed Lv %.1f: Collect ${activeRule.label} ${activeRule.symbol}".format(difficulty)
            } else {
                "Warm-up: Collect ${activeRule.label} ${activeRule.symbol}"
            }
            ruleBannerUntilNs = nowNs + 3_400_000_000L
            nextTapPromptSec = if (config.durationSec <= 90) 12.0 else 24.0
            activePrompt = null
            feedback = null
            trauma = 0f
            calmAccentTimer = 0f
            stats = LiveStats()
            resetStaircaseWindow()
            timeline.clear()
            timeline.add(AdaptivePoint(0, difficulty, 100, SessionPhase.WARMUP))
            entities.clear()
            lastSpawnNs = nowNs
            lastHudEmitNs = nowNs
            lastFrameNs = nowNs
            entityCounter = 1
            promptCounter = 1

            seedInitialEntities(nowNs)
            tiltController.recenter()
            mode = "playing"
            emitHud(nowNs)
        }
    }

    private fun resetStaircaseWindow() {
        winTargetHits = 0
        winTargetMisses = 0
        winNonTargetErrors = 0
        winNonTargetAvoids = 0
        winResolved = 0
    }

    fun updateSettings(settings: AppSettings) {
        synchronized(this) {
            activeConfig = activeConfig?.copy(settings = settings)
            soundHaptics.soundEnabled = settings.soundEnabled
            soundHaptics.hapticsEnabled = settings.hapticsEnabled
        }
    }

    fun pause() {
        synchronized(this) {
            if (mode == "playing") {
                mode = "paused"
                analogHoldDir = 0
                stats.pauseCount++
                sessionLog.log(EventType.PAUSE, 0, "user_pause")
                emitHud(monoNowNs())
            }
        }
    }

    fun resume() {
        synchronized(this) {
            if (mode == "paused") {
                lastFrameNs = monoNowNs()
                mode = "playing"
                sessionLog.log(EventType.RESUME, 0, "user_resume")
                emitHud(monoNowNs())
            }
        }
    }

    fun returnToTitle() {
        synchronized(this) {
            mode = "title"
            activePrompt = null
            activeWmCue = null
            entities.clear()
            analogHoldDir = 0
        }
    }

    fun finishSession(completedFull: Boolean) {
        val cfg = activeConfig ?: return
        val record: SessionRecord
        val snapshotEvents: List<TrialEvent>
        synchronized(this) {
            if (mode == "title") return
            val finalTimeline = timeline + AdaptivePoint(
                tSec = elapsedSec.roundToInt(),
                level = difficulty,
                accuracy = AdaptiveEngine.computeHitRatePct(stats),
                phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
            )
            snapshotEvents = sessionLog.events.toList()
            record = Analytics.buildSessionRecord(
                stats = stats,
                config = cfg,
                elapsedSec = max(1.0, elapsedSec.toDouble()),
                endingDifficulty = difficulty,
                timeline = finalTimeline,
                completedFullDuration = completedFull,
                rawEvents = snapshotEvents
            )
            mode = "title"
            activePrompt = null
            activeWmCue = null
            entities.clear()
        }
        soundHaptics.playSessionComplete()
        onSessionComplete(record, snapshotEvents)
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

    /** Logs PREMATURE if a tap occurs while no tap prompt is active during gameplay. */
    fun handlePrematureTap() {
        synchronized(this) {
            if (mode != "playing" || activePrompt != null) return
            stats.prematureTaps++
            sessionLog.log(EventType.PREMATURE, 0, "no_active_prompt")
        }
    }

    fun handleTapPrompt() {
        synchronized(this) {
            if (mode != "playing") return
            val prompt = activePrompt
            if (prompt == null) {
                stats.prematureTaps++
                sessionLog.log(EventType.PREMATURE, 0, "no_active_prompt")
                return
            }
            val nowNs = monoNowNs()
            // Raw unclamped true reaction time (no 80 ms / 120 ms / 3500 ms clamps)
            val rtMs = (nowNs - prompt.spawnedAtNs) / 1_000_000.0
            activePrompt = null

            if (!prompt.isNoGo) {
                stats.tapHits++
                stats.streak++
                stats.bestStreak = max(stats.bestStreak, stats.streak)
                stats.tapReactionTimesMs.add(rtMs)
                stats.focusPoints += AdaptiveEngine.computeFocusPointsDelta("tap_hit", stats.streak)
                winTargetHits++
                recordTrialForStaircase()
                pushFeedback(FeedbackKind.HIT, "Nice tap · %.0f ms".format(rtMs), nowNs)
                soundHaptics.playTapHit()
                sessionLog.log(EventType.TAP_RESPONSE, prompt.id, "tap_go", rtMs = rtMs, value = if (prompt.sideLeft) -1.0 else 1.0)
            } else {
                stats.tapFalseAlarms++
                stats.nogoErrors++
                stats.streak = 0
                // Never subtract Focus Points on errors
                winNonTargetErrors++
                recordTrialForStaircase()
                pushFeedback(FeedbackKind.NOGO_ERROR, "No-Go tapped", nowNs)
                if (activeConfig?.settings?.reducedMotion != true) {
                    trauma = min(1f, trauma + 0.25f)
                }
                soundHaptics.playNoGoError()
                sessionLog.log(EventType.TAP_RESPONSE, prompt.id, "tap_nogo", rtMs = rtMs, value = if (prompt.sideLeft) -1.0 else 1.0)
            }
            emitHud(nowNs)
        }
    }

    /** Optional 1-back working memory match response during 3D driving. */
    fun handleWmMatchTap() {
        synchronized(this) {
            val cue = activeWmCue ?: return
            if (mode != "playing" || cue.responded) return
            val nowNs = monoNowNs()
            val rtMs = (nowNs - cue.spawnedAtNs) / 1_000_000.0
            activeWmCue = cue.copy(responded = true)
            if (cue.isMatch) {
                stats.wmHits++
                stats.focusPoints += AdaptiveEngine.computeFocusPointsDelta("wm_hit", stats.streak)
                pushFeedback(FeedbackKind.WM_HIT, "1-Back Match · %.0f ms".format(rtMs), nowNs)
                soundHaptics.playTapHit()
                sessionLog.log(EventType.TAP_RESPONSE, cue.trialIndex, "wm_match_hit", rtMs = rtMs)
            } else {
                stats.wmFalseAlarms++
                pushFeedback(FeedbackKind.WM_ERROR, "Not a 1-Back match", nowNs)
                soundHaptics.playFalseAlarm()
                sessionLog.log(EventType.TAP_RESPONSE, cue.trialIndex, "wm_match_fa", rtMs = rtMs)
            }
            emitHud(nowNs)
        }
    }

    private fun recordTrialForStaircase() {
        winResolved++
        val cfg = activeConfig ?: return
        if (winResolved < 20) return

        val totalTrials = winTargetHits + winTargetMisses + winNonTargetErrors + winNonTargetAvoids
        val accuracy = if (totalTrials > 0) (winTargetHits + winNonTargetAvoids).toDouble() / totalTrials else 0.75
        val totalNonTargets = winNonTargetErrors + winNonTargetAvoids
        val nonTargetErrRate = if (totalNonTargets > 0) winNonTargetErrors.toDouble() / totalNonTargets else 0.0

        val pSettings = cfg.settings.personalisation
        if (cfg.fixedDifficultyLevel != null || pSettings.autoAdaptEnabled) {
            val next = staircase.update(accuracy, nonTargetErrRate)
            val capped = if (cfg.fixedDifficultyLevel == null && pSettings.userOverrideLevel != null) {
                min(next, pSettings.userOverrideLevel)
            } else {
                next
            }
            difficulty = capped
        }

        val phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
        timeline.add(
            AdaptivePoint(
                tSec = elapsedSec.roundToInt(),
                level = difficulty,
                accuracy = AdaptiveEngine.computeHitRatePct(stats),
                phase = phase
            )
        )
        resetStaircaseWindow()
    }

    private fun seedInitialEntities(nowNs: Long) {
        val mid = lanes / 2
        val tX = laneToX(mid)
        val targetId = entityCounter++
        entities.add(WorldEntity(targetId, StimulusKind.TARGET, activeRule, tX, 0f, 0f, 1f, -28f, tX, nowNs))
        sessionLog.log(EventType.SPAWN, targetId, "target", value = tX.toDouble())

        val obsX = laneToX(min(lanes - 1, mid + 1))
        val obsId = entityCounter++
        entities.add(WorldEntity(obsId, StimulusKind.OBSTACLE, activeRule, obsX, 0f, 0f, 1f, -44f, obsX, null))
        sessionLog.log(EventType.SPAWN, obsId, "obstacle", value = obsX.toDouble())

        val distRule = AdaptiveEngine.pickDistractorRule(activeRule, gameRng)
        val distX = laneToX(max(0, mid - 1))
        val distId = entityCounter++
        entities.add(WorldEntity(distId, StimulusKind.DISTRACTOR, distRule, distX, 0f, 0f, 1f, -36f, distX, null))
        sessionLog.log(EventType.SPAWN, distId, "distractor", value = distX.toDouble())
    }

    private fun pushFeedback(kind: FeedbackKind, text: String, nowNs: Long) {
        feedback = FeedbackEvent(feedbackCounter++, kind, text, nowNs)
    }

    /** Visual-only particle burst (unseeded, skipped when reducedMotion is active). */
    private fun spawnBurst(x: Float, y: Float, z: Float, rgb: FloatArray, count: Int) {
        if (activeConfig?.settings?.reducedMotion == true) return
        repeat(count) { i ->
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            p.active = true
            p.x = x; p.y = y; p.z = z
            val angle = (2.0 * Math.PI * i / count) + (Random.nextFloat() - 0.5f) * 0.4f
            val spd = 2.4f + Random.nextFloat() * 4.4f
            p.vx = (cos(angle) * spd).toFloat()
            p.vy = 1.8f + Random.nextFloat() * 3.8f
            p.vz = (sin(angle) * spd).toFloat()
            p.life = 0f
            p.maxLife = 0.40f + Random.nextFloat() * 0.20f
            p.r = rgb[0]; p.g = rgb[1]; p.b = rgb[2]
        }
    }

    private fun spawnEntity(phase: SessionPhase) {
        val params = AdaptiveEngine.computeDifficultyParams(difficulty, phase)
        val kind = AdaptiveEngine.rollStimulusKind(params, gameRng)
        val rawLane = gameRng.nextInt(lanes)
        val sameLane = entities.any { abs(it.baseX - laneToX(rawLane)) < 1.2f && it.z < spawnZ + 12f }
        val chosenLane = if (sameLane) (rawLane + 2) % lanes else rawLane
        addSingleEntity(kind, chosenLane, spawnZ, params.swayAmplitude)

        if (params.doubleSpawnChance > 0.0 && gameRng.nextDouble() < params.doubleSpawnChance) {
            var secondLane = (chosenLane + 1 + gameRng.nextInt(max(1, lanes - 2))) % lanes
            if (secondLane == chosenLane) secondLane = (chosenLane + 2) % lanes
            var secondKind = AdaptiveEngine.rollStimulusKind(params, gameRng)
            if (kind == StimulusKind.OBSTACLE && secondKind == StimulusKind.OBSTACLE) {
                secondKind = if (gameRng.nextBoolean()) StimulusKind.TARGET else StimulusKind.DISTRACTOR
            }
            addSingleEntity(secondKind, secondLane, spawnZ - 4f, params.swayAmplitude)
        }
    }

    private fun addSingleEntity(kind: StimulusKind, lane: Int, zPos: Float, swayAmp: Float) {
        val rule = if (kind == StimulusKind.DISTRACTOR) {
            AdaptiveEngine.pickDistractorRule(activeRule, gameRng)
        } else {
            activeRule
        }
        val bx = laneToX(lane)
        val sway = if (kind != StimulusKind.OBSTACLE && swayAmp > 0.05f && gameRng.nextFloat() < 0.65f) swayAmp else 0f
        val id = entityCounter++
        entities.add(
            WorldEntity(
                id = id,
                kind = kind,
                rule = rule,
                baseX = bx,
                swayAmp = sway,
                swayPhase = gameRng.nextFloat() * 6.28f,
                swaySpeed = 1.4f + gameRng.nextFloat() * 1.1f,
                z = zPos,
                x = bx,
                enteredWindowNs = null
            )
        )
        sessionLog.log(EventType.SPAWN, id, kindName(kind), value = bx.toDouble())
    }

    private fun emitHud(nowNs: Long) {
        val cfg = activeConfig ?: return
        val phase = AdaptiveEngine.getSessionPhase(elapsedSec.toDouble(), cfg.durationSec.toDouble())
        val maxS = max(1f, maxSteerX())
        val promptSnapshot = activePrompt?.let { p ->
            val rem = ((p.expiresAtNs - nowNs).toFloat() / max(1f, p.durationNs.toFloat())).coerceIn(0f, 1f)
            p.copy(remainingFraction = rem)
        }
        val tapMean = AdaptiveEngine.computeMean(stats.tapReactionTimesMs)?.roundToInt()
        onHudUpdate(
            HudSnapshot(
                phase = phase,
                elapsedSec = elapsedSec,
                remainingSec = max(0f, cfg.durationSec - elapsedSec),
                focusPoints = stats.focusPoints,
                streak = stats.streak,
                personalBestPoints = max(cfg.personalBestPoints, stats.focusPoints),
                lastSessionPoints = cfg.lastSessionPoints,
                difficulty = difficulty,
                hitRatePct = AdaptiveEngine.computeHitRatePct(stats),
                activeRule = activeRule,
                ruleBannerText = if (nowNs < ruleBannerUntilNs) ruleBannerText else null,
                activePrompt = promptSnapshot,
                activeWmCue = activeWmCue,
                wmHits = stats.wmHits,
                wmMisses = stats.wmMisses,
                targetHits = stats.targetHits + stats.tapHits,
                targetOmissions = stats.targetMisses + stats.tapMisses,
                nonTargetContacts = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms,
                collisions = stats.collisions,
                tapRtAvgMs = tapMean,
                frameDrops = stats.frameDrops,
                feedback = feedback?.takeIf { nowNs - it.timestampNs < 1_300_000_000L },
                breakPromptVisible = nowNs < breakPromptUntilNs,
                lane = currentLane,
                lanes = lanes,
                lateralNorm = (currentX / maxS).coerceIn(-1f, 1f),
                tiltActive = tiltController.isRunning,
                tiltMessage = tiltController.activeSensorLabel,
                isPaused = mode == "paused",
                isResearchSession = cfg.isResearchSession,
                fixedDifficultyUsed = cfg.fixedDifficultyLevel != null
            )
        )
    }

    private fun stepSimulation(dt: Float, nowNs: Long) {
        worldTime += dt
        val cfg = activeConfig
        val reduced = cfg?.settings?.reducedMotion == true

        if (mode != "playing" || cfg == null) {
            val spd = if (reduced) 6f else 18f
            dashOffset = (dashOffset + dt * spd) % 6f
            gateOffset = (gateOffset + dt * spd) % 22f
            updateStreaks(dt, spd)
            updateParticles(dt)
            currentX = if (reduced) 0f else sin(worldTime * 0.45f) * 1.1f
            bankAngleDeg = if (reduced) 0f else cos(worldTime * 0.45f) * -6f
            Matrix.setLookAtM(
                viewMatrix, 0,
                -2.2f + (if (reduced) 0f else sin(worldTime * 0.35f) * 1.1f), 4.9f, 9.8f,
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

        // Gentle break prompt at 5 min and 10 min (calm, non-blocking)
        if (!breakHint5MinShown && elapsedSec >= 300f && cfg.durationSec > 330) {
            breakHint5MinShown = true
            breakPromptUntilNs = nowNs + 7_000_000_000L
            pushFeedback(FeedbackKind.BREAK_HINT, "5 min reached — feel free to pause for a breather", nowNs)
        }
        if (!breakHint10MinShown && elapsedSec >= 600f && cfg.durationSec > 630) {
            breakHint10MinShown = true
            breakPromptUntilNs = nowNs + 7_000_000_000L
            pushFeedback(FeedbackKind.BREAK_HINT, "10 min reached — consider a short break", nowNs)
        }

        val params = AdaptiveEngine.computeDifficultyParams(difficulty, phase)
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
        val alpha = 1f - kotlin.math.exp(-(if (cfg.settings.movementMode == MovementMode.ANALOG) 12f + steerSens * 1.3f else 9f + steerSens).toDouble() * dt).toFloat()
        currentX += (targetX - currentX) * alpha
        val vx = (currentX - prevX) / max(0.001f, dt)
        bankAngleDeg += ((-vx * 1.65f).coerceIn(-22f, 22f) - bankAngleDeg) * min(1f, dt * 14f)
        yawAngleDeg += ((-vx * 0.7f).coerceIn(-9f, 9f) - yawAngleDeg) * min(1f, dt * 14f)

        // Rule switching (seeded)
        if (phase == SessionPhase.TRAINING && elapsedSec >= nextRuleSwitchSec) {
            activeRule = AdaptiveEngine.pickNextTargetRule(activeRule, gameRng)
            stats.ruleSwitches++
            nextRuleSwitchSec = elapsedSec + params.ruleSwitchIntervalSec
            ruleBannerText = "Rule Change: Collect ${activeRule.label} ${activeRule.symbol}"
            ruleBannerUntilNs = nowNs + 3_600_000_000L
            pushFeedback(FeedbackKind.RULE_SWITCH, "New rule: ${activeRule.shortLabel}", nowNs)
            soundHaptics.playRuleSwitch()
            sessionLog.log(EventType.SPAWN, 0, "rule_switch_${activeRule.id}")
        }

        // Dual-task tap prompts (seeded, monotonic ns)
        if (cfg.settings.tapPromptsEnabled && phase == SessionPhase.TRAINING && activePrompt == null && elapsedSec >= nextTapPromptSec) {
            val isNoGo = gameRng.nextFloat() < 0.28f
            val pid = promptCounter++
            val durNs = params.promptDurationMs * 1_000_000L
            activePrompt = TapPromptState(
                id = pid,
                isNoGo = isNoGo,
                rule = activeRule,
                sideLeft = gameRng.nextBoolean(),
                topPct = 0.30f + gameRng.nextFloat() * 0.14f,
                spawnedAtNs = nowNs,
                expiresAtNs = nowNs + durNs,
                durationNs = durNs,
                remainingFraction = 1f
            )
            sessionLog.log(EventType.SPAWN, pid, if (isNoGo) "tap_nogo" else "tap_go")
            soundHaptics.playPromptAppear(isNoGo)
            nextTapPromptSec = elapsedSec + params.tapPromptIntervalSec
        }
        activePrompt?.let { prompt ->
            if (nowNs >= prompt.expiresAtNs) {
                activePrompt = null
                if (!prompt.isNoGo) {
                    stats.tapMisses++
                    stats.streak = 0
                    winTargetMisses++
                    recordTrialForStaircase()
                    pushFeedback(FeedbackKind.MISS, "Tap target missed", nowNs)
                    sessionLog.log(EventType.TAP_OMISSION, prompt.id, "tap_go", value = if (prompt.sideLeft) -1.0 else 1.0)
                } else {
                    stats.tapCorrectRejects++
                    winNonTargetAvoids++
                    recordTrialForStaircase()
                    sessionLog.log(EventType.TAP_AVOID, prompt.id, "tap_nogo", value = if (prompt.sideLeft) -1.0 else 1.0)
                }
            }
        }

        // Optional 1-back Working Memory cue (seeded, monotonic ns)
        if (cfg.settings.workingMemoryEnabled && phase == SessionPhase.TRAINING && activeWmCue == null && elapsedSec >= nextWmCueSec) {
            val (sym, isMatch) = WorkingMemoryEngine.pickNextSymbol(wmHistory, nLevel = 1, matchProbability = 0.34, random = gameRng)
            wmHistory.add(sym)
            val tid = wmTrialCounter++
            activeWmCue = WorkingMemoryCue(
                trialIndex = tid,
                symbol = sym,
                isMatch = isMatch,
                spawnedAtNs = nowNs,
                expiresAtNs = nowNs + 3_400_000_000L
            )
            sessionLog.log(EventType.SPAWN, tid, if (isMatch) "wm_match" else "wm_nonmatch")
            nextWmCueSec = elapsedSec + 7.5
        }
        activeWmCue?.let { cue ->
            if (nowNs >= cue.expiresAtNs) {
                activeWmCue = null
                if (!cue.responded) {
                    if (cue.isMatch) {
                        stats.wmMisses++
                        sessionLog.log(EventType.TAP_OMISSION, cue.trialIndex, "wm_match")
                    } else {
                        stats.wmCorrectRejects++
                        sessionLog.log(EventType.TAP_AVOID, cue.trialIndex, "wm_nonmatch")
                    }
                }
            }
        }

        // Scroll road dashes & gates
        dashOffset = (dashOffset + dt * params.speed) % 6f
        gateOffset = (gateOffset + dt * params.speed) % 22f
        if ((nowNs - lastSpawnNs) >= params.spawnIntervalMs * 1_000_000L) {
            lastSpawnNs = nowNs
            spawnEntity(phase)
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
            if (e.enteredWindowNs == null && e.z >= windowEntryZ) {
                e.enteredWindowNs = nowNs
            }
            if (!e.checked && e.z >= -1.15f) {
                e.checked = true
                val hit = abs(currentX - e.x) < hitRadius
                resolveEntity(e, hit, nowNs)
            }
            if (e.z > despawnZ) iter.remove()
        }

        // Calm wingtip accent fade & trauma camera shake (disabled when reducedMotion is enabled)
        if (calmAccentTimer > 0f) calmAccentTimer = max(0f, calmAccentTimer - dt)
        trauma = max(0f, trauma - dt * 1.9f)
        val shake = if (reduced) 0f else trauma * trauma * 0.35f
        val sx = (Random.nextFloat() - 0.5f) * shake
        val sy = (Random.nextFloat() - 0.5f) * shake

        val baseSpeedFov = if (reduced) 60f else 60f + (difficulty.toFloat() - 1f) * 1.2f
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

        if (nowNs - lastHudEmitNs >= 100_000_000L) {
            lastHudEmitNs = nowNs
            emitHud(nowNs)
        }
    }

    private fun resolveEntity(e: WorldEntity, hit: Boolean, nowNs: Long) {
        val maxS = max(1f, maxSteerX())
        val stimNorm = ((e.x / maxS).coerceIn(-1f, 1f)).toDouble()
        val kName = kindName(e.kind)

        when (e.kind) {
            StimulusKind.TARGET -> {
                if (hit) {
                    stats.targetHits++
                    stats.streak++
                    stats.bestStreak = max(stats.bestStreak, stats.streak)
                    // Raw unclamped interception_latency_ms (lane/window entry to contact; NOT tap-prompt RT)
                    val interceptionLatencyMs = e.enteredWindowNs?.let { startNs ->
                        (nowNs - startNs) / 1_000_000.0
                    }
                    if (interceptionLatencyMs != null) {
                        stats.interceptionLatenciesMs.add(interceptionLatencyMs)
                    }
                    val pts = AdaptiveEngine.computeFocusPointsDelta("target_hit", stats.streak)
                    stats.focusPoints += pts
                    val rgb = hexToRgb(e.rule.colorHex)
                    if (activeConfig?.settings?.reducedMotion != true) {
                        calmAccentRgb = rgb
                        calmAccentTimer = 0.22f
                    }
                    spawnBurst(currentX, 1.0f, 0f, rgb, 10)
                    pushFeedback(FeedbackKind.HIT, "+$pts Focus Points · ${e.rule.shortLabel}", nowNs)
                    soundHaptics.playTargetHit(stats.streak)
                    sessionLog.log(EventType.CONTACT, e.id, kName, rtMs = interceptionLatencyMs, value = stimNorm)
                    winTargetHits++
                } else {
                    stats.targetMisses++
                    stats.streak = 0
                    pushFeedback(FeedbackKind.MISS, "Target passed", nowNs)
                    sessionLog.log(EventType.OMISSION, e.id, kName, value = stimNorm)
                    winTargetMisses++
                }
                recordTrialForStaircase()
            }
            StimulusKind.DISTRACTOR -> {
                if (hit) {
                    stats.distractorFalseAlarms++
                    stats.streak = 0
                    // Never subtract Focus Points on errors
                    val rgb = floatArrayOf(0.96f, 0.62f, 0.04f)
                    if (activeConfig?.settings?.reducedMotion != true) {
                        trauma = min(1f, trauma + 0.18f)
                    }
                    spawnBurst(currentX, 1.0f, 0f, rgb, 8)
                    pushFeedback(FeedbackKind.FALSE_ALARM, "Distractor touched", nowNs)
                    soundHaptics.playFalseAlarm()
                    sessionLog.log(EventType.CONTACT, e.id, kName, value = stimNorm)
                    winNonTargetErrors++
                } else {
                    stats.distractorCorrectRejects++
                    sessionLog.log(EventType.AVOID, e.id, kName, value = stimNorm)
                    winNonTargetAvoids++
                }
                recordTrialForStaircase()
            }
            StimulusKind.NOGO -> {
                if (hit) {
                    stats.nogoErrors++
                    stats.streak = 0
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    if (activeConfig?.settings?.reducedMotion != true) {
                        trauma = min(1f, trauma + 0.35f)
                    }
                    spawnBurst(currentX, 1.0f, 0f, rgb, 12)
                    pushFeedback(FeedbackKind.NOGO_ERROR, "No-Go touched", nowNs)
                    soundHaptics.playNoGoError()
                    sessionLog.log(EventType.CONTACT, e.id, kName, value = stimNorm)
                    winNonTargetErrors++
                } else {
                    stats.nogoCorrectRejects++
                    sessionLog.log(EventType.AVOID, e.id, kName, value = stimNorm)
                    winNonTargetAvoids++
                }
                recordTrialForStaircase()
            }
            StimulusKind.OBSTACLE -> {
                if (hit) {
                    stats.collisions++
                    stats.streak = 0
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    if (activeConfig?.settings?.reducedMotion != true) {
                        trauma = min(1f, trauma + 0.55f)
                    }
                    spawnBurst(currentX, 1.0f, 0f, rgb, 14)
                    pushFeedback(FeedbackKind.COLLISION, "Barrier bump", nowNs)
                    soundHaptics.playCollision()
                    sessionLog.log(EventType.CONTACT, e.id, kName, value = stimNorm)
                } else {
                    stats.obstaclesDodged++
                    sessionLog.log(EventType.AVOID, e.id, kName, value = stimNorm)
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
        val nowNs = monoNowNs()
        val rawGapNs = nowNs - lastFrameNs
        val rawGapMs = rawGapNs / 1_000_000.0
        val dt = (rawGapNs / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        synchronized(this) {
            if (mode == "playing" && rawGapMs > 25.0) {
                stats.frameDrops++
                sessionLog.log(EventType.FRAME_DROP, 0, "frame", value = rawGapMs)
            }
            if (mode != "paused") {
                stepSimulation(dt, nowNs)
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
        drawMesh(boxMesh, 0f, -0.1f, -52f, roadW, 0.2f, 150f, rgb = p.deck)

        for (side in floatArrayOf(-1f, 1f)) {
            drawMesh(boxMesh, side * (halfW + 0.35f), 0.35f, -52f, 0.45f, 0.7f, 150f, rgb = floatArrayOf(0.06f, 0.09f, 0.16f))
            drawMesh(
                boxMesh, side * (halfW + 0.12f), 0.58f, -52f, 0.14f, 0.14f, 150f,
                rgb = p.rail, emissiveR = p.rail[0] * 0.5f, emissiveG = p.rail[1] * 0.5f, emissiveB = p.rail[2] * 0.5f
            )
        }

        val dashColor = floatArrayOf(p.rail[0] * 0.45f, p.rail[1] * 0.45f, p.rail[2] * 0.45f)
        for (l in 1 until lanes) {
            val lx = -halfW + l * laneWidth
            var z = -108f + dashOffset
            while (z < 10f) {
                drawMesh(boxMesh, lx, 0.02f, z, 0.09f, 0.02f, 2.2f, rgb = dashColor, emissiveR = dashColor[0] * 0.2f, emissiveG = dashColor[1] * 0.2f, emissiveB = dashColor[2] * 0.2f)
                z += 6f
            }
        }

        val gateSpan = roadW + 2.4f
        for (i in 0 until 6) {
            val gz = -i * 22f - 12f + gateOffset
            drawMesh(boxMesh, -gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f, rgb = p.monolith)
            drawMesh(boxMesh, gateSpan / 2f, 3.8f, gz, 0.55f, 7.6f, 0.65f, rgb = p.monolith)
            drawMesh(boxMesh, 0f, 7.6f, gz, gateSpan + 0.55f, 0.48f, 0.68f, rgb = p.monolith)
            drawMesh(
                boxMesh, 0f, 7.28f, gz + 0.26f, gateSpan - 1.2f, 0.12f, 0.16f,
                rgb = p.rail, emissiveR = p.rail[0] * 0.35f, emissiveG = p.rail[1] * 0.35f, emissiveB = p.rail[2] * 0.35f
            )
        }

        monoliths.forEach { m ->
            drawMesh(boxMesh, m[0], m[1], m[2], m[3], m[4], m[5], rgb = p.monolith)
        }
    }

    private fun drawEntities() {
        val reduced = activeConfig?.settings?.reducedMotion == true
        val spin = if (reduced) 0f else worldTime * 110f
        entities.forEach { e ->
            if (e.checked && e.kind != StimulusKind.OBSTACLE) return@forEach
            val bob = if (reduced) 1.04f else 1.04f + sin(worldTime * 3.2f + e.id) * 0.14f
            when (e.kind) {
                StimulusKind.TARGET, StimulusKind.DISTRACTOR -> {
                    val rgb = hexToRgb(e.rule.colorHex)
                    val glow = if (e.kind == StimulusKind.TARGET) 0.34f else 0.14f
                    val mesh = when (e.rule.shape) {
                        StimulusShape.ORB -> sphereMesh
                        StimulusShape.PRISM -> prismMesh
                        StimulusShape.DIAMOND -> diamondMesh
                    }
                    drawMesh(mesh, e.x, bob, e.z, 1f, 1f, 1f, rotY = spin, rgb = rgb, emissiveR = rgb[0] * glow, emissiveG = rgb[1] * glow, emissiveB = rgb[2] * glow)
                }
                StimulusKind.NOGO -> {
                    val rgb = floatArrayOf(0.96f, 0.25f, 0.37f)
                    drawMesh(nogoMesh, e.x, 1.05f, e.z, 1.05f, 1.05f, 1.05f, rotY = -spin * 0.8f, rgb = rgb, emissiveR = 0.34f, emissiveG = 0.06f, emissiveB = 0.10f)
                }
                StimulusKind.OBSTACLE -> {
                    val base = floatArrayOf(0.18f, 0.20f, 0.26f)
                    val hazard = floatArrayOf(0.96f, 0.32f, 0.38f)
                    drawMesh(boxMesh, e.x, 0.35f, e.z, 1.9f, 0.7f, 0.6f, rgb = base)
                    drawMesh(boxMesh, e.x, 0.85f, e.z, 1.95f, 0.32f, 0.66f, rgb = hazard, emissiveR = 0.28f, emissiveG = 0.05f, emissiveB = 0.07f)
                    drawMesh(boxMesh, e.x - 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard)
                    drawMesh(boxMesh, e.x + 0.85f, 1.2f, e.z, 0.22f, 0.65f, 0.22f, rgb = hazard)
                }
            }
        }
    }

    private fun drawPlayerVehicle(p: ThemeColors) {
        val reduced = activeConfig?.settings?.reducedMotion == true
        val hoverY = if (reduced) 0.58f else 0.58f + sin(worldTime * 4.5f) * 0.055f
        val accent = if (calmAccentTimer > 0f && !reduced) calmAccentRgb else hexToRgb(activeRule.colorHex)
        val bodyColor = floatArrayOf(0.86f, 0.90f, 0.95f)
        val canopyColor = floatArrayOf(0.08f, 0.13f, 0.22f)
        val thrusterColor = floatArrayOf(0.22f, 0.74f, 0.97f)

        drawMesh(noseMesh, currentX, hoverY, 0f, 1f, 1f, 1f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = bodyColor)
        drawMesh(sphereMesh, currentX, hoverY + 0.26f, 0.05f, 0.48f, 0.34f, 0.78f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = canopyColor, emissiveR = 0.04f, emissiveG = 0.12f, emissiveB = 0.20f)
        drawMesh(boxMesh, currentX, hoverY - 0.04f, 0.28f, 2.7f, 0.10f, 0.62f, rotY = yawAngleDeg, rotZ = bankAngleDeg, rgb = floatArrayOf(0.18f, 0.24f, 0.34f))
        for (side in floatArrayOf(-1f, 1f)) {
            drawMesh(
                boxMesh, currentX + side * 1.38f, hoverY + 0.06f, 0.25f, 0.18f, 0.34f, 0.85f,
                rotY = yawAngleDeg, rotZ = bankAngleDeg,
                rgb = accent, emissiveR = accent[0] * 0.45f, emissiveG = accent[1] * 0.45f, emissiveB = accent[2] * 0.45f
            )
            val pulse = if (reduced) 0.85f else 0.78f + sin(worldTime * 12f) * 0.12f
            drawMesh(
                sphereMesh, currentX + side * 0.32f, hoverY - 0.02f, 0.72f + pulse * 0.16f,
                0.22f, 0.22f, 0.50f * pulse,
                rgb = thrusterColor, emissiveR = 0.16f, emissiveG = 0.65f, emissiveB = 0.88f
            )
        }
    }

    private fun drawSpeedStreaks(p: ThemeColors) {
        if (activeConfig?.settings?.reducedMotion == true) return
        val active = mode == "playing"
        val intensity = if (active) ((difficulty.toFloat() - 1f) / 9f).coerceIn(0.15f, 1f) else 0.2f
        val alpha = 0.10f + intensity * 0.36f
        streaks.forEach { s ->
            drawMesh(
                boxMesh, s.x, s.y, s.z, 0.07f, 0.07f, s.len * (0.7f + intensity * 1.4f),
                rgb = p.rail, emissiveR = p.rail[0] * 0.5f, emissiveG = p.rail[1] * 0.5f, emissiveB = p.rail[2] * 0.5f,
                alpha = alpha
            )
        }
    }

    private fun drawParticles() {
        particles.forEach { pt ->
            if (!pt.active) return@forEach
            val s = 0.18f * (1f - pt.life / pt.maxLife)
            val rgb = floatArrayOf(pt.r, pt.g, pt.b)
            drawMesh(diamondMesh, pt.x, pt.y, pt.z, s, s, s, rotY = pt.life * 260f, rgb = rgb, emissiveR = pt.r * 0.55f, emissiveG = pt.g * 0.55f, emissiveB = pt.b * 0.55f)
        }
    }
}
