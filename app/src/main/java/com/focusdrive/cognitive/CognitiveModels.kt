package com.focusdrive.cognitive

/** Explicit top-level application mode separating standardised assessment from adaptive training. */
enum class AppMode(val label: String) {
    ASSESSMENT("Assessment"),
    TRAINING("Training")
}

enum class CognitiveDomain(val displayName: String, val shortLabel: String, val description: String) {
    SUSTAINED_ATTENTION(
        "Sustained Attention",
        "CPT",
        "Continuous performance task measuring vigilance across time with infrequent targets."
    ),
    INHIBITORY_CONTROL(
        "Inhibitory Control",
        "Go/No-Go",
        "Response inhibition task distinguishing Go cues from rare No-Go cues."
    ),
    SELECTIVE_ATTENTION(
        "Selective Attention",
        "Flanker",
        "Central arrow identification flanked by congruent or incongruent distractors."
    ),
    COGNITIVE_FLEXIBILITY(
        "Cognitive Flexibility",
        "Switch",
        "Task-switching between colour, shape, and direction rules."
    ),
    DIVIDED_ATTENTION(
        "Divided Attention",
        "Dual-Task",
        "Driving navigation paired with secondary cognitive target detection."
    ),
    WORKING_MEMORY(
        "Working Memory (Beta)",
        "N-Back",
        "Experimental 1-back / 2-back / 3-back stream matching; excluded from initial core battery."
    )
}

enum class TrialType {
    GO,
    NO_GO,
    TARGET,
    DISTRACTOR,
    CONGRUENT,
    INCONGRUENT,
    SWITCH,
    REPEAT,
    N_BACK_MATCH,
    N_BACK_NON_MATCH
}

enum class TrialValidityFlag {
    VALID,
    PREMATURE_RESPONSE,
    LATE_OUTLIER,
    INVALID_TIMESTAMP,
    DUPLICATE_EVENT,
    INTERRUPTED,
    PRACTICE
}

enum class ErrorClassification {
    HIT,
    CORRECT_REJECTION,
    OMISSION,
    COMMISSION,
    INCORRECT_CHOICE,
    EXCLUDED
}

enum class BaselineCondition(val label: String) {
    MOTOR_ONLY("Motor-Only Baseline"),
    COGNITIVE_ONLY("Cognitive-Only Baseline"),
    DUAL_TASK("Dual-Task Condition")
}

/**
 * Event-driven stimulus descriptor linking every visual game or assessment object
 * to an unambiguous cognitive task role.
 */
data class StimulusEvent(
    val objectId: String,
    val stimulusType: TrialType,
    val colour: String,
    val shape: String,
    val direction: String,
    val isTarget: Boolean,
    val isDistractor: Boolean,
    val isHazard: Boolean,
    val taskRule: String,
    val onsetMonotonicMs: Long,
    val expectedResponse: String,
    val actualResponse: String? = null
)

/**
 * Immutable trial-level record storing both raw experimental parameters and validity flags.
 * Compatible with the core specification (`id`, `domain`, `type`, `onsetMs`, `responseMs`,
 * `responseExpected`, `correct`, `gameSpeed`, `objectDensity`, `difficulty`, `valid`)
 * plus rich provenance fields for SQLite persistence and auditing.
 */
data class CognitiveTrial(
    val id: String,
    val domain: CognitiveDomain,
    val type: TrialType,
    val onsetMs: Long,
    val responseMs: Long? = null,
    val responseExpected: Boolean,
    val correct: Boolean,
    val gameSpeed: Float,
    val objectDensity: Float,
    val difficulty: Float,
    val valid: Boolean = true,
    // Provenance & audit fields
    val sessionId: String = "",
    val mode: AppMode = AppMode.ASSESSMENT,
    val protocolVersion: String = "2.0.0",
    val isPractice: Boolean = false,
    val blockIndex: Int = 0,
    val responseTimestampMs: Long? = null,
    val distractorPresent: Boolean = false,
    val classification: ErrorClassification = classifyTrial(responseExpected, responseMs, correct, valid),
    val validityFlag: TrialValidityFlag = when {
        isPractice -> TrialValidityFlag.PRACTICE
        !valid -> TrialValidityFlag.INTERRUPTED
        responseMs != null && responseMs < 0L -> TrialValidityFlag.INVALID_TIMESTAMP
        responseMs != null && responseMs < 150L -> TrialValidityFlag.PREMATURE_RESPONSE
        responseMs != null && responseMs > 3000L -> TrialValidityFlag.LATE_OUTLIER
        else -> TrialValidityFlag.VALID
    },
    val inputMethod: String = "TOUCH",
    val deviceInfo: String = "Android",
    val frameTimeMs: Float = 16.7f,
    val difficultyVectorJson: String = "{}",
    val stimulus: StimulusEvent? = null,
    val condition: BaselineCondition = BaselineCondition.COGNITIVE_ONLY
)

fun classifyTrial(
    responseExpected: Boolean,
    responseMs: Long?,
    correct: Boolean,
    valid: Boolean
): ErrorClassification {
    if (!valid) return ErrorClassification.EXCLUDED
    return when {
        responseExpected && responseMs == null -> ErrorClassification.OMISSION
        responseExpected && correct -> ErrorClassification.HIT
        responseExpected && !correct -> ErrorClassification.INCORRECT_CHOICE
        !responseExpected && responseMs != null -> ErrorClassification.COMMISSION
        else -> ErrorClassification.CORRECT_REJECTION
    }
}

/** Independent motor performance metrics separated from cognitive attention scores. */
data class MotorMetrics(
    val steeringAccuracyPct: Double?,
    val meanLaneDeviation: Double?,
    val collisionCount: Int,
    val collisionRatePct: Double?,
    val medianMotorRtMs: Double?,
    val inputModality: String,
    val medianFrameTimeMs: Double?
)
