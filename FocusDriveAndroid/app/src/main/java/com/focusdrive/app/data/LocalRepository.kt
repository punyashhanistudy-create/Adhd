package com.focusdrive.app.data

import android.content.Context
import com.focusdrive.app.data.db.AuditLogEntity
import com.focusdrive.app.data.db.ConsentEntity
import com.focusdrive.app.data.db.EventEntity
import com.focusdrive.app.data.db.FocusDriveDatabase
import com.focusdrive.app.data.db.FocusLogEntity
import com.focusdrive.app.data.db.RoutineEntity
import com.focusdrive.app.data.db.SessionEntity
import com.focusdrive.app.data.db.TaskEntity
import com.focusdrive.app.data.db.WorkingMemorySummaryEntity
import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.AuditEvent
import com.focusdrive.app.game.ConsentRecord
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.FocusSessionLog
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.PersonalisationSettings
import com.focusdrive.app.game.ResearchManager
import com.focusdrive.app.game.RoutineItem
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.SubTask
import com.focusdrive.app.game.TaskItem
import com.focusdrive.app.game.TaskPriority
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import com.focusdrive.app.game.WorkingMemorySummary
import com.focusdrive.app.research.EventType
import com.focusdrive.app.research.TrialEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-first repository backed by Room DB_VERSION 2 (non-destructive migration)
 * and SharedPreferences (settings, profile, optional anonymous participant ID).
 */
class LocalRepository(context: Context) {
    private val db = FocusDriveDatabase.getInstance(context)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sessions = MutableStateFlow<List<SessionRecord>>(emptyList())
    val sessions: StateFlow<List<SessionRecord>> = _sessions.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _routines = MutableStateFlow<List<RoutineItem>>(emptyList())
    val routines: StateFlow<List<RoutineItem>> = _routines.asStateFlow()

    private val _focusLogs = MutableStateFlow<List<FocusSessionLog>>(emptyList())
    val focusLogs: StateFlow<List<FocusSessionLog>> = _focusLogs.asStateFlow()

    private val _consents = MutableStateFlow<List<ConsentRecord>>(emptyList())
    val consents: StateFlow<List<ConsentRecord>> = _consents.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditEvent>>(emptyList())
    val auditLogs: StateFlow<List<AuditEvent>> = _auditLogs.asStateFlow()

    private val _wmSummaries = MutableStateFlow<List<WorkingMemorySummary>>(emptyList())
    val wmSummaries: StateFlow<List<WorkingMemorySummary>> = _wmSummaries.asStateFlow()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _participantId = MutableStateFlow(loadOrCreateParticipantId())
    val participantId: StateFlow<String> = _participantId.asStateFlow()

    init {
        scope.launch {
            seedDefaultRoutines()
            db.sessionDao().observeAll().collect { rows ->
                _sessions.value = rows.mapNotNull { runCatching { sessionFromJson(JSONObject(it.payloadJson)) }.getOrNull() }
            }
        }
        scope.launch {
            db.taskDao().observeAll().collect { rows ->
                _tasks.value = rows.mapNotNull { runCatching { taskFromJson(JSONObject(it.payloadJson)) }.getOrNull() }
            }
        }
        scope.launch {
            db.routineDao().observeAll().collect { rows ->
                _routines.value = rows.map {
                    RoutineItem(
                        id = it.id,
                        title = it.title,
                        timeOfDay = it.timeOfDay,
                        durationMinutes = it.durationMinutes,
                        completedToday = it.completedToday
                    )
                }
            }
        }
        scope.launch {
            db.focusLogDao().observeAll().collect { rows ->
                _focusLogs.value = rows.mapNotNull { runCatching { focusLogFromJson(JSONObject(it.payloadJson)) }.getOrNull() }
            }
        }
        scope.launch {
            db.consentDao().observeAll().collect { rows ->
                _consents.value = rows.map {
                    ConsentRecord(
                        id = it.id,
                        participantId = it.participantId,
                        protocolId = it.protocolId,
                        protocolVersion = it.protocolVersion,
                        consentedAtIso = it.consentedAtIso,
                        allowLocalExport = it.allowLocalExport,
                        revokedAtIso = it.revokedAtIso
                    )
                }
            }
        }
        scope.launch {
            db.auditLogDao().observeAll().collect { rows ->
                _auditLogs.value = rows.map { AuditEvent(ts = it.ts, action = it.action, detail = it.detail) }
            }
        }
        scope.launch {
            db.workingMemoryDao().observeAll().collect { rows ->
                _wmSummaries.value = rows.mapNotNull { runCatching { wmFromJson(JSONObject(it.payloadJson)) }.getOrNull() }
            }
        }
    }

    private suspend fun seedDefaultRoutines() {
        val defaults = listOf(
            RoutineEntity("rtn_morning_plan", "Morning", "Pick top 1–2 priorities for today", 5, false),
            RoutineEntity("rtn_midday_reset", "Midday", "Short stretch & posture reset", 5, false),
            RoutineEntity("rtn_evening_wrap", "Evening", "Close open loops & note tomorrow's first step", 10, false)
        )
        db.routineDao().insertDefaults(defaults)
    }

    fun saveSession(record: SessionRecord, events: List<TrialEvent> = emptyList()) {
        scope.launch {
            db.sessionDao().upsert(
                SessionEntity(
                    id = record.id,
                    createdMs = System.currentTimeMillis(),
                    isResearch = record.isResearchSession,
                    payloadJson = sessionToJson(record).toString(),
                    participantId = record.participantId,
                    consentConfirmed = if (record.consentConfirmed) 1 else 0,
                    studyArm = record.studyArm,
                    visit = record.visit,
                    protocolVersion = record.protocolVersion,
                    gameVersion = record.gameVersion,
                    seed = record.seed,
                    difficultyMode = record.difficultyMode,
                    deviceModel = record.deviceModel,
                    androidApiLevel = record.androidApiLevel,
                    startTimeUtc = record.startTimeUtc,
                    displayRefreshRate = record.displayRefreshRateHz
                )
            )
            if (events.isNotEmpty()) {
                db.eventDao().insertAll(
                    events.map { e ->
                        EventEntity(
                            sessionId = record.id,
                            tNs = e.tNs,
                            type = e.type.name,
                            id = e.id,
                            kind = e.kind,
                            rtMs = e.rtMs,
                            value = e.value
                        )
                    }
                )
            }
            recordAudit(
                "session",
                "Saved ${if (record.isResearchSession) "research" else "practice"} session ${record.id} (seed=${record.seed}, mode=${record.difficultyMode}, events=${events.size})"
            )
        }
    }

    fun deleteSession(id: String) {
        scope.launch {
            db.sessionDao().deleteById(id)
            db.eventDao().deleteForSession(id)
            recordAudit("delete", "Deleted session $id and its raw events")
        }
    }

    fun clearAllSessions() {
        scope.launch {
            db.sessionDao().clearAll()
            db.eventDao().clearAll()
            recordAudit("delete", "Cleared all sessions and raw events")
        }
    }

    fun saveTask(task: TaskItem) {
        scope.launch {
            db.taskDao().upsert(
                TaskEntity(
                    id = task.id,
                    createdMs = task.createdMs,
                    completed = task.completed,
                    payloadJson = taskToJson(task).toString()
                )
            )
        }
    }

    fun deleteTask(id: String) {
        scope.launch {
            db.taskDao().deleteById(id)
            recordAudit("delete", "Deleted task $id")
        }
    }

    fun saveRoutine(item: RoutineItem) {
        scope.launch {
            db.routineDao().upsert(
                RoutineEntity(
                    id = item.id,
                    timeOfDay = item.timeOfDay,
                    title = item.title,
                    durationMinutes = item.durationMinutes,
                    completedToday = item.completedToday
                )
            )
        }
    }

    fun deleteRoutine(id: String) {
        scope.launch {
            db.routineDao().deleteById(id)
            recordAudit("delete", "Deleted routine $id")
        }
    }

    fun resetRoutinesToday() {
        scope.launch {
            db.routineDao().resetAllToday()
            recordAudit("edit", "Reset daily routines")
        }
    }

    fun saveFocusLog(log: FocusSessionLog) {
        scope.launch {
            db.focusLogDao().upsert(
                FocusLogEntity(
                    id = log.id,
                    createdMs = System.currentTimeMillis(),
                    payloadJson = focusLogToJson(log).toString()
                )
            )
        }
    }

    fun saveWorkingMemorySummary(summary: WorkingMemorySummary) {
        scope.launch {
            db.workingMemoryDao().upsert(
                WorkingMemorySummaryEntity(
                    id = summary.id,
                    createdMs = System.currentTimeMillis(),
                    payloadJson = wmToJson(summary).toString()
                )
            )
        }
    }

    fun saveConsent(record: ConsentRecord) {
        scope.launch {
            db.consentDao().upsert(
                ConsentEntity(
                    id = record.id,
                    participantId = record.participantId,
                    protocolId = record.protocolId,
                    protocolVersion = record.protocolVersion,
                    consentedAtIso = record.consentedAtIso,
                    allowLocalExport = record.allowLocalExport,
                    revokedAtIso = record.revokedAtIso
                )
            )
            recordAudit("consent", "Confirmed consent for ${record.participantId} (${record.protocolId} ${record.protocolVersion})")
        }
    }

    fun revokeConsent(record: ConsentRecord) {
        val revoked = record.copy(revokedAtIso = Analytics.nowIsoUtc())
        scope.launch {
            db.consentDao().upsert(
                ConsentEntity(
                    id = revoked.id,
                    participantId = revoked.participantId,
                    protocolId = revoked.protocolId,
                    protocolVersion = revoked.protocolVersion,
                    consentedAtIso = revoked.consentedAtIso,
                    allowLocalExport = revoked.allowLocalExport,
                    revokedAtIso = revoked.revokedAtIso
                )
            )
            recordAudit("consent", "Revoked consent ${revoked.id} (${revoked.participantId})")
        }
    }

    fun rotateParticipantId() {
        val next = ResearchManager.generateParticipantId()
        prefs.edit().putString("participant_id", next).apply()
        _participantId.value = next
        scope.launch { recordAudit("edit", "Generated new anonymous participant ID $next") }
    }

    fun logAudit(action: String, detail: String) {
        scope.launch { recordAudit(action, detail) }
    }

    private suspend fun recordAudit(action: String, detail: String) {
        val ev = ResearchManager.createAuditEvent(action, detail)
        db.auditLogDao().insert(AuditLogEntity(ts = ev.ts, action = ev.action, detail = ev.detail))
    }

    fun saveProfile(profile: UserProfile) {
        prefs.edit()
            .putString("profile_name", profile.displayName)
            .putString("profile_goal", profile.focusGoal)
            .putInt("profile_duration", profile.preferredDurationSec)
            .putString("profile_theme", profile.preferredTheme.name)
            .apply()
        _profile.value = profile
        logAudit("edit", "Updated local profile")
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString("ctrl_mode", settings.controlMode.name)
            .putString("move_mode", settings.movementMode.name)
            .putInt("tilt_sens", settings.tiltSensitivity)
            .putInt("steer_sens", settings.steerSensitivity)
            .putBoolean("sound_on", settings.soundEnabled)
            .putBoolean("haptics_on", settings.hapticsEnabled)
            .putBoolean("reduced_motion", settings.reducedMotion)
            .putBoolean("high_contrast", settings.highContrast)
            .putBoolean("left_handed", settings.leftHandedLayout)
            .putBoolean("tap_prompts", settings.tapPromptsEnabled)
            .putBoolean("wm_enabled", settings.workingMemoryEnabled)
            .putBoolean("reminders_on", settings.gentleRemindersEnabled)
            .putInt("reminder_hours", settings.reminderIntervalHours)
            .putInt("lanes", settings.lanes)
            .putInt("start_diff", settings.startingDifficulty)
            .putBoolean("auto_adapt", settings.personalisation.autoAdaptEnabled)
            .putBoolean("fatigue_ease", settings.personalisation.fatigueAwareEasing)
            .putFloat("override_max_lv", settings.personalisation.userOverrideLevel?.toFloat() ?: -1f)
            .putInt("pref_focus_min", settings.personalisation.preferredFocusMinutes)
            .putInt("pref_break_min", settings.personalisation.preferredBreakMinutes)
            .apply()
        _settings.value = settings
    }

    suspend fun exportRawEventsCsv(): String {
        val rows = db.eventDao().getAll()
        val mapped = rows.mapNotNull { row ->
            val type = runCatching { EventType.valueOf(row.type) }.getOrNull() ?: return@mapNotNull null
            row.sessionId to TrialEvent(
                tNs = row.tNs,
                type = type,
                id = row.id,
                kind = row.kind,
                rtMs = row.rtMs,
                value = row.value
            )
        }
        recordAudit("export", "Exported raw events CSV (${mapped.size} rows)")
        return Analytics.rawEventsToCsv(mapped)
    }

    suspend fun exportResearchBundleJson(): String {
        val events = db.eventDao().getAll()
        val auditRows = db.auditLogDao().getAll()
        val root = JSONObject().apply {
            put("protocol_version", ResearchManager.PROTOCOL_VERSION)
            put("exported_at_utc", Analytics.nowIsoUtc())
            put("disclaimer", "These are in-game performance measures. They do not diagnose or treat ADHD.")
            put("data_dictionary", JSONArray().apply {
                Analytics.DATA_DICTIONARY.forEach { d ->
                    put(JSONObject().apply {
                        put("field", d.field)
                        put("unit", d.unit)
                        put("domain", d.domain)
                        put("description", d.description)
                    })
                }
            })
            put("sessions", JSONArray().apply { _sessions.value.forEach { put(sessionToJson(it)) } })
            put("events", JSONArray().apply {
                events.forEach { e ->
                    put(JSONObject().apply {
                        put("session_id", e.sessionId)
                        put("t_ns", e.tNs)
                        put("type", e.type)
                        put("id", e.id)
                        put("kind", e.kind)
                        put("rt_ms", e.rtMs ?: JSONObject.NULL)
                        put("value", e.value ?: JSONObject.NULL)
                    })
                }
            })
            put("audit_log", JSONArray().apply {
                auditRows.forEach { a ->
                    put(JSONObject().apply {
                        put("ts", a.ts)
                        put("action", a.action)
                        put("detail", a.detail)
                    })
                }
            })
            put("consents", JSONArray().apply {
                _consents.value.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("participant_id", c.participantId)
                        put("protocol_id", c.protocolId)
                        put("protocol_version", c.protocolVersion)
                        put("consented_at_iso", c.consentedAtIso)
                        put("allow_local_export", c.allowLocalExport)
                        put("revoked_at_iso", c.revokedAtIso ?: JSONObject.NULL)
                    })
                }
            })
        }
        recordAudit("export", "Exported research JSON bundle (${_sessions.value.size} sessions, ${events.size} events)")
        return root.toString(2)
    }

    suspend fun exportBackupJson(): String {
        val root = JSONObject().apply {
            put("protocol_version", ResearchManager.PROTOCOL_VERSION)
            put("exported_at_utc", Analytics.nowIsoUtc())
            put("disclaimer", "These are in-game performance measures. They do not diagnose or treat ADHD.")
            put("data_dictionary", JSONArray().apply {
                Analytics.DATA_DICTIONARY.forEach { d ->
                    put(JSONObject().apply {
                        put("field", d.field)
                        put("unit", d.unit)
                        put("domain", d.domain)
                        put("description", d.description)
                    })
                }
            })
            put("profile", JSONObject().apply {
                put("displayName", _profile.value.displayName)
                put("focusGoal", _profile.value.focusGoal)
            })
            put("sessions", JSONArray().apply { _sessions.value.forEach { put(sessionToJson(it)) } })
            put("tasks", JSONArray().apply { _tasks.value.forEach { put(taskToJson(it)) } })
            put("focusLogs", JSONArray().apply { _focusLogs.value.forEach { put(focusLogToJson(it)) } })
            put("workingMemorySummaries", JSONArray().apply { _wmSummaries.value.forEach { put(wmToJson(it)) } })
        }
        recordAudit("export", "Exported local backup JSON")
        return root.toString(2)
    }

    private fun loadOrCreateParticipantId(): String {
        val existing = prefs.getString("participant_id", null)
        if (!existing.isNullOrBlank() && ResearchManager.isValidParticipantId(existing)) return existing
        val created = ResearchManager.generateParticipantId()
        prefs.edit().putString("participant_id", created).apply()
        return created
    }

    private fun loadProfile(): UserProfile {
        val themeName = prefs.getString("profile_theme", TrackTheme.OBSIDIAN.name) ?: TrackTheme.OBSIDIAN.name
        return UserProfile(
            displayName = prefs.getString("profile_name", "Driver") ?: "Driver",
            focusGoal = prefs.getString("profile_goal", "Practice sustained focus, inhibition, and daily task follow-through")
                ?: "Practice sustained focus, inhibition, and daily task follow-through",
            preferredDurationSec = prefs.getInt("profile_duration", 300),
            preferredTheme = runCatching { TrackTheme.valueOf(themeName) }.getOrDefault(TrackTheme.OBSIDIAN)
        )
    }

    private fun loadSettings(): AppSettings {
        val ctrlName = prefs.getString("ctrl_mode", ControlMode.TILT.name) ?: ControlMode.TILT.name
        val moveName = prefs.getString("move_mode", MovementMode.ANALOG.name) ?: MovementMode.ANALOG.name
        val maxOverrideRaw = prefs.getFloat("override_max_lv", -1f)
        return AppSettings(
            controlMode = runCatching { ControlMode.valueOf(ctrlName) }.getOrDefault(ControlMode.TILT),
            movementMode = runCatching { MovementMode.valueOf(moveName) }.getOrDefault(MovementMode.ANALOG),
            tiltSensitivity = prefs.getInt("tilt_sens", 6),
            steerSensitivity = prefs.getInt("steer_sens", 7),
            soundEnabled = prefs.getBoolean("sound_on", true),
            hapticsEnabled = prefs.getBoolean("haptics_on", true),
            reducedMotion = prefs.getBoolean("reduced_motion", false),
            highContrast = prefs.getBoolean("high_contrast", false),
            leftHandedLayout = prefs.getBoolean("left_handed", false),
            tapPromptsEnabled = prefs.getBoolean("tap_prompts", true),
            workingMemoryEnabled = prefs.getBoolean("wm_enabled", false),
            gentleRemindersEnabled = prefs.getBoolean("reminders_on", false),
            reminderIntervalHours = prefs.getInt("reminder_hours", 4),
            lanes = prefs.getInt("lanes", 5).let { if (it == 7) 7 else 5 },
            startingDifficulty = prefs.getInt("start_diff", 1).coerceIn(1, 3),
            personalisation = PersonalisationSettings(
                autoAdaptEnabled = prefs.getBoolean("auto_adapt", true),
                fatigueAwareEasing = prefs.getBoolean("fatigue_ease", false),
                userOverrideLevel = if (maxOverrideRaw > 0f) maxOverrideRaw.toDouble() else null,
                preferredFocusMinutes = prefs.getInt("pref_focus_min", 25).coerceIn(5, 90),
                preferredBreakMinutes = prefs.getInt("pref_break_min", 5).coerceIn(1, 30)
            )
        )
    }

    private fun optDoubleOrNull(o: JSONObject, key: String): Double? =
        if (!o.has(key) || o.isNull(key)) null else o.optDouble(key).takeIf { !it.isNaN() }

    private fun sessionToJson(s: SessionRecord): JSONObject {
        val tl = JSONArray()
        s.difficultyTimeline.forEach { pt ->
            tl.put(JSONObject().apply {
                put("tSec", pt.tSec)
                put("level", pt.level)
                put("accuracy", pt.accuracy)
                put("phase", pt.phase.name)
            })
        }
        val blocks = JSONArray()
        s.blockHitRates.forEach { r -> blocks.put(r ?: JSONObject.NULL) }
        return JSONObject().apply {
            put("id", s.id)
            put("dateIso", s.dateIso)
            put("durationSec", s.durationSec)
            put("actualElapsedSec", s.actualElapsedSec)
            put("presetLabel", s.presetLabel)
            put("theme", s.theme.name)
            put("lanes", s.lanes)
            put("focus_points_cosmetic", s.focusPoints)
            put("best_streak", s.bestStreak)
            put("starting_difficulty", s.startingDifficulty)
            put("ending_difficulty", s.endingDifficulty)
            put("peak_difficulty", s.peakDifficulty)
            put("target_hits", s.targetHits)
            put("target_omissions", s.targetOmissions)
            put("non_target_contacts", s.nonTargetContacts)
            put("non_target_avoids", s.nonTargetAvoids)
            put("collisions", s.collisions)
            put("obstacles_dodged", s.obstaclesDodged)
            put("tap_hits", s.tapHits)
            put("tap_omissions", s.tapOmissions)
            put("tap_false_alarms", s.tapFalseAlarms)
            put("tap_avoids", s.tapAvoids)
            put("premature_taps", s.prematureTaps)
            put("wm_hits", s.wmHits)
            put("wm_misses", s.wmMisses)
            put("wm_false_alarms", s.wmFalseAlarms)
            put("wm_correct_rejects", s.wmCorrectRejects)
            put("rule_switches", s.ruleSwitches)
            put("pauses", s.pauseCount)
            put("frame_drops", s.frameDrops)
            put("hit_rate", s.hitRate ?: JSONObject.NULL)
            put("omission_rate", s.omissionRate ?: JSONObject.NULL)
            put("commission_rate", s.commissionRate ?: JSONObject.NULL)
            put("d_prime", s.dPrime ?: JSONObject.NULL)
            put("criterion_c", s.criterionC ?: JSONObject.NULL)
            put("tap_rt_mean_ms", s.tapRtMeanMs ?: JSONObject.NULL)
            put("tap_rt_median_ms", s.tapRtMedianMs ?: JSONObject.NULL)
            put("tap_rt_sd_ms", s.tapRtSdMs ?: JSONObject.NULL)
            put("tap_rt_cv", s.tapRtCv ?: JSONObject.NULL)
            put("tap_rt_n", s.tapRtCount)
            put("ex_gaussian_mu", s.exGaussianMu ?: JSONObject.NULL)
            put("ex_gaussian_sigma", s.exGaussianSigma ?: JSONObject.NULL)
            put("ex_gaussian_tau", s.exGaussianTau ?: JSONObject.NULL)
            put("interception_latency_mean_ms", s.interceptionLatencyMeanMs ?: JSONObject.NULL)
            put("interception_latency_median_ms", s.interceptionLatencyMedianMs ?: JSONObject.NULL)
            put("block_hit_rates", blocks)
            put("vigilance_decrement_slope", s.vigilanceDecrementSlope ?: JSONObject.NULL)
            put("hit_rate_with_distractor", s.hitRateWithDistractor ?: JSONObject.NULL)
            put("hit_rate_without_distractor", s.hitRateWithoutDistractor ?: JSONObject.NULL)
            put("completed_full_duration", s.completedFullDuration)
            put("is_research_session", s.isResearchSession)
            put("participant_id", s.participantId ?: JSONObject.NULL)
            put("consent_confirmed", s.consentConfirmed)
            put("study_arm", s.studyArm)
            put("visit", s.visit)
            put("protocol_id", s.protocolId ?: JSONObject.NULL)
            put("protocol_version", s.protocolVersion)
            put("game_version", s.gameVersion)
            put("seed", s.seed)
            put("difficulty_mode", s.difficultyMode)
            put("locked_difficulty", s.lockedDifficultyLevel ?: JSONObject.NULL)
            put("device_model", s.deviceModel)
            put("android_api_level", s.androidApiLevel)
            put("start_time_utc", s.startTimeUtc)
            put("display_refresh_rate_hz", s.displayRefreshRateHz.toDouble())
            put("difficultyTimeline", tl)
        }
    }

    private fun sessionFromJson(o: JSONObject): SessionRecord {
        val arr = o.optJSONArray("difficultyTimeline") ?: JSONArray()
        val tl = buildList {
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                add(
                    AdaptivePoint(
                        tSec = p.getInt("tSec"),
                        level = p.getDouble("level"),
                        accuracy = p.getInt("accuracy"),
                        phase = runCatching { SessionPhase.valueOf(p.getString("phase")) }.getOrDefault(SessionPhase.TRAINING)
                    )
                )
            }
        }
        val bArr = o.optJSONArray("block_hit_rates") ?: JSONArray()
        val blocks = buildList {
            for (i in 0 until bArr.length()) {
                add(if (bArr.isNull(i)) null else bArr.optDouble(i).takeIf { !it.isNaN() })
            }
        }
        return SessionRecord(
            id = o.getString("id"),
            dateIso = o.getString("dateIso"),
            durationSec = o.getInt("durationSec"),
            actualElapsedSec = o.getInt("actualElapsedSec"),
            presetLabel = o.getString("presetLabel"),
            theme = runCatching { TrackTheme.valueOf(o.getString("theme")) }.getOrDefault(TrackTheme.OBSIDIAN),
            lanes = o.optInt("lanes", 5),
            focusPoints = o.optInt("focus_points_cosmetic", o.optInt("score", 0)),
            bestStreak = o.optInt("best_streak", o.optInt("bestStreak", 0)),
            startingDifficulty = o.optDouble("starting_difficulty", o.optDouble("startingDifficulty", 1.0)),
            endingDifficulty = o.optDouble("ending_difficulty", o.optDouble("endingDifficulty", 1.0)),
            peakDifficulty = o.optDouble("peak_difficulty", o.optDouble("peakDifficulty", 1.0)),
            targetHits = o.optInt("target_hits", o.optInt("targetHits", 0)),
            targetOmissions = o.optInt("target_omissions", o.optInt("missedTargets", 0)),
            nonTargetContacts = o.optInt("non_target_contacts", o.optInt("distractorFalseAlarms", 0)),
            nonTargetAvoids = o.optInt("non_target_avoids", 0),
            collisions = o.optInt("collisions", 0),
            obstaclesDodged = o.optInt("obstacles_dodged", o.optInt("obstaclesDodged", 0)),
            tapHits = o.optInt("tap_hits", o.optInt("tapHits", 0)),
            tapOmissions = o.optInt("tap_omissions", o.optInt("tapMisses", 0)),
            tapFalseAlarms = o.optInt("tap_false_alarms", o.optInt("tapFalseAlarms", 0)),
            tapAvoids = o.optInt("tap_avoids", 0),
            prematureTaps = o.optInt("premature_taps", 0),
            wmHits = o.optInt("wm_hits", o.optInt("wmHits", 0)),
            wmMisses = o.optInt("wm_misses", o.optInt("wmMisses", 0)),
            wmFalseAlarms = o.optInt("wm_false_alarms", o.optInt("wmFalseAlarms", 0)),
            wmCorrectRejects = o.optInt("wm_correct_rejects", o.optInt("wmCorrectRejects", 0)),
            ruleSwitches = o.optInt("rule_switches", o.optInt("ruleSwitches", 0)),
            pauseCount = o.optInt("pauses", o.optInt("pauseCount", 0)),
            frameDrops = o.optInt("frame_drops", 0),
            hitRate = optDoubleOrNull(o, "hit_rate"),
            omissionRate = optDoubleOrNull(o, "omission_rate"),
            commissionRate = optDoubleOrNull(o, "commission_rate"),
            dPrime = optDoubleOrNull(o, "d_prime") ?: optDoubleOrNull(o, "dPrime"),
            criterionC = optDoubleOrNull(o, "criterion_c") ?: optDoubleOrNull(o, "responseBiasC"),
            tapRtMeanMs = optDoubleOrNull(o, "tap_rt_mean_ms"),
            tapRtMedianMs = optDoubleOrNull(o, "tap_rt_median_ms"),
            tapRtSdMs = optDoubleOrNull(o, "tap_rt_sd_ms"),
            tapRtCv = optDoubleOrNull(o, "tap_rt_cv"),
            tapRtCount = o.optInt("tap_rt_n", 0),
            exGaussianMu = optDoubleOrNull(o, "ex_gaussian_mu"),
            exGaussianSigma = optDoubleOrNull(o, "ex_gaussian_sigma"),
            exGaussianTau = optDoubleOrNull(o, "ex_gaussian_tau"),
            interceptionLatencyMeanMs = optDoubleOrNull(o, "interception_latency_mean_ms"),
            interceptionLatencyMedianMs = optDoubleOrNull(o, "interception_latency_median_ms"),
            blockHitRates = blocks,
            vigilanceDecrementSlope = optDoubleOrNull(o, "vigilance_decrement_slope"),
            hitRateWithDistractor = optDoubleOrNull(o, "hit_rate_with_distractor"),
            hitRateWithoutDistractor = optDoubleOrNull(o, "hit_rate_without_distractor"),
            difficultyTimeline = tl,
            completedFullDuration = o.optBoolean("completed_full_duration", o.optBoolean("completedFullDuration", true)),
            isResearchSession = o.optBoolean("is_research_session", o.optBoolean("isResearchSession", false)),
            participantId = o.optString("participant_id").takeIf { it.isNotBlank() && it != "null" },
            consentConfirmed = o.optBoolean("consent_confirmed", false),
            studyArm = o.optString("study_arm", "practice"),
            visit = o.optString("visit", "practice"),
            protocolId = o.optString("protocol_id").takeIf { it.isNotBlank() && it != "null" },
            protocolVersion = o.optString("protocol_version", ResearchManager.PROTOCOL_VERSION),
            gameVersion = o.optString("game_version", "2.0.0"),
            seed = o.optLong("seed", 0L),
            difficultyMode = o.optString("difficulty_mode", "adaptive"),
            lockedDifficultyLevel = optDoubleOrNull(o, "locked_difficulty"),
            deviceModel = o.optString("device_model", ""),
            androidApiLevel = o.optInt("android_api_level", 0),
            startTimeUtc = o.optString("start_time_utc", o.optString("dateIso", "")),
            displayRefreshRateHz = o.optDouble("display_refresh_rate_hz", 60.0).toFloat()
        )
    }

    private fun taskToJson(t: TaskItem): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("notes", t.notes)
        put("priority", t.priority.name)
        put("estimatedMinutes", t.estimatedMinutes)
        put("completed", t.completed)
        put("createdMs", t.createdMs)
        put("completedMs", t.completedMs ?: JSONObject.NULL)
        put("resumeCue", t.resumeCue)
        put("subtasks", JSONArray().apply {
            t.subtasks.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id)
                    put("title", st.title)
                    put("done", st.done)
                })
            }
        })
    }

    private fun taskFromJson(o: JSONObject): TaskItem {
        val arr = o.optJSONArray("subtasks") ?: JSONArray()
        val subs = buildList {
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                add(SubTask(id = s.getString("id"), title = s.getString("title"), done = s.optBoolean("done", false)))
            }
        }
        return TaskItem(
            id = o.getString("id"),
            title = o.getString("title"),
            notes = o.optString("notes", ""),
            priority = runCatching { TaskPriority.valueOf(o.optString("priority", "MEDIUM")) }.getOrDefault(TaskPriority.MEDIUM),
            estimatedMinutes = o.optInt("estimatedMinutes", 15),
            subtasks = subs,
            completed = o.optBoolean("completed", false),
            createdMs = o.optLong("createdMs", System.currentTimeMillis()),
            completedMs = if (o.isNull("completedMs")) null else o.optLong("completedMs"),
            resumeCue = o.optString("resumeCue", "")
        )
    }

    private fun focusLogToJson(l: FocusSessionLog): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("dateIso", l.dateIso)
        put("taskTitle", l.taskTitle)
        put("plannedMinutes", l.plannedMinutes)
        put("elapsedMinutes", l.elapsedMinutes)
        put("interruptions", l.interruptions)
        put("completed", l.completed)
        put("recoveryNote", l.recoveryNote)
    }

    private fun focusLogFromJson(o: JSONObject): FocusSessionLog = FocusSessionLog(
        id = o.getString("id"),
        dateIso = o.getString("dateIso"),
        taskTitle = o.getString("taskTitle"),
        plannedMinutes = o.getInt("plannedMinutes"),
        elapsedMinutes = o.getInt("elapsedMinutes"),
        interruptions = o.optInt("interruptions", 0),
        completed = o.optBoolean("completed", false),
        recoveryNote = o.optString("recoveryNote", "")
    )

    private fun wmToJson(w: WorkingMemorySummary): JSONObject = JSONObject().apply {
        put("id", w.id)
        put("dateIso", w.dateIso)
        put("nLevel", w.nLevel)
        put("totalTrials", w.totalTrials)
        put("hits", w.hits)
        put("misses", w.misses)
        put("falseAlarms", w.falseAlarms)
        put("correctRejects", w.correctRejects)
        put("avgRtMs", w.avgRtMs)
        put("accuracyPct", w.accuracyPct)
    }

    private fun wmFromJson(o: JSONObject): WorkingMemorySummary = WorkingMemorySummary(
        id = o.getString("id"),
        dateIso = o.getString("dateIso"),
        nLevel = o.getInt("nLevel"),
        totalTrials = o.getInt("totalTrials"),
        hits = o.getInt("hits"),
        misses = o.getInt("misses"),
        falseAlarms = o.getInt("falseAlarms"),
        correctRejects = o.getInt("correctRejects"),
        avgRtMs = o.getInt("avgRtMs"),
        accuracyPct = o.getInt("accuracyPct")
    )

    companion object {
        private const val PREFS_NAME = "focusdrive_prefs"
    }
}
