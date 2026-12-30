package com.focusdrive.app.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Attention scoring for a Go/No-Go style game. Not a diagnostic tool.
 * Composite uses the structure of the published TOVA ACS formula:
 * RT z (half 1) + d' z (half 2) + RT variability z (total),
 * computed exclusively against YOUR game's own local reference data — NOT TOVA norms.
 */
object AttentionScoring {
    const val MIN_RT_MS = 150.0
    const val BLOCK_TRIALS = 40

    data class Trial(
        val isTarget: Boolean,
        val rtMs: Double?
    )

    data class AttentionMetrics(
        val accuracy: Double,
        val omissions: Double,
        val commissions: Double,
        val meanRt: Double?,
        val rtSd: Double?,
        val dPrime: Double
    )

    data class RefBand(
        val mean: Double,
        val sd: Double
    )

    data class ReferenceNorms(
        val rtH1: RefBand,
        val dPrimeH2: RefBand,
        val rtSd: RefBand
    )

    data class ScoredSessionResult(
        val metrics: AttentionMetrics?,
        val score: Int?,
        val compositeZ: Double?,
        val progress: String,
        val rtH1Mean: Double?,
        val dPrimeH2: Double?,
        val totalTrials: Int
    )

    data class LevelConfig(
        val level: Int,
        val showMs: Long,
        val windowMs: Long,
        val gapMs: Long,
        val targetRatio: Double
    )

    /** Standard normal inverse CDF (Acklam rational approximation). */
    fun probit(p: Double): Double {
        val clamped = p.coerceIn(1e-6, 1.0 - 1e-6)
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
        if (clamped < 0.02425 || clamped > 0.97575) {
            val q = sqrt(-2.0 * ln(min(clamped, 1.0 - clamped)))
            val x = (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
            return if (clamped < 0.5) x else -x
        }
        val q = clamped - 0.5
        val r = q * q
        return (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q /
            (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1.0)
    }

    fun mean(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        return values.sum() / values.size
    }

    /** Sample standard deviation (n - 1 denominator), returning null if < 2 samples. */
    fun sd(values: List<Double>): Double? {
        if (values.size < 2) return null
        val m = mean(values) ?: return null
        val sumSq = values.sumOf { (it - m) * (it - m) }
        return sqrt(sumSq / (values.size - 1))
    }

    fun metrics(trials: List<Trial>): AttentionMetrics? {
        val targets = trials.filter { it.isTarget }
        val nonTargets = trials.filter { !it.isTarget }
        if (targets.isEmpty() || nonTargets.isEmpty()) return null

        val rts = targets.mapNotNull { t ->
            t.rtMs?.takeIf { it >= MIN_RT_MS }
        }
        val falseTaps = nonTargets.count { it.rtMs != null }

        // +0.5 / +1 log-linear correction keeps d' finite at 0% or 100%
        val hitRate = (rts.size + 0.5) / (targets.size + 1.0)
        val faRate = (falseTaps + 0.5) / (nonTargets.size + 1.0)
        val accuracy = 100.0 * rts.size / targets.size
        val commissions = 100.0 * falseTaps / nonTargets.size

        return AttentionMetrics(
            accuracy = accuracy,
            omissions = 100.0 - accuracy,
            commissions = commissions,
            meanRt = mean(rts),
            rtSd = sd(rts),
            dPrime = probit(hitRate) - probit(faRate)
        )
    }

    fun gameScore(m: AttentionMetrics?): Int? {
        val meanRt = m?.meanRt ?: return null
        val rtSd = m.rtSd ?: return null
        if (meanRt <= 0.0) return null
        val consistency = 100.0 * max(0.0, 1.0 - (rtSd / meanRt) / 0.5)
        return (0.4 * m.accuracy + 0.3 * (100.0 - m.commissions) + 0.3 * consistency).roundToInt()
    }

    /**
     * Positive z = better than the local reference group (same level, player's own prior sessions).
     * Never uses clinical TOVA norms.
     */
    fun compositeZ(trials: List<Trial>, ref: ReferenceNorms?): Double? {
        if (ref == null) return null
        if (ref.rtH1.sd <= 1e-6 || ref.dPrimeH2.sd <= 1e-6 || ref.rtSd.sd <= 1e-6) return null
        val half = floor(trials.size / 2.0).toInt()
        if (half < 2) return null
        val h1 = metrics(trials.subList(0, half)) ?: return null
        val h2 = metrics(trials.subList(half, trials.size)) ?: return null
        val all = metrics(trials) ?: return null
        val h1Mean = h1.meanRt ?: return null
        val allSd = all.rtSd ?: return null
        return (ref.rtH1.mean - h1Mean) / ref.rtH1.sd +
            (h2.dPrime - ref.dPrimeH2.mean) / ref.dPrimeH2.sd +
            (ref.rtSd.mean - allSd) / ref.rtSd.sd
    }

    fun progressLabel(score: Int?, baseline: Int?): String {
        if (score == null || baseline == null) return "Not enough data"
        if (score - baseline >= 5) return "Improving"
        if (baseline - score >= 5) return "Lower today"
        return "Stable"
    }

    fun scoreSession(
        trials: List<Trial>,
        baseline: Int? = null,
        ref: ReferenceNorms? = null
    ): ScoredSessionResult {
        val m = metrics(trials)
        val score = gameScore(m)
        val half = floor(trials.size / 2.0).toInt()
        val h1 = if (half >= 2) metrics(trials.subList(0, half)) else null
        val h2 = if (half >= 2 && trials.size - half >= 2) metrics(trials.subList(half, trials.size)) else null
        return ScoredSessionResult(
            metrics = m,
            score = score,
            compositeZ = compositeZ(trials, ref),
            progress = progressLabel(score, baseline),
            rtH1Mean = h1?.meanRt,
            dPrimeH2 = h2?.dPrime,
            totalTrials = trials.size
        )
    }

    /** Levels (1–10). Drives stimulus speed, exposure, response window, and inter-stimulus gap. */
    fun levelSettings(level: Int): LevelConfig {
        val n = level.coerceIn(1, 10) - 1
        return LevelConfig(
            level = n + 1,
            showMs = 1000L - n * 60L,    // 1000 -> 460 ms on screen
            windowMs = 1500L - n * 80L,  // 1500 -> 780 ms to respond
            gapMs = 1000L - n * 50L,     // 1000 -> 550 ms between items
            targetRatio = 0.5
        )
    }

    /** Shuffled list of true (target) / false (non-target) trials for one block. */
    fun makeBlock(level: Int, count: Int = BLOCK_TRIALS, random: Random = Random.Default): List<Boolean> {
        val cfg = levelSettings(level)
        val targetCount = (count * cfg.targetRatio).roundToInt()
        val list = MutableList(count) { i -> i < targetCount }
        for (i in list.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
        return list
    }

    fun nextLevel(level: Int, result: ScoredSessionResult): Int {
        val score = result.score ?: return level.coerceIn(1, 10)
        val commissions = result.metrics?.commissions ?: return level.coerceIn(1, 10)
        return when {
            score >= 80 && commissions <= 20.0 -> min(10, level + 1)
            score < 60 -> max(1, level - 1)
            else -> level.coerceIn(1, 10)
        }
    }

    /** Helper converting a discrete level (1..10) to 3D track speed (m/s). */
    fun speedForLevel(level: Int): Float {
        val cfg = levelSettings(level)
        // Faster windowMs = higher track speed so stimulus travel matches response window smoothly
        val t = (1500f - cfg.windowMs.toFloat()) / (1500f - 780f)
        return 26f + t.coerceIn(0f, 1f) * 38f
    }

    /** Records Go/No-Go stimulus onset and first tap/collection reaction time. */
    class TrialSessionRecorder {
        val trials = mutableListOf<Trial>()
        private var currentIsTarget: Boolean? = null
        private var currentStartNs: Long = 0L
        private var currentRtMs: Double? = null

        fun reset() {
            trials.clear()
            currentIsTarget = null
            currentStartNs = 0L
            currentRtMs = null
        }

        fun stimulus(isTarget: Boolean, nowNs: Long = System.nanoTime()) {
            end()
            currentIsTarget = isTarget
            currentStartNs = nowNs
            currentRtMs = null
        }

        fun tap(nowNs: Long = System.nanoTime()) {
            if (currentIsTarget != null && currentRtMs == null) {
                currentRtMs = max(0.0, (nowNs - currentStartNs) / 1_000_000.0)
            }
        }

        fun recordCompletedTrial(isTarget: Boolean, rtMs: Double?) {
            trials.add(Trial(isTarget = isTarget, rtMs = rtMs))
        }

        fun end() {
            val isTarget = currentIsTarget ?: return
            trials.add(Trial(isTarget = isTarget, rtMs = currentRtMs))
            currentIsTarget = null
            currentStartNs = 0L
            currentRtMs = null
        }

        fun finish(baseline: Int? = null, ref: ReferenceNorms? = null): ScoredSessionResult {
            end()
            return scoreSession(trials.toList(), baseline = baseline, ref = ref)
        }
    }

    fun formatSigned(v: Double?): String {
        if (v == null || v.isNaN() || v.isInfinite()) return "—"
        val sign = if (v >= 0.0 && abs(v) >= 0.005) "+" else ""
        return String.format(java.util.Locale.US, "%s%.2f", sign, v)
    }
}
