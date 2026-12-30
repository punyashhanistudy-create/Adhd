package com.focusdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusdrive.app.FocusDriveViewModel
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.gl.FocusDriveGlView

private data class NavTab(val screen: ScreenId, val label: String, val icon: ImageVector)

private val PRIMARY_TABS = listOf(
    NavTab(ScreenId.HOME, "Home", Icons.Default.Home),
    NavTab(ScreenId.TRAIN, "Train", Icons.Default.SportsEsports),
    NavTab(ScreenId.PLAN, "Plan", Icons.Default.Checklist),
    NavTab(ScreenId.FOCUS, "Focus", Icons.Default.Timer),
    NavTab(ScreenId.PROGRESS, "Progress", Icons.Default.BarChart)
)

@Composable
fun FocusDriveApp(
    glView: FocusDriveGlView,
    viewModel: FocusDriveViewModel
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val focusLogs by viewModel.focusLogs.collectAsStateWithLifecycle()
    val consents by viewModel.consents.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val wmSummaries by viewModel.wmSummaries.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val participantId by viewModel.participantId.collectAsStateWithLifecycle()

    val showBottomNav = PRIMARY_TABS.any { it.screen == ui.screen }

    FocusDriveTheme(highContrast = settings.highContrast) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { glView },
                modifier = Modifier.fillMaxSize()
            )

            when (ui.screen) {
                ScreenId.HOME -> HomeScreen(
                    profile = profile,
                    sessionCount = sessions.size,
                    openTasksCount = tasks.count { !it.completed },
                    focusMinutesToday = focusLogs.sumOf { it.elapsedMinutes },
                    onStartQuick = viewModel::startSession,
                    onNavigate = viewModel::navigate
                )
                ScreenId.TRAIN -> TrainScreen(
                    selectedPreset = ui.selectedPreset,
                    theme = ui.theme,
                    settings = settings,
                    sessions = sessions,
                    wmSummaries = wmSummaries,
                    onSelectPreset = viewModel::selectPreset,
                    onSelectTheme = viewModel::selectTheme,
                    onUpdateSettings = viewModel::updateSettings,
                    onOpenWorkingMemory = { viewModel.openWorkingMemoryDialog(true) },
                    onBegin = viewModel::startSession
                )
                ScreenId.PLAN -> PlanScreen(
                    tasks = tasks,
                    routines = routines,
                    onAddTask = viewModel::addTask,
                    onToggleTask = viewModel::toggleTaskComplete,
                    onAddSubTask = viewModel::addSubTask,
                    onToggleSubTask = viewModel::toggleSubTask,
                    onUpdateResumeCue = viewModel::updateTaskResumeCue,
                    onDeleteTask = viewModel::deleteTask,
                    onToggleRoutine = viewModel::toggleRoutine,
                    onAddRoutine = viewModel::addRoutine,
                    onResetRoutines = viewModel::resetRoutinesToday,
                    onQuickStartFocus = { title, mins ->
                        viewModel.startFocusBlock(title, mins, settings.personalisation.preferredBreakMinutes)
                        viewModel.navigate(ScreenId.FOCUS)
                    }
                )
                ScreenId.FOCUS -> FocusScreen(
                    timer = ui.focusTimer,
                    focusLogs = focusLogs,
                    onStart = viewModel::startFocusBlock,
                    onPauseResume = viewModel::pauseOrResumeFocus,
                    onLogInterruption = viewModel::logFocusInterruption,
                    onEndAndSave = viewModel::endFocusBlockAndSave
                )
                ScreenId.PROGRESS -> ProgressScreen(
                    sessions = sessions,
                    tasks = tasks,
                    routines = routines,
                    focusLogs = focusLogs,
                    wmSummaries = wmSummaries,
                    onDeleteSession = viewModel::deleteSession,
                    onExportCsv = viewModel::exportSessionsCsv,
                    onExportJson = viewModel::exportBackupJson,
                    onOpenResearch = { viewModel.navigate(ScreenId.RESEARCH) },
                    onStartTraining = { viewModel.navigate(ScreenId.TRAIN) }
                )
                ScreenId.RESEARCH -> ResearchScreen(
                    defaultParticipantId = participantId,
                    consents = consents,
                    auditLogs = auditLogs,
                    onRotateParticipantId = viewModel::rotateParticipantId,
                    onRevokeConsent = viewModel::revokeConsent,
                    onLaunchResearch = viewModel::startResearchSession,
                    onExportSessionsCsv = viewModel::exportSessionsCsv,
                    onExportRawEventsCsv = viewModel::exportRawEventsCsv,
                    onExportBundleJson = viewModel::exportResearchBundleJson,
                    onBack = { viewModel.navigate(ScreenId.SETTINGS) }
                )
                ScreenId.INSTRUCTIONS -> InstructionsScreen(
                    onStart = { viewModel.navigate(ScreenId.TRAIN) },
                    onBack = { viewModel.navigate(ScreenId.HOME) }
                )
                ScreenId.PROFILE -> ProfileScreen(
                    profile = profile,
                    sessionCount = sessions.size,
                    onSave = viewModel::saveProfile,
                    onBack = { viewModel.navigate(ScreenId.HOME) }
                )
                ScreenId.PLAYING -> GameplayHud(
                    hud = ui.hud,
                    settings = settings,
                    onSteerCenter = { viewModel.renderer.steer(0) },
                    onSteerHoldStart = { viewModel.renderer.setSteerHold(it) },
                    onSteerHoldEnd = { viewModel.renderer.setSteerHold(0) },
                    onRecenterTilt = viewModel::recenterTilt,
                    onTapPrompt = { viewModel.renderer.handleTapPrompt() },
                    onWmMatchTap = { viewModel.renderer.handleWmMatchTap() },
                    onPauseToggle = viewModel::togglePause,
                    onMuteToggle = viewModel::toggleMute,
                    onRestart = viewModel::restartLastSession,
                    onEndAndSave = viewModel::endAndSave,
                    onQuitHome = viewModel::quitHome
                )
                ScreenId.RESULTS -> {
                    val res = ui.latestResult
                    if (res != null) {
                        val prevPts = sessions.firstOrNull { it.id != res.id }?.focusPoints ?: 0
                        val bestPts = sessions.maxOfOrNull { it.focusPoints } ?: res.focusPoints
                        ResultsScreen(
                            session = res,
                            personalBestPoints = bestPts,
                            lastSessionPoints = prevPts,
                            onTrainAgain = viewModel::restartLastSession,
                            onOpenProgress = { viewModel.navigate(ScreenId.PROGRESS) },
                            onHome = viewModel::quitHome
                        )
                    }
                }
                ScreenId.SETTINGS -> SettingsScreen(
                    settings = settings,
                    tiltStatusMessage = ui.tiltStatusMessage,
                    sessionCount = sessions.size,
                    onUpdateSettings = viewModel::updateSettings,
                    onRecenterTilt = viewModel::recenterTilt,
                    onOpenResearch = { viewModel.navigate(ScreenId.RESEARCH) },
                    onExportJson = viewModel::exportBackupJson,
                    onClearHistory = viewModel::clearAllHistory,
                    onBack = { viewModel.navigate(ScreenId.HOME) }
                )
            }

            if (showBottomNav) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0xF5070D18))
                        .border(1.dp, BorderSlate)
                        .navigationBarsPadding()
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PRIMARY_TABS.forEach { tab ->
                        val active = ui.screen == tab.screen
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.navigate(tab.screen) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) AccentCyan else TextMuted,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                tab.label,
                                color = if (active) AccentCyan else TextMuted,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (ui.showWmDialog) {
                WorkingMemoryDialog(
                    onDismiss = { viewModel.openWorkingMemoryDialog(false) },
                    onComplete = viewModel::saveWorkingMemoryRun
                )
            }
        }
    }
}
