package com.focusdrive.app.research

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

/**
 * Research layer (UNBUILT: written without a Kotlin compiler; run `./gradlew test` before relying on it).
 * Pure Kotlin, no Android deps, so it is unit-testable on the JVM.
 */
enum class EventType { SPAWN, CONTACT, OMISSION, AVOID, TAP_RESPONSE, TAP_OMISSION, TAP_AVOID, PREMATURE, DIFFICULTY, PAUSE, RESUME, FRAME_DROP }

data class TrialEvent(val tNs: Long, val type: EventType, val id: Int, val kind: String, val rtMs: Double? = null, val value: Double? = null)

/** Append-only log on a monotonic clock. Inject SystemClock::elapsedRealtimeNanos on device. Never wall-clock. */
class SessionLog(private val nowNs: () -> Long = System::nanoTime) {
    private val t0 = nowNs()
    private val _events = mutableListOf<TrialEvent>()
    val events: List<TrialEvent> get() = _events
    fun log(type: EventType, id: Int, kind: String, rtMs: Double? = null, value: Double? = null) {
        _events.add(TrialEvent(nowNs() - t0, type, id, kind, rtMs, value))
    }
}

/** Seed is stored with the session so the stimulus stream can be replayed. */
fun seededRandom(seed: Long) = kotlin.random.Random(seed)

data class ExGaussian(val mu: Double, val sigma: Double, val tau: Double)

object ResearchMetrics {
    fun mean(v: List<Double>) = if (v.isEmpty()) null else v.sum() / v.size
    fun median(v: List<Double>): Double? {
        if (v.isEmpty()) return null
        val s = v.sorted(); val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }
    /** Sample SD (n-1). */
    fun sd(v: List<Double>): Double? {
        if (v.size < 2) return null
        val m = v.sum() / v.size
        return sqrt(v.sumOf { (it - m).pow(2) } / (v.size - 1))
    }
    fun cv(v: List<Double>): Double? { val m = mean(v); val s = sd(v); return if (m == null || s == null || m == 0.0) null else s / m }

    /** Method-of-moments ex-Gaussian (tau = SD*(skew/2)^(1/3)). Needs n>=30 and positive skew; MLE is more efficient, so treat as descriptive. */
    fun exGaussian(rt: List<Double>): ExGaussian? {
        if (rt.size < 30) return null
        val m = rt.sum() / rt.size
        val s = sd(rt) ?: return null
        if (s == 0.0) return null
        val skew = rt.sumOf { (it - m).pow(3) } / rt.size / s.pow(3)
        if (skew <= 0.0) return null
        val tau = min(s * (skew / 2).pow(1.0 / 3), s * 0.999)
        return ExGaussian(m - tau, sqrt(max(s * s - tau * tau, 0.0)), tau)
    }

    /** Inverse normal CDF (Acklam). No clamping at 0.01/0.99: clamping biases d' when the false-alarm rate is below 1%. */
    fun invNorm(p0: Double): Double {
        val p = p0.coerceIn(1e-10, 1 - 1e-10)
        val a = doubleArrayOf(-39.69683028665376, 220.9460984245205, -275.9285104469687, 138.357751867269, -30.66479806614716, 2.506628277459239)
        val b = doubleArrayOf(-54.47609879822406, 161.5858368580409, -155.6989798598866, 66.80131188771972, -13.28068155288572)
        val c = doubleArrayOf(-0.007784894002430293, -0.3223964580411365, -2.400758277161838, -2.549732539343734, 4.374664141464968, 2.938163982698783)
        val d = doubleArrayOf(0.007784695709041462, 0.3224671290700398, 2.445134137142996, 3.754408661907416)
        val lo = 0.02425
        return when {
            p < lo -> { val q = sqrt(-2 * ln(p)); (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1) }
            p <= 1 - lo -> { val q = p - 0.5; val r = q * q; (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1) }
            else -> { val q = sqrt(-2 * ln(1 - p)); -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1) }
        }
    }

    /** Log-linear corrected d' and criterion c. Returns null if either denominator is 0. Unrounded. */
    fun dPrimeAndC(hits: Int, targets: Int, fa: Int, nonTargets: Int): Pair<Double, Double>? {
        if (targets == 0 || nonTargets == 0) return null
        val zh = invNorm((hits + 0.5) / (targets + 1.0)); val zf = invNorm((fa + 0.5) / (nonTargets + 1.0))
        return Pair(zh - zf, -(zh + zf) / 2)
    }

    /** OLS slope of block rate on block index (vigilance decrement). Null blocks skipped. */
    fun blockSlope(rates: List<Double?>): Double? {
        val p = rates.mapIndexedNotNull { i, r -> r?.let { i.toDouble() to it } }
        if (p.size < 2) return null
        val mx = p.sumOf { it.first } / p.size; val my = p.sumOf { it.second } / p.size
        return p.sumOf { (it.first - mx) * (it.second - my) } / p.sumOf { (it.first - mx).pow(2) }
    }
}

/** Pre-specified staircase: 20-trial window, fixed 0.1 step, range 1..10. lockedLevel != null freezes difficulty (fixed research mode). */
class Staircase(startLevel: Double, private val lockedLevel: Double? = null, private val log: SessionLog? = null) {
    var level: Double = lockedLevel ?: startLevel; private set
    fun update(accuracy: Double, nonTargetErrorRate: Double): Double {
        if (lockedLevel != null) return level
        val next = when {
            accuracy >= 0.85 && nonTargetErrorRate <= 0.15 -> level + 0.1
            accuracy <= 0.60 -> level - 0.1
            else -> level
        }.coerceIn(1.0, 10.0).let { round(it * 10) / 10 }
        if (abs(next - level) > 1e-9) log?.log(EventType.DIFFICULTY, 0, "-", value = next)
        level = next
        return level
    }
}
