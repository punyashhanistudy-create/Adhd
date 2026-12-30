package com.focusdrive.app.research

import com.focusdrive.app.game.DataDictionaryEntry

/**
 * Pure-Kotlin session metric extractor operating directly on append-only [TrialEvent] logs.
 * Keeps every measure separate and transparent — never merges metrics into a composite score.
 *
 * Notice on terminology:
 * - Only tap-prompt response latencies (`TAP_RESPONSE`) are labelled reaction time (`tap_rt_ms`).
 * - Time from target lane/window entry to vehicle contact is labelled `interception_latency_ms`.
 */
data class ComputedSessionMetrics(
    val targetHits: Int,
    val targetOmissions: Int,
    val nonTargetContacts: Int,
    val nonTargetAvoids: Int,
    val tapHits: Int,
    val tapOmissions: Int,
    val tapFalseAlarms: Int,
    val tapAvoids: Int,
    val prematureTaps: Int,
    val obstacleCollisions: Int,
    val obstacleAvoids: Int,
    val hitRate: Double?,
    val omissionRate: Double?,
    val commissionRate: Double?,
    val dPrime: Double?,
    val criterionC: Double?,
    val tapRtMeanMs: Double?,
    val tapRtMedianMs: Double?,
    val tapRtSdMs: Double?,
    val tapRtCv: Double?,
    val tapRtCount: Int,
    val exGaussianMu: Double?,
    val exGaussianSigma: Double?,
    val exGaussianTau: Double?,
    val interceptionLatencyMeanMs: Double?,
    val interceptionLatencyMedianMs: Double?,
    val blockHitRates: List<Double?>,
    val vigilanceDecrementSlope: Double?,
    val hitRateWithDistractor: Double?,
    val hitRateWithoutDistractor: Double?,
    val frameDrops: Int,
    val pauses: Int
)

object SessionAnalytics {
    const val PROTOCOL_VERSION = "FD-PROTO-0.1-DRAFT"
    const val NON_CLINICAL_NOTICE = "These are in-game performance measures. They do not diagnose or treat ADHD."

    private const val BLOCK_DURATION_NS = 60_000_000_000L

    fun isTargetKind(kind: String): Boolean = kind == "target" || kind == "tap_go"
    fun isNonTargetKind(kind: String): Boolean = kind == "distractor" || kind == "nogo" || kind == "tap_nogo"

    /**
     * Derives all research measures independently from the monotonic append-only event stream.
     */
    fun compute(events: List<TrialEvent>, totalDurationSec: Int): ComputedSessionMetrics {
        var targetHits = 0
        var targetOmissions = 0
        var nonTargetContacts = 0
        var nonTargetAvoids = 0
        var tapHits = 0
        var tapOmissions = 0
        var tapFalseAlarms = 0
        var tapAvoids = 0
        var prematureTaps = 0
        var obstacleCollisions = 0
        var obstacleAvoids = 0
        var frameDrops = 0
        var pauses = 0

        val tapRts = mutableListOf<Double>()
        val interceptionLatencies = mutableListOf<Double>()

        // Track active distractor intervals [spawnNs, resolvedNs] to compare target hit rate with vs without distractor on screen
        val distractorSpawns = mutableMapOf<Int, Long>()
        val distractorIntervals = mutableListOf<Pair<Long, Long>>()
        var maxTNs = 0L

        for (e in events) {
            if (e.tNs > maxTNs) maxTNs = e.tNs
            when (e.type) {
                EventType.SPAWN -> {
                    if (e.kind == "distractor") distractorSpawns[e.id] = e.tNs
                }
                EventType.CONTACT -> {
                    when (e.kind) {
                        "target" -> {
                            targetHits++
                            e.rtMs?.let { interceptionLatencies.add(it) }
                        }
                        "distractor" -> {
                            nonTargetContacts++
                            distractorSpawns.remove(e.id)?.let { s -> distractorIntervals.add(s to e.tNs) }
                        }
                        "nogo" -> nonTargetContacts++
                        "obstacle" -> obstacleCollisions++
                    }
                }
                EventType.OMISSION -> {
                    if (e.kind == "target") targetOmissions++
                }
                EventType.AVOID -> {
                    when (e.kind) {
                        "distractor" -> {
                            nonTargetAvoids++
                            distractorSpawns.remove(e.id)?.let { s -> distractorIntervals.add(s to e.tNs) }
                        }
                        "nogo" -> nonTargetAvoids++
                        "obstacle" -> obstacleAvoids++
                    }
                }
                EventType.TAP_RESPONSE -> {
                    if (e.kind == "tap_go") {
                        tapHits++
                        e.rtMs?.let { tapRts.add(it) }
                    } else if (e.kind == "tap_nogo") {
                        tapFalseAlarms++
                        nonTargetContacts++
                    }
                }
                EventType.TAP_OMISSION -> tapOmissions++
                EventType.TAP_AVOID -> {
                    tapAvoids++
                    nonTargetAvoids++
                }
                EventType.PREMATURE -> prematureTaps++
                EventType.FRAME_DROP -> frameDrops++
                EventType.PAUSE -> pauses++
                EventType.RESUME, EventType.DIFFICULTY -> Unit
            }
        }
        // Any distractor still un-resolved at end of session stays active until session end
        for ((_, s) in distractorSpawns) {
            distractorIntervals.add(s to maxTNs)
        }

        val totalHits = targetHits + tapHits
        val totalTargets = targetHits + targetOmissions + tapHits + tapOmissions
        val totalNonTargets = nonTargetContacts + nonTargetAvoids

        val hitRate = if (totalTargets > 0) totalHits.toDouble() / totalTargets else null
        val omissionRate = if (totalTargets > 0) (targetOmissions + tapOmissions).toDouble() / totalTargets else null
        val commissionRate = if (totalNonTargets > 0) nonTargetContacts.toDouble() / totalNonTargets else null
        val sdt = ResearchMetrics.dPrimeAndC(totalHits, totalTargets, nonTargetContacts, totalNonTargets)

        val exG = ResearchMetrics.exGaussian(tapRts)

        // Block-wise hit rate per 60 s block & vigilance decrement slope
        val numBlocks = maxOf(1, ((totalDurationSec.coerceAtLeast(1) + 59) / 60))
        val blockHits = IntArray(numBlocks)
        val blockTotals = IntArray(numBlocks)

        var withDistHits = 0
        var withDistTotal = 0
        var noDistHits = 0
        var noDistTotal = 0

        for (e in events) {
            val isTargetHit = (e.type == EventType.CONTACT && e.kind == "target") ||
                (e.type == EventType.TAP_RESPONSE && e.kind == "tap_go")
            val isTargetMiss = e.type == EventType.OMISSION && e.kind == "target" ||
                e.type == EventType.TAP_OMISSION
            if (!isTargetHit && !isTargetMiss) continue

            val blk = (e.tNs / BLOCK_DURATION_NS).toInt().coerceIn(0, numBlocks - 1)
            blockTotals[blk]++
            if (isTargetHit) blockHits[blk]++

            // Compare target outcomes with vs without an active distractor on screen
            val distractorActive = distractorIntervals.any { (startNs, endNs) ->
                e.tNs in startNs..endNs
            }
            if (distractorActive) {
                withDistTotal++
                if (isTargetHit) withDistHits++
            } else {
                noDistTotal++
                if (isTargetHit) noDistHits++
            }
        }

        val blockRates: List<Double?> = (0 until numBlocks).map { i ->
            if (blockTotals[i] > 0) blockHits[i].toDouble() / blockTotals[i] else null
        }
        val slope = ResearchMetrics.blockSlope(blockRates)
        val hrWithDist = if (withDistTotal > 0) withDistHits.toDouble() / withDistTotal else null
        val hrNoDist = if (noDistTotal > 0) noDistHits.toDouble() / noDistTotal else null

        return ComputedSessionMetrics(
            targetHits = targetHits,
            targetOmissions = targetOmissions,
            nonTargetContacts = nonTargetContacts,
            nonTargetAvoids = nonTargetAvoids,
            tapHits = tapHits,
            tapOmissions = tapOmissions,
            tapFalseAlarms = tapFalseAlarms,
            tapAvoids = tapAvoids,
            prematureTaps = prematureTaps,
            obstacleCollisions = obstacleCollisions,
            obstacleAvoids = obstacleAvoids,
            hitRate = hitRate,
            omissionRate = omissionRate,
            commissionRate = commissionRate,
            dPrime = sdt?.first,
            criterionC = sdt?.second,
            tapRtMeanMs = ResearchMetrics.mean(tapRts),
            tapRtMedianMs = ResearchMetrics.median(tapRts),
            tapRtSdMs = ResearchMetrics.sd(tapRts),
            tapRtCv = ResearchMetrics.cv(tapRts),
            tapRtCount = tapRts.size,
            exGaussianMu = exG?.mu,
            exGaussianSigma = exG?.sigma,
            exGaussianTau = exG?.tau,
            interceptionLatencyMeanMs = ResearchMetrics.mean(interceptionLatencies),
            interceptionLatencyMedianMs = ResearchMetrics.median(interceptionLatencies),
            blockHitRates = blockRates,
            vigilanceDecrementSlope = slope,
            hitRateWithDistractor = hrWithDist,
            hitRateWithoutDistractor = hrNoDist,
            frameDrops = frameDrops,
            pauses = pauses
        )
    }

    val DATA_DICTIONARY: List<DataDictionaryEntry> = listOf(
        DataDictionaryEntry("t_ns", "ns (monotonic)", "Raw Event", "Elapsed monotonic nanoseconds from session start (SystemClock.elapsedRealtimeNanos - t0). Never wall-clock."),
        DataDictionaryEntry("type", "enum", "Raw Event", "SPAWN, CONTACT, OMISSION, AVOID, TAP_RESPONSE, TAP_OMISSION, TAP_AVOID, PREMATURE, DIFFICULTY, PAUSE, RESUME, FRAME_DROP."),
        DataDictionaryEntry("rt_ms", "ms (raw Double)", "Raw Event", "Unclamped latency: true reaction time ONLY for TAP_RESPONSE; interception_latency_ms (lane-entry to contact) for target CONTACT."),
        DataDictionaryEntry("interception_latency_ms", "ms (raw Double)", "Navigation / Interception", "Time from target lane/window entry to vehicle contact. Distinct from tap-prompt reaction time."),
        DataDictionaryEntry("hit_rate", "0.0–1.0", "Cognitive", "(targetHits + tapHits) / (targetHits + targetOmissions + tapHits + tapOmissions). Null if denominator is 0."),
        DataDictionaryEntry("omission_rate", "0.0–1.0", "Cognitive", "(targetOmissions + tapOmissions) / totalTargets. Null if denominator is 0."),
        DataDictionaryEntry("commission_rate", "0.0–1.0", "Cognitive", "nonTargetContacts / (nonTargetContacts + nonTargetAvoids). Includes distractor, No-Go, and tap No-Go errors."),
        DataDictionaryEntry("d_prime", "z-diff (unclamped)", "SDT", "Log-linear corrected sensitivity z((H+0.5)/(T+1)) - z((FA+0.5)/(NT+1)) via Acklam invNorm (no 0.01/0.99 clamp)."),
        DataDictionaryEntry("criterion_c", "z-bias (unclamped)", "SDT", "Response bias -0.5 * (z(H_adj) + z(FA_adj)). Negative = liberal, positive = conservative."),
        DataDictionaryEntry("tap_rt_mean_ms", "ms", "Tap RT", "Arithmetic mean of unclamped TAP_RESPONSE (go) reaction times."),
        DataDictionaryEntry("tap_rt_median_ms", "ms", "Tap RT", "Median of unclamped TAP_RESPONSE (go) reaction times."),
        DataDictionaryEntry("tap_rt_sd_ms", "ms", "Tap RT", "Sample standard deviation (n-1) of unclamped TAP_RESPONSE (go) reaction times."),
        DataDictionaryEntry("tap_rt_cv", "ratio", "Tap RT", "Coefficient of variation (sample SD / mean) of TAP_RESPONSE (go) reaction times."),
        DataDictionaryEntry("ex_gaussian_mu/sigma/tau", "ms", "Tap RT (n>=30)", "Method-of-moments ex-Gaussian fit (tau = SD * (skew/2)^(1/3)); descriptive only, computed only when n>=30 and skew>0."),
        DataDictionaryEntry("block_hit_rates", "0.0–1.0 list", "Vigilance", "Hit rate per 60-second block from session start. Null if a block had zero target opportunities."),
        DataDictionaryEntry("vigilance_decrement_slope", "rate/block", "Vigilance", "OLS slope of non-null 60-second block hit rates on block index (ResearchMetrics.blockSlope)."),
        DataDictionaryEntry("hit_rate_with_distractor", "0.0–1.0", "Selective Attention", "Hit rate for targets resolved while at least one distractor entity was active on screen."),
        DataDictionaryEntry("hit_rate_without_distractor", "0.0–1.0", "Selective Attention", "Hit rate for targets resolved when no distractor entity was active on screen."),
        DataDictionaryEntry("premature_taps", "count", "Inhibition", "Count of taps occurring while no tap prompt was active."),
        DataDictionaryEntry("frame_drops", "count", "Telemetry", "Count of rendered frames with raw gap > 25 ms (physics dt clamped separately to 0.05 s)."),
        DataDictionaryEntry("pauses", "count", "Session Flow", "Count of PAUSE events logged during the session."),
        DataDictionaryEntry("seed", "Int64", "Reproducibility", "Single per-session RNG seed used for spawning, lanes, rule switches, sway, and prompt timing."),
        DataDictionaryEntry("focus_points", "points (cosmetic)", "Game Only", "Additive-only cosmetic score for hits and streaks. Never subtracted; excluded from research metrics and Staircase.")
    )
}
