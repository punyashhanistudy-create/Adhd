package com.focusdrive.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.focusdrive.app.game.AdaptivePoint
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class LocalRepository(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _sessions = MutableStateFlow<List<SessionRecord>>(emptyList())
    val sessions: StateFlow<List<SessionRecord>> = _sessions.asStateFlow()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        _sessions.value = queryAllSessions()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SESSIONS (
                id TEXT PRIMARY KEY,
                created_ms INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SESSIONS")
        onCreate(db)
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
        writableDatabase.delete(TABLE_SESSIONS, "id = ?", arrayOf(id))
        _sessions.value = queryAllSessions()
    }

    fun clearAllSessions() {
        writableDatabase.delete(TABLE_SESSIONS, null, null)
        _sessions.value = emptyList()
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

    fun exportBackupJson(): String {
        val root = JSONObject()
        val arr = JSONArray()
        _sessions.value.forEach { arr.put(sessionToJson(it)) }
        root.put("profile", JSONObject().apply {
            put("displayName", _profile.value.displayName)
            put("focusGoal", _profile.value.focusGoal)
            put("preferredDurationSec", _profile.value.preferredDurationSec)
            put("preferredTheme", _profile.value.preferredTheme.name)
        })
        root.put("sessions", arr)
        return root.toString(2)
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
            TABLE_SESSIONS,
            arrayOf("payload_json"),
            null,
            null,
            null,
            null,
            "created_ms DESC",
            "120"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                runCatching {
                    sessionFromJson(JSONObject(cursor.getString(0)))
                }.onSuccess { list.add(it) }
            }
        }
        return list
    }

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

    private fun optNullableDouble(o: JSONObject, key: String): Double? {
        return if (o.has(key) && !o.isNull(key)) o.optDouble(key).takeIf { !it.isNaN() && !it.isInfinite() } else null
    }

    private fun optNullableInt(o: JSONObject, key: String): Int? {
        return if (o.has(key) && !o.isNull(key)) o.optInt(key) else null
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
        private const val DB_VERSION = 1
        private const val TABLE_SESSIONS = "sessions"
        private const val PREFS_NAME = "focusdrive_prefs"
    }
}
