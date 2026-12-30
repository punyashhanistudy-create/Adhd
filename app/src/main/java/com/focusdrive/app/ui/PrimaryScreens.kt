package com.focusdrive.app.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.AttentionScoring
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
                    IconButton(
                        onClick = { onNavigate(ScreenId.PROFILE) },
                        modifier = Modifier.testTag("welcome_profile_button")
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = AccentCyan)
                    }
                    IconButton(
                        onClick = { onNavigate(ScreenId.SETTINGS) },
                        modifier = Modifier.testTag("welcome_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                }
            }

            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Dual-task attention training on a dynamic 3D track.",
                    color = TextPrimary,
                    fontFamily = OxaniumFontFamily,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "FocusDrive 2.0 separates standardised fixed-protocol cognitive assessment from adaptive 3D driving training—stored locally with zero diagnostic claims.",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartQuick,
                        modifier = Modifier.height(50.dp).testTag("start_training_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Adaptive Training", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily, fontSize = 15.sp)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(ScreenId.ASSESSMENT_HUB) },
                        modifier = Modifier.height(50.dp).testTag("assessment_mode_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Standardised Assessment", color = AccentEmerald, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(ScreenId.SELECT) },
                        modifier = Modifier.height(50.dp).testTag("choose_session_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Configure Game", color = TextPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        onClick = { onNavigate(ScreenId.INSTRUCTIONS) },
                        modifier = Modifier.height(48.dp).testTag("instructions_button")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Guide", color = TextSecondary)
                    }
                    TextButton(
                        onClick = { onNavigate(ScreenId.DASHBOARD) },
                        modifier = Modifier.height(48.dp).testTag("dashboard_button")
                    ) {
                        Icon(Icons.Default.BarChart, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Dashboard ($sessionCount)", color = TextSecondary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Driver: ${profile.displayName} · Local SQLite v2 · Real-time Tilt + Touch",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    "Experimental cognitive-training & assessment platform. Not an FDA-cleared medical device and does not diagnose or treat ADHD.",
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
                            .testTag("preset_${preset.id}")
                            .clickable { onSelectPreset(preset) }
                            .padding(14.dp)
                    ) {
                        Text(preset.label, color = TextPrimary, fontFamily = OxaniumFontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (preset.recommended) "${preset.subtitle} · Default" else preset.subtitle,
                            color = TextMuted,
                            fontSize = 11.sp
                        )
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
                        .testTag("theme_${t.name.lowercase(Locale.US)}")
                        .clickable { onSelectTheme(t) }
                        .padding(12.dp)
                ) {
                    Box(Modifier.size(22.dp).background(Color(t.accentHex), RoundedCornerShape(6.dp)))
                    Spacer(Modifier.height(6.dp))
                    Text(t.displayName.split(" ").first(), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(t.description, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        SectionTitle("Steering Style")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MovementMode.entries.forEach { mode ->
                SelectableChip(
                    label = mode.label,
                    selected = settings.movementMode == mode,
                    onClick = { onUpdateSettings(settings.copy(movementMode = mode)) },
                    testTag = "movement_${mode.name.lowercase(Locale.US)}",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionTitle("Track Width")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(5 to "Standard (5)", 7 to "Wide (7)").forEach { (count, label) ->
                SelectableChip(
                    label = label,
                    selected = settings.lanes == count,
                    onClick = { onUpdateSettings(settings.copy(lanes = count)) },
                    testTag = "lanes_$count",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val selectedLevel = settings.startingDifficulty.coerceIn(1, 10)
        val lvlCfg = remember(selectedLevel) { AttentionScoring.levelSettings(selectedLevel) }
        val lvlSpeed = remember(selectedLevel) { AttentionScoring.speedForLevel(selectedLevel).toInt() }
        SectionTitle("Starting Level & Speed (1 – 10)")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(12.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Level $selectedLevel / 10",
                    color = AccentCyan,
                    fontFamily = OxaniumFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "$lvlSpeed m/s",
                    color = TextSecondary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
            }
            Slider(
                value = selectedLevel.toFloat(),
                onValueChange = { onUpdateSettings(settings.copy(startingDifficulty = it.toInt().coerceIn(1, 10))) },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan),
                modifier = Modifier.testTag("starting_level_slider")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1, 4, 7, 10).forEach { lvl ->
                    SelectableChip(
                        label = "Lv $lvl",
                        selected = selectedLevel == lvl,
                        onClick = { onUpdateSettings(settings.copy(startingDifficulty = lvl)) },
                        testTag = "start_lv_$lvl",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                "Show ${lvlCfg.showMs}ms · Window ${lvlCfg.windowMs}ms · Gap ${lvlCfg.gapMs}ms · Block ${AttentionScoring.BLOCK_TRIALS} trials (50% target)",
                color = TextMuted,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        Text(
            "Selected: ${selectedPreset.label} (${selectedPreset.subtitle}) · ${if (settings.movementMode == MovementMode.ANALOG) "Analog space" else "${settings.lanes} lanes"} · Starts Lv $selectedLevel / 10",
            color = TextMuted,
            fontSize = 11.sp
        )

        Button(
            onClick = onBegin,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("begin_session_button"),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text("Begin ${selectedPreset.label} Session", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily, fontSize = 16.sp)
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
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("instructions_select_button"),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Choose Session", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile,
    sessions: List<SessionRecord>,
    onSave: (UserProfile) -> Unit,
    onBack: () -> Unit
) {
    val summary = remember(sessions) { Analytics.computeDashboardSummary(sessions) }
    var name by remember(profile) { mutableStateOf(profile.displayName) }
    var goal by remember(profile) { mutableStateOf(profile.focusGoal) }
    var preferredDuration by remember(profile) { mutableIntStateOf(profile.preferredDurationSec) }
    var preferredTheme by remember(profile) { mutableStateOf(profile.preferredTheme) }
    var savedMsg by remember { mutableStateOf(false) }

    ScreenShell(title = "Player Profile", subtitle = "Stored locally on this device", onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Sessions", summary.totalSessions.toString(), TextPrimary, Modifier.weight(1f))
            MetricCard("Minutes", summary.totalMinutes.toString(), TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Day Streak", summary.streakDays.toString(), AccentCyan, Modifier.weight(1f))
            MetricCard(
                "Peak Level",
                if (summary.peakDifficulty > 0) String.format(Locale.US, "%.1f", summary.peakDifficulty) else "—",
                AccentEmerald,
                Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it.take(40)
                savedMsg = false
            },
            label = { Text("Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
        )
        OutlinedTextField(
            value = goal,
            onValueChange = {
                goal = it.take(140)
                savedMsg = false
            },
            label = { Text("Personal Practice Note") },
            modifier = Modifier.fillMaxWidth().testTag("profile_goal_input"),
            minLines = 2
        )

        SectionTitle("Preferred Session Length")
        SESSION_PRESETS.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { preset ->
                    SelectableChip(
                        label = preset.label,
                        selected = preferredDuration == preset.durationSec,
                        onClick = {
                            preferredDuration = preset.durationSec
                            savedMsg = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        SectionTitle("Preferred Track Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TrackTheme.entries.forEach { t ->
                SelectableChip(
                    label = t.displayName.split(" ").first(),
                    selected = preferredTheme == t,
                    onClick = {
                        preferredTheme = t
                        savedMsg = false
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Button(
            onClick = {
                onSave(
                    profile.copy(
                        displayName = name.trim().ifBlank { "Driver" },
                        focusGoal = goal.trim(),
                        preferredDurationSec = preferredDuration,
                        preferredTheme = preferredTheme
                    )
                )
                savedMsg = true
            },
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_button"),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Save Profile", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
        }
        if (savedMsg) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Check, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                Text("Profile saved locally.", color = AccentEmerald, fontSize = 12.sp)
            }
        }
    }
}
