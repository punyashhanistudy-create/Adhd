package com.focusdrive.app.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

object AdaptiveEngine {
    const val MIN_DIFFICULTY = 1.0
    const val MAX_DIFFICULTY = 10.0

    fun getSessionPhase(elapsedSec: Double, totalDurationSec: Double): SessionPhase {
        if (elapsedSec >= totalDurationSec) return SessionPhase.SUMMARY
        val warmupDuration = min(25.0, max(8.0, (totalDurationSec * 0.12).roundToInt().toDouble()))
        return if (elapsedSec < warmupDuration) SessionPhase.WARMUP else SessionPhase.TRAINING
    }

    fun computeDifficultyParams(level: Double, phase: SessionPhase): DifficultyParams {
        val clamped = level.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
        val t = (clamped - MIN_DIFFICULTY) / (MAX_DIFFICULTY - MIN_DIFFICULTY)

        if (phase == SessionPhase.WARMUP) {
            return DifficultyParams(
                level = clamped,
                speed = 24f,
                spawnIntervalMs = 1220L,
                distractorRatio = 0.20,
                nogoRatio = 0.0,
                obstacleRatio = 0.22,
                ruleSwitchIntervalSec = 9999,
                tapPromptIntervalSec = 18,
                doubleSpawnChance = 0.0,
                swayAmplitude = 0f,
                promptDurationMs = 3200L
            )
        }

        return DifficultyParams(
            level = clamped,
            speed = (27.0 + t * 35.0).toFloat(),
            spawnIntervalMs = (1080.0 - t * 620.0).roundToInt().toLong(),
            distractorRatio = 0.22 + t * 0.14,
            nogoRatio = 0.11 + t * 0.10,
            obstacleRatio = 0.22 + t * 0.12,
            ruleSwitchIntervalSec = (28.0 - t * 16.0).roundToInt(),
            tapPromptIntervalSec = (13.0 - t * 7.5).roundToInt(),
            doubleSpawnChance = if (t < 0.12) 0.0 else min(0.68, (t - 0.10) * 0.80),
            swayAmplitude = if (t < 0.28) 0f else ((t - 0.28) * 1.45).toFloat(),
            promptDurationMs = max(1350.0, 3100.0 - t * 1750.0).roundToInt().toLong()
        )
    }

    data class AdaptiveWindow(
        val hits: Int,
        val misses: Int,
        val falseAlarms: Int,
        val correctRejects: Int,
        val collisions: Int,
        val avgReactionMs: Int,
        val elapsedSec: Double = 0.0
    )

    data class AdaptiveDecision(
        val nextLevel: Double,
        val delta: Double,
        val reason: String
    )

    fun evaluateAdaptiveDifficulty(currentLevel: Double, window: AdaptiveWindow): AdaptiveDecision {
        val totalTargets = window.hits + window.misses
        val totalNonTargets = window.falseAlarms + window.correctRejects
        if (totalTargets + totalNonTargets < 4 && window.collisions < 2) {
            return AdaptiveDecision(currentLevel, 0.0, "hold")
        }

        val hitRate = if (totalTargets > 0) window.hits.toDouble() / totalTargets else 0.75
        val falseAlarmRate = if (totalNonTargets > 0) window.falseAlarms.toDouble() / totalNonTargets else 0.0

        var delta = 0.0
        var reason = "hold"

        if (hitRate >= 0.80 && falseAlarmRate <= 0.18 && window.collisions == 0) {
            val speedBonus = if (window.avgReactionMs in 1..819) 0.18 else 0.0
            val masteryBonus = if (hitRate >= 0.92) 0.18 else 0.0
            delta = 0.35 + speedBonus + masteryBonus
            reason = "step_up"
        } else if (hitRate < 0.58 || falseAlarmRate > 0.32 || window.collisions >= 2) {
            delta = if (window.collisions >= 2 || hitRate < 0.42) -0.42 else -0.25
            reason = "step_down"
        } else if (window.elapsedSec >= 30.0 && hitRate >= 0.68 && window.collisions <= 1) {
            delta = 0.12
            reason = "step_up"
        }

        val nextLevel = ((currentLevel + delta).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) * 100.0).roundToInt() / 100.0
        val actualDelta = ((nextLevel - currentLevel) * 100.0).roundToInt() / 100.0
        return AdaptiveDecision(
            nextLevel = nextLevel,
            delta = actualDelta,
            reason = if (abs(nextLevel - currentLevel) < 1e-6) "hold" else reason
        )
    }

    fun pickNextTargetRule(current: TargetRule, rand: Double = Random.nextDouble()): TargetRule {
        val candidates = TARGET_RULES.filter { it.id != current.id }
        val idx = floor(rand.coerceIn(0.0, 0.9999) * candidates.size).toInt()
        return candidates[idx]
    }

    fun pickDistractorRule(active: TargetRule, rand: Double = Random.nextDouble()): TargetRule {
        val candidates = TARGET_RULES.filter { it.id != active.id }
        val idx = floor(rand.coerceIn(0.0, 0.9999) * candidates.size).toInt()
        return candidates[idx]
    }

    fun rollStimulusKind(params: DifficultyParams, roll: Double = Random.nextDouble()): StimulusKind {
        return when {
            roll < params.obstacleRatio -> StimulusKind.OBSTACLE
            roll < params.obstacleRatio + params.nogoRatio -> StimulusKind.NOGO
            roll < params.obstacleRatio + params.nogoRatio + params.distractorRatio -> StimulusKind.DISTRACTOR
            else -> StimulusKind.TARGET
        }
    }

    fun computeTargetAccuracyPct(stats: LiveStats): Int {
        val total = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses
        if (total == 0) return 0
        return (((stats.targetHits + stats.tapHits).toDouble() / total) * 100.0).roundToInt()
    }

    fun computeFalseAlarmRatePct(stats: LiveStats): Int {
        val fa = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms
        val cr = stats.distractorCorrectRejects + stats.nogoCorrectRejects
        val total = fa + cr
        if (total == 0) return 0
        return ((fa.toDouble() / total) * 100.0).roundToInt()
    }

    fun computeOmissionRatePct(stats: LiveStats): Int {
        val total = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses
        if (total == 0) return 0
        return (((stats.targetMisses + stats.tapMisses).toDouble() / total) * 100.0).roundToInt()
    }

    fun computeOverallAccuracyPct(stats: LiveStats): Int {
        val correct = stats.targetHits + stats.tapHits +
            stats.distractorCorrectRejects + stats.nogoCorrectRejects +
            stats.obstaclesDodged
        val total = correct + stats.targetMisses + stats.tapMisses +
            stats.distractorFalseAlarms + stats.nogoErrors +
            stats.tapFalseAlarms + stats.collisions
        if (total == 0) return 0
        return ((correct.toDouble() / total) * 100.0).roundToInt()
    }

    fun computeDualTaskBalancePct(stats: LiveStats): Int {
        val navTotal = stats.obstaclesDodged + stats.collisions
        val navRate = if (navTotal > 0) stats.obstaclesDodged.toDouble() / navTotal else 1.0

        val targetTotal = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses
        val targetRate = if (targetTotal > 0) (stats.targetHits + stats.tapHits).toDouble() / targetTotal else 1.0

        val nonTargetTotal = stats.distractorFalseAlarms + stats.distractorCorrectRejects +
            stats.nogoErrors + stats.nogoCorrectRejects
        val inhibitionRate = if (nonTargetTotal > 0) {
            (stats.distractorCorrectRejects + stats.nogoCorrectRejects).toDouble() / nonTargetTotal
        } else 1.0

        val cogRate = targetRate * 0.65 + inhibitionRate * 0.35
        return (((navRate + cogRate) / 2.0) * 100.0).roundToInt()
    }

    fun computeScoreDelta(event: String, difficulty: Double, streak: Int): Int {
        val mult = 1.0 + (max(1.0, difficulty) - 1.0) * 0.15
        return when (event) {
            "target_hit" -> {
                val streakBonus = min(8, (streak / 3) * 2)
                ((12 + streakBonus) * mult).roundToInt()
            }
            "tap_hit" -> (15 * mult).roundToInt()
            "distractor_fa" -> -6
            "nogo_error" -> -10
            "collision" -> -12
            else -> 0
        }
    }

    fun computeMean(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        return (values.sum().toDouble() / values.size).roundToInt()
    }

    fun computeMedian(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToInt()
        } else {
            sorted[mid]
        }
    }

    fun computeStdDev(values: List<Int>): Int {
        if (values.size < 2) return 0
        val mean = values.sum().toDouble() / values.size
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance).roundToInt()
    }

    /**
     * Peter John Acklam rational approximation for inverse standard normal CDF.
     * Used solely for experimental in-game Signal Detection Theory d' (not a clinical ADHD score).
     */
    fun inverseNormalCDF(p: Double): Double {
        val clamped = p.coerceIn(0.01, 0.99)
        val a = doubleArrayOf(
            -39.69683028665376, 220.9460984245205, -275.9285104469687,
            138.357751867269, -30.66479806614716, 2.506628277459239
        )
        val b = doubleArrayOf(
            -54.47609879822406, 161.5858368580409, -155.6989798598866,
            66.80131188771972, -13.28068155288572
        )
        val c = doubleArrayOf(
            -0.007784894002430293, -0.3223964580411365, -2.400758277161838,
            -2.549732539343734, 4.374664141464968, 2.938163982698783
        )
        val d = doubleArrayOf(
            0.007784695709041462, 0.3224671290700398, 2.445134137142996, 3.754408661907416
        )

        val pLow = 0.02425
        val pHigh = 1.0 - pLow
        return when {
            clamped < pLow -> {
                val q = sqrt(-2.0 * ln(clamped))
                (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                    ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
            }
            clamped <= pHigh -> {
                val q = clamped - 0.5
                val r = q * q
                (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q /
                    (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1.0)
            }
            else -> {
                val q = sqrt(-2.0 * ln(1.0 - clamped))
                -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                    ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
            }
        }
    }

    /**
     * Signal Detection Theory sensitivity d' with Hautus/Macmillan log-linear smoothing.
     * Experimental in-game task discrimination metric only (NOT an ADHD diagnosis/grade).
     */
    fun computeDPrime(stats: LiveStats): Double {
        val hits = stats.targetHits + stats.tapHits
        val totalTargets = hits + stats.targetMisses + stats.tapMisses
        val fa = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms
        val totalNonTargets = fa + stats.distractorCorrectRejects + stats.nogoCorrectRejects
        if (totalTargets == 0 || totalNonTargets == 0) return 0.0

        val hitRate = (hits + 0.5) / (totalTargets + 1.0)
        val faRate = (fa + 0.5) / (totalNonTargets + 1.0)
        return ((inverseNormalCDF(hitRate) - inverseNormalCDF(faRate)) * 100.0).roundToInt() / 100.0
    }

    fun computeInGameTier(overallAccuracyPct: Int, dPrime: Double): String {
        return when {
            overallAccuracyPct >= 88 && dPrime >= 2.0 -> "Peak Focus"
            overallAccuracyPct >= 75 && dPrime >= 1.2 -> "Strong"
            overallAccuracyPct >= 58 -> "Consistent"
            else -> "Developing"
        }
    }
}
