package com.focusdrive.app

import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.FocusSessionLog
import com.focusdrive.app.game.LiveStats
import com.focusdrive.app.game.ResearchManager
import com.focusdrive.app.game.RoutineItem
import com.focusdrive.app.game.SessionConfig
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.SubTask
import com.focusdrive.app.game.TaskItem
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.research.EventType
import com.focusdrive.app.research.SessionAnalytics
import com.focusdrive.app.research.TrialEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchAndAnalyticsTest {

    @Test
    fun participantIdMatchesAnonymousFormat() {
        val id = ResearchManager.generateParticipantId()
        assertTrue(ResearchManager.isValidParticipantId(id))
        assertFalse(ResearchManager.isValidParticipantId("JohnDoe"))
    }

    @Test
    fun protocolVersionAndOptionalSeedParsingWork() {
        assertEquals("FD-PROTO-0.1-DRAFT", ResearchManager.PROTOCOL_VERSION)
        assertEquals("FD-PROTO-0.1-DRAFT", SessionAnalytics.PROTOCOL_VERSION)
        assertEquals(123456L, ResearchManager.parseOptionalSeed(" 123456 "))
        assertNull(ResearchManager.parseOptionalSeed("   "))
        assertNull(ResearchManager.parseOptionalSeed("not-a-number"))
    }

    @Test
    fun consentAndAuditBuildersMatchSchema() {
        val proto = ResearchManager.PROTOCOLS.first { it.fixedDifficultyLevel != null }
        val pid = ResearchManager.generateParticipantId()
        val consent = ResearchManager.createConsentRecord(
            participantId = pid,
            protocolId = proto.id,
            protocolVersion = proto.version,
            allowLocalExport = true,
            nowIso = "2026-12-20T00:00:00Z"
        )
        assertEquals(proto.id, consent.protocolId)
        assertEquals("FD-PROTO-0.1-DRAFT", consent.protocolVersion)
        assertEquals(pid, consent.participantId)

        val audit = ResearchManager.createAuditEvent(
            action = "export",
            detail = "Exported raw events CSV",
            nowIso = "2026-12-20T00:01:00Z"
        )
        assertEquals("2026-12-20T00:01:00Z", audit.ts)
        assertEquals("export", audit.action)
        assertEquals("Exported raw events CSV", audit.detail)
    }

    @Test
    fun everydaySummarySeparatesTasksRoutinesAndFocus() {
        val tasks = listOf(
            TaskItem("t1", "Plan week", subtasks = listOf(SubTask("s1", "A", true), SubTask("s2", "B", false)), completed = false),
            TaskItem("t2", "Send email", completed = true)
        )
        val routines = listOf(
            RoutineItem("r1", "Stretch", "Morning", 5, true),
            RoutineItem("r2", "Review", "Evening", 5, false)
        )
        val logs = listOf(
            FocusSessionLog("f1", "2026-12-20T00:00:00Z", "Study", 25, 20, interruptions = 2, completed = false)
        )
        val summary = Analytics.computeEverydaySummary(tasks, routines, logs)
        assertEquals(2, summary.totalTasks)
        assertEquals(1, summary.completedTasks)
        assertEquals(50, summary.subtaskCompletionPct)
        assertEquals(1, summary.routinesDoneToday)
        assertEquals(20, summary.focusMinutesLogged)
        assertEquals(2, summary.totalInterruptions)
    }

    @Test
    fun rawEventsAndSessionCsvExportExactColumnsWithoutCompositeScores() {
        val events = listOf(
            TrialEvent(tNs = 1_000_000_000L, type = EventType.SPAWN, id = 1, kind = "target"),
            TrialEvent(tNs = 1_540_000_000L, type = EventType.CONTACT, id = 1, kind = "target", rtMs = 540.0),
            TrialEvent(tNs = 2_000_000_000L, type = EventType.TAP_RESPONSE, id = 2, kind = "tap_go", rtMs = 312.5),
            TrialEvent(tNs = 3_000_000_000L, type = EventType.PREMATURE, id = 0, kind = "none")
        )
        val rawCsv = Analytics.rawEventsToCsv(events.map { "s1" to it })
        assertTrue(rawCsv.startsWith("session_id,t_ns,type,id,kind,rt_ms,value\n"))
        assertTrue(rawCsv.contains("1540000000,CONTACT,1,\"target\",540.0,"))
        assertTrue(rawCsv.contains("TAP_RESPONSE"))
        assertTrue(rawCsv.contains("PREMATURE"))

        val record = Analytics.buildSessionRecord(
            stats = LiveStats(focusPoints = 22, bestStreak = 1),
            config = SessionConfig(
                sessionId = "s1",
                durationSec = 60,
                presetLabel = "1 min",
                theme = TrackTheme.OBSIDIAN,
                lanes = 5,
                startingDifficulty = 1.0,
                settings = AppSettings(),
                seed = 777L,
                isResearchSession = true,
                participantId = "FD-P-ABCDEF",
                consentConfirmed = true,
                studyArm = "pilot",
                visit = "baseline",
                protocolId = "fixed_sustained_v1",
                protocolVersion = ResearchManager.PROTOCOL_VERSION,
                fixedDifficultyLevel = 3.0,
                deviceModel = "Test Device",
                androidApiLevel = 35,
                startTimeUtc = "2026-12-20T00:00:00Z",
                displayRefreshRateHz = 60f
            ),
            elapsedSec = 60.0,
            endingDifficulty = 3.0,
            timeline = listOf(AdaptivePoint(10, 3.0, 100, SessionPhase.TRAINING)),
            completedFullDuration = true,
            rawEvents = events
        )
        val sessionsCsv = Analytics.sessionsToCsv(listOf(record))
        assertTrue(sessionsCsv.contains("interception_latency_mean_ms"))
        assertTrue(sessionsCsv.contains("tap_rt_median_ms"))
        assertTrue(sessionsCsv.contains("FD-PROTO-0.1-DRAFT"))
        assertTrue(sessionsCsv.contains("777"))
        assertFalse(sessionsCsv.contains("inGameTier"))
        assertFalse(sessionsCsv.contains("dualTaskBalance"))
        assertFalse(sessionsCsv.contains("adhd"))
    }
}
