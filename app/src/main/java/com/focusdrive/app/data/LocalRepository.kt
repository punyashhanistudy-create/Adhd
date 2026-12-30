package com.focusdrive.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import com.focusdrive.cognitive.AppMode
import com.focusdrive.cognitive.BaselineCondition
import com.focusdrive.cognitive.CognitiveDomain
import com.focusdrive.cognitive.CognitiveTrial
import com.focusdrive.cognitive.DomainMetrics
import com.focusdrive.cognitive.MotorMetrics
import com.focusdrive.persistence.AssessmentSessionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Unified offline SQLite repository (v2) with non-destructive migration from v1.
 * Strictly separates:
 * - Standardised assessment sessions (`assessment_sessions`)
 * - Adaptive training sessions (`sessions`)
 * - Immutable raw trial-level events (`cognitive_trials`)
 * - Separately stored derived psychometric scores (`derived_scores`)
 * - Independent motor baseline snapshots (`motor_baselines`)
 */
class LocalRepository(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val localProfileId: String = prefs.getString("local_profile_id", null)
        ?: ("fd_local_" + UUID.randomUUID().toString().replace("-", "").take(12)).also {
            prefs.edit().putString("local_profile_id", it).apply()
        }

    val deviceSummary: String = "${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})"

    private val _sessions = MutableStateFlow<List<SessionRecord>>(emptyList())
    val sessions: StateFlow<List<SessionRecord>> = _sessions.asStateFlow()

    private val _assessments = MutableStateFlow<List<AssessmentSessionRecord>>(emptyList())
    val assessments: StateFlow<List<AssessmentSessionRecord>> = _assessments.asStateFlow()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        _sessions.value = queryAllSessions()
        _assessments.value = queryAllAssessments()
    }

    override fun onCreate(db: SQLiteDatabase) {
        createTrainingTable(db)
        createV2Tables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive migration preserving all existing v1 training sessions.
        if (oldVersion < 2) {
            createV2Tables(db)
        }
    }

    private fun createTrainingTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SESSIONS (
                id TEXT PRIMARY KEY,
                created_ms INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV2Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ASSESSMENTS (
                id TEXT PRIMARY KEY,
                profile_id TEXT NOT NULL,
                protocol_id TEXT NOT NULL,
                protocol_version TEXT NOT NULL,
                domain TEXT NOT NULL,
                seed INTEGER NOT NULL,
                created_ms INTEGER NOT NULL,
                completed_full INTEGER NOT NULL,
                interrupted INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRIALS (
                trial_id TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                mode TEXT NOT NULL,
                protocol_version TEXT NOT NULL,
                domain TEXT NOT NULL,
                trial_type TEXT NOT NULL,
                is_practice INTEGER NOT NULL,
                onset_ms INTEGER NOT NULL,
                response_ts_ms INTEGER,
                response_ms INTEGER,
                response_expected INTEGER NOT NULL,
                correct INTEGER NOT NULL,
                classification TEXT NOT NULL,
                valid INTEGER NOT NULL,
                validity_flag TEXT NOT NULL,
                game_speed REAL NOT NULL,
                object_density REAL NOT NULL,
                difficulty REAL NOT NULL,
                difficulty_vector_json TEXT NOT NULL,
                input_method TEXT NOT NULL,
                device_info TEXT NOT NULL,
                frame_time_ms REAL NOT NULL,
                stimulus_json TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trials_session ON $TABLE_TRIALS(session_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DERIVED (
                session_id TEXT NOT NULL,
                domain TEXT NOT NULL,
                mode TEXT NOT NULL,
                protocol_version TEXT NOT NULL,
                calculated_ms INTEGER NOT NULL,
                metrics_json TEXT NOT NULL,
                PRIMARY KEY (session_id, domain)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MOTOR (
                session_id TEXT PRIMARY KEY,
                mode TEXT NOT NULL,
                condition TEXT NOT NULL,
                created_ms INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    fun saveSession(record: SessionRecord) {
        val values = ContentValues().apply {
            put("id", record.id)
            put("created_ms", System.currentTimeMillis())
            put("payload_json", sessionToJson(record).toString())
        }
        writableDatabase.insertWithOnConflict(TABLE_SESSIONS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        _sessions.value = queryAllSessions()
    }

    fun deleteSession(id: String) {
        val db = writableDatabase
        db.delete(TABLE_SESSIONS, "id = ?", arrayOf(id))
        db.delete(TABLE_TRIALS, "session_id = ?", arrayOf(id))
        db.delete(TABLE_DERIVED, "session_id = ?", arrayOf(id))
        db.delete(TABLE_MOTOR, "session_id = ?", arrayOf(id))
        _sessions.value = queryAllSessions()
    }

    /**
     * Persists a standardised assessment session, its immutable raw trials,
     * and its separately stored derived psychometric scores in one atomic transaction.
     */
    fun saveAssessmentResult(record: AssessmentSessionRecord, rawTrials: List<CognitiveTrial>) {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            val aVals = ContentValues().apply {
                put("id", record.id)
                put("profile_id", record.profileId)
                put("protocol_id", record.protocolId)
                put("protocol_version", record.protocolVersion)
                put("domain", record.domain.name)
                put("seed", record.seed)
                put("created_ms", now)
                put("completed_full", if (record.completedFull) 1 else 0)
                put("interrupted", if (record.interrupted) 1 else 0)
                put("payload_json", assessmentToJson(record).toString())
            }
            db.insertWithOnConflict(TABLE_ASSESSMENTS, null, aVals, SQLiteDatabase.CONFLICT_REPLACE)

            // Raw trials are immutable after session completion (CONFLICT_IGNORE prevents overwrite).
            insertTrialsInternal(db, record.id, AppMode.ASSESSMENT, rawTrials)

            val dVals = ContentValues().apply {
                put("session_id", record.id)
                put("domain", record.domain.name)
                put("mode", AppMode.ASSESSMENT.name)
                put("protocol_version", record.protocolVersion)
                put("calculated_ms", now)
                put("metrics_json", metricsToJson(record.metrics).toString())
            }
            db.insertWithOnConflict(TABLE_DERIVED, null, dVals, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _assessments.value = queryAllAssessments()
    }

    fun saveTrainingTrials(sessionId: String, trials: List<CognitiveTrial>) {
        if (trials.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            insertTrialsInternal(db, sessionId, AppMode.TRAINING, trials)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveMotorBaseline(sessionId: String, mode: AppMode, condition: BaselineCondition, motor: MotorMetrics) {
        val obj = JSONObject().apply {
            motor.steeringAccuracyPct?.let { put("steeringAccuracyPct", it) }
            motor.meanLaneDeviation?.let { put("meanLaneDeviation", it) }
            put("collisionCount", motor.collisionCount)
            motor.collisionRatePct?.let { put("collisionRatePct", it) }
            motor.medianMotorRtMs?.let { put("medianMotorRtMs", it) }
            put("inputModality", motor.inputModality)
            motor.medianFrameTimeMs?.let { put("medianFrameTimeMs", it) }
        }
        val values = ContentValues().apply {
            put("session_id", sessionId)
            put("mode", mode.name)
            put("condition", condition.name)
            put("created_ms", System.currentTimeMillis())
            put("payload_json", obj.toString())
        }
        writableDatabase.insertWithOnConflict(TABLE_MOTOR, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun insertTrialsInternal(
        db: SQLiteDatabase,
        sessionId: String,
        mode: AppMode,
        trials: List<CognitiveTrial>
    ) {
        for (t in trials) {
            val stimJson = t.stimulus?.let { s ->
                JSONObject().apply {
                    put("objectId", s.objectId)
                    put("colour", s.colour)
                    put("shape", s.shape)
                    put("direction", s.direction)
                    put("isTarget", s.isTarget)
                    put("isDistractor", s.isDistractor)
                    put("isHazard", s.isHazard)
                    put("taskRule", s.taskRule)
                    put("expectedResponse", s.expectedResponse)
                    s.actualResponse?.let { put("actualResponse", it) }
                }.toString()
            }
            val cv = ContentValues().apply {
                put("trial_id", t.id)
                put("session_id", sessionId)
                put("mode", mode.name)
                put("protocol_version", t.protocolVersion)
                put("domain", t.domain.name)
                put("trial_type", t.type.name)
                put("is_practice", if (t.isPractice) 1 else 0)
                put("onset_ms", t.onsetMs)
                t.responseTimestampMs?.let { put("response_ts_ms", it) }
                t.responseMs?.let { put("response_ms", it) }
                put("response_expected", if (t.responseExpected) 1 else 0)
                put("correct", if (t.correct) 1 else 0)
                put("classification", t.classification.name)
                put("valid", if (t.valid) 1 else 0)
                put("validity_flag", t.validityFlag.name)
                put("game_speed", t.gameSpeed)
                put("object_density", t.objectDensity)
                put("difficulty", t.difficulty)
                put("difficulty_vector_json", t.difficultyVectorJson)
                put("input_method", t.inputMethod)
                put("device_info", t.deviceInfo)
                put("frame_time_ms", t.frameTimeMs)
                if (stimJson != null) put("stimulus_json", stimJson)
            }
            db.insertWithOnConflict(TABLE_TRIALS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun deleteAssessment(id: String) {
        val db = writableDatabase
        db.delete(TABLE_ASSESSMENTS, "id = ?", arrayOf(id))
        db.delete(TABLE_TRIALS, "session_id = ?", arrayOf(id))
        db.delete(TABLE_DERIVED, "session_id = ?", arrayOf(id))
        _assessments.value = queryAllAssessments()
    }

    fun countStoredTrials(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_TRIALS", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun clearAllSessions() {
        val db = writableDatabase
        db.delete(TABLE_SESSIONS, null, null)
        db.delete(TABLE_ASSESSMENTS, null, null)
        db.delete(TABLE_TRIALS, null, null)
        db.delete(TABLE_DERIVED, null, null)
        db.delete(TABLE_MOTOR, null, null)
        _sessions.value = emptyList()
        _assessments.value = emptyList()
    }

    fun saveProfile(profile: UserProfile) {
        prefs.edit()
            .putString("profile_name", profile.displayName)
            .putString("profile_goal", profile.focusGoal)
            .putInt("profile_duration", profile.preferredDurationSec)
            .putString("profile_theme", profile.preferredTheme.name)
            .apply()
        _profile.value = profile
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
            .putBoolean("left_handed", settings.leftHandedLayout)
            .putBoolean("tap_prompts", settings.tapPromptsEnabled)
            .putInt("lanes", settings.lanes)
            .putInt("start_diff", settings.startingDifficulty.coerceIn(1, 10))
            .putBoolean("gfx_planar_refl", settings.planarReflectionsEnabled)
            .putBoolean("gfx_dof", settings.depthOfFieldEnabled)
            .putBoolean("gfx_vol_fog", settings.volumetricFogEnabled)
            .putBoolean("gfx_color_grade", settings.colorGradingEnabled)
            .apply()
        _settings.value = settings
    }

    /** Full local export keeping Assessment and Training records strictly separated. */
    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("schemaVersion", DB_VERSION)
        root.put("pseudonymousProfileId", localProfileId)
        root.put("profile", JSONObject().apply {
            put("displayName", _profile.value.displayName)
            put("focusGoal", _profile.value.focusGoal)
            put("preferredDurationSec", _profile.value.preferredDurationSec)
            put("preferredTheme", _profile.value.preferredTheme.name)
        })
        val assessmentsArr = JSONArray()
        _assessments.value.forEach { assessmentsArr.put(assessmentToJson(it)) }
        root.put("assessmentSessions", assessmentsArr)

        val trainingArr = JSONArray()
        _sessions.value.forEach { trainingArr.put(sessionToJson(it)) }
        root.put("trainingSessions", trainingArr)

        root.put("storedRawTrialCount", countStoredTrials())
        return root.toString(2)
    }

    fun exportAssessmentsCsv(): String {
        val header = listOf(
            "Date", "ProtocolId", "ProtocolVersion", "Domain", "CompletedFull", "Interrupted",
            "ValidTrials", "ExcludedTrials", "AccuracyPct", "OmissionRatePct", "CommissionRatePct",
            "MedianRT_ms", "RT_SD_ms", "RT_CV", "dPrime", "Interference_ms", "SwitchCost_ms",
            "VigilanceDecrementPct", "PrematureCount", "LateOutlierCount", "InputMethod"
        ).joinToString(",")
        val rows = _assessments.value.joinToString("\n") { a ->
            val m = a.metrics
            listOf(
                a.dateIso,
                a.protocolId,
                a.protocolVersion,
                a.domain.name,
                a.completedFull,
                a.interrupted,
                m.validTrialCount,
                m.excludedTrialCount,
                m.accuracy?.let { "%.1f".format(java.util.Locale.US, it * 100.0) } ?: "",
                m.omissionRate?.let { "%.1f".format(java.util.Locale.US, it * 100.0) } ?: "",
                m.commissionRate?.let { "%.1f".format(java.util.Locale.US, it * 100.0) } ?: "",
                m.medianRtMs?.let { "%.0f".format(java.util.Locale.US, it) } ?: "",
                m.rtStandardDeviationMs?.let { "%.0f".format(java.util.Locale.US, it) } ?: "",
                m.rtCoefficientOfVariation?.let { "%.3f".format(java.util.Locale.US, it) } ?: "",
                m.dPrime?.let { "%.2f".format(java.util.Locale.US, it) } ?: "",
                m.congruencyInterferenceMs?.let { "%.0f".format(java.util.Locale.US, it) } ?: "",
                m.switchCostMs?.let { "%.0f".format(java.util.Locale.US, it) } ?: "",
                m.vigilanceDecrementPct?.let { "%.1f".format(java.util.Locale.US, it) } ?: "",
                m.prematureCount,
                m.lateOutlierCount,
                a.inputMethod
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    private fun loadProfile(): UserProfile {
        val themeName = prefs.getString("profile_theme", TrackTheme.OBSIDIAN.name) ?: TrackTheme.OBSIDIAN.name
        return UserProfile(
            displayName = prefs.getString("profile_name", "Driver") ?: "Driver",
            focusGoal = prefs.getString("profile_goal", "Practice sustained focus and dual-task steering")
                ?: "Practice sustained focus and dual-task steering",
            preferredDurationSec = prefs.getInt("profile_duration", 300),
            preferredTheme = runCatching { TrackTheme.valueOf(themeName) }.getOrDefault(TrackTheme.OBSIDIAN)
        )
    }

    private fun loadSettings(): AppSettings {
        val ctrlName = prefs.getString("ctrl_mode", ControlMode.TOUCH.name) ?: ControlMode.TOUCH.name
        val moveName = prefs.getString("move_mode", MovementMode.ANALOG.name) ?: MovementMode.ANALOG.name
        return AppSettings(
            controlMode = runCatching { ControlMode.valueOf(ctrlName) }.getOrDefault(ControlMode.TOUCH),
            movementMode = runCatching { MovementMode.valueOf(moveName) }.getOrDefault(MovementMode.ANALOG),
            tiltSensitivity = prefs.getInt("tilt_sens", 6),
            steerSensitivity = prefs.getInt("steer_sens", 7),
            soundEnabled = prefs.getBoolean("sound_on", true),
            hapticsEnabled = prefs.getBoolean("haptics_on", true),
            reducedMotion = prefs.getBoolean("reduced_motion", false),
            leftHandedLayout = prefs.getBoolean("left_handed", false),
            tapPromptsEnabled = prefs.getBoolean("tap_prompts", true),
            lanes = prefs.getInt("lanes", 5).let { if (it == 7) 7 else 5 },
            startingDifficulty = prefs.getInt("start_diff", 1).coerceIn(1, 10),
            planarReflectionsEnabled = prefs.getBoolean("gfx_planar_refl", true),
            depthOfFieldEnabled = prefs.getBoolean("gfx_dof", true),
            volumetricFogEnabled = prefs.getBoolean("gfx_vol_fog", true),
            colorGradingEnabled = prefs.getBoolean("gfx_color_grade", true)
        )
    }

    private fun queryAllSessions(): List<SessionRecord> {
        val list = mutableListOf<SessionRecord>()
        readableDatabase.query(
            TABLE_SESSIONS, arrayOf("payload_json"), null, null, null, null, "created_ms DESC", "120"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                runCatching { sessionFromJson(JSONObject(cursor.getString(0))) }.onSuccess { list.add(it) }
            }
        }
        return list
    }

    private fun queryAllAssessments(): List<AssessmentSessionRecord> {
        val list = mutableListOf<AssessmentSessionRecord>()
        readableDatabase.query(
            TABLE_ASSESSMENTS, arrayOf("payload_json"), null, null, null, null, "created_ms DESC", "120"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                runCatching { assessmentFromJson(JSONObject(cursor.getString(0))) }.onSuccess { list.add(it) }
            }
        }
        return list
    }

    private fun metricsToJson(m: DomainMetrics): JSONObject = JSONObject().apply {
        m.accuracy?.let { put("accuracy", it) }
        m.omissionRate?.let { put("omissionRate", it) }
        m.commissionRate?.let { put("commissionRate", it) }
        m.medianRtMs?.let { put("medianRtMs", it) }
        m.rtStandardDeviationMs?.let { put("rtStandardDeviationMs", it) }
        m.rtCoefficientOfVariation?.let { put("rtCoefficientOfVariation", it) }
        put("validTrialCount", m.validTrialCount)
        m.hitRate?.let { put("hitRate", it) }
        m.falseAlarmRate?.let { put("falseAlarmRate", it) }
        m.dPrime?.let { put("dPrime", it) }
        m.congruencyInterferenceMs?.let { put("congruencyInterferenceMs", it) }
        m.switchCostMs?.let { put("switchCostMs", it) }
        m.switchAccuracyCostPct?.let { put("switchAccuracyCostPct", it) }
        m.vigilanceDecrementPct?.let { put("vigilanceDecrementPct", it) }
        put("speedAccuracyTradeOff", m.speedAccuracyTradeOff)
        put("excludedTrialCount", m.excludedTrialCount)
        put("prematureCount", m.prematureCount)
        put("lateOutlierCount", m.lateOutlierCount)
        put("invalidTimestampCount", m.invalidTimestampCount)
        put("duplicateCount", m.duplicateCount)
        put("interruptedCount", m.interruptedCount)
    }

    private fun metricsFromJson(o: JSONObject): DomainMetrics = DomainMetrics(
        accuracy = optNullableDouble(o, "accuracy"),
        omissionRate = optNullableDouble(o, "omissionRate"),
        commissionRate = optNullableDouble(o, "commissionRate"),
        medianRtMs = optNullableDouble(o, "medianRtMs"),
        rtStandardDeviationMs = optNullableDouble(o, "rtStandardDeviationMs"),
        rtCoefficientOfVariation = optNullableDouble(o, "rtCoefficientOfVariation"),
        validTrialCount = o.optInt("validTrialCount", 0),
        hitRate = optNullableDouble(o, "hitRate"),
        falseAlarmRate = optNullableDouble(o, "falseAlarmRate"),
        dPrime = optNullableDouble(o, "dPrime"),
        congruencyInterferenceMs = optNullableDouble(o, "congruencyInterferenceMs"),
        switchCostMs = optNullableDouble(o, "switchCostMs"),
        switchAccuracyCostPct = optNullableDouble(o, "switchAccuracyCostPct"),
        vigilanceDecrementPct = optNullableDouble(o, "vigilanceDecrementPct"),
        speedAccuracyTradeOff = o.optBoolean("speedAccuracyTradeOff", false),
        excludedTrialCount = o.optInt("excludedTrialCount", 0),
        prematureCount = o.optInt("prematureCount", 0),
        lateOutlierCount = o.optInt("lateOutlierCount", 0),
        invalidTimestampCount = o.optInt("invalidTimestampCount", 0),
        duplicateCount = o.optInt("duplicateCount", 0),
        interruptedCount = o.optInt("interruptedCount", 0)
    )

    private fun assessmentToJson(a: AssessmentSessionRecord): JSONObject = JSONObject().apply {
        put("id", a.id)
        put("profileId", a.profileId)
        put("dateIso", a.dateIso)
        put("protocolId", a.protocolId)
        put("protocolVersion", a.protocolVersion)
        put("domain", a.domain.name)
        put("seed", a.seed)
        put("fixedDifficulty", a.fixedDifficulty.toDouble())
        put("completedFull", a.completedFull)
        put("interrupted", a.interrupted)
        put("inputMethod", a.inputMethod)
        put("deviceInfo", a.deviceInfo)
        put("isExperimentalBeta", a.isExperimentalBeta)
        put("condition", a.condition.name)
        put("metrics", metricsToJson(a.metrics))
    }

    private fun assessmentFromJson(o: JSONObject): AssessmentSessionRecord = AssessmentSessionRecord(
        id = o.getString("id"),
        profileId = o.optString("profileId", localProfileId),
        dateIso = o.getString("dateIso"),
        protocolId = o.getString("protocolId"),
        protocolVersion = o.optString("protocolVersion", "2.0.0"),
        domain = runCatching { CognitiveDomain.valueOf(o.getString("domain")) }
            .getOrDefault(CognitiveDomain.SUSTAINED_ATTENTION),
        seed = o.optLong("seed", 0L),
        fixedDifficulty = o.optDouble("fixedDifficulty", 3.0).toFloat(),
        completedFull = o.optBoolean("completedFull", true),
        interrupted = o.optBoolean("interrupted", false),
        inputMethod = o.optString("inputMethod", "TOUCH"),
        deviceInfo = o.optString("deviceInfo", deviceSummary),
        isExperimentalBeta = o.optBoolean("isExperimentalBeta", false),
        condition = runCatching { BaselineCondition.valueOf(o.optString("condition", BaselineCondition.COGNITIVE_ONLY.name)) }
            .getOrDefault(BaselineCondition.COGNITIVE_ONLY),
        metrics = metricsFromJson(o.getJSONObject("metrics"))
    )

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
        return JSONObject().apply {
            put("id", s.id)
            put("dateIso", s.dateIso)
            put("durationSec", s.durationSec)
            put("actualElapsedSec", s.actualElapsedSec)
            put("presetLabel", s.presetLabel)
            put("theme", s.theme.name)
            put("lanes", s.lanes)
            put("score", s.score)
            put("bestStreak", s.bestStreak)
            put("startingDifficulty", s.startingDifficulty)
            put("endingDifficulty", s.endingDifficulty)
            put("peakDifficulty", s.peakDifficulty)
            put("overallAccuracy", s.overallAccuracy)
            put("targetDetectionAccuracy", s.targetDetectionAccuracy)
            put("falseAlarmRate", s.falseAlarmRate)
            put("omissionRate", s.omissionRate)
            put("missedTargets", s.missedTargets)
            put("targetHits", s.targetHits)
            put("distractorFalseAlarms", s.distractorFalseAlarms)
            put("nogoErrors", s.nogoErrors)
            put("collisions", s.collisions)
            put("obstaclesDodged", s.obstaclesDodged)
            put("avgReactionTimeMs", s.avgReactionTimeMs)
            put("medianReactionTimeMs", s.medianReactionTimeMs)
            put("rtStdDevMs", s.rtStdDevMs)
            put("dPrime", s.dPrime)
            put("inGameTier", s.inGameTier)
            put("dualTaskBalance", s.dualTaskBalance)
            put("ruleSwitches", s.ruleSwitches)
            put("tapHits", s.tapHits)
            put("tapMisses", s.tapMisses)
            put("tapFalseAlarms", s.tapFalseAlarms)
            put("completedFullDuration", s.completedFullDuration)
            s.attentionScore?.let { put("attentionScore", it) }
            s.omissionsPct?.let { put("omissionsPct", it) }
            s.commissionsPct?.let { put("commissionsPct", it) }
            s.compositeZ?.let { put("compositeZ", it) }
            put("progressLabel", s.progressLabel)
            put("recommendedNextLevel", s.recommendedNextLevel)
            put("trialCount", s.trialCount)
            s.rtH1Mean?.let { put("rtH1Mean", it) }
            s.dPrimeH2?.let { put("dPrimeH2", it) }
            put("difficultyTimeline", tl)
        }
    }

    private fun optNullableDouble(o: JSONObject, key: String): Double? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key).takeIf { !it.isNaN() && !it.isInfinite() } else null

    private fun optNullableInt(o: JSONObject, key: String): Int? =
        if (o.has(key) && !o.isNull(key)) o.optInt(key) else null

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
                        phase = runCatching { SessionPhase.valueOf(p.getString("phase")) }
                            .getOrDefault(SessionPhase.TRAINING)
                    )
                )
            }
        }
        return SessionRecord(
            id = o.getString("id"),
            dateIso = o.getString("dateIso"),
            durationSec = o.getInt("durationSec"),
            actualElapsedSec = o.getInt("actualElapsedSec"),
            presetLabel = o.getString("presetLabel"),
            theme = runCatching { TrackTheme.valueOf(o.getString("theme")) }
                .getOrDefault(TrackTheme.OBSIDIAN),
            lanes = o.optInt("lanes", 5),
            score = o.getInt("score"),
            bestStreak = o.optInt("bestStreak", 0),
            startingDifficulty = o.getDouble("startingDifficulty"),
            endingDifficulty = o.getDouble("endingDifficulty"),
            peakDifficulty = o.getDouble("peakDifficulty"),
            overallAccuracy = o.getInt("overallAccuracy"),
            targetDetectionAccuracy = o.getInt("targetDetectionAccuracy"),
            falseAlarmRate = o.getInt("falseAlarmRate"),
            omissionRate = o.optInt("omissionRate", 0),
            missedTargets = o.getInt("missedTargets"),
            targetHits = o.getInt("targetHits"),
            distractorFalseAlarms = o.getInt("distractorFalseAlarms"),
            nogoErrors = o.getInt("nogoErrors"),
            collisions = o.getInt("collisions"),
            obstaclesDodged = o.optInt("obstaclesDodged", 0),
            avgReactionTimeMs = o.getInt("avgReactionTimeMs"),
            medianReactionTimeMs = o.optInt("medianReactionTimeMs", 0),
            rtStdDevMs = o.optInt("rtStdDevMs", 0),
            dPrime = o.optDouble("dPrime", 0.0),
            inGameTier = o.optString("inGameTier", "Consistent"),
            dualTaskBalance = o.optInt("dualTaskBalance", 0),
            ruleSwitches = o.optInt("ruleSwitches", 0),
            tapHits = o.optInt("tapHits", 0),
            tapMisses = o.optInt("tapMisses", 0),
            tapFalseAlarms = o.optInt("tapFalseAlarms", 0),
            difficultyTimeline = tl,
            completedFullDuration = o.optBoolean("completedFullDuration", true),
            attentionScore = optNullableInt(o, "attentionScore"),
            omissionsPct = optNullableDouble(o, "omissionsPct"),
            commissionsPct = optNullableDouble(o, "commissionsPct"),
            compositeZ = optNullableDouble(o, "compositeZ"),
            progressLabel = o.optString("progressLabel", "Not enough data"),
            recommendedNextLevel = o.optInt("recommendedNextLevel", 1).coerceIn(1, 10),
            trialCount = o.optInt("trialCount", 0),
            rtH1Mean = optNullableDouble(o, "rtH1Mean"),
            dPrimeH2 = optNullableDouble(o, "dPrimeH2")
        )
    }

    companion object {
        private const val DB_NAME = "focusdrive_local.db"
        private const val DB_VERSION = 2
        private const val TABLE_SESSIONS = "sessions"
        private const val TABLE_ASSESSMENTS = "assessment_sessions"
        private const val TABLE_TRIALS = "cognitive_trials"
        private const val TABLE_DERIVED = "derived_scores"
        private const val TABLE_MOTOR = "motor_baselines"
        private const val PREFS_NAME = "focusdrive_prefs"
    }
}
