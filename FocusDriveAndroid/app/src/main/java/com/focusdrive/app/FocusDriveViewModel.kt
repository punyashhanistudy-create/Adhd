package com.focusdrive.app

import android.app.Application
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusdrive.app.data.LocalRepository
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ConsentRecord
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.FocusSessionEngine
import com.focusdrive.app.game.FocusTimerPhase
import com.focusdrive.app.game.FocusTimerState
import com.focusdrive.app.game.HudSnapshot
import com.focusdrive.app.game.ResearchLaunchConfig
import com.focusdrive.app.game.ResearchManager
import com.focusdrive.app.game.RoutineItem
import com.focusdrive.app.game.SESSION_PRESETS
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.game.SessionConfig
import com.focusdrive.app.game.SessionPreset
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.SoundHaptics
import com.focusdrive.app.game.SubTask
import com.focusdrive.app.game.TaskItem
import com.focusdrive.app.game.TaskPriority
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import com.focusdrive.app.game.WorkingMemoryEngine
import com.focusdrive.app.gl.FocusDriveRenderer
import com.focusdrive.app.notifications.FocusReminderWorker
import com.focusdrive.app.sensor.RotationVectorTiltController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val screen: ScreenId = ScreenId.HOME,
    val selectedPreset: SessionPreset = SESSION_PRESETS[0],
    val theme: TrackTheme = TrackTheme.OBSIDIAN,
    val hud: HudSnapshot = HudSnapshot(),
    val latestResult: SessionRecord? = null,
    val tiltStatusMessage: String = "Rotation vector sensor ready",
    val focusTimer: FocusTimerState = FocusTimerState(),
    val showWmDialog: Boolean = false
)

class FocusDriveViewModel(application: Application) : AndroidViewModel(application) {
    val repository = LocalRepository(application)
    val tiltController = RotationVectorTiltController(application)
    val soundHaptics = SoundHaptics(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            selectedPreset = SESSION_PRESETS.find { it.durationSec == repository.profile.value.preferredDurationSec }
                ?: SESSION_PRESETS[0],
            theme = repository.profile.value.preferredTheme,
            tiltStatusMessage = tiltController.activeSensorLabel,
            focusTimer = FocusTimerState(
                plannedFocusMinutes = repository.settings.value.personalisation.preferredFocusMinutes,
                plannedBreakMinutes = repository.settings.value.personalisation.preferredBreakMinutes,
                remainingSec = repository.settings.value.personalisation.preferredFocusMinutes * 60
            )
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val sessions = repository.sessions
    val tasks = repository.tasks
    val routines = repository.routines
    val focusLogs = repository.focusLogs
    val consents = repository.consents
    val auditLogs = repository.auditLogs
    val wmSummaries = repository.wmSummaries
    val profile = repository.profile
    val settings = repository.settings
    val participantId = repository.participantId

    private var focusTickerJob: Job? = null
    private var lastConfig: SessionConfig? = null

    val renderer = FocusDriveRenderer(
        tiltController = tiltController,
        soundHaptics = soundHaptics,
        onHudUpdate = { snap ->
            _uiState.update { it.copy(hud = snap) }
        },
        onSessionComplete = { record, rawEvents ->
            repository.saveSession(record, rawEvents)
            _uiState.update {
                it.copy(latestResult = record, screen = ScreenId.RESULTS)
            }
        }
    )

    init {
        soundHaptics.soundEnabled = repository.settings.value.soundEnabled
        soundHaptics.hapticsEnabled = repository.settings.value.hapticsEnabled
        if (repository.settings.value.controlMode == ControlMode.TILT) {
            tiltController.start()
        }
        renderer.setPreviewTheme(repository.profile.value.preferredTheme, repository.settings.value.lanes)
        FocusReminderWorker.scheduleOrCancel(
            application,
            repository.settings.value.gentleRemindersEnabled,
            repository.settings.value.reminderIntervalHours
        )
    }

    /** Detects Android system "remove animations" / animator scale = 0 preference. */
    private fun systemReducedMotion(): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                getApplication<Application>().contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }

    private fun currentDisplayRefreshRateHz(): Float {
        return runCatching {
            val wm = getApplication<Application>().getSystemService(WindowManager::class.java)
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.refreshRate ?: 60f
        }.getOrDefault(60f)
    }

    private fun effectiveSettings(base: AppSettings): AppSettings {
        return if (systemReducedMotion()) base.copy(reducedMotion = true) else base
    }

    fun navigate(screen: ScreenId) {
        _uiState.update { it.copy(screen = screen) }
    }

    fun selectPreset(preset: SessionPreset) {
        _uiState.update { it.copy(selectedPreset = preset) }
    }

    fun selectTheme(theme: TrackTheme) {
        _uiState.update { it.copy(theme = theme) }
        renderer.setPreviewTheme(theme, repository.settings.value.lanes)
    }

    fun updateSettings(next: AppSettings) {
        repository.saveSettings(next)
        renderer.updateSettings(effectiveSettings(next))
        FocusReminderWorker.scheduleOrCancel(
            getApplication(),
            next.gentleRemindersEnabled,
            next.reminderIntervalHours
        )
        val msg = if (next.controlMode == ControlMode.TILT) {
            val started = tiltController.start()
            if (started) tiltController.activeSensorLabel else "Motion sensor unavailable — touch active"
        } else {
            tiltController.stop()
            "Touch controls active"
        }
        _uiState.update { it.copy(tiltStatusMessage = msg) }
        renderer.setPreviewTheme(_uiState.value.theme, next.lanes)
    }

    fun saveProfile(next: UserProfile) {
        repository.saveProfile(next)
        val matched = SESSION_PRESETS.find { it.durationSec == next.preferredDurationSec }
        _uiState.update {
            it.copy(
                theme = next.preferredTheme,
                selectedPreset = matched ?: it.selectedPreset
            )
        }
        renderer.setPreviewTheme(next.preferredTheme, repository.settings.value.lanes)
    }

    private fun personalBestPoints(): Int = repository.sessions.value.maxOfOrNull { it.focusPoints } ?: 0
    private fun lastSessionPoints(): Int = repository.sessions.value.firstOrNull()?.focusPoints ?: 0

    /** Practice mode session — no participant ID or consent required. */
    fun startSession() {
        val state = _uiState.value
        val s = effectiveSettings(repository.settings.value)
        if (s.controlMode == ControlMode.TILT) tiltController.start()
        val seed = System.nanoTime() xor UUID.randomUUID().mostSignificantBits
        val config = SessionConfig(
            sessionId = "fd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            durationSec = state.selectedPreset.durationSec,
            presetLabel = state.selectedPreset.label,
            theme = state.theme,
            lanes = s.lanes,
            startingDifficulty = s.startingDifficulty.toDouble(),
            settings = s,
            seed = seed,
            isResearchSession = false,
            participantId = null,
            consentConfirmed = false,
            studyArm = "practice",
            visit = "practice",
            protocolVersion = ResearchManager.PROTOCOL_VERSION,
            fixedDifficultyLevel = null,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidApiLevel = Build.VERSION.SDK_INT,
            startTimeUtc = Analytics.nowIsoUtc(),
            displayRefreshRateHz = currentDisplayRefreshRateHz(),
            personalBestPoints = personalBestPoints(),
            lastSessionPoints = lastSessionPoints()
        )
        lastConfig = config
        _uiState.update { it.copy(screen = ScreenId.PLAYING) }
        renderer.startSession(config)
    }

    /** Research mode session — strictly gated on consent confirmation checkbox. */
    fun startResearchSession(launch: ResearchLaunchConfig) {
        if (!launch.consentConfirmed) return
        val pid = launch.participantId.trim().ifBlank { repository.participantId.value }
        val s = effectiveSettings(
            repository.settings.value.copy(
                tapPromptsEnabled = launch.enableTapPrompts,
                workingMemoryEnabled = launch.enableWorkingMemory
            )
        )
        if (s.controlMode == ControlMode.TILT) tiltController.start()

        val parsedSeed = ResearchManager.parseOptionalSeed(launch.optionalSeedText)
        val seed = parsedSeed ?: (System.nanoTime() xor UUID.randomUUID().mostSignificantBits)
        val locked = launch.fixedDifficultyLevel?.coerceIn(1.0, 10.0)
        val modeLabel = if (locked != null) "fixed_lv_%.1f".format(locked) else "adaptive_staircase"

        repository.saveConsent(
            ResearchManager.createConsentRecord(
                participantId = pid,
                protocolId = modeLabel,
                protocolVersion = ResearchManager.PROTOCOL_VERSION,
                allowLocalExport = true
            )
        )

        val config = SessionConfig(
            sessionId = "fdr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            durationSec = launch.durationSec.coerceIn(60, 1800),
            presetLabel = if (locked != null) "Research Fixed Lv %.1f".format(locked) else "Research Staircase",
            theme = TrackTheme.OBSIDIAN,
            lanes = 5,
            startingDifficulty = locked ?: 1.0,
            settings = s,
            seed = seed,
            isResearchSession = true,
            participantId = pid,
            consentConfirmed = true,
            studyArm = launch.studyArm,
            visit = launch.visit,
            protocolId = modeLabel,
            protocolVersion = ResearchManager.PROTOCOL_VERSION,
            fixedDifficultyLevel = locked,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidApiLevel = Build.VERSION.SDK_INT,
            startTimeUtc = Analytics.nowIsoUtc(),
            displayRefreshRateHz = currentDisplayRefreshRateHz(),
            personalBestPoints = personalBestPoints(),
            lastSessionPoints = lastSessionPoints()
        )
        lastConfig = config
        _uiState.update { it.copy(screen = ScreenId.PLAYING) }
        renderer.startSession(config)
    }

    fun restartLastSession() {
        val prev = lastConfig
        if (prev?.isResearchSession == true && prev.consentConfirmed) {
            startResearchSession(
                ResearchLaunchConfig(
                    participantId = prev.participantId ?: repository.participantId.value,
                    consentConfirmed = true,
                    studyArm = prev.studyArm,
                    visit = prev.visit,
                    durationSec = prev.durationSec,
                    fixedDifficultyLevel = prev.fixedDifficultyLevel,
                    optionalSeedText = prev.seed.toString(),
                    enableWorkingMemory = prev.settings.workingMemoryEnabled,
                    enableTapPrompts = prev.settings.tapPromptsEnabled
                )
            )
            return
        }
        startSession()
    }

    fun recenterTilt() {
        tiltController.recenter()
        _uiState.update { it.copy(tiltStatusMessage = "Tilt recentered (neutral set)") }
    }

    fun togglePause() {
        if (_uiState.value.hud.isPaused) renderer.resume() else renderer.pause()
    }

    fun toggleMute() {
        updateSettings(repository.settings.value.copy(soundEnabled = !repository.settings.value.soundEnabled))
    }

    fun endAndSave() = renderer.finishSession(false)

    fun quitHome() {
        renderer.returnToTitle()
        navigate(ScreenId.HOME)
    }

    // --- Everyday Functioning Actions ---

    fun addTask(title: String, priority: TaskPriority, estimateMinutes: Int, firstStep: String) {
        if (title.isBlank()) return
        val subtasks = if (firstStep.isNotBlank()) {
            listOf(SubTask("st_${UUID.randomUUID().toString().take(6)}", firstStep.trim(), false))
        } else {
            emptyList()
        }
        repository.saveTask(
            TaskItem(
                id = "tsk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}",
                title = title.trim(),
                priority = priority,
                estimatedMinutes = estimateMinutes.coerceIn(5, 240),
                subtasks = subtasks
            )
        )
    }

    fun toggleTaskComplete(task: TaskItem) {
        val done = !task.completed
        repository.saveTask(
            task.copy(
                completed = done,
                completedMs = if (done) System.currentTimeMillis() else null
            )
        )
    }

    fun addSubTask(task: TaskItem, title: String) {
        if (title.isBlank()) return
        val sub = SubTask("st_${UUID.randomUUID().toString().take(6)}", title.trim(), false)
        repository.saveTask(task.copy(subtasks = task.subtasks + sub))
    }

    fun toggleSubTask(task: TaskItem, subTaskId: String) {
        val updated = task.subtasks.map {
            if (it.id == subTaskId) it.copy(done = !it.done) else it
        }
        repository.saveTask(task.copy(subtasks = updated))
    }

    fun updateTaskResumeCue(task: TaskItem, cue: String) {
        repository.saveTask(task.copy(resumeCue = cue.trim()))
    }

    fun deleteTask(id: String) = repository.deleteTask(id)

    fun toggleRoutine(item: RoutineItem) {
        repository.saveRoutine(item.copy(completedToday = !item.completedToday))
    }

    fun addRoutine(title: String, timeOfDay: String, durationMinutes: Int) {
        if (title.isBlank()) return
        repository.saveRoutine(
            RoutineItem(
                id = "rtn_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                title = title.trim(),
                timeOfDay = timeOfDay,
                durationMinutes = durationMinutes.coerceIn(1, 90),
                completedToday = false
            )
        )
    }

    fun resetRoutinesToday() = repository.resetRoutinesToday()

    // --- Focus & Self-Regulation Timer Actions ---

    fun startFocusBlock(taskTitle: String, focusMinutes: Int, breakMinutes: Int) {
        focusTickerJob?.cancel()
        val next = FocusSessionEngine.start(taskTitle, focusMinutes, breakMinutes)
        _uiState.update { it.copy(focusTimer = next) }
        focusTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                var shouldStop = false
                _uiState.update { st ->
                    val ticked = FocusSessionEngine.tick(st.focusTimer, 1)
                    if (ticked.phase == FocusTimerPhase.COMPLETE && st.focusTimer.phase != FocusTimerPhase.COMPLETE) {
                        val log = FocusSessionEngine.toLogRecord(
                            ticked,
                            "foc_${System.currentTimeMillis()}",
                            Analytics.nowIsoUtc()
                        )
                        repository.saveFocusLog(log)
                        soundHaptics.playSessionComplete()
                        shouldStop = true
                    }
                    st.copy(focusTimer = ticked)
                }
                if (shouldStop) break
            }
        }
    }

    fun pauseOrResumeFocus() {
        _uiState.update { st ->
            val updated = when (st.focusTimer.phase) {
                FocusTimerPhase.FOCUS, FocusTimerPhase.BREAK -> FocusSessionEngine.pause(st.focusTimer)
                FocusTimerPhase.PAUSED -> FocusSessionEngine.resume(st.focusTimer)
                else -> st.focusTimer
            }
            st.copy(focusTimer = updated)
        }
    }

    fun logFocusInterruption(note: String) {
        _uiState.update { st ->
            st.copy(focusTimer = FocusSessionEngine.logInterruption(st.focusTimer, note))
        }
    }

    fun endFocusBlockAndSave() {
        focusTickerJob?.cancel()
        val current = _uiState.value.focusTimer
        if (current.elapsedFocusSec >= 15) {
            repository.saveFocusLog(
                FocusSessionEngine.toLogRecord(
                    current,
                    "foc_${System.currentTimeMillis()}",
                    Analytics.nowIsoUtc()
                )
            )
        }
        val p = repository.settings.value.personalisation
        _uiState.update {
            it.copy(
                focusTimer = FocusTimerState(
                    plannedFocusMinutes = p.preferredFocusMinutes,
                    plannedBreakMinutes = p.preferredBreakMinutes,
                    remainingSec = p.preferredFocusMinutes * 60
                )
            )
        }
    }

    // --- Standalone Working Memory Dialog ---

    fun openWorkingMemoryDialog(show: Boolean) {
        _uiState.update { it.copy(showWmDialog = show) }
    }

    fun saveWorkingMemoryRun(nLevel: Int, hits: Int, misses: Int, fa: Int, cr: Int, rts: List<Int>) {
        val summary = WorkingMemoryEngine.buildSummary(
            id = "wm_${System.currentTimeMillis()}",
            dateIso = Analytics.nowIsoUtc(),
            nLevel = nLevel,
            hits = hits,
            misses = misses,
            falseAlarms = fa,
            correctRejects = cr,
            reactionTimesMs = rts
        )
        repository.saveWorkingMemorySummary(summary)
    }

    // --- Research Infrastructure Actions ---

    fun revokeConsent(record: ConsentRecord) = repository.revokeConsent(record)

    fun rotateParticipantId() = repository.rotateParticipantId()

    suspend fun exportSessionsCsv(): String {
        repository.logAudit("export", "Exported session summaries CSV (${repository.sessions.value.size} rows)")
        return Analytics.sessionsToCsv(repository.sessions.value)
    }

    suspend fun exportRawEventsCsv(): String = repository.exportRawEventsCsv()

    suspend fun exportResearchBundleJson(): String = repository.exportResearchBundleJson()

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun deleteSession(id: String) = repository.deleteSession(id)

    fun clearAllHistory() = repository.clearAllSessions()

    fun onAppPause() {
        if (_uiState.value.screen == ScreenId.PLAYING) renderer.pause()
        tiltController.stop()
    }

    fun onAppResume() {
        if (repository.settings.value.controlMode == ControlMode.TILT) tiltController.start()
    }

    override fun onCleared() {
        focusTickerJob?.cancel()
        tiltController.stop()
        super.onCleared()
    }
}
