package com.focusdrive.app.game

enum class ScreenId {
    WELCOME,
    PROFILE,
    INSTRUCTIONS,
    SELECT,
    PLAYING,
    RESULTS,
    ASSESSMENT_HUB,
    ASSESSMENT_RUNNER,
    ASSESSMENT_RESULTS,
    DASHBOARD,
    SETTINGS,
    PRIVACY
}

enum class StimulusShape {
    ORB,
    PRISM,
    DIAMOND
}

enum class StimulusKind {
    TARGET,
    DISTRACTOR,
    NOGO,
    OBSTACLE
}

enum class TrackTheme(val displayName: String, val description: String, val accentHex: Long) {
    OBSIDIAN("Obsidian Circuit", "Cool slate & cyan", 0xFF22D3EE),
    SOLAR("Solar Ridge", "Warm dusk & amber", 0xFFF59E0B),
    CRYO("Cryo Corridor", "Deep teal & mint", 0xFF5EEAD4)
}

enum class ControlMode(val label: String) {
    TOUCH("Touch"),
    TILT("Device Tilt"),
    KEYBOARD("Keyboard")
}

enum class MovementMode(val label: String) {
    ANALOG("Analog Space"),
    LANES("Discrete Lanes")
}

enum class SessionPhase {
    WARMUP,
    TRAINING,
    SUMMARY
}

data class TargetRule(
    val id: String,
    val shape: StimulusShape,
    val label: String,
    val shortLabel: String,
    val colorHex: Long,
    val emissiveHex: Long,
    val symbol: String
)

val TARGET_RULES: List<TargetRule> = listOf(
    TargetRule(
        id = "emerald_orb",
        shape = StimulusShape.ORB,
        label = "Emerald Sphere",
        shortLabel = "Sphere",
        colorHex = 0xFF34D399,
        emissiveHex = 0xFF059669,
        symbol = "●"
    ),
    TargetRule(
        id = "cyan_prism",
        shape = StimulusShape.PRISM,
        label = "Cyan Hex Prism",
        shortLabel = "Hex Prism",
        colorHex = 0xFF22D3EE,
        emissiveHex = 0xFF0891B2,
        symbol = "⬡"
    ),
    TargetRule(
        id = "amber_diamond",
        shape = StimulusShape.DIAMOND,
        label = "Amber Diamond",
        shortLabel = "Diamond",
        colorHex = 0xFFF59E0B,
        emissiveHex = 0xFFD97706,
        symbol = "◆"
    )
)

data class SessionPreset(
    val id: String,
    val durationSec: Int,
    val label: String,
    val subtitle: String,
    val recommended: Boolean = false
)

val SESSION_PRESETS: List<SessionPreset> = listOf(
    SessionPreset("intro_5", 300, "5 min", "Introductory", recommended = true),
    SessionPreset("standard_10", 600, "10 min", "Standard"),
    SessionPreset("extended_15", 900, "15 min", "Extended"),
    SessionPreset("optional_20", 1200, "20 min", "Optional"),
    SessionPreset("calibration_1", 60, "1 min", "Quick Calibration")
)

data class DifficultyParams(
    val level: Double,
    val speed: Float,
    val spawnIntervalMs: Long,
    val distractorRatio: Double,
    val nogoRatio: Double,
    val obstacleRatio: Double,
    val ruleSwitchIntervalSec: Int,
    val tapPromptIntervalSec: Int,
    val doubleSpawnChance: Double,
    val swayAmplitude: Float,
    val promptDurationMs: Long
)

data class AdaptivePoint(
    val tSec: Int,
    val level: Double,
    val accuracy: Int,
    val phase: SessionPhase
)

data class TapPromptState(
    val id: Int,
    val isNoGo: Boolean,
    val rule: TargetRule,
    val sideLeft: Boolean,
    val topPct: Float,
    val spawnedAtMs: Long,
    val expiresAtMs: Long,
    val durationMs: Long
)

data class LiveStats(
    var score: Int = 0,
    var streak: Int = 0,
    var bestStreak: Int = 0,
    var targetHits: Int = 0,
    var targetMisses: Int = 0,
    var distractorFalseAlarms: Int = 0,
    var distractorCorrectRejects: Int = 0,
    var nogoErrors: Int = 0,
    var nogoCorrectRejects: Int = 0,
    var obstaclesDodged: Int = 0,
    var collisions: Int = 0,
    var tapHits: Int = 0,
    var tapMisses: Int = 0,
    var tapFalseAlarms: Int = 0,
    val reactionTimesMs: MutableList<Int> = mutableListOf(),
    var ruleSwitches: Int = 0
)

data class SessionRecord(
    val id: String,
    val dateIso: String,
    val durationSec: Int,
    val actualElapsedSec: Int,
    val presetLabel: String,
    val theme: TrackTheme,
    val lanes: Int,
    val score: Int,
    val bestStreak: Int,
    val startingDifficulty: Double,
    val endingDifficulty: Double,
    val peakDifficulty: Double,
    val overallAccuracy: Int,
    val targetDetectionAccuracy: Int,
    val falseAlarmRate: Int,
    val omissionRate: Int,
    val missedTargets: Int,
    val targetHits: Int,
    val distractorFalseAlarms: Int,
    val nogoErrors: Int,
    val collisions: Int,
    val obstaclesDodged: Int,
    val avgReactionTimeMs: Int,
    val medianReactionTimeMs: Int,
    val rtStdDevMs: Int,
    val dPrime: Double,
    val inGameTier: String,
    val dualTaskBalance: Int,
    val ruleSwitches: Int,
    val tapHits: Int,
    val tapMisses: Int,
    val tapFalseAlarms: Int,
    val difficultyTimeline: List<AdaptivePoint>,
    val completedFullDuration: Boolean,
    // Attention-scoring block metrics (non-diagnostic, self-referenced)
    val attentionScore: Int? = null,
    val omissionsPct: Double? = null,
    val commissionsPct: Double? = null,
    val compositeZ: Double? = null,
    val progressLabel: String = "Not enough data",
    val recommendedNextLevel: Int = 1,
    val trialCount: Int = 0,
    val rtH1Mean: Double? = null,
    val dPrimeH2: Double? = null
)

data class UserProfile(
    val displayName: String = "Driver",
    val focusGoal: String = "Practice sustained focus and dual-task steering",
    val preferredDurationSec: Int = 300,
    val preferredTheme: TrackTheme = TrackTheme.OBSIDIAN
)

data class AppSettings(
    val controlMode: ControlMode = ControlMode.TOUCH,
    val movementMode: MovementMode = MovementMode.ANALOG,
    val tiltSensitivity: Int = 6,
    val steerSensitivity: Int = 7,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val leftHandedLayout: Boolean = false,
    val tapPromptsEnabled: Boolean = true,
    val lanes: Int = 5,
    val startingDifficulty: Int = 1,
    // Visual pipeline toggles
    val planarReflectionsEnabled: Boolean = true,
    val depthOfFieldEnabled: Boolean = true,
    val volumetricFogEnabled: Boolean = true,
    val colorGradingEnabled: Boolean = true
)

enum class FeedbackKind {
    HIT,
    MISS,
    FALSE_ALARM,
    NOGO_ERROR,
    COLLISION,
    RULE_SWITCH
}

data class FeedbackEvent(
    val id: Int,
    val kind: FeedbackKind,
    val text: String,
    val timestampMs: Long
)

data class HudSnapshot(
    val phase: SessionPhase = SessionPhase.WARMUP,
    val elapsedSec: Float = 0f,
    val remainingSec: Float = 300f,
    val score: Int = 0,
    val streak: Int = 0,
    val difficulty: Double = 1.0,
    val accuracy: Int = 0,
    val activeRule: TargetRule = TARGET_RULES[0],
    val ruleBannerText: String? = null,
    val activePrompt: TapPromptState? = null,
    val targetHits: Int = 0,
    val targetMisses: Int = 0,
    val falseAlarms: Int = 0,
    val nogoErrors: Int = 0,
    val collisions: Int = 0,
    val avgRtMs: Int = 0,
    val feedback: FeedbackEvent? = null,
    val lane: Int = 2,
    val lanes: Int = 5,
    val lateralNorm: Float = 0f,
    val tiltActive: Boolean = false,
    val tiltMessage: String = "Rotation vector sensor ready",
    val isPaused: Boolean = false,
    val currentBlockLevel: Int = 1,
    val trialIndex: Int = 0,
    val blockTrialCount: Int = AttentionScoring.BLOCK_TRIALS,
    val speedMsLabel: String = "1000ms"
)

data class SessionConfig(
    val durationSec: Int,
    val presetLabel: String,
    val theme: TrackTheme,
    val lanes: Int,
    val startingDifficulty: Int,
    val settings: AppSettings,
    val baselineScore: Int? = null,
    val selfReferenceNorms: AttentionScoring.ReferenceNorms? = null
)
