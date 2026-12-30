package com.focusdrive.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val assessments by viewModel.assessments.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    BackHandler(enabled = ui.screen != ScreenId.WELCOME) {
        when (ui.screen) {
            ScreenId.PLAYING -> viewModel.togglePause()
            ScreenId.ASSESSMENT_RUNNER -> viewModel.abortAssessment()
            ScreenId.ASSESSMENT_RESULTS -> viewModel.navigate(ScreenId.ASSESSMENT_HUB)
            ScreenId.RESULTS -> viewModel.quitHome()
            ScreenId.PRIVACY -> viewModel.navigate(ScreenId.SETTINGS)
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
                sessionCount = sessions.size + assessments.size,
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
            ScreenId.ASSESSMENT_HUB -> AssessmentHubScreen(
                onSelectProtocol = viewModel::openAssessmentProtocol,
                onOpenDashboard = { viewModel.navigate(ScreenId.DASHBOARD) },
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.ASSESSMENT_RUNNER -> AssessmentRunnerScreen(
                state = ui.assessmentRunner,
                onBeginPhase = viewModel::beginAssessmentTrials,
                onRespond = viewModel::submitAssessmentResponse,
                onStimulusTimeout = viewModel::onAssessmentWindowTick,
                onAbort = viewModel::abortAssessment
            )
            ScreenId.ASSESSMENT_RESULTS -> {
                val res = ui.latestAssessment
                if (res != null) {
                    AssessmentResultsScreen(
                        record = res,
                        onRunAgain = { viewModel.openAssessmentProtocol(ui.assessmentRunner.protocol) },
                        onOpenDashboard = { viewModel.navigate(ScreenId.DASHBOARD) },
                        onBack = { viewModel.navigate(ScreenId.ASSESSMENT_HUB) }
                    )
                }
            }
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
                assessments = assessments,
                onDeleteSession = viewModel::deleteSession,
                onDeleteAssessment = viewModel::deleteAssessment,
                onExportCsv = viewModel::exportCsvString,
                onExportAssessmentsCsv = viewModel::exportAssessmentsCsvString,
                onStartTraining = { viewModel.navigate(ScreenId.SELECT) },
                onStartAssessment = { viewModel.navigate(ScreenId.ASSESSMENT_HUB) },
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.SETTINGS -> SettingsScreen(
                settings = settings,
                tiltStatusMessage = ui.tiltStatusMessage,
                sessionCount = sessions.size + assessments.size,
                onUpdateSettings = viewModel::updateSettings,
                onRecenterTilt = viewModel::recenterTilt,
                onOpenPrivacy = { viewModel.navigate(ScreenId.PRIVACY) },
                onExportJson = viewModel::exportJsonString,
                onClearHistory = viewModel::clearAllHistory,
                onBack = { viewModel.navigate(ScreenId.WELCOME) }
            )
            ScreenId.PRIVACY -> PrivacyScreen(
                localProfileId = viewModel.repository.localProfileId,
                storedTrials = viewModel.storedTrialCount(),
                onExportJson = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "FocusDrive 2.0 Local Backup JSON")
                        putExtra(Intent.EXTRA_TEXT, viewModel.exportJsonString())
                    }
                    context.startActivity(Intent.createChooser(share, "Share JSON Backup"))
                },
                onClearAll = {
                    viewModel.clearAllHistory()
                    viewModel.navigate(ScreenId.SETTINGS)
                },
                onBack = { viewModel.navigate(ScreenId.SETTINGS) }
            )
        }
    }
}
