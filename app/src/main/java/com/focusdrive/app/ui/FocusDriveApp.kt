package com.focusdrive.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusdrive.app.FocusDriveViewModel
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.gl.FocusDriveGlView

@Composable
fun FocusDriveApp(
    glView: FocusDriveGlView,
    viewModel: FocusDriveViewModel
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    BackHandler(enabled = ui.screen != ScreenId.WELCOME) {
        when (ui.screen) {
            ScreenId.PLAYING -> viewModel.togglePause()
            ScreenId.RESULTS -> viewModel.quitHome()
            else -> viewModel.navigate(ScreenId.WELCOME)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        when (ui.screen) {
            ScreenId.WELCOME -> WelcomeScreen(
                profile = profile,
                sessionCount = sessions.size,
                onStartQuick = viewModel::startSession,
                onNavigate = viewModel::navigate
            )
            ScreenId.SELECT -> SelectSessionScreen(
                selectedPreset = ui.selectedPreset,
                theme = ui.theme,
                settings = settings,
                onSelectPreset = viewModel::selectPreset,
                onSelectTheme = viewModel::selectTheme,
                onUpdateSettings = viewModel::updateSettings,
                onBegin = viewModel::startSession,
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.INSTRUCTIONS -> InstructionsScreen(
                onStart = { viewModel.navigate(ScreenId.SELECT) },
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.PROFILE -> ProfileScreen(
                profile = profile,
                sessions = sessions,
                onSave = viewModel::saveProfile,
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.PLAYING -> GameplayHud(
                hud = ui.hud,
                settings = settings,
                onSteerCenter = { viewModel.renderer.steer(0) },
                onSteerHoldStart = { viewModel.renderer.setSteerHold(it) },
                onSteerHoldEnd = { viewModel.renderer.setSteerHold(0) },
                onRecenterTilt = viewModel::recenterTilt,
                onTapPrompt = { viewModel.renderer.handleTapPrompt() },
                onPauseToggle = viewModel::togglePause,
                onMuteToggle = viewModel::toggleMute,
                onRestart = viewModel::startSession,
                onEndAndSave = viewModel::endAndSave,
                onQuitHome = viewModel::quitHome
            )
            ScreenId.RESULTS -> {
                val res = ui.latestResult
                if (res != null) {
                    ResultsScreen(
                        session = res,
                        onTrainAgain = viewModel::startSession,
                        onOpenDashboard = { viewModel.navigate(ScreenId.DASHBOARD) },
                        onHome = viewModel::quitHome
                    )
                }
            }
            ScreenId.DASHBOARD -> DashboardScreen(
                sessions = sessions,
                onDeleteSession = viewModel::deleteSession,
                onExportCsv = viewModel::exportCsvString,
                onStartTraining = { viewModel.navigate(ScreenId.SELECT) },
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.SETTINGS -> SettingsScreen(
                settings = settings,
                tiltStatusMessage = ui.tiltStatusMessage,
                sessionCount = sessions.size,
                onUpdateSettings = viewModel::updateSettings,
                onRecenterTilt = viewModel::recenterTilt,
                onExportJson = viewModel::exportJsonString,
                onClearHistory = viewModel::clearAllHistory,
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
        }
    }
}
