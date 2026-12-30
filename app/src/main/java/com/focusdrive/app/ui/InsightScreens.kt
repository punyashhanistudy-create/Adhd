package com.focusdrive.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.AttentionScoring
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.persistence.AssessmentSessionRecord
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsScreen(
    session: SessionRecord,
    onTrainAgain: () -> Unit,
    onOpenDashboard: () -> Unit,
    onHome: () -> Unit
) {
    ScreenShell(
        title = if (session.completedFullDuration) "Session Complete" else "Session Summary",
        subtitle = "${session.presetLabel} · ${Analytics.formatDuration(session.actualElapsedSec)} · ${session.lanes} lanes · Rule switches: ${session.ruleSwitches}",
        onBack = onHome
    ) {
        val progressColor = when (session.progressLabel) {
            "Improving" -> AccentEmerald
            "Lower today" -> AccentAmber
            else -> AccentCyan
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Attention Game Score", color = TextMuted, fontSize = 11.sp)
                    Text(
                        "Progress: ${session.progressLabel}",
                        color = progressColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Next Level: Lv ${session.startingDifficulty.roundToInt()} → Lv ${session.recommendedNextLevel}",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
                Text(
                    session.attentionScore?.toString() ?: "—",
                    color = AccentCyan,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = OxaniumFontFamily
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Accuracy", "${session.targetDetectionAccuracy}%", AccentEmerald, Modifier.weight(1f))
                MetricCard("Omissions", "${session.omissionRate}%", if (session.omissionRate > 25) AccentAmber else TextPrimary, Modifier.weight(1f))
                MetricCard("Commissions", "${session.falseAlarmRate}%", if (session.falseAlarmRate > 20) AccentRose else TextPrimary, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Mean RT", if (session.avgReactionTimeMs > 0) "${session.avgReactionTimeMs} ms" else "—", TextPrimary, Modifier.weight(1f))
                MetricCard("RT SD", if (session.rtStdDevMs > 0) "${session.rtStdDevMs} ms" else "—", TextPrimary, Modifier.weight(1f))
                MetricCard("d' (+0.5/+1)", String.format(Locale.US, "%.2f", session.dPrime), AccentCyan, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard(
                    "Composite z (self-ref)",
                    AttentionScoring.formatSigned(session.compositeZ),
                    if ((session.compositeZ ?: 0.0) >= 0.0) AccentEmerald else AccentAmber,
                    Modifier.weight(1f)
                )
                MetricCard("Trials (≥150ms)", session.trialCount.toString(), TextSecondary, Modifier.weight(1f))
            }
            if (session.compositeZ == null) {
                Text(
                    "Complete 2+ sessions at the same level to unlock self-referenced Composite z (uses your own local game baseline — never clinical TOVA norms).",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text("Arcade Score", color = TextMuted, fontSize = 12.sp)
                Text(
                    "In-game band: ${session.inGameTier}",
                    color = AccentEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                session.score.toString(),
                color = AccentCyan,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = OxaniumFontFamily
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Overall Acc.", "${session.overallAccuracy}%", AccentCyan, Modifier.weight(1f))
            MetricCard("Collisions", session.collisions.toString(), if (session.collisions > 0) AccentRose else TextPrimary, Modifier.weight(1f))
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(12.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Dual-task: ${session.dualTaskBalance}%", color = TextSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
            Text("Hits/Miss: ${session.targetHits}/${session.missedTargets}", color = TextSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
            Text("No-Go Err: ${session.nogoErrors}", color = if (session.nogoErrors > 0) AccentRose else TextSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
            Text(
                "Median RT: ${if (session.medianReactionTimeMs > 0) "${session.medianReactionTimeMs} ms" else "—"}",
                color = TextSecondary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        TrendChart(
            title = "Adaptive Difficulty (1.0 – 10.0)",
            subtitle = String.format(Locale.US, "Lv %.1f → %.1f (peak %.1f)", session.startingDifficulty, session.endingDifficulty, session.peakDifficulty),
            points = session.difficultyTimeline.map { ChartPoint(Analytics.formatDuration(it.tSec), it.level.toFloat()) },
            minVal = 1f,
            maxVal = 10f,
            lineColor = AccentCyan
        )

        TrendChart(
            title = "Overall Accuracy Over Session",
            subtitle = "Combined target, inhibition & navigation accuracy",
            points = session.difficultyTimeline.map { ChartPoint(Analytics.formatDuration(it.tSec), it.accuracy.toFloat()) },
            minVal = 0f,
            maxVal = 100f,
            lineColor = AccentEmerald,
            unit = "%"
        )

        DisclaimerCard("Composite z mirrors the TOVA ACS structure (RT z H1 + d' z H2 + RT SD z) strictly against your own prior game sessions at the same level — NOT TOVA or clinical norms. Taps faster than 150ms are filtered as guesses. Not a diagnostic tool.")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onTrainAgain,
                modifier = Modifier.weight(1f).height(50.dp).testTag("results_train_again_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Train Again", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
            }
            OutlinedButton(
                onClick = onOpenDashboard,
                modifier = Modifier.weight(1f).height(50.dp).testTag("results_dashboard_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Dashboard", color = TextPrimary)
            }
        }
        OutlinedButton(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("results_home_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Home, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Home", color = TextSecondary)
        }
    }
}

@Composable
fun DashboardScreen(
    sessions: List<SessionRecord>,
    assessments: List<AssessmentSessionRecord>,
    onDeleteSession: (String) -> Unit,
    onDeleteAssessment: (String) -> Unit,
    onExportCsv: () -> String,
    onExportAssessmentsCsv: () -> String,
    onStartTraining: () -> Unit,
    onStartAssessment: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showAssessmentTab by remember { mutableStateOf(assessments.isNotEmpty() && sessions.isEmpty()) }
    val summary = remember(sessions) { Analytics.computeDashboardSummary(sessions) }
    val ordered = remember(sessions) { sessions.reversed() }

    ScreenShell(
        title = if (showAssessmentTab) "Assessment Reports" else "Training Dashboard",
        subtitle = "Strictly separated offline SQLite v2 histories",
        onBack = onBack
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SelectableChip(
                label = "Training (${sessions.size})",
                selected = !showAssessmentTab,
                onClick = { showAssessmentTab = false },
                testTag = "dashboard_tab_training",
                modifier = Modifier.weight(1f)
            )
            SelectableChip(
                label = "Assessment (${assessments.size})",
                selected = showAssessmentTab,
                onClick = { showAssessmentTab = true },
                testTag = "dashboard_tab_assessment",
                modifier = Modifier.weight(1f)
            )
        }

        if (showAssessmentTab) {
            if (assessments.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "FocusDrive Assessment Reports CSV")
                            putExtra(Intent.EXTRA_TEXT, onExportAssessmentsCsv())
                        }
                        context.startActivity(Intent.createChooser(share, "Share Assessment CSV"))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dashboard_export_assessments_csv_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Share Assessment CSV", color = TextPrimary)
                }
            }
            if (assessments.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfacePanel, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("No standardised assessments yet.", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Run a fixed-protocol CPT, Go/No-Go, Flanker, or Task-Switch session.", color = TextMuted, fontSize = 12.sp)
                    Button(
                        onClick = onStartAssessment,
                        modifier = Modifier.height(48.dp).testTag("dashboard_start_assessment_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald, contentColor = BgObsidian),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open Assessment Mode", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
                    }
                }
            } else {
                assessments.forEach { a ->
                    val m = a.metrics
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfacePanel, RoundedCornerShape(12.dp))
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${Analytics.formatShortDate(a.dateIso)} · ${a.domain.shortLabel} (${a.protocolVersion})${if (a.interrupted) " · Partial" else ""}${if (a.isExperimentalBeta) " · Beta" else ""}",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                String.format(
                                    Locale.US,
                                    "Acc %s · MedRT %s · SD %s · Omit %s · Comm %s",
                                    m.accuracy?.let { "%.0f%%".format(it * 100.0) } ?: "—",
                                    m.medianRtMs?.let { "%.0fms".format(it) } ?: "—",
                                    m.rtStandardDeviationMs?.let { "%.0f".format(it) } ?: "—",
                                    m.omissionRate?.let { "%.0f%%".format(it * 100.0) } ?: "—",
                                    m.commissionRate?.let { "%.0f%%".format(it * 100.0) } ?: "—"
                                ),
                                color = TextMuted,
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                        IconButton(onClick = { onDeleteAssessment(a.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete assessment", tint = AccentRose, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            DisclaimerCard("Standardised assessment reports are never merged with adaptive training scores. These metrics are experimental and non-diagnostic.")
            return@ScreenShell
        }

        if (sessions.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "FocusDrive Training History CSV")
                        putExtra(Intent.EXTRA_TEXT, onExportCsv())
                    }
                    context.startActivity(Intent.createChooser(share, "Share CSV"))
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dashboard_export_csv_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Share Training CSV Export", color = TextPrimary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Sessions", summary.totalSessions.toString(), TextPrimary, Modifier.weight(1f))
            MetricCard("Day Streak", summary.streakDays.toString(), AccentCyan, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Avg Acc.", if (summary.totalSessions > 0) "${summary.avgAccuracy}%" else "—", AccentCyan, Modifier.weight(1f))
            MetricCard("Target Det.", if (summary.totalSessions > 0) "${summary.avgTargetDetection}%" else "—", AccentEmerald, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("False Alarm", if (summary.totalSessions > 0) "${summary.avgFalseAlarmRate}%" else "—", AccentAmber, Modifier.weight(1f))
            MetricCard("Avg RT", if (summary.avgReactionTimeMs > 0) "${summary.avgReactionTimeMs} ms" else "—", TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Avg Score", summary.avgAttentionScore?.toString() ?: "—", AccentCyan, Modifier.weight(1f))
            MetricCard("Peak Lv", if (summary.peakDifficulty > 0) String.format(Locale.US, "%.1f", summary.peakDifficulty) else "—", AccentEmerald, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Collisions", summary.totalCollisions.toString(), if (summary.totalCollisions > 0) AccentRose else TextPrimary, Modifier.weight(1f))
            MetricCard("Minutes", summary.totalMinutes.toString(), TextPrimary, Modifier.weight(1f))
        }

        TrendChart(
            title = "Overall Accuracy Over Time",
            subtitle = "In-game target, inhibition & navigation accuracy",
            points = ordered.mapIndexed { idx, s -> ChartPoint("#${idx + 1}", s.overallAccuracy.toFloat()) },
            minVal = 0f,
            maxVal = 100f,
            lineColor = AccentCyan,
            unit = "%"
        )

        TrendChart(
            title = "Difficulty Progression (1.0 – 10.0)",
            subtitle = "Ending adaptive level per session",
            points = ordered.mapIndexed { idx, s -> ChartPoint("#${idx + 1}", s.endingDifficulty.toFloat()) },
            minVal = 1f,
            maxVal = 10f,
            lineColor = AccentEmerald
        )

        SectionTitle("Session History (${sessions.size})")
        if (sessions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfacePanel, RoundedCornerShape(14.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("No sessions saved yet.", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Complete a 1 min calibration or 5 min session to see trends.", color = TextMuted, fontSize = 12.sp)
                Button(
                    onClick = onStartTraining,
                    modifier = Modifier.height(48.dp).testTag("dashboard_start_first_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Start First Session", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
                }
            }
        } else {
            sessions.forEach { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfacePanel, RoundedCornerShape(12.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${Analytics.formatShortDate(s.dateIso)} · ${s.presetLabel} · Score ${s.attentionScore ?: "—"} · ${s.progressLabel}",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            String.format(Locale.US, "d' %.2f · z %s · RT %dms (±%d) · Lv %.0f→%d", s.dPrime, AttentionScoring.formatSigned(s.compositeZ), s.avgReactionTimeMs, s.rtStdDevMs, s.startingDifficulty, s.recommendedNextLevel),
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    IconButton(onClick = { onDeleteSession(s.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = AccentRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        DisclaimerCard("FocusDrive separates game scores from real-world attention outcomes. Metrics are experimental task statistics — not an official ADHD grading tool or clinical treatment.")
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    tiltStatusMessage: String,
    sessionCount: Int,
    onUpdateSettings: (AppSettings) -> Unit,
    onRecenterTilt: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onExportJson: () -> String,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showConfirm by remember { mutableStateOf(false) }

    ScreenShell(title = "Settings", subtitle = "Controls, sensors & offline data", onBack = onBack) {
        SectionTitle("Control Mode")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ControlMode.entries.forEach { mode ->
                SelectableChip(
                    label = mode.label,
                    selected = settings.controlMode == mode,
                    onClick = { onUpdateSettings(settings.copy(controlMode = mode)) },
                    testTag = "control_${mode.name.lowercase(Locale.US)}",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tiltStatusMessage, color = TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(
                onClick = onRecenterTilt,
                modifier = Modifier.height(48.dp).testTag("settings_recenter_tilt_button")
            ) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Recenter Tilt", color = AccentCyan, fontSize = 12.sp)
            }
        }

        SectionTitle("Steering Style")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MovementMode.entries.forEach { mode ->
                SelectableChip(
                    label = mode.label,
                    selected = settings.movementMode == mode,
                    onClick = { onUpdateSettings(settings.copy(movementMode = mode)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text("Steering Responsiveness: ${settings.steerSensitivity}/10", color = TextPrimary, fontSize = 13.sp)
        Slider(
            value = settings.steerSensitivity.toFloat(),
            onValueChange = { onUpdateSettings(settings.copy(steerSensitivity = it.toInt())) },
            valueRange = 1f..10f,
            steps = 8,
            colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
        )

        Text("Tilt Sensitivity: ${settings.tiltSensitivity}/10", color = TextPrimary, fontSize = 13.sp)
        Slider(
            value = settings.tiltSensitivity.toFloat(),
            onValueChange = { onUpdateSettings(settings.copy(tiltSensitivity = it.toInt())) },
            valueRange = 1f..10f,
            steps = 8,
            colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            ToggleRow("Dual-task tap prompts", "Go / No-Go flank cues", settings.tapPromptsEnabled, "toggle_tap_prompts") {
                onUpdateSettings(settings.copy(tapPromptsEnabled = it))
            }
            ToggleRow("Audio cues", "Offline synthesized tones", settings.soundEnabled, "toggle_sound") {
                onUpdateSettings(settings.copy(soundEnabled = it))
            }
            ToggleRow("Haptic feedback", "Vibration on hits and collisions", settings.hapticsEnabled, "toggle_haptics") {
                onUpdateSettings(settings.copy(hapticsEnabled = it))
            }
            ToggleRow("Reduced motion", "Reduce camera shake & speed streaks", settings.reducedMotion, "toggle_reduced_motion") {
                onUpdateSettings(settings.copy(reducedMotion = it))
            }
            ToggleRow("Reverse thumb buttons", "Left-handed layout", settings.leftHandedLayout, "toggle_left_handed") {
                onUpdateSettings(settings.copy(leftHandedLayout = it))
            }
        }

        SectionTitle("3D Graphics Pipeline")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                "Displacement, Roughness, AO, Clear Coat, HDRI Sky & Particle System run continuously.",
                color = TextMuted,
                fontSize = 11.sp
            )
            ToggleRow("Planar reflections", "Real-time mirrored track & gates", settings.planarReflectionsEnabled, "toggle_planar_reflections") {
                onUpdateSettings(settings.copy(planarReflectionsEnabled = it))
            }
            ToggleRow("Depth of field", "Bokeh blur on horizon & edges", settings.depthOfFieldEnabled, "toggle_dof") {
                onUpdateSettings(settings.copy(depthOfFieldEnabled = it))
            }
            ToggleRow("Volumetric fog & bloom", "Height haze, Mie sun & gate cones", settings.volumetricFogEnabled, "toggle_volumetric_fog") {
                onUpdateSettings(settings.copy(volumetricFogEnabled = it))
            }
            ToggleRow("Color grading & ACES", "Filmic tone map & split-toning", settings.colorGradingEnabled, "toggle_color_grading") {
                onUpdateSettings(settings.copy(colorGradingEnabled = it))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "FocusDrive Backup JSON")
                        putExtra(Intent.EXTRA_TEXT, onExportJson())
                    }
                    context.startActivity(Intent.createChooser(share, "Share JSON Backup"))
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("settings_backup_json_button")
            ) {
                Text("Backup JSON", color = TextPrimary, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showConfirm = true },
                enabled = sessionCount > 0,
                modifier = Modifier.weight(1f).height(48.dp).testTag("settings_clear_history_button")
            ) {
                Text("Clear ($sessionCount)", color = AccentRose, fontSize = 12.sp)
            }
        }

        OutlinedButton(
            onClick = onOpenPrivacy,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_privacy_button")
        ) {
            Text("Privacy & Local Data Storage", color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        DisclaimerCard("FocusDrive is an original experimental educational game. It is not FDA-cleared and does not diagnose, grade, or treat ADHD.")
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = SurfacePanel,
            title = { Text("Clear all session history?", color = TextPrimary) },
            text = { Text("This deletes all $sessionCount locally saved sessions.", color = TextMuted) },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    showConfirm = false
                }) {
                    Text("Clear", color = AccentRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }
}
