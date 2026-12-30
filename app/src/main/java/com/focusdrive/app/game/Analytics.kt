package com.focusdrive.app.game

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class DashboardSummary(
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val streakDays: Int = 0,
    val avgAccuracy: Int = 0,
    val avgTargetDetection: Int = 0,
    val avgFalseAlarmRate: Int = 0,
    val avgReactionTimeMs: Int = 0,
    val avgAttentionScore: Int? = null,
    val totalCollisions: Int = 0,
    val peakDifficulty: Double = 0.0
)

object Analytics {
    fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    /**
     * Computes local self-reference norms from the player's own prior sessions at the same level.
     * Returns null unless at least 2 valid prior sessions exist with non-zero SDs.
     * Never substitutes clinical TOVA norms.
     */
    fun computeSelfReference(
        sessions: List<SessionRecord>,
        level: Int
    ): AttentionScoring.ReferenceNorms? {
        val sameLevel = sessions.filter { it.startingDifficulty.roundToInt() == level }
        val pool = if (sameLevel.size >= 2) sameLevel else return null

        val rtH1Vals = pool.mapNotNull { it.rtH1Mean }
        val dPrimeH2Vals = pool.mapNotNull { it.dPrimeH2 }
        val rtSdVals = pool.mapNotNull { s -> if (s.rtStdDevMs > 0) s.rtStdDevMs.toDouble() else null }

        val rtH1Mean = AttentionScoring.mean(rtH1Vals) ?: return null
        val rtH1Sd = AttentionScoring.sd(rtH1Vals) ?: return null
        val dH2Mean = AttentionScoring.mean(dPrimeH2Vals) ?: return null
        val dH2Sd = AttentionScoring.sd(dPrimeH2Vals) ?: return null
        val sdMean = AttentionScoring.mean(rtSdVals) ?: return null
        val sdSd = AttentionScoring.sd(rtSdVals) ?: return null

        if (rtH1Sd <= 1e-6 || dH2Sd <= 1e-6 || sdSd <= 1e-6) return null
        return AttentionScoring.ReferenceNorms(
            rtH1 = AttentionScoring.RefBand(rtH1Mean, rtH1Sd),
            dPrimeH2 = AttentionScoring.RefBand(dH2Mean, dH2Sd),
            rtSd = AttentionScoring.RefBand(sdMean, sdSd)
        )
    }

    fun computeBaselineScore(sessions: List<SessionRecord>, level: Int): Int? {
        val sameLevel = sessions
            .filter { it.startingDifficulty.roundToInt() == level && it.attentionScore != null }
            .mapNotNull { it.attentionScore }
        if (sameLevel.isEmpty()) {
            val anyScores = sessions.mapNotNull { it.attentionScore }
            return if (anyScores.isEmpty()) null else anyScores.average().roundToInt()
        }
        return sameLevel.average().roundToInt()
    }

    fun buildSessionRecord(
        stats: LiveStats,
        config: SessionConfig,
        elapsedSec: Double,
        endingDifficulty: Double,
        timeline: List<AdaptivePoint>,
        completedFullDuration: Boolean,
        scored: AttentionScoring.ScoredSessionResult? = null
    ): SessionRecord {
        val peak = timeline.maxOfOrNull { it.level }
            ?.let { max(it, max(config.startingDifficulty.toDouble(), endingDifficulty)) }
            ?: max(config.startingDifficulty.toDouble(), endingDifficulty)

        val overall = AdaptiveEngine.computeOverallAccuracyPct(stats)
        val dPrime = scored?.metrics?.dPrime?.let { (it * 100.0).roundToInt() / 100.0 }
            ?: AdaptiveEngine.computeDPrime(stats)
        val recommendedNext = scored?.let {
            AttentionScoring.nextLevel(config.startingDifficulty, it)
        } ?: config.startingDifficulty.coerceIn(1, 10)

        return SessionRecord(
            id = "fd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            dateIso = nowIsoUtc(),
            durationSec = config.durationSec,
            actualElapsedSec = max(1, elapsedSec.roundToInt()),
            presetLabel = config.presetLabel,
            theme = config.theme,
            lanes = config.lanes,
            score = stats.score,
            bestStreak = stats.bestStreak,
            startingDifficulty = (config.startingDifficulty * 10.0).roundToInt() / 10.0,
            endingDifficulty = (endingDifficulty * 10.0).roundToInt() / 10.0,
            peakDifficulty = (peak * 10.0).roundToInt() / 10.0,
            overallAccuracy = overall,
            targetDetectionAccuracy = scored?.metrics?.accuracy?.roundToInt()
                ?: AdaptiveEngine.computeTargetAccuracyPct(stats),
            falseAlarmRate = scored?.metrics?.commissions?.roundToInt()
                ?: AdaptiveEngine.computeFalseAlarmRatePct(stats),
            omissionRate = scored?.metrics?.omissions?.roundToInt()
                ?: AdaptiveEngine.computeOmissionRatePct(stats),
            missedTargets = stats.targetMisses + stats.tapMisses,
            targetHits = stats.targetHits + stats.tapHits,
            distractorFalseAlarms = stats.distractorFalseAlarms + stats.tapFalseAlarms,
            nogoErrors = stats.nogoErrors,
            collisions = stats.collisions,
            obstaclesDodged = stats.obstaclesDodged,
            avgReactionTimeMs = scored?.metrics?.meanRt?.roundToInt()
                ?: AdaptiveEngine.computeMean(stats.reactionTimesMs),
            medianReactionTimeMs = AdaptiveEngine.computeMedian(stats.reactionTimesMs),
            rtStdDevMs = scored?.metrics?.rtSd?.roundToInt()
                ?: AdaptiveEngine.computeStdDev(stats.reactionTimesMs),
            dPrime = dPrime,
            inGameTier = AdaptiveEngine.computeInGameTier(overall, dPrime),
            dualTaskBalance = AdaptiveEngine.computeDualTaskBalancePct(stats),
            ruleSwitches = stats.ruleSwitches,
            tapHits = stats.tapHits,
            tapMisses = stats.tapMisses,
            tapFalseAlarms = stats.tapFalseAlarms,
            difficultyTimeline = timeline,
            completedFullDuration = completedFullDuration,
            attentionScore = scored?.score,
            omissionsPct = scored?.metrics?.omissions,
            commissionsPct = scored?.metrics?.commissions,
            compositeZ = scored?.compositeZ,
            progressLabel = scored?.progress ?: "Not enough data",
            recommendedNextLevel = recommendedNext,
            trialCount = scored?.totalTrials ?: 0,
            rtH1Mean = scored?.rtH1Mean,
            dPrimeH2 = scored?.dPrimeH2
        )
    }

    fun computeDashboardSummary(sessions: List<SessionRecord>): DashboardSummary {
        if (sessions.isEmpty()) return DashboardSummary()
        val totalSec = sessions.sumOf { it.actualElapsedSec }
        val validRts = sessions.map { it.avgReactionTimeMs }.filter { it > 0 }
        val validAttention = sessions.mapNotNull { it.attentionScore }
        return DashboardSummary(
            totalSessions = sessions.size,
            totalMinutes = max(1, (totalSec / 60.0).roundToInt()),
            streakDays = computeStreakDays(sessions),
            avgAccuracy = AdaptiveEngine.computeMean(sessions.map { it.overallAccuracy }),
            avgTargetDetection = AdaptiveEngine.computeMean(sessions.map { it.targetDetectionAccuracy }),
            avgFalseAlarmRate = AdaptiveEngine.computeMean(sessions.map { it.falseAlarmRate }),
            avgReactionTimeMs = AdaptiveEngine.computeMean(validRts),
            avgAttentionScore = if (validAttention.isNotEmpty()) validAttention.average().roundToInt() else null,
            totalCollisions = sessions.sumOf { it.collisions },
            peakDifficulty = sessions.maxOf { it.peakDifficulty }
        )
    }

    private fun computeStreakDays(sessions: List<SessionRecord>): Int {
        val uniqueDays = sessions.mapNotNull { record ->
            runCatching {
                Instant.parse(record.dateIso).atZone(ZoneOffset.UTC).toLocalDate()
            }.getOrNull()
        }.toSet()
        if (uniqueDays.isEmpty()) return 0

        val today = LocalDate.now(ZoneOffset.UTC)
        var cursor = when {
            today in uniqueDays -> today
            today.minusDays(1) in uniqueDays -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in uniqueDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun formatDuration(seconds: Float): String = formatDuration(seconds.toInt())

    fun formatDuration(seconds: Int): String {
        val clamped = max(0, seconds)
        return String.format(Locale.US, "%d:%02d", clamped / 60, clamped % 60)
    }

    fun formatShortDate(dateIso: String): String {
        return runCatching {
            val d = Instant.parse(dateIso).atZone(ZoneOffset.UTC).toLocalDate()
            String.format(Locale.US, "%02d/%02d", d.monthValue, d.dayOfMonth)
        }.getOrDefault(dateIso.take(10))
    }

    fun sessionsToCsv(sessions: List<SessionRecord>): String {
        val header = listOf(
            "Date", "Preset", "ElapsedSec", "GameScore", "AttentionScore",
            "Progress", "RecommendedNextLevel", "OverallAccuracyPct",
            "TargetDetectionPct", "OmissionRatePct", "CommissionRatePct",
            "MissedTargets", "AvgReactionTimeMs", "RT_SD_ms", "dPrime",
            "CompositeZ_SelfRef", "InGameBand", "Collisions", "NoGoErrors",
            "StartingLevel", "EndingDifficulty", "PeakDifficulty", "DualTaskBalancePct"
        ).joinToString(",")
        val rows = sessions.joinToString("\n") { s ->
            listOf(
                s.dateIso,
                "\"${s.presetLabel}\"",
                s.actualElapsedSec,
                s.score,
                s.attentionScore ?: "",
                "\"${s.progressLabel}\"",
                s.recommendedNextLevel,
                s.overallAccuracy,
                s.targetDetectionAccuracy,
                s.omissionRate,
                s.falseAlarmRate,
                s.missedTargets,
                s.avgReactionTimeMs,
                s.rtStdDevMs,
                s.dPrime,
                s.compositeZ?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                "\"${s.inGameTier}\"",
                s.collisions,
                s.nogoErrors,
                s.startingDifficulty,
                s.endingDifficulty,
                s.peakDifficulty,
                s.dualTaskBalance
            ).joinToString(",")
        }
        return "$header\n$rows"
    }
}
