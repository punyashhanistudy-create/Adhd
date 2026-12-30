package com.focusdrive.app.game

import com.focusdrive.app.research.ResearchMetrics
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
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

    /** Recommends a gentle starting difficulty based on recent session history (user can always override 1–10). */
    fun recommendStartingDifficulty(recentSessions: List<SessionRecord>, currentStart: Int): Int {
        if (recentSessions.isEmpty()) return currentStart.coerceIn(1, 3)
        val recent = recentSessions.take(3)
        val avgEnd = recent.map { it.endingDifficulty }.average()
        val avgHr = recent.mapNotNull { it.hitRate }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        return when {
            avgHr >= 0.85 && avgEnd >= 4.0 -> min(3, currentStart + 1)
            avgHr in 0.001..0.58 && currentStart > 1 -> max(1, currentStart - 1)
            else -> currentStart.coerceIn(1, 3)
        }
    }

    fun pickNextTargetRule(current: TargetRule, random: Random = Random.Default): TargetRule {
        val candidates = TARGET_RULES.filter { it.id != current.id }
        val idx = floor(random.nextDouble().coerceIn(0.0, 0.9999) * candidates.size).toInt()
        return candidates[idx]
    }

    fun pickDistractorRule(active: TargetRule, random: Random = Random.Default): TargetRule {
        val candidates = TARGET_RULES.filter { it.id != active.id }
        val idx = floor(random.nextDouble().coerceIn(0.0, 0.9999) * candidates.size).toInt()
        return candidates[idx]
    }

    fun rollStimulusKind(params: DifficultyParams, random: Random = Random.Default): StimulusKind {
        val roll = random.nextDouble()
        return when {
            roll < params.obstacleRatio -> StimulusKind.OBSTACLE
            roll < params.obstacleRatio + params.nogoRatio -> StimulusKind.NOGO
            roll < params.obstacleRatio + params.nogoRatio + params.distractorRatio -> StimulusKind.DISTRACTOR
            else -> StimulusKind.TARGET
        }
    }

    fun computeHitRatePct(stats: LiveStats): Int {
        val total = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses
        if (total == 0) return 0
        return (((stats.targetHits + stats.tapHits).toDouble() / total) * 100.0).roundToInt()
    }

    fun computeOmissionRatePct(stats: LiveStats): Int {
        val total = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses
        if (total == 0) return 0
        return (((stats.targetMisses + stats.tapMisses).toDouble() / total) * 100.0).roundToInt()
    }

    fun computeCommissionRatePct(stats: LiveStats): Int {
        val contacts = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms
        val avoids = stats.distractorCorrectRejects + stats.nogoCorrectRejects + stats.tapCorrectRejects
        val total = contacts + avoids
        if (total == 0) return 0
        return ((contacts.toDouble() / total) * 100.0).roundToInt()
    }

    /**
     * ADHD-friendly cosmetic "Focus Points":
     * Awards points ONLY for correct hits and streaks. NEVER subtracts points for errors.
     * Cosmetic only — never feeds research metrics or the Staircase.
     */
    fun computeFocusPointsDelta(event: String, streak: Int): Int {
        return when (event) {
            "target_hit" -> 10 + min(10, (streak / 3) * 2)
            "tap_hit" -> 12
            "wm_hit" -> 14
            else -> 0 // Never subtract points for errors
        }
    }

    fun computeMean(values: List<Double>): Double? = ResearchMetrics.mean(values)

    fun computeMeanInt(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        return (values.sum().toDouble() / values.size).roundToInt()
    }

    fun computeMedian(values: List<Double>): Double? = ResearchMetrics.median(values)

    /** Sample SD (n-1) via ResearchMetrics.sd (no biased population variance). */
    fun computeStdDev(values: List<Double>): Double? = ResearchMetrics.sd(values)

    /** Coefficient of variation (sample SD / mean) via ResearchMetrics.cv. */
    fun computeCv(values: List<Double>): Double? = ResearchMetrics.cv(values)

    /**
     * Unclamped log-linear corrected d' delegated directly to [ResearchMetrics.dPrimeAndC].
     * Returns null if either denominator is zero.
     */
    fun computeDPrime(stats: LiveStats): Double? {
        val hits = stats.targetHits + stats.tapHits
        val targets = hits + stats.targetMisses + stats.tapMisses
        val fa = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms
        val nonTargets = fa + stats.distractorCorrectRejects + stats.nogoCorrectRejects + stats.tapCorrectRejects
        return ResearchMetrics.dPrimeAndC(hits, targets, fa, nonTargets)?.first
    }

    /**
     * Unclamped log-linear corrected response criterion c delegated directly to [ResearchMetrics.dPrimeAndC].
     */
    fun computeResponseBiasC(stats: LiveStats): Double? {
        val hits = stats.targetHits + stats.tapHits
        val targets = hits + stats.targetMisses + stats.tapMisses
        val fa = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms
        val nonTargets = fa + stats.distractorCorrectRejects + stats.nogoCorrectRejects + stats.tapCorrectRejects
        return ResearchMetrics.dPrimeAndC(hits, targets, fa, nonTargets)?.second
    }
}
