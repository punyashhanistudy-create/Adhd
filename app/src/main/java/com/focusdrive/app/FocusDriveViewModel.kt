package com.focusdrive.app

import android.app.Application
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MainUiState(
    val screen: ScreenId = ScreenId.WELCOME,
    val selectedPreset: SessionPreset = SESSION_PRESETS[0],
    val theme: TrackTheme = TrackTheme.OBSIDIAN,
    val hud: HudSnapshot = HudSnapshot(),
    val latestResult: SessionRecord? = null,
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
    val profile: StateFlow<UserProfile> = repository.profile
    val settings: StateFlow<AppSettings> = repository.settings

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
        _uiState.update { it.copy(screen = ScreenId.PLAYING) }
        renderer.startSession(config)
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

    fun clearAllHistory() = repository.clearAllSessions()

    fun exportCsvString(): String = Analytics.sessionsToCsv(repository.sessions.value)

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
