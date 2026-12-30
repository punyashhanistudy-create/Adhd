package com.focusdrive.training

import kotlin.math.abs

/**
 * Six independently adjustable cognitive & motor training dimensions (range 1.0..10.0).
 * Never used as a clinical score or substitute for standardised assessment results.
 */
data class DifficultyVector(
    val sustainedAttention: Float = 3f,
    val inhibition: Float = 3f,
    val flexibility: Float = 3f,
    val workingMemory: Float = 3f,
    val motor: Float = 3f,
    val temporalPressure: Float = 3f
) {
    fun valueFor(domain: String): Float = when (domain) {
        DOMAIN_INHIBITION -> inhibition
        DOMAIN_FLEXIBILITY -> flexibility
        DOMAIN_WORKING_MEMORY -> workingMemory
        DOMAIN_MOTOR -> motor
        DOMAIN_TEMPORAL -> temporalPressure
        else -> sustainedAttention
    }

    fun copyWith(domain: String, value: Float): DifficultyVector = when (domain) {
        DOMAIN_INHIBITION -> copy(inhibition = value)
        DOMAIN_FLEXIBILITY -> copy(flexibility = value)
        DOMAIN_WORKING_MEMORY -> copy(workingMemory = value)
        DOMAIN_MOTOR -> copy(motor = value)
        DOMAIN_TEMPORAL -> copy(temporalPressure = value)
        else -> copy(sustainedAttention = value)
    }

    companion object {
        const val DOMAIN_SUSTAINED = "sustainedAttention"
        const val DOMAIN_INHIBITION = "inhibition"
        const val DOMAIN_FLEXIBILITY = "flexibility"
        const val DOMAIN_WORKING_MEMORY = "workingMemory"
        const val DOMAIN_MOTOR = "motor"
        const val DOMAIN_TEMPORAL = "temporalPressure"
        val ALL_DOMAINS = listOf(
            DOMAIN_SUSTAINED,
            DOMAIN_INHIBITION,
            DOMAIN_FLEXIBILITY,
            DOMAIN_WORKING_MEMORY,
            DOMAIN_MOTOR,
            DOMAIN_TEMPORAL
        )
    }
}

data class TrainingObservation(
    val accuracy: Double,
    val validTrials: Int,
    val medianRtMs: Double?,
    val baselineRtMs: Double? = null
)

data class DifficultyAdjustmentRecord(
    val timestampMs: Long,
    val domain: String,
    val previousLevel: Float,
    val nextLevel: Float,
    val reason: String,
    val accuracy: Double,
    val validTrials: Int
)

data class DimensionState(
    val domain: String,
    val minLevel: Float = AdaptiveController.MIN_DIFFICULTY,
    val maxLevel: Float = AdaptiveController.MAX_DIFFICULTY,
    val currentLevel: Float = 3f,
    val performanceEstimate: Double = 0.0,
    val minValidTrials: Int = AdaptiveController.MIN_VALID_TRIALS,
    val confidence: Double = 0.0,
    val recentTrend: String = "Stable",
    val consecutiveUpWindows: Int = 0,
    val consecutiveDownWindows: Int = 0,
    val lastAdjustmentMs: Long? = null,
    val history: List<DifficultyAdjustmentRecord> = emptyList()
)

/**
 * Conservative, hysteresis-guarded multidimensional adaptive controller.
 * - Requires at least 20 valid trials per observation window.
 * - Applies hysteresis (requires 2 consecutive qualifying windows for stateful updates).
 * - Uses bounded +/- 0.2 steps per adjustment within [1.0, 10.0].
 * - Detects speed-accuracy trade-offs and avoids promoting rushed inaccurate play.
 * - Strictly isolates each domain: adjusting inhibition never alters motor difficulty.
 */
object AdaptiveController {
    const val MIN_DIFFICULTY = 1f
    const val MAX_DIFFICULTY = 10f
    const val MIN_VALID_TRIALS = 20
    const val STEP_SIZE = 0.2f
    const val HYSTERESIS_WINDOWS = 2

    fun update(
        current: Float,
        observation: TrainingObservation
    ): Float {
        if (observation.validTrials < MIN_VALID_TRIALS) return current
        val speedTradeOff = observation.medianRtMs != null &&
            observation.medianRtMs < 280.0 &&
            observation.accuracy < 0.80
        val target = when {
            speedTradeOff -> -1f
            observation.accuracy > 0.90 -> 1f
            observation.accuracy < 0.70 -> -1f
            else -> 0f
        }
        val adjustment = when (target) {
            1f -> STEP_SIZE
            -1f -> -STEP_SIZE
            else -> 0f
        }
        return (current + adjustment).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
    }

    fun updateDomain(
        current: DifficultyVector,
        domain: String,
        observation: TrainingObservation
    ): DifficultyVector {
        val next = update(current.valueFor(domain), observation)
        return current.copyWith(domain, next)
    }

    /**
     * Stateful update enforcing hysteresis (2 consecutive windows before moving level),
     * confidence estimation, speed-accuracy guardrails, and full audit history.
     */
    fun evaluateDimension(
        state: DimensionState,
        observation: TrainingObservation,
        nowMs: Long = System.currentTimeMillis()
    ): DimensionState {
        if (observation.validTrials < state.minValidTrials) {
            return state.copy(
                confidence = (observation.validTrials.toDouble() / state.minValidTrials).coerceIn(0.0, 0.95),
                recentTrend = "Gathering data"
            )
        }
        val confidence = (observation.validTrials.toDouble() / (state.minValidTrials * 2.0)).coerceIn(0.5, 1.0)
        val speedTradeOff = observation.medianRtMs != null &&
            observation.medianRtMs < 280.0 &&
            observation.accuracy < 0.80

        val wantsUp = !speedTradeOff && observation.accuracy > 0.90
        val wantsDown = speedTradeOff || observation.accuracy < 0.70

        val nextUpCount = if (wantsUp) state.consecutiveUpWindows + 1 else 0
        val nextDownCount = if (wantsDown) state.consecutiveDownWindows + 1 else 0

        var nextLevel = state.currentLevel
        var reason: String? = null
        var trend = "Stable"
        var resetUp = nextUpCount
        var resetDown = nextDownCount

        when {
            nextUpCount >= HYSTERESIS_WINDOWS -> {
                nextLevel = (state.currentLevel + STEP_SIZE).coerceIn(state.minLevel, state.maxLevel)
                reason = if (abs(nextLevel - state.currentLevel) > 0.001f) {
                    "2 consecutive windows >90% accuracy"
                } else null
                trend = "Increasing"
                resetUp = 0
            }
            nextDownCount >= HYSTERESIS_WINDOWS -> {
                nextLevel = (state.currentLevel - STEP_SIZE).coerceIn(state.minLevel, state.maxLevel)
                reason = if (abs(nextLevel - state.currentLevel) > 0.001f) {
                    if (speedTradeOff) "Speed-accuracy trade-off detected" else "2 consecutive windows <70% accuracy"
                } else null
                trend = "Easing"
                resetDown = 0
            }
            wantsUp -> trend = "Warming up"
            wantsDown -> trend = "Monitoring"
        }

        val updatedHistory = if (reason != null) {
            state.history + DifficultyAdjustmentRecord(
                timestampMs = nowMs,
                domain = state.domain,
                previousLevel = state.currentLevel,
                nextLevel = nextLevel,
                reason = reason,
                accuracy = observation.accuracy,
                validTrials = observation.validTrials
            )
        } else {
            state.history
        }

        return state.copy(
            currentLevel = nextLevel,
            performanceEstimate = observation.accuracy,
            confidence = confidence,
            recentTrend = trend,
            consecutiveUpWindows = resetUp,
            consecutiveDownWindows = resetDown,
            lastAdjustmentMs = if (reason != null) nowMs else state.lastAdjustmentMs,
            history = updatedHistory.takeLast(80)
        )
    }
}
