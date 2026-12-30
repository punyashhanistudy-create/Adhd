package com.focusdrive.app

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import com.focusdrive.app.data.LocalRepository
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.HudSnapshot
import com.focusdrive.app.game.SESSION_PRESETS
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.game.SessionConfig
import com.focusdrive.app.game.SessionPreset
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.SoundHaptics
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import com.focusdrive.app.gl.FocusDriveRenderer
import com.focusdrive.app.sensor.RotationVectorTiltController
import com.focusdrive.assessment.AssessmentProtocol
import com.focusdrive.assessment.AssessmentProtocols
import com.focusdrive.assessment.AssessmentStimulusItem
import com.focusdrive.cognitive.AppMode
import com.focusdrive.cognitive.BaselineCondition
import com.focusdrive.cognitive.CognitiveDomain
import com.focusdrive.cognitive.CognitiveScoring
import com.focusdrive.cognitive.CognitiveTrial
import com.focusdrive.cognitive.StimulusEvent
import com.focusdrive.persistence.AssessmentSessionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class AssessmentRunnerUiState(
    val protocol: AssessmentProtocol = AssessmentProtocols.CPT_SUSTAINED,
    val sessionId: String = "",
    val seed: Long = 0L,
    val awaitingIntro: Boolean = true,
    val currentIndex: Int = 0,
    val totalItems: Int = 0,
    val scoredCompleted: Int = 0,
    val inGap: Boolean = false,
    val currentItem: AssessmentStimulusItem? = null
)

data class MainUiState(
    val screen: ScreenId = ScreenId.WELCOME,
    val appMode: AppMode = AppMode.TRAINING,
    val selectedPreset: SessionPreset = SESSION_PRESETS[0],
    val theme: TrackTheme = TrackTheme.OBSIDIAN,
    val hud: HudSnapshot = HudSnapshot(),
    val latestResult: SessionRecord? = null,
    val assessmentRunner: AssessmentRunnerUiState = AssessmentRunnerUiState(),
    val latestAssessment: AssessmentSessionRecord? = null,
    val tiltStatusMessage: String = "Rotation vector sensor ready"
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
            tiltStatusMessage = tiltController.activeSensorLabel
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val sessions: StateFlow<List<SessionRecord>> = repository.sessions
    val assessments: StateFlow<List<AssessmentSessionRecord>> = repository.assessments
    val profile: StateFlow<UserProfile> = repository.profile
    val settings: StateFlow<AppSettings> = repository.settings

    private var activeSequence: List<AssessmentStimulusItem> = emptyList()
    private val recordedAssessmentTrials = mutableListOf<CognitiveTrial>()
    private var currentStimulusOnsetMs: Long = 0L
    private var currentTrialResponded: Boolean = false

    val renderer = FocusDriveRenderer(
        tiltController = tiltController,
        soundHaptics = soundHaptics,
        onHudUpdate = { snap ->
            _uiState.update { it.copy(hud = snap) }
        },
        onSessionComplete = { record ->
            repository.saveSession(record)
            val nextLv = record.recommendedNextLevel.coerceIn(1, 10)
            val currentSettings = repository.settings.value
            if (currentSettings.startingDifficulty != nextLv) {
                repository.saveSettings(currentSettings.copy(startingDifficulty = nextLv))
            }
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
        renderer.updateSettings(next)
        val msg = when (next.controlMode) {
            ControlMode.TILT -> {
                val started = tiltController.start()
                if (started) tiltController.activeSensorLabel else "Motion sensor unavailable — touch active"
            }
            ControlMode.KEYBOARD -> {
                tiltController.stop()
                "Keyboard (Arrow / A-D) & touch controls active"
            }
            ControlMode.TOUCH -> {
                tiltController.stop()
                "Touch & drag controls active"
            }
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

    // ---- Training Mode (Adaptive 3D Game) ----

    fun startSession() {
        val state = _uiState.value
        val s = repository.settings.value
        if (s.controlMode == ControlMode.TILT) {
            tiltController.start()
        }
        val level = s.startingDifficulty.coerceIn(1, 10)
        val priorSessions = repository.sessions.value
        val config = SessionConfig(
            durationSec = state.selectedPreset.durationSec,
            presetLabel = state.selectedPreset.label,
            theme = state.theme,
            lanes = s.lanes,
            startingDifficulty = level,
            settings = s,
            baselineScore = Analytics.computeBaselineScore(priorSessions, level),
            selfReferenceNorms = Analytics.computeSelfReference(priorSessions, level)
        )
        _uiState.update { it.copy(appMode = AppMode.TRAINING, screen = ScreenId.PLAYING) }
        renderer.startSession(config)
    }

    // ---- Assessment Mode (Standardised, Fixed Protocol, Monotonic Timing) ----

    fun openAssessmentProtocol(protocol: AssessmentProtocol) {
        val seed = protocol.defaultSeed
        activeSequence = AssessmentProtocols.generateSequence(protocol, seed)
        recordedAssessmentTrials.clear()
        currentTrialResponded = false
        val sessionId = "as_${protocol.id}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        _uiState.update {
            it.copy(
                appMode = AppMode.ASSESSMENT,
                screen = ScreenId.ASSESSMENT_RUNNER,
                assessmentRunner = AssessmentRunnerUiState(
                    protocol = protocol,
                    sessionId = sessionId,
                    seed = seed,
                    awaitingIntro = true,
                    currentIndex = 0,
                    totalItems = activeSequence.size,
                    scoredCompleted = 0,
                    inGap = false,
                    currentItem = activeSequence.firstOrNull()
                )
            )
        }
    }

    fun beginAssessmentTrials() {
        val first = activeSequence.firstOrNull() ?: return
        currentStimulusOnsetMs = SystemClock.elapsedRealtime()
        currentTrialResponded = false
        _uiState.update {
            it.copy(
                assessmentRunner = it.assessmentRunner.copy(
                    awaitingIntro = false,
                    currentIndex = 0,
                    inGap = false,
                    currentItem = first
                )
            )
        }
    }

    fun submitAssessmentResponse(action: String) {
        val runner = _uiState.value.assessmentRunner
        val item = runner.currentItem ?: return
        if (runner.awaitingIntro || runner.inGap || currentTrialResponded) return
        val nowMs = SystemClock.elapsedRealtime()
        val rt = (nowMs - currentStimulusOnsetMs).coerceAtLeast(0L)
        currentTrialResponded = true

        val isCorrect = item.responseExpected && action == item.expectedAction
        recordAssessmentItem(runner, item, nowMs, rt, action, isCorrect, valid = true)
        moveToAssessmentGapOrNext()
    }

    fun onAssessmentWindowTick() {
        val runner = _uiState.value.assessmentRunner
        if (runner.awaitingIntro) return
        if (runner.inGap) {
            val nextIdx = runner.currentIndex + 1
            if (nextIdx >= activeSequence.size) {
                finalizeAssessment(interrupted = false)
                return
            }
            currentStimulusOnsetMs = SystemClock.elapsedRealtime()
            currentTrialResponded = false
            val nextItem = activeSequence[nextIdx]
            _uiState.update {
                it.copy(
                    assessmentRunner = runner.copy(
                        currentIndex = nextIdx,
                        inGap = false,
                        currentItem = nextItem,
                        scoredCompleted = recordedAssessmentTrials.count { t -> !t.isPractice }
                    )
                )
            }
        } else {
            val item = runner.currentItem ?: return
            if (!currentTrialResponded) {
                val correct = !item.responseExpected
                recordAssessmentItem(runner, item, null, null, null, correct, valid = true)
            }
            moveToAssessmentGapOrNext()
        }
    }

    private fun moveToAssessmentGapOrNext() {
        val runner = _uiState.value.assessmentRunner
        if (runner.currentIndex + 1 >= activeSequence.size) {
            finalizeAssessment(interrupted = false)
            return
        }
        _uiState.update {
            it.copy(
                assessmentRunner = runner.copy(
                    inGap = true,
                    scoredCompleted = recordedAssessmentTrials.count { t -> !t.isPractice }
                )
            )
        }
    }

    fun abortAssessment() {
        val runner = _uiState.value.assessmentRunner
        if (runner.awaitingIntro) {
            navigate(ScreenId.ASSESSMENT_HUB)
            return
        }
        val item = runner.currentItem
        if (item != null && !currentTrialResponded && !runner.inGap && !item.isPractice) {
            recordAssessmentItem(runner, item, null, null, null, false, valid = false)
        }
        finalizeAssessment(interrupted = true)
    }

    private fun recordAssessmentItem(
        runner: AssessmentRunnerUiState,
        item: AssessmentStimulusItem,
        responseTsMs: Long?,
        responseMs: Long?,
        actualResponse: String?,
        correct: Boolean,
        valid: Boolean
    ) {
        val protocol = runner.protocol
        val trial = CognitiveTrial(
            id = "${runner.sessionId}_t${item.index}",
            domain = item.domain,
            type = item.trialType,
            onsetMs = currentStimulusOnsetMs,
            responseMs = responseMs,
            responseExpected = item.responseExpected,
            correct = correct,
            gameSpeed = 0f,
            objectDensity = 1f,
            difficulty = protocol.fixedDifficulty,
            valid = valid,
            sessionId = runner.sessionId,
            mode = AppMode.ASSESSMENT,
            protocolVersion = protocol.version,
            isPractice = item.isPractice,
            blockIndex = item.blockIndex,
            responseTimestampMs = responseTsMs,
            distractorPresent = item.distractorPresent,
            inputMethod = repository.settings.value.controlMode.name,
            deviceInfo = repository.deviceSummary,
            condition = BaselineCondition.COGNITIVE_ONLY,
            stimulus = StimulusEvent(
                objectId = "stim_${item.index}",
                stimulusType = item.trialType,
                colour = "#%06X".format(0xFFFFFFL and item.colourHex),
                shape = item.glyphLabel,
                direction = item.expectedAction,
                isTarget = item.responseExpected,
                isDistractor = item.distractorPresent,
                isHazard = false,
                taskRule = item.ruleLabel,
                onsetMonotonicMs = currentStimulusOnsetMs,
                expectedResponse = item.expectedAction,
                actualResponse = actualResponse
            )
        )
        recordedAssessmentTrials.add(trial)
    }

    private fun finalizeAssessment(interrupted: Boolean) {
        val runner = _uiState.value.assessmentRunner
        val protocol = runner.protocol
        val snapshot = recordedAssessmentTrials.toList()
        val metrics = CognitiveScoring.calculate(snapshot)
        val record = AssessmentSessionRecord(
            id = runner.sessionId,
            profileId = repository.localProfileId,
            dateIso = Analytics.nowIsoUtc(),
            protocolId = protocol.id,
            protocolVersion = protocol.version,
            domain = protocol.domain,
            seed = runner.seed,
            fixedDifficulty = protocol.fixedDifficulty,
            completedFull = !interrupted,
            interrupted = interrupted,
            inputMethod = repository.settings.value.controlMode.name,
            deviceInfo = repository.deviceSummary,
            isExperimentalBeta = protocol.isExperimentalBeta,
            condition = BaselineCondition.COGNITIVE_ONLY,
            metrics = metrics
        )
        repository.saveAssessmentResult(record, snapshot)
        _uiState.update {
            it.copy(
                latestAssessment = record,
                screen = ScreenId.ASSESSMENT_RESULTS
            )
        }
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
        navigate(ScreenId.WELCOME)
    }

    fun deleteSession(id: String) = repository.deleteSession(id)

    fun deleteAssessment(id: String) = repository.deleteAssessment(id)

    fun clearAllHistory() = repository.clearAllSessions()

    fun storedTrialCount(): Int = repository.countStoredTrials()

    fun exportCsvString(): String = Analytics.sessionsToCsv(repository.sessions.value)

    fun exportAssessmentsCsvString(): String = repository.exportAssessmentsCsv()

    fun exportJsonString(): String = repository.exportBackupJson()

    fun onAppPause() {
        if (_uiState.value.screen == ScreenId.PLAYING) {
            renderer.pause()
        }
        tiltController.stop()
    }

    fun onAppResume() {
        if (repository.settings.value.controlMode == ControlMode.TILT) {
            tiltController.start()
        }
    }

    override fun onCleared() {
        tiltController.stop()
        soundHaptics.release()
        super.onCleared()
    }
}
