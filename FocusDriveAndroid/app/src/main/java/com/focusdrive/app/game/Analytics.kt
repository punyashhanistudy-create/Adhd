package com.focusdrive.app.game

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class DashboardSummary(
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val avgAccuracy: Int = 0,
    val avgTargetDetection: Int = 0,
    val avgFalseAlarmRate: Int = 0,
    val avgReactionTimeMs: Int = 0,
    val totalCollisions: Int = 0,
    val peakDifficulty: Double = 0.0
)

object Analytics {
    fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun buildSessionRecord(
        stats: LiveStats,
        config: SessionConfig,
        elapsedSec: Double,
        endingDifficulty: Double,
        timeline: List<AdaptivePoint>,
        completedFullDuration: Boolean
    ): SessionRecord {
        val peak = timeline.maxOfOrNull { it.level }
            ?.let { max(it, max(config.startingDifficulty.toDouble(), endingDifficulty)) }
            ?: max(config.startingDifficulty.toDouble(), endingDifficulty)

        val overall = AdaptiveEngine.computeOverallAccuracyPct(stats)
        val dPrime = AdaptiveEngine.computeDPrime(stats)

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
            targetDetectionAccuracy = AdaptiveEngine.computeTargetAccuracyPct(stats),
            falseAlarmRate = AdaptiveEngine.computeFalseAlarmRatePct(stats),
            omissionRate = AdaptiveEngine.computeOmissionRatePct(stats),
            missedTargets = stats.targetMisses + stats.tapMisses,
            targetHits = stats.targetHits + stats.tapHits,
            distractorFalseAlarms = stats.distractorFalseAlarms + stats.tapFalseAlarms,
            nogoErrors = stats.nogoErrors,
            collisions = stats.collisions,
            obstaclesDodged = stats.obstaclesDodged,
            avgReactionTimeMs = AdaptiveEngine.computeMean(stats.reactionTimesMs),
            medianReactionTimeMs = AdaptiveEngine.computeMedian(stats.reactionTimesMs),
            rtStdDevMs = AdaptiveEngine.computeStdDev(stats.reactionTimesMs),
            dPrime = dPrime,
            inGameTier = AdaptiveEngine.computeInGameTier(overall, dPrime),
            dualTaskBalance = AdaptiveEngine.computeDualTaskBalancePct(stats),
            ruleSwitches = stats.ruleSwitches,
            tapHits = stats.tapHits,
            tapMisses = stats.tapMisses,
            tapFalseAlarms = stats.tapFalseAlarms,
            difficultyTimeline = timeline,
            completedFullDuration = completedFullDuration
        )
    }

    fun computeDashboardSummary(sessions: List<SessionRecord>): DashboardSummary {
        if (sessions.isEmpty()) return DashboardSummary()
        val totalSec = sessions.sumOf { it.actualElapsedSec }
        val validRts = sessions.map { it.avgReactionTimeMs }.filter { it > 0 }
        return DashboardSummary(
            totalSessions = sessions.size,
            totalMinutes = max(1, (totalSec / 60.0).roundToInt()),
            avgAccuracy = AdaptiveEngine.computeMean(sessions.map { it.overallAccuracy }),
            avgTargetDetection = AdaptiveEngine.computeMean(sessions.map { it.targetDetectionAccuracy }),
            avgFalseAlarmRate = AdaptiveEngine.computeMean(sessions.map { it.falseAlarmRate }),
            avgReactionTimeMs = AdaptiveEngine.computeMean(validRts),
            totalCollisions = sessions.sumOf { it.collisions },
            peakDifficulty = sessions.maxOf { it.peakDifficulty }
        )
    }

    fun formatDuration(seconds: Float): String = formatDuration(seconds.toInt())

    fun formatDuration(seconds: Int): String {
        val clamped = max(0, seconds)
        return String.format(Locale.US, "%d:%02d", clamped / 60, clamped % 60)
    }

    fun sessionsToCsv(sessions: List<SessionRecord>): String {
        val header = listOf(
            "Date", "Preset", "ElapsedSec", "Score", "OverallAccuracyPct",
            "TargetDetectionPct", "FalseAlarmRatePct", "OmissionRatePct",
            "MissedTargets", "AvgReactionTimeMs", "RT_SD_ms", "dPrime",
            "InGameBand", "Collisions", "NoGoErrors", "EndingDifficulty",
            "PeakDifficulty", "DualTaskBalancePct"
        ).joinToString(",")
        val rows = sessions.joinToString("\n") { s ->
            listOf(
                s.dateIso,
                "\"${s.presetLabel}\"",
                s.actualElapsedSec,
                s.score,
                s.overallAccuracy,
                s.targetDetectionAccuracy,
                s.falseAlarmRate,
                s.omissionRate,
                s.missedTargets,
                s.avgReactionTimeMs,
                s.rtStdDevMs,
                s.dPrime,
                "\"${s.inGameTier}\"",
                s.collisions,
                s.nogoErrors,
                s.endingDifficulty,
                s.peakDifficulty,
                s.dualTaskBalance
            ).joinToString(",")
        }
        return "$header\n$rows"
    }
}
