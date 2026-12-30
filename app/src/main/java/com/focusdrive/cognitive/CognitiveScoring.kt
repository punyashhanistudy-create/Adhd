package com.focusdrive.cognitive

import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Psychometric domain metrics with explicit exclusion counts and condition-specific costs.
 * Does NOT generate unsupported composite ADHD scores or clinical diagnoses.
 */
data class DomainMetrics(
    val accuracy: Double?,
    val omissionRate: Double?,
    val commissionRate: Double?,
    val medianRtMs: Double?,
    val rtStandardDeviationMs: Double?,
    val rtCoefficientOfVariation: Double?,
    val validTrialCount: Int,
    // Extended transparent audit fields
    val hitRate: Double? = null,
    val falseAlarmRate: Double? = null,
    val dPrime: Double? = null,
    val congruencyInterferenceMs: Double? = null,
    val switchCostMs: Double? = null,
    val switchAccuracyCostPct: Double? = null,
    val vigilanceDecrementPct: Double? = null,
    val speedAccuracyTradeOff: Boolean = false,
    val excludedTrialCount: Int = 0,
    val prematureCount: Int = 0,
    val lateOutlierCount: Int = 0,
    val invalidTimestampCount: Int = 0,
    val duplicateCount: Int = 0,
    val interruptedCount: Int = 0
)

/**
 * Scientifically transparent scoring engine for FocusDrive 2.0.
 *
 * Exclusion rules (documented, never silent):
 * - Practice trials are excluded from scored metrics.
 * - Duplicate trial IDs keep the first event and increment [DomainMetrics.duplicateCount].
 * - Negative / non-monotonic response times are flagged as invalid timestamps.
 * - Responses < 150 ms are counted as premature/anticipatory (excluded from RT statistics).
 * - Responses > 3000 ms are counted as late outliers (excluded from RT statistics).
 * - Trials marked `valid = false` (e.g. session interrupted / backgrounded) are counted separately.
 */
object CognitiveScoring {
    const val MIN_VALID_RT_MS = 150L
    const val MAX_VALID_RT_MS = 3000L

    fun calculate(trials: List<CognitiveTrial>): DomainMetrics {
        if (trials.isEmpty()) {
            return DomainMetrics(
                accuracy = null,
                omissionRate = null,
                commissionRate = null,
                medianRtMs = null,
                rtStandardDeviationMs = null,
                rtCoefficientOfVariation = null,
                validTrialCount = 0
            )
        }

        val seenIds = mutableSetOf<String>()
        var duplicateCount = 0
        var invalidTimestampCount = 0
        var interruptedCount = 0
        var prematureCount = 0
        var lateOutlierCount = 0
        val usable = mutableListOf<CognitiveTrial>()

        for (t in trials) {
            if (t.isPractice) continue
            if (!seenIds.add(t.id)) {
                duplicateCount++
                continue
            }
            if (!t.valid) {
                interruptedCount++
                continue
            }
            val rt = t.responseMs
            if (rt != null && rt < 0L) {
                invalidTimestampCount++
                continue
            }
            if (t.responseTimestampMs != null && t.responseTimestampMs < t.onsetMs) {
                invalidTimestampCount++
                continue
            }
            if (rt != null && rt < MIN_VALID_RT_MS) prematureCount++
            if (rt != null && rt > MAX_VALID_RT_MS) lateOutlierCount++
            usable.add(t)
        }

        val go = usable.filter { it.responseExpected }
        val noGo = usable.filterNot { it.responseExpected }

        val validRts = go.mapNotNull { trial ->
            trial.responseMs?.takeIf { it in MIN_VALID_RT_MS..MAX_VALID_RT_MS }
        }.sorted()

        val hits = go.count { it.responseMs != null && it.correct }
        val omissions = go.count { it.responseMs == null }
        val commissions = noGo.count { it.responseMs != null }

        val accuracy = usable.takeIf { it.isNotEmpty() }?.let {
            it.count { trial -> trial.correct }.toDouble() / it.size
        }
        val omissionRate = go.takeIf { it.isNotEmpty() }?.let {
            omissions.toDouble() / it.size
        }
        val commissionRate = noGo.takeIf { it.isNotEmpty() }?.let {
            commissions.toDouble() / it.size
        }
        val hitRate = go.takeIf { it.isNotEmpty() }?.let {
            hits.toDouble() / it.size
        }
        val falseAlarmRate = commissionRate

        val median = medianOf(validRts.map { it.toDouble() })
        val sd = sampleStdDev(validRts.map { it.toDouble() })
        val cv = if (median != null && median > 0.0 && sd != null) sd / median else null

        // Signal-detection d' only when both Go & No-Go pools exist (log-linear +0.5/+1 correction)
        val dPrime = if (go.isNotEmpty() && noGo.isNotEmpty()) {
            val adjHit = (hits + 0.5) / (go.size + 1.0)
            val adjFa = (commissions + 0.5) / (noGo.size + 1.0)
            probit(adjHit) - probit(adjFa)
        } else null

        // Flanker congruency interference (Incongruent median RT - Congruent median RT)
        val congRts = usable.filter { it.type == TrialType.CONGRUENT && it.correct }
            .mapNotNull { it.responseMs?.takeIf { rt -> rt in MIN_VALID_RT_MS..MAX_VALID_RT_MS }?.toDouble() }
        val incongRts = usable.filter { it.type == TrialType.INCONGRUENT && it.correct }
            .mapNotNull { it.responseMs?.takeIf { rt -> rt in MIN_VALID_RT_MS..MAX_VALID_RT_MS }?.toDouble() }
        val congruencyInterferenceMs = if (congRts.isNotEmpty() && incongRts.isNotEmpty()) {
            medianOf(incongRts)!! - medianOf(congRts)!!
        } else null

        // Task-switch cost (Switch median RT - Repeat median RT)
        val switchTrials = usable.filter { it.type == TrialType.SWITCH }
        val repeatTrials = usable.filter { it.type == TrialType.REPEAT }
        val switchRts = switchTrials.filter { it.correct }
            .mapNotNull { it.responseMs?.takeIf { rt -> rt in MIN_VALID_RT_MS..MAX_VALID_RT_MS }?.toDouble() }
        val repeatRts = repeatTrials.filter { it.correct }
            .mapNotNull { it.responseMs?.takeIf { rt -> rt in MIN_VALID_RT_MS..MAX_VALID_RT_MS }?.toDouble() }
        val switchCostMs = if (switchRts.isNotEmpty() && repeatRts.isNotEmpty()) {
            medianOf(switchRts)!! - medianOf(repeatRts)!!
        } else null
        val switchAccCostPct = if (switchTrials.isNotEmpty() && repeatTrials.isNotEmpty()) {
            val repAcc = repeatTrials.count { it.correct }.toDouble() / repeatTrials.size
            val swAcc = switchTrials.count { it.correct }.toDouble() / switchTrials.size
            (repAcc - swAcc) * 100.0
        } else null

        // Vigilance decrement: drop in accuracy from first half/block to final half/block (when >= 12 trials)
        val vigilanceDecrementPct = if (usable.size >= 12) {
            val third = usable.size / 3
            val firstAcc = usable.take(third).count { it.correct }.toDouble() / third
            val lastAcc = usable.takeLast(third).count { it.correct }.toDouble() / third
            (firstAcc - lastAcc) * 100.0
        } else null

        // Speed-accuracy trade-off flag: fast RT (< 320 ms) paired with elevated commission/error rate (> 25%)
        val speedAccuracyTradeOff = median != null && median < 320.0 && (accuracy ?: 1.0) < 0.75

        val excludedCount = duplicateCount + invalidTimestampCount + interruptedCount

        return DomainMetrics(
            accuracy = accuracy,
            omissionRate = omissionRate,
            commissionRate = commissionRate,
            medianRtMs = median,
            rtStandardDeviationMs = sd,
            rtCoefficientOfVariation = cv,
            validTrialCount = usable.size,
            hitRate = hitRate,
            falseAlarmRate = falseAlarmRate,
            dPrime = dPrime,
            congruencyInterferenceMs = congruencyInterferenceMs,
            switchCostMs = switchCostMs,
            switchAccuracyCostPct = switchAccCostPct,
            vigilanceDecrementPct = vigilanceDecrementPct,
            speedAccuracyTradeOff = speedAccuracyTradeOff,
            excludedTrialCount = excludedCount,
            prematureCount = prematureCount,
            lateOutlierCount = lateOutlierCount,
            invalidTimestampCount = invalidTimestampCount,
            duplicateCount = duplicateCount,
            interruptedCount = interruptedCount
        )
    }

    fun medianOf(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[middle - 1] + sorted[middle]) / 2.0
        } else {
            sorted[middle]
        }
    }

    fun sampleStdDev(values: List<Double>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
    }

    /** Acklam rational approximation of the standard normal inverse CDF. */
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
}
