# PROMPT FOR GEMINI (paste everything below this line)

You are a senior Android (Kotlin/Compose/OpenGL ES) engineer and clinical-research software engineer. Work on the existing FocusDriveAndroid project. DO NOT remove existing gameplay, 3D graphics, tilt controls, screens or offline behaviour. Do not copy any proprietary code from EndeavorRx/EndeavorOTC.

## Honesty rules (mandatory)
- You cannot compile or run Android here. NEVER write that the project was built, that tests passed, or that anything was tested on an emulator. In your final report write "NOT COMPILED, NOT RUN" unless a tool actually executed it.
- Never describe any metric as diagnosing, grading, treating or screening ADHD. Never merge research metrics into one "ADHD score".

## Step 1 - add these two files exactly (full code is at the end of this prompt)
- app/src/main/java/com/focusdrive/app/research/ResearchCore.kt
- app/src/test/java/com/focusdrive/app/research/ResearchCoreTest.kt

## Step 2 - wire the research layer into the game
1. FocusDriveRenderer.kt: create a `SessionLog(SystemClock::elapsedRealtimeNanos)` per session. Replace every `System.currentTimeMillis()` used for reaction time or event timing with the monotonic log clock.
2. Log events: SPAWN when an entity spawns; CONTACT (hit of target OR collision with distractor/no-go/obstacle), OMISSION (target left unhit), AVOID (non-target left unhit) in `resolveEntity`; TAP_RESPONSE / TAP_OMISSION / TAP_AVOID for tap prompts; PREMATURE when a tap occurs with no active prompt; PAUSE/RESUME; FRAME_DROP when raw frame time > 25 ms (keep the 0.05 s clamp for physics but log the raw gap).
3. Remove the RT clamps (`coerceIn(120,3500)` and `max(80,...)`). Store raw values. Do not discard anything.
4. Naming: only tap-prompt response time is a true reaction time. Time from lane-entry to contact must be labelled `interception_latency_ms` everywhere (UI, CSV, JSON, docs).
5. Randomness: replace every `kotlin.random.Random` use in game logic (spawning, lanes, rule switches, sway) with ONE `seededRandom(seed)` per session. Store the seed in session metadata. Visual-only particles/shake may stay unseeded.
6. Adaptive difficulty: replace `AdaptiveEngine.evaluateAdaptiveDifficulty` usage with `Staircase` (20-resolved-trial windows, 0.1 step). Add Research Mode "Fixed difficulty" (`lockedLevel`) that disables adaptation. Remove the `coerceIn(1.0, 3.0)` clamp on starting difficulty when a locked level is chosen (allow 1.0-10.0). Every difficulty change must be logged as a DIFFICULTY event.
7. Delete `AdaptiveEngine.inverseNormalCDF` clamping bug by making `computeDPrime` call `ResearchMetrics.dPrimeAndC` (no 0.01/0.99 clamp). Change `computeStdDev` to sample SD (n-1).

## Step 3 - data and privacy
1. SQLite: DB_VERSION 2. `onUpgrade` must NEVER drop data: use CREATE TABLE IF NOT EXISTS / ALTER TABLE. Add table `events(session_id TEXT, t_ns INTEGER, type TEXT, id INTEGER, kind TEXT, rt_ms REAL, value REAL)` and store session metadata: participant_id (nullable), consent_confirmed, study_arm, visit (baseline/followup), protocol_version "FD-PROTO-0.1-DRAFT", game_version, seed, difficulty_mode, device model, Android API level, start time UTC, display refresh rate.
2. Manifest: `android:allowBackup="false"` and `android:dataExtractionRules` excluding the database and prefs.
3. New "Research Mode" screen (behind Settings): anonymous participant ID, checkbox "Study team confirms valid consent/assent and ethics approval", study arm, visit, fixed-difficulty selector, optional seed. Research sessions cannot start unless the checkbox is ticked. Practice mode stays available with no ID.
4. Export: write CSV and JSON to a file and share with FileProvider (do NOT use Intent.EXTRA_TEXT; it fails for large data). Include raw events and computed metrics. Include a `data_dictionary` section/file listing every field and formula.
5. Add an audit table `audit_log(ts, action, detail)` for export, delete and edit actions.

## Step 4 - metrics shown and exported (separately, never combined)
Hit rate, omission rate, commission rate (non-target contacts / resolved non-targets), d-prime and criterion c (log-linear), median/mean/sample-SD/CV of tap-prompt RT, ex-Gaussian mu/sigma/tau (only if n>=30), block-wise hit rate and decrement slope per 60 s block, hit rate with vs without a distractor on screen, frame drops, pauses. Remove the composite "inGameTier" and "dualTaskBalance" from the UI and exports (or keep them only in a clearly labelled "experimental, not validated" section). Show a plain message: "These are in-game performance measures. They do not diagnose or treat ADHD."

## Step 5 - score design (ADHD-friendly, original)
"Focus Points": award points for correct hits and streaks only; NEVER subtract points for errors; show progress against the player's own personal best and last session; immediate, calm feedback; recommended session length 5-10 min with a gentle break prompt; no flashing or strobing; respect the system "reduce motion" setting. Points are cosmetic and must not feed the research metrics or the staircase.

## Step 6 - build hygiene
Add `gradlew`, `gradlew.bat` (the wrapper JAR cannot be generated by you; tell me to run `gradle wrapper --gradle-version 8.9` locally). Add unit tests for every new pure function. Keep minSdk 26.

## Final report format
List files changed, then three sections: "Implemented", "Not implemented / uncertain", "Needs a real build" (including the exact command `./gradlew test` and `./gradlew assembleDebug`). Do not claim success you did not verify.

---
## FILE 1: ResearchCore.kt
```kotlin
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
```

## FILE 2: ResearchCoreTest.kt
```kotlin
package com.focusdrive.app.research

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

class ResearchCoreTest {
    private val rt = listOf(400.0, 450.0, 500.0, 550.0, 1200.0)

    @Test fun rtDescriptives() {
        assertEquals(620.0, ResearchMetrics.mean(rt)!!, 1e-9)
        assertEquals(500.0, ResearchMetrics.median(rt)!!, 1e-9)
        assertEquals(329.0136775, ResearchMetrics.sd(rt)!!, 1e-6)   // sample SD (n-1)
        assertEquals(0.5306672, ResearchMetrics.cv(rt)!!, 1e-6)
        assertNull(ResearchMetrics.sd(listOf(1.0)))
    }

    @Test fun dPrimeIsNotClampedAtOnePercent() {
        val (d, c) = ResearchMetrics.dPrimeAndC(18, 20, 0, 100)!!
        assertEquals(3.759029, d, 1e-4)   // a 0.01 clamp would give 3.506
        assertEquals(0.699754, c, 1e-4)
        assertNull(ResearchMetrics.dPrimeAndC(1, 0, 0, 10))
    }

    @Test fun exGaussianRecoversKnownParameters() {
        val g = java.util.Random(1)
        val xs = List(20000) { 400.0 + 40.0 * g.nextGaussian() - 150.0 * ln(1.0 - g.nextDouble()) }
        val e = ResearchMetrics.exGaussian(xs)
        assertNotNull(e)
        assertEquals(150.0, e!!.tau, 25.0); assertEquals(400.0, e.mu, 25.0); assertEquals(40.0, e.sigma, 20.0)
        assertNull(ResearchMetrics.exGaussian(xs.take(10)))
    }

    @Test fun vigilanceDecrementSlope() {
        assertEquals(-0.5, ResearchMetrics.blockSlope(listOf(1.0, 0.5, 0.0))!!, 1e-9)
        assertNull(ResearchMetrics.blockSlope(listOf(0.9, null)))
    }

    @Test fun staircaseRulesAndLock() {
        val s = Staircase(2.0)
        assertEquals(2.1, s.update(0.9, 0.05), 1e-9)
        assertEquals(2.1, s.update(0.95, 0.40), 1e-9)   // guessing/sweeping does not raise difficulty
        assertEquals(2.0, s.update(0.5, 0.5), 1e-9)
        assertEquals(1.0, Staircase(1.0).update(0.1, 0.9), 1e-9)
        assertEquals(10.0, Staircase(10.0).update(1.0, 0.0), 1e-9)
        assertEquals(3.0, Staircase(3.0, lockedLevel = 3.0).update(1.0, 0.0), 1e-9)
    }

    @Test fun logIsMonotonicAndSeedReproducible() {
        var t = 0L
        val log = SessionLog { t += 1_000_000; t }
        log.log(EventType.SPAWN, 1, "target"); log.log(EventType.CONTACT, 1, "target", rtMs = 5.0)
        assertTrue(log.events[1].tNs > log.events[0].tNs)
        val a = seededRandom(42); val b = seededRandom(42)
        repeat(100) { assertEquals(a.nextDouble(), b.nextDouble(), 0.0) }
    }
}
```
