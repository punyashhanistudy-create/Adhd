package com.focusdrive.app.game

import com.focusdrive.app.research.SessionAnalytics
import com.focusdrive.app.research.TrialEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Separate summary stats for Progress view. Never merges cognitive metrics into one composite score.
 */
data class DashboardSummary(
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val avgHitRate: Double? = null,
    val avgOmissionRate: Double? = null,
    val avgCommissionRate: Double? = null,
    val avgDPrime: Double? = null,
    val avgTapRtMedianMs: Double? = null,
    val totalFrameDrops: Int = 0,
    val totalPauses: Int = 0,
    val totalCollisions: Int = 0,
    val peakDifficulty: Double = 0.0
)

object Analytics {
    val DATA_DICTIONARY: List<DataDictionaryEntry> = SessionAnalytics.DATA_DICTIONARY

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
        completedFullDuration: Boolean,
        rawEvents: List<TrialEvent>
    ): SessionRecord {
        val computed = SessionAnalytics.compute(rawEvents, max(1, elapsedSec.roundToInt()))
        val peak = timeline.maxOfOrNull { it.level }
            ?.let { max(it, max(config.startingDifficulty, endingDifficulty)) }
            ?: max(config.startingDifficulty, endingDifficulty)

        return SessionRecord(
            id = config.sessionId.ifBlank {
                "fd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            },
            dateIso = nowIsoUtc(),
            durationSec = config.durationSec,
            actualElapsedSec = max(1, elapsedSec.roundToInt()),
            presetLabel = config.presetLabel,
            theme = config.theme,
            lanes = config.lanes,
            focusPoints = stats.focusPoints,
            bestStreak = stats.bestStreak,
            startingDifficulty = config.startingDifficulty,
            endingDifficulty = endingDifficulty,
            peakDifficulty = peak,
            targetHits = computed.targetHits,
            targetOmissions = computed.targetOmissions,
            nonTargetContacts = computed.nonTargetContacts,
            nonTargetAvoids = computed.nonTargetAvoids,
            collisions = computed.obstacleCollisions,
            obstaclesDodged = computed.obstacleAvoids,
            tapHits = computed.tapHits,
            tapOmissions = computed.tapOmissions,
            tapFalseAlarms = computed.tapFalseAlarms,
            tapAvoids = computed.tapAvoids,
            prematureTaps = computed.prematureTaps,
            wmHits = stats.wmHits,
            wmMisses = stats.wmMisses,
            wmFalseAlarms = stats.wmFalseAlarms,
            wmCorrectRejects = stats.wmCorrectRejects,
            ruleSwitches = stats.ruleSwitches,
            pauseCount = computed.pauses,
            frameDrops = computed.frameDrops,
            hitRate = computed.hitRate,
            omissionRate = computed.omissionRate,
            commissionRate = computed.commissionRate,
            dPrime = computed.dPrime,
            criterionC = computed.criterionC,
            tapRtMeanMs = computed.tapRtMeanMs,
            tapRtMedianMs = computed.tapRtMedianMs,
            tapRtSdMs = computed.tapRtSdMs,
            tapRtCv = computed.tapRtCv,
            tapRtCount = computed.tapRtCount,
            exGaussianMu = computed.exGaussianMu,
            exGaussianSigma = computed.exGaussianSigma,
            exGaussianTau = computed.exGaussianTau,
            interceptionLatencyMeanMs = computed.interceptionLatencyMeanMs,
            interceptionLatencyMedianMs = computed.interceptionLatencyMedianMs,
            blockHitRates = computed.blockHitRates,
            vigilanceDecrementSlope = computed.vigilanceDecrementSlope,
            hitRateWithDistractor = computed.hitRateWithDistractor,
            hitRateWithoutDistractor = computed.hitRateWithoutDistractor,
            difficultyTimeline = timeline,
            completedFullDuration = completedFullDuration,
            isResearchSession = config.isResearchSession,
            participantId = config.participantId,
            consentConfirmed = config.consentConfirmed,
            studyArm = config.studyArm,
            visit = config.visit,
            protocolId = config.protocolId,
            protocolVersion = config.protocolVersion,
            gameVersion = "2.0.0",
            seed = config.seed,
            difficultyMode = if (config.fixedDifficultyLevel != null) "fixed" else "adaptive",
            lockedDifficultyLevel = config.fixedDifficultyLevel,
            deviceModel = config.deviceModel,
            androidApiLevel = config.androidApiLevel,
            startTimeUtc = config.startTimeUtc.ifBlank { nowIsoUtc() },
            displayRefreshRateHz = config.displayRefreshRateHz
        )
    }

    fun computeDashboardSummary(sessions: List<SessionRecord>): DashboardSummary {
        if (sessions.isEmpty()) return DashboardSummary()
        val totalSec = sessions.sumOf { it.actualElapsedSec }
        return DashboardSummary(
            totalSessions = sessions.size,
            totalMinutes = max(1, (totalSec / 60.0).roundToInt()),
            avgHitRate = sessions.mapNotNull { it.hitRate }.takeIf { it.isNotEmpty() }?.average(),
            avgOmissionRate = sessions.mapNotNull { it.omissionRate }.takeIf { it.isNotEmpty() }?.average(),
            avgCommissionRate = sessions.mapNotNull { it.commissionRate }.takeIf { it.isNotEmpty() }?.average(),
            avgDPrime = sessions.mapNotNull { it.dPrime }.takeIf { it.isNotEmpty() }?.average(),
            avgTapRtMedianMs = sessions.mapNotNull { it.tapRtMedianMs }.takeIf { it.isNotEmpty() }?.average(),
            totalFrameDrops = sessions.sumOf { it.frameDrops },
            totalPauses = sessions.sumOf { it.pauseCount },
            totalCollisions = sessions.sumOf { it.collisions },
            peakDifficulty = sessions.maxOf { it.peakDifficulty }
        )
    }

    fun computeEverydaySummary(
        tasks: List<TaskItem>,
        routines: List<RoutineItem>,
        focusLogs: List<FocusSessionLog>
    ): EverydaySummary {
        val allSubtasks = tasks.flatMap { it.subtasks }
        val subPct = if (allSubtasks.isEmpty()) {
            0
        } else {
            ((allSubtasks.count { it.done }.toDouble() / allSubtasks.size) * 100.0).roundToInt()
        }
        return EverydaySummary(
            totalTasks = tasks.size,
            completedTasks = tasks.count { it.completed },
            subtaskCompletionPct = subPct,
            routinesDoneToday = routines.count { it.completedToday },
            totalRoutines = routines.size,
            focusMinutesLogged = focusLogs.sumOf { it.elapsedMinutes },
            focusSessionsCompleted = focusLogs.count { it.completed },
            totalInterruptions = focusLogs.sumOf { it.interruptions }
        )
    }

    fun formatDuration(seconds: Float): String = formatDuration(seconds.toInt())

    fun formatDuration(seconds: Int): String {
        val clamped = max(0, seconds)
        return String.format(Locale.US, "%d:%02d", clamped / 60, clamped % 60)
    }

    fun formatPct(rate: Double?): String =
        if (rate == null) "—" else "${(rate * 100.0).roundToInt()}%"

    fun formatNum(value: Double?, decimals: Int = 2): String =
        if (value == null) "—" else String.format(Locale.US, "%.${decimals}f", value)

    /**
     * Separate session summary CSV — NO composite inGameTier or dualTaskBalance.
     * Clearly distinguishes tap_rt_* (true reaction time) from interception_latency_ms.
     */
    fun sessionsToCsv(sessions: List<SessionRecord>): String {
        val header = listOf(
            "session_id", "start_time_utc", "participant_id", "consent_confirmed", "study_arm",
            "visit", "protocol_version", "game_version", "seed", "difficulty_mode",
            "locked_difficulty", "device_model", "android_api_level", "display_refresh_rate_hz",
            "elapsed_sec", "starting_difficulty", "ending_difficulty", "peak_difficulty",
            "hit_rate", "omission_rate", "commission_rate", "d_prime", "criterion_c",
            "tap_rt_n", "tap_rt_mean_ms", "tap_rt_median_ms", "tap_rt_sd_ms", "tap_rt_cv",
            "ex_gaussian_mu", "ex_gaussian_sigma", "ex_gaussian_tau",
            "interception_latency_mean_ms", "interception_latency_median_ms",
            "block_hit_rates", "vigilance_decrement_slope",
            "hit_rate_with_distractor", "hit_rate_without_distractor",
            "premature_taps", "frame_drops", "pauses", "collisions", "focus_points_cosmetic"
        ).joinToString(",")

        val rows = sessions.joinToString("\n") { s ->
            val blockStr = s.blockHitRates.joinToString(";") { it?.let { v -> "%.4f".format(Locale.US, v) } ?: "" }
            listOf(
                csvEscape(s.id),
                csvEscape(s.startTimeUtc),
                csvEscape(s.participantId ?: ""),
                s.consentConfirmed,
                csvEscape(s.studyArm),
                csvEscape(s.visit),
                csvEscape(s.protocolVersion),
                csvEscape(s.gameVersion),
                s.seed,
                csvEscape(s.difficultyMode),
                s.lockedDifficultyLevel ?: "",
                csvEscape(s.deviceModel),
                s.androidApiLevel,
                s.displayRefreshRateHz,
                s.actualElapsedSec,
                s.startingDifficulty,
                s.endingDifficulty,
                s.peakDifficulty,
                s.hitRate ?: "",
                s.omissionRate ?: "",
                s.commissionRate ?: "",
                s.dPrime ?: "",
                s.criterionC ?: "",
                s.tapRtCount,
                s.tapRtMeanMs ?: "",
                s.tapRtMedianMs ?: "",
                s.tapRtSdMs ?: "",
                s.tapRtCv ?: "",
                s.exGaussianMu ?: "",
                s.exGaussianSigma ?: "",
                s.exGaussianTau ?: "",
                s.interceptionLatencyMeanMs ?: "",
                s.interceptionLatencyMedianMs ?: "",
                csvEscape(blockStr),
                s.vigilanceDecrementSlope ?: "",
                s.hitRateWithDistractor ?: "",
                s.hitRateWithoutDistractor ?: "",
                s.prematureTaps,
                s.frameDrops,
                s.pauseCount,
                s.collisions,
                s.focusPoints
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    /** Raw append-only event stream CSV matching SQLite table schema `events(session_id, t_ns, type, id, kind, rt_ms, value)`. */
    fun rawEventsToCsv(events: List<Pair<String, TrialEvent>>): String {
        val header = "session_id,t_ns,type,id,kind,rt_ms,value"
        val rows = events.joinToString("\n") { (sessionId, e) ->
            listOf(
                csvEscape(sessionId),
                e.tNs,
                e.type.name,
                e.id,
                csvEscape(e.kind),
                e.rtMs ?: "",
                e.value ?: ""
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
