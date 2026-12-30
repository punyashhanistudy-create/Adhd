package com.focusdrive.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val createdMs: Long,
    val isResearch: Boolean,
    val payloadJson: String,
    @ColumnInfo(name = "participant_id") val participantId: String? = null,
    @ColumnInfo(name = "consent_confirmed") val consentConfirmed: Int = 0,
    @ColumnInfo(name = "study_arm") val studyArm: String = "practice",
    @ColumnInfo(name = "visit") val visit: String = "practice",
    @ColumnInfo(name = "protocol_version") val protocolVersion: String = "FD-PROTO-0.1-DRAFT",
    @ColumnInfo(name = "game_version") val gameVersion: String = "2.0.0",
    @ColumnInfo(name = "seed") val seed: Long = 0L,
    @ColumnInfo(name = "difficulty_mode") val difficultyMode: String = "adaptive",
    @ColumnInfo(name = "device_model") val deviceModel: String = "",
    @ColumnInfo(name = "android_api_level") val androidApiLevel: Int = 0,
    @ColumnInfo(name = "start_time_utc") val startTimeUtc: String = "",
    @ColumnInfo(name = "display_refresh_rate") val displayRefreshRate: Float = 60f
)

/**
 * Append-only research event table:
 * events(session_id TEXT, t_ns INTEGER, type TEXT, id INTEGER, kind TEXT, rt_ms REAL, value REAL)
 */
@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "row_id") val rowId: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "t_ns") val tNs: Long,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "id") val id: Int,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "rt_ms") val rtMs: Double? = null,
    @ColumnInfo(name = "value") val value: Double? = null
)

/**
 * Audit trail table for export, delete, edit, consent, and session actions:
 * audit_log(ts TEXT, action TEXT, detail TEXT)
 */
@Entity(tableName = "audit_log")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "row_id") val rowId: Long = 0,
    @ColumnInfo(name = "ts") val ts: String,
    @ColumnInfo(name = "action") val action: String,
    @ColumnInfo(name = "detail") val detail: String
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val createdMs: Long,
    val completed: Boolean,
    val payloadJson: String
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val timeOfDay: String,
    val title: String,
    val durationMinutes: Int,
    val completedToday: Boolean
)

@Entity(tableName = "focus_logs")
data class FocusLogEntity(
    @PrimaryKey val id: String,
    val createdMs: Long,
    val payloadJson: String
)

@Entity(tableName = "consents")
data class ConsentEntity(
    @PrimaryKey val id: String,
    val participantId: String,
    val protocolId: String,
    val protocolVersion: String,
    val consentedAtIso: String,
    val allowLocalExport: Boolean,
    val revokedAtIso: String?
)

@Entity(tableName = "wm_summaries")
data class WorkingMemorySummaryEntity(
    @PrimaryKey val id: String,
    val createdMs: Long,
    val payloadJson: String
)
