package com.focusdrive.app.game

enum class ScreenId {
    HOME,
    TRAIN,
    PLAN,
    FOCUS,
    PROGRESS,
    PROFILE,
    INSTRUCTIONS,
    PLAYING,
    RESULTS,
    SETTINGS,
    RESEARCH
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

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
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
    SessionPreset("intro_5", 300, "5 min", "Recommended", recommended = true),
    SessionPreset("standard_10", 600, "10 min", "Recommended"),
    SessionPreset("extended_15", 900, "15 min", "Extended"),
    SessionPreset("optional_20", 1200, "20 min", "Optional"),
    SessionPreset("calibration_1", 60, "1 min", "Quick Check")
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

/** Monotonic-clock tap prompt state (nanoseconds relative to session start or elapsedRealtimeNanos). */
data class TapPromptState(
    val id: Int,
    val isNoGo: Boolean,
    val rule: TargetRule,
    val sideLeft: Boolean,
    val topPct: Float,
    val spawnedAtNs: Long,
    val expiresAtNs: Long,
    val durationNs: Long,
    val remainingFraction: Float = 1f
)

data class WorkingMemoryCue(
    val trialIndex: Int,
    val symbol: String,
    val isMatch: Boolean,
    val spawnedAtNs: Long,
    val expiresAtNs: Long,
    val responded: Boolean = false
)

data class LiveStats(
    /** Cosmetic Focus Points (additive only; never subtracted; never feeds research metrics or Staircase). */
    var focusPoints: Int = 0,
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
    var tapCorrectRejects: Int = 0,
    var prematureTaps: Int = 0,
    var wmHits: Int = 0,
    var wmMisses: Int = 0,
    var wmFalseAlarms: Int = 0,
    var wmCorrectRejects: Int = 0,
    var pauseCount: Int = 0,
    var frameDrops: Int = 0,
    /** True reaction times from tap prompts ONLY (unclamped raw ms). */
    val tapReactionTimesMs: MutableList<Double> = mutableListOf(),
    /** Lane/window-entry to contact latencies ONLY (unclamped raw ms). Distinct from tap RT. */
    val interceptionLatenciesMs: MutableList<Double> = mutableListOf(),
    var ruleSwitches: Int = 0
)

/**
 * Full session summary persisted locally.
 * Research measures remain strictly separate and are NEVER combined into a diagnostic/composite ADHD score.
 */
data class SessionRecord(
    val id: String,
    val dateIso: String,
    val durationSec: Int,
    val actualElapsedSec: Int,
    val presetLabel: String,
    val theme: TrackTheme,
    val lanes: Int,
    /** Cosmetic Focus Points earned via hits/streaks only (never subtracted). */
    val focusPoints: Int,
    val bestStreak: Int,
    val startingDifficulty: Double,
    val endingDifficulty: Double,
    val peakDifficulty: Double,
    val targetHits: Int,
    val targetOmissions: Int,
    val nonTargetContacts: Int,
    val nonTargetAvoids: Int,
    val collisions: Int,
    val obstaclesDodged: Int,
    val tapHits: Int,
    val tapOmissions: Int,
    val tapFalseAlarms: Int,
    val tapAvoids: Int,
    val prematureTaps: Int,
    val wmHits: Int = 0,
    val wmMisses: Int = 0,
    val wmFalseAlarms: Int = 0,
    val wmCorrectRejects: Int = 0,
    val ruleSwitches: Int = 0,
    val pauseCount: Int = 0,
    val frameDrops: Int = 0,
    // Separate research metrics (nullable when denominator/sample size insufficient)
    val hitRate: Double? = null,
    val omissionRate: Double? = null,
    val commissionRate: Double? = null,
    val dPrime: Double? = null,
    val criterionC: Double? = null,
    val tapRtMeanMs: Double? = null,
    val tapRtMedianMs: Double? = null,
    val tapRtSdMs: Double? = null,
    val tapRtCv: Double? = null,
    val tapRtCount: Int = 0,
    val exGaussianMu: Double? = null,
    val exGaussianSigma: Double? = null,
    val exGaussianTau: Double? = null,
    val interceptionLatencyMeanMs: Double? = null,
    val interceptionLatencyMedianMs: Double? = null,
    val blockHitRates: List<Double?> = emptyList(),
    val vigilanceDecrementSlope: Double? = null,
    val hitRateWithDistractor: Double? = null,
    val hitRateWithoutDistractor: Double? = null,
    val difficultyTimeline: List<AdaptivePoint> = emptyList(),
    val completedFullDuration: Boolean = true,
    // Research session metadata (Step 3)
    val isResearchSession: Boolean = false,
    val participantId: String? = null,
    val consentConfirmed: Boolean = false,
    val studyArm: String = "practice",
    val visit: String = "practice", // "baseline" | "followup" | "practice"
    val protocolId: String? = null,
    val protocolVersion: String = "FD-PROTO-0.1-DRAFT",
    val gameVersion: String = "2.0.0",
    val seed: Long = 0L,
    val difficultyMode: String = "adaptive", // "adaptive" | "fixed"
    val lockedDifficultyLevel: Double? = null,
    val deviceModel: String = "",
    val androidApiLevel: Int = 0,
    val startTimeUtc: String = "",
    val displayRefreshRateHz: Float = 60f
)

data class UserProfile(
    val displayName: String = "Driver",
    val focusGoal: String = "Practice sustained focus, inhibition, and daily task follow-through",
    val preferredDurationSec: Int = 300,
    val preferredTheme: TrackTheme = TrackTheme.OBSIDIAN
)

data class PersonalisationSettings(
    val autoAdaptEnabled: Boolean = true,
    val fatigueAwareEasing: Boolean = false,
    val userOverrideLevel: Double? = null,
    val preferredFocusMinutes: Int = 25,
    val preferredBreakMinutes: Int = 5
)

data class AppSettings(
    val controlMode: ControlMode = ControlMode.TILT,
    val movementMode: MovementMode = MovementMode.ANALOG,
    val tiltSensitivity: Int = 6,
    val steerSensitivity: Int = 7,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val leftHandedLayout: Boolean = false,
    val tapPromptsEnabled: Boolean = true,
    val workingMemoryEnabled: Boolean = false,
    val gentleRemindersEnabled: Boolean = false,
    val reminderIntervalHours: Int = 4,
    val lanes: Int = 5,
    val startingDifficulty: Int = 1,
    val personalisation: PersonalisationSettings = PersonalisationSettings()
)

enum class FeedbackKind {
    HIT,
    MISS,
    FALSE_ALARM,
    NOGO_ERROR,
    COLLISION,
    RULE_SWITCH,
    WM_HIT,
    WM_ERROR,
    BREAK_HINT
}

data class FeedbackEvent(
    val id: Int,
    val kind: FeedbackKind,
    val text: String,
    val timestampNs: Long
)

data class HudSnapshot(
    val phase: SessionPhase = SessionPhase.WARMUP,
    val elapsedSec: Float = 0f,
    val remainingSec: Float = 300f,
    val focusPoints: Int = 0,
    val streak: Int = 0,
    val personalBestPoints: Int = 0,
    val lastSessionPoints: Int = 0,
    val difficulty: Double = 1.0,
    val hitRatePct: Int = 0,
    val activeRule: TargetRule = TARGET_RULES[0],
    val ruleBannerText: String? = null,
    val activePrompt: TapPromptState? = null,
    val activeWmCue: WorkingMemoryCue? = null,
    val wmHits: Int = 0,
    val wmMisses: Int = 0,
    val targetHits: Int = 0,
    val targetOmissions: Int = 0,
    val nonTargetContacts: Int = 0,
    val collisions: Int = 0,
    val tapRtAvgMs: Int? = null,
    val frameDrops: Int = 0,
    val feedback: FeedbackEvent? = null,
    val breakPromptVisible: Boolean = false,
    val lane: Int = 2,
    val lanes: Int = 5,
    val lateralNorm: Float = 0f,
    val tiltActive: Boolean = false,
    val tiltMessage: String = "Rotation vector sensor ready",
    val isPaused: Boolean = false,
    val isResearchSession: Boolean = false,
    val fixedDifficultyUsed: Boolean = false
)

data class SessionConfig(
    val sessionId: String,
    val durationSec: Int,
    val presetLabel: String,
    val theme: TrackTheme,
    val lanes: Int,
    val startingDifficulty: Double,
    val settings: AppSettings,
    val seed: Long,
    val isResearchSession: Boolean = false,
    val participantId: String? = null,
    val consentConfirmed: Boolean = false,
    val studyArm: String = "practice",
    val visit: String = "practice",
    val protocolId: String? = null,
    val protocolVersion: String = "FD-PROTO-0.1-DRAFT",
    val fixedDifficultyLevel: Double? = null,
    val deviceModel: String = "",
    val androidApiLevel: Int = 0,
    val startTimeUtc: String = "",
    val displayRefreshRateHz: Float = 60f,
    val personalBestPoints: Int = 0,
    val lastSessionPoints: Int = 0
)

data class ResearchLaunchConfig(
    val participantId: String,
    val consentConfirmed: Boolean,
    val studyArm: String,
    val visit: String, // "baseline" | "followup"
    val durationSec: Int,
    val fixedDifficultyLevel: Double?, // null = adaptive Staircase; 1.0..10.0 = locked
    val optionalSeedText: String = "",
    val enableWorkingMemory: Boolean = false,
    val enableTapPrompts: Boolean = true
)

// --- Everyday Functioning Support Models ---

data class SubTask(
    val id: String,
    val title: String,
    val done: Boolean = false
)

data class TaskItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimatedMinutes: Int = 15,
    val subtasks: List<SubTask> = emptyList(),
    val completed: Boolean = false,
    val createdMs: Long = System.currentTimeMillis(),
    val completedMs: Long? = null,
    val resumeCue: String = ""
)

data class RoutineItem(
    val id: String,
    val title: String,
    val timeOfDay: String,
    val durationMinutes: Int = 10,
    val completedToday: Boolean = false
)

data class FocusSessionLog(
    val id: String,
    val dateIso: String,
    val taskTitle: String,
    val plannedMinutes: Int,
    val elapsedMinutes: Int,
    val interruptions: Int,
    val completed: Boolean,
    val recoveryNote: String = ""
)

data class EverydaySummary(
    val totalTasks: Int = 0,
    val completedTasks: Int = 0,
    val subtaskCompletionPct: Int = 0,
    val routinesDoneToday: Int = 0,
    val totalRoutines: Int = 0,
    val focusMinutesLogged: Int = 0,
    val focusSessionsCompleted: Int = 0,
    val totalInterruptions: Int = 0
)

// --- Research Infrastructure Models ---

data class ResearchProtocol(
    val id: String,
    val version: String,
    val title: String,
    val description: String,
    val durationSec: Int,
    val fixedDifficultyLevel: Double?,
    val enableWorkingMemory: Boolean,
    val enableTapPrompts: Boolean
)

data class ConsentRecord(
    val id: String,
    val participantId: String,
    val protocolId: String,
    val protocolVersion: String,
    val consentedAtIso: String,
    val allowLocalExport: Boolean,
    val revokedAtIso: String? = null
)

data class AuditEvent(
    val ts: String,
    val action: String, // "export", "delete", "edit", "consent", "session"
    val detail: String
)

data class DataDictionaryEntry(
    val field: String,
    val unit: String,
    val domain: String,
    val description: String
)

// --- Working Memory Sequence Game Summary ---

data class WorkingMemorySummary(
    val id: String,
    val dateIso: String,
    val nLevel: Int,
    val totalTrials: Int,
    val hits: Int,
    val misses: Int,
    val falseAlarms: Int,
    val correctRejects: Int,
    val avgRtMs: Int,
    val accuracyPct: Int
)
