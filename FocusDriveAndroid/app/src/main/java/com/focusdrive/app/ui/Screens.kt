package com.focusdrive.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SESSION_PRESETS
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.game.SessionPreset
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.TARGET_RULES
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(
    profile: UserProfile,
    sessionCount: Int,
    onStartQuick: () -> Unit,
    onNavigate: (ScreenId) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xE0060B14), Color(0x7A060B14), Color(0x14060B14))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusDriveLogo()
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { onNavigate(ScreenId.PROFILE) }) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = AccentCyan)
                    }
                    IconButton(onClick = { onNavigate(ScreenId.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(0.9f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Dual-task attention training on a dynamic 3D track.",
                    color = TextPrimary,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Tilt your phone in real time or glide smoothly with touch. Collect active targets, ignore distractors, inhibit No-Go signals, and adapt up to level 10.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartQuick,
                        modifier = Modifier.height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Start Training", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(ScreenId.SELECT) },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Choose Session", color = TextPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextButton(onClick = { onNavigate(ScreenId.INSTRUCTIONS) }) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Instructions", color = Color(0xFFCBD5E1))
                    }
                    TextButton(onClick = { onNavigate(ScreenId.DASHBOARD) }) {
                        Icon(Icons.Default.BarChart, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Dashboard ($sessionCount)", color = Color(0xFFCBD5E1))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Driver: ${profile.displayName} · Real-time Rotation Vector tilt + Touch fallback",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp
                )
                Text(
                    "Experimental cognitive-training game. Not an FDA-cleared medical device and does not diagnose or treat ADHD.",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun SelectSessionScreen(
    selectedPreset: SessionPreset,
    theme: TrackTheme,
    settings: AppSettings,
    onSelectPreset: (SessionPreset) -> Unit,
    onSelectTheme: (TrackTheme) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onBegin: () -> Unit,
    onBack: () -> Unit
) {
    ScreenShell(title = "Select Training Session", subtitle = "Warm-up → Adaptive Training → Summary", onBack = onBack) {
        SectionTitle("Session Duration")
        SESSION_PRESETS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { preset ->
                    val active = preset.id == selectedPreset.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (active) Color(0x66083344) else SurfacePanel, RoundedCornerShape(12.dp))
                            .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(12.dp))
                            .clickable { onSelectPreset(preset) }
                            .padding(14.dp)
                    ) {
                        Text(preset.label, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(preset.subtitle, color = TextMuted, fontSize = 11.sp)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        SectionTitle("Track Environment")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TrackTheme.entries.forEach { t ->
                val active = t == theme
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (active) Color(0x66083344) else SurfacePanel, RoundedCornerShape(12.dp))
                        .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(12.dp))
                        .clickable { onSelectTheme(t) }
                        .padding(12.dp)
                ) {
                    Box(Modifier.size(20.dp).background(Color(t.accentHex), RoundedCornerShape(5.dp)))
                    Spacer(Modifier.height(6.dp))
                    Text(t.displayName.split(" ").first(), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(t.description, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        SectionTitle("Steering Style & Starting Difficulty")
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1, 2, 3).forEach { lvl ->
                SelectableChip(
                    label = "Start Lv $lvl",
                    selected = settings.startingDifficulty == lvl,
                    onClick = { onUpdateSettings(settings.copy(startingDifficulty = lvl)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Button(
            onClick = onBegin,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text("Begin ${selectedPreset.label} Session", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun InstructionsScreen(onStart: () -> Unit, onBack: () -> Unit) {
    ScreenShell(title = "How FocusDrive Works", subtitle = "Dual-task guide", onBack = onBack) {
        SectionTitle("Track Objects & Actions")
        TARGET_RULES.forEach { rule ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfacePanel, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShapeGlyph(shape = rule.shape, colorHex = rule.colorHex, sizeDp = 34.dp)
                Column {
                    Text(rule.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Collect when shown as the active target rule; ignore when it is a distractor.", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShapeGlyph(isNoGo = true, sizeDp = 34.dp)
            Column {
                Text("No-Go Octagon", color = AccentRose, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Withhold response. Do not steer into it or tap it when it appears on the flank.", color = TextMuted, fontSize = 12.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShapeGlyph(isObstacle = true, sizeDp = 34.dp)
            Column {
                Text("Hazard Barrier", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Steer around solid barriers. Collisions count as navigation errors.", color = TextMuted, fontSize = 12.sp)
            }
        }

        DisclaimerCard("Adaptive difficulty (1.0 – 10.0) evaluates a 10-second rolling window and adds double waves, swaying stimuli, faster speed, and shorter rule switches. Sensitivity d', RT SD, and bands are experimental in-game metrics only — not a clinical ADHD diagnosis or grade.")

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Choose Session", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile,
    sessionCount: Int,
    onSave: (UserProfile) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(profile) { mutableStateOf(profile.displayName) }
    var goal by remember(profile) { mutableStateOf(profile.focusGoal) }
    var savedMsg by remember { mutableStateOf(false) }

    ScreenShell(title = "User Profile", subtitle = "$sessionCount session(s) stored offline", onBack = onBack) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Display Name") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = goal,
            onValueChange = { goal = it },
            label = { Text("Personal Training Goal") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        Button(
            onClick = {
                onSave(profile.copy(displayName = name.ifBlank { "Driver" }, focusGoal = goal))
                savedMsg = true
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Save Profile", fontWeight = FontWeight.Bold)
        }
        if (savedMsg) Text("Profile saved locally.", color = AccentEmerald, fontSize = 12.sp)
    }
}

@Composable
fun ResultsScreen(
    session: SessionRecord,
    onTrainAgain: () -> Unit,
    onOpenDashboard: () -> Unit,
    onHome: () -> Unit
) {
    ScreenShell(
        title = if (session.completedFullDuration) "Session Complete" else "Session Summary",
        subtitle = "${session.presetLabel} · ${Analytics.formatDuration(session.actualElapsedSec)} · Band: ${session.inGameTier}",
        onBack = onHome
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text("Game Score", color = TextMuted, fontSize = 13.sp)
            Text(session.score.toString(), color = AccentCyan, fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Overall Acc.", "${session.overallAccuracy}%", AccentCyan, Modifier.weight(1f))
            MetricCard("Target Hit", "${session.targetDetectionAccuracy}%", AccentEmerald, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("False Alarm", "${session.falseAlarmRate}%", AccentAmber, Modifier.weight(1f))
            MetricCard("Avg RT", if (session.avgReactionTimeMs > 0) "${session.avgReactionTimeMs} ms" else "—", TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("d' (In-game)", String.format(Locale.US, "%.2f", session.dPrime), AccentCyan, Modifier.weight(1f))
            MetricCard("RT SD", if (session.rtStdDevMs > 0) "${session.rtStdDevMs} ms" else "—", TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Omission Rate", "${session.omissionRate}%", AccentAmber, Modifier.weight(1f))
            MetricCard("Collisions", session.collisions.toString(), if (session.collisions > 0) AccentRose else TextPrimary, Modifier.weight(1f))
        }

        TrendChart(
            title = "Adaptive Difficulty (1.0 – 10.0)",
            subtitle = String.format(Locale.US, "Lv %.1f → %.1f (peak %.1f)", session.startingDifficulty, session.endingDifficulty, session.peakDifficulty),
            points = session.difficultyTimeline.map { ChartPoint(Analytics.formatDuration(it.tSec), it.level.toFloat()) },
            minVal = 1f,
            maxVal = 10f,
            lineColor = AccentCyan
        )

        DisclaimerCard("Sensitivity (d'), RT variability (SD), omission rate, and in-game bands reflect this session only. FocusDrive is not an FDA-cleared medical device and does not diagnose or grade ADHD.")

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onTrainAgain,
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Train Again", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenDashboard,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Dashboard", color = TextPrimary)
            }
        }
    }
}

@Composable
fun DashboardScreen(
    sessions: List<SessionRecord>,
    onDeleteSession: (String) -> Unit,
    onExportCsv: () -> String,
    onStartTraining: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val summary = remember(sessions) { Analytics.computeDashboardSummary(sessions) }
    val ordered = remember(sessions) { sessions.reversed() }

    ScreenShell(title = "Progress Dashboard", subtitle = "Offline SQLite session history", onBack = onBack) {
        if (sessions.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "FocusDrive Session History CSV")
                        putExtra(Intent.EXTRA_TEXT, onExportCsv())
                    }
                    context.startActivity(Intent.createChooser(share, "Share CSV"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Share CSV Export", color = TextPrimary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Sessions", summary.totalSessions.toString(), TextPrimary, Modifier.weight(1f))
            MetricCard("Avg Acc.", if (summary.totalSessions > 0) "${summary.avgAccuracy}%" else "—", AccentCyan, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Avg RT", if (summary.avgReactionTimeMs > 0) "${summary.avgReactionTimeMs} ms" else "—", TextPrimary, Modifier.weight(1f))
            MetricCard("Peak Lv", if (summary.peakDifficulty > 0) String.format(Locale.US, "%.1f", summary.peakDifficulty) else "—", AccentEmerald, Modifier.weight(1f))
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
            Button(
                onClick = onStartTraining,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Start First Session", fontWeight = FontWeight.Bold)
            }
        } else {
            sessions.forEach { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfacePanel, RoundedCornerShape(12.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${s.presetLabel} · ${s.overallAccuracy}% · ${s.inGameTier}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            String.format(Locale.US, "d' %.2f · RT %dms (±%d) · Lv %.1f · Col %d", s.dPrime, s.avgReactionTimeMs, s.rtStdDevMs, s.endingDifficulty, s.collisions),
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(onClick = { onDeleteSession(s.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AccentRose, modifier = Modifier.size(18.dp))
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
            TextButton(onClick = onRecenterTilt) {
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
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(14.dp)).border(1.dp, BorderSlate, RoundedCornerShape(14.dp)).padding(14.dp)
        ) {
            ToggleRow("Dual-task tap prompts", "Go / No-Go flank cues", settings.tapPromptsEnabled) {
                onUpdateSettings(settings.copy(tapPromptsEnabled = it))
            }
            ToggleRow("Audio cues", "Offline synthesized tones", settings.soundEnabled) {
                onUpdateSettings(settings.copy(soundEnabled = it))
            }
            ToggleRow("Haptic feedback", "Vibration on hits and collisions", settings.hapticsEnabled) {
                onUpdateSettings(settings.copy(hapticsEnabled = it))
            }
            ToggleRow("Reduced motion", "Reduce camera shake & speed streaks", settings.reducedMotion) {
                onUpdateSettings(settings.copy(reducedMotion = it))
            }
            ToggleRow("Reverse thumb buttons", "Left-handed layout", settings.leftHandedLayout) {
                onUpdateSettings(settings.copy(leftHandedLayout = it))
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
                modifier = Modifier.weight(1f)
            ) {
                Text("Backup JSON", color = TextPrimary, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showConfirm = true },
                enabled = sessionCount > 0,
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear ($sessionCount)", color = AccentRose, fontSize = 12.sp)
            }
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

@Composable
private fun ScreenShell(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF0060B14))
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Column {
                Text(title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextMuted, fontSize = 11.sp)
            }
        }
        content()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun SelectableChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(44.dp)
            .background(if (selected) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) AccentCyan else BorderSlate, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) AccentCyan else Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun DisclaimerCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A1322), RoundedCornerShape(12.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(text, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}
