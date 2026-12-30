package com.focusdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.data.ExportHelper
import com.focusdrive.app.game.AdaptiveEngine
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.ControlMode
import com.focusdrive.app.game.FocusSessionLog
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.RoutineItem
import com.focusdrive.app.game.SESSION_PRESETS
import com.focusdrive.app.game.SessionPreset
import com.focusdrive.app.game.SessionRecord
import com.focusdrive.app.game.TARGET_RULES
import com.focusdrive.app.game.TaskItem
import com.focusdrive.app.game.TrackTheme
import com.focusdrive.app.game.UserProfile
import com.focusdrive.app.game.WorkingMemorySummary
import com.focusdrive.app.research.SessionAnalytics
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TrainScreen(
    selectedPreset: SessionPreset,
    theme: TrackTheme,
    settings: AppSettings,
    sessions: List<SessionRecord>,
    wmSummaries: List<WorkingMemorySummary>,
    onSelectPreset: (SessionPreset) -> Unit,
    onSelectTheme: (TrackTheme) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenWorkingMemory: () -> Unit,
    onBegin: () -> Unit
) {
    val recommendedStart = remember(sessions, settings.startingDifficulty) {
        AdaptiveEngine.recommendStartingDifficulty(sessions, settings.startingDifficulty)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060B14))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Practice Mode", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("No participant ID required · Recommended 5–10 min sessions with gentle breaks", color = TextMuted, fontSize = 11.sp)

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
                        Text(preset.label, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(preset.subtitle, color = if (preset.recommended) AccentEmerald else TextMuted, fontSize = 11.sp)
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
                    Box(Modifier.size(18.dp).background(Color(t.accentHex), RoundedCornerShape(4.dp)))
                    Spacer(Modifier.height(6.dp))
                    Text(t.displayName.split(" ").first(), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(t.description, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        SectionTitle("Steering & Starting Level")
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
                    label = if (lvl == recommendedStart && sessions.isNotEmpty()) "Lv $lvl ★" else "Start Lv $lvl",
                    selected = settings.startingDifficulty == lvl,
                    onClick = { onUpdateSettings(settings.copy(startingDifficulty = lvl)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ToggleCard {
            ToggleRow(
                "Add 1-Back Working Memory cues",
                "Optional triple-task cue inside 3D training",
                settings.workingMemoryEnabled
            ) { onUpdateSettings(settings.copy(workingMemoryEnabled = it)) }
            ToggleRow(
                "Dual-task Go / No-Go tap prompts",
                "Measures true tap-prompt reaction time",
                settings.tapPromptsEnabled
            ) { onUpdateSettings(settings.copy(tapPromptsEnabled = it)) }
        }

        Button(
            onClick = onBegin,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text("Start ${selectedPreset.label} Practice Session", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        SectionTitle("Focused Working Memory Module")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(12.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenWorkingMemory)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Psychology, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(28.dp))
                Column {
                    Text("N-Back Sequence Task (1-Back / 2-Back)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (wmSummaries.isEmpty()) "16-trial updating check" else "Last run: ${wmSummaries.first().accuracyPct}% · ${wmSummaries.first().avgRtMs} ms",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
            Text("Launch", color = AccentEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun InstructionsScreen(onStart: () -> Unit, onBack: () -> Unit) {
    ScreenShell(title = "How FocusDrive Works", subtitle = "Dual-task guide & measure definitions", onBack = onBack) {
        SectionTitle("Track Objects & Actions")
        TARGET_RULES.forEach { rule ->
            Row(
                modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShapeGlyph(shape = rule.shape, colorHex = rule.colorHex, sizeDp = 34.dp)
                Column {
                    Text(rule.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Collect when active; ignore when shown as a distractor.", color = TextMuted, fontSize = 12.sp)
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
                Text("Withhold response. Do not steer into it or tap it.", color = TextMuted, fontSize = 12.sp)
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
                Text("Steer around barriers using real-time tilt, drag, or touch pads.", color = TextMuted, fontSize = 12.sp)
            }
        }

        DisclaimerCard("Only tap-prompt response time is labelled reaction time. Time from target window entry to contact is labelled interception_latency_ms. ${SessionAnalytics.NON_CLINICAL_NOTICE}")

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Go to Practice Mode", fontWeight = FontWeight.Bold)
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

    ScreenShell(title = "User Profile", subtitle = "$sessionCount session(s) stored locally", onBack = onBack) {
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
        if (savedMsg) Text("Profile saved offline.", color = AccentEmerald, fontSize = 12.sp)
    }
}

@Composable
fun ResultsScreen(
    session: SessionRecord,
    personalBestPoints: Int,
    lastSessionPoints: Int,
    onTrainAgain: () -> Unit,
    onOpenProgress: () -> Unit,
    onHome: () -> Unit
) {
    ScreenShell(
        title = if (session.completedFullDuration) "Session Complete" else "Session Summary",
        subtitle = "${session.presetLabel} · ${Analytics.formatDuration(session.actualElapsedSec)} · ${session.difficultyMode.uppercase(Locale.US)}",
        onBack = onHome
    ) {
        // Cosmetic ADHD-friendly Focus Points (additive only, compared to own best/last)
        Column(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, AccentEmerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("Focus Points (cosmetic, hits only)", color = TextMuted, fontSize = 12.sp)
                Text(session.focusPoints.toString(), color = AccentEmerald, fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Text(
                "Personal best: ${maxOf(personalBestPoints, session.focusPoints)} · Previous: $lastSessionPoints · Never subtracts for errors",
                color = TextMuted,
                fontSize = 10.sp
            )
        }

        if (session.actualElapsedSec >= 300) {
            Box(
                modifier = Modifier.fillMaxWidth().background(Color(0x33083344), RoundedCornerShape(10.dp)).border(1.dp, AccentCyan, RoundedCornerShape(10.dp)).padding(10.dp)
            ) {
                Text("Nice work reaching ${session.actualElapsedSec / 60} min. Consider a calm water or stretch break before your next run.", color = AccentCyan, fontSize = 11.sp)
            }
        }

        SectionTitle("Separate Task Measures (Never Combined)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Hit Rate", Analytics.formatPct(session.hitRate), AccentCyan, Modifier.weight(1f))
            MetricCard("Omission Rate", Analytics.formatPct(session.omissionRate), AccentAmber, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Commission Rate", Analytics.formatPct(session.commissionRate), AccentAmber, Modifier.weight(1f))
            MetricCard("d' / Criterion c", "${Analytics.formatNum(session.dPrime)} / ${Analytics.formatNum(session.criterionC)}", AccentCyan, Modifier.weight(1f))
        }

        SectionTitle("Tap-Prompt Reaction Time (n = ${session.tapRtCount})")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Median / Mean", "${Analytics.formatNum(session.tapRtMedianMs, 0)} / ${Analytics.formatNum(session.tapRtMeanMs, 0)} ms", TextPrimary, Modifier.weight(1f))
            MetricCard("Sample SD / CV", "${Analytics.formatNum(session.tapRtSdMs, 1)} ms / ${Analytics.formatNum(session.tapRtCv, 3)}", TextPrimary, Modifier.weight(1f))
        }
        if (session.exGaussianMu != null && session.exGaussianSigma != null && session.exGaussianTau != null) {
            MetricCard(
                "ex-Gaussian (n >= 30, descriptive)",
                "μ=${Analytics.formatNum(session.exGaussianMu, 1)} · σ=${Analytics.formatNum(session.exGaussianSigma, 1)} · τ=${Analytics.formatNum(session.exGaussianTau, 1)} ms",
                AccentEmerald,
                Modifier.fillMaxWidth()
            )
        } else {
            Text("ex-Gaussian (μ/σ/τ): requires n ≥ 30 positively skewed tap-prompt RTs (n=${session.tapRtCount}).", color = TextMuted, fontSize = 10.sp)
        }

        SectionTitle("Interception Latency (Separate from Tap RT)")
        MetricCard(
            "interception_latency_ms (median / mean)",
            "${Analytics.formatNum(session.interceptionLatencyMedianMs, 0)} / ${Analytics.formatNum(session.interceptionLatencyMeanMs, 0)} ms",
            TextPrimary,
            Modifier.fillMaxWidth()
        )

        SectionTitle("Vigilance & Distractor Load")
        val blockText = if (session.blockHitRates.isEmpty()) "—" else {
            session.blockHitRates.mapIndexed { idx, r -> "B${idx + 1}: ${Analytics.formatPct(r)}" }.joinToString(" · ")
        }
        MetricCard("60s Block Hit Rates", blockText, TextPrimary, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Decrement Slope", Analytics.formatNum(session.vigilanceDecrementSlope, 3), AccentCyan, Modifier.weight(1f))
            MetricCard("With / No Distractor", "${Analytics.formatPct(session.hitRateWithDistractor)} / ${Analytics.formatPct(session.hitRateWithoutDistractor)}", TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Frame Drops (>25ms)", session.frameDrops.toString(), if (session.frameDrops > 0) AccentAmber else TextPrimary, Modifier.weight(1f))
            MetricCard("Pauses / Premature", "${session.pauseCount} / ${session.prematureTaps}", TextPrimary, Modifier.weight(1f))
        }

        TrendChart(
            title = if (session.difficultyMode == "fixed") "Fixed-Difficulty Trace" else "Staircase Level (20-trial, ±0.1)",
            subtitle = String.format(Locale.US, "Lv %.1f → %.1f · seed %d", session.startingDifficulty, session.endingDifficulty, session.seed),
            points = session.difficultyTimeline.map { ChartPoint(Analytics.formatDuration(it.tSec), it.level.toFloat()) },
            minVal = 1f,
            maxVal = 10f,
            lineColor = AccentCyan
        )

        DisclaimerCard(SessionAnalytics.NON_CLINICAL_NOTICE)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onTrainAgain,
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Run Again", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = onOpenProgress,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Progress", color = TextPrimary) }
        }
    }
}

@Composable
fun ProgressScreen(
    sessions: List<SessionRecord>,
    tasks: List<TaskItem>,
    routines: List<RoutineItem>,
    focusLogs: List<FocusSessionLog>,
    wmSummaries: List<WorkingMemorySummary>,
    onDeleteSession: (String) -> Unit,
    onExportCsv: suspend () -> String,
    onExportJson: suspend () -> String,
    onOpenResearch: () -> Unit,
    onStartTraining: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cogSummary = remember(sessions) { Analytics.computeDashboardSummary(sessions) }
    val everyday = remember(tasks, routines, focusLogs) { Analytics.computeEverydaySummary(tasks, routines, focusLogs) }
    val ordered = remember(sessions) { sessions.reversed() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060B14))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Progress & Reporting", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Separate measures — never merged into a single score", color = TextMuted, fontSize = 11.sp)

        SectionTitle("Everyday Functioning Summary")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Tasks Done", "${everyday.completedTasks}/${everyday.totalTasks}", AccentEmerald, Modifier.weight(1f))
            MetricCard("Focus Time", "${everyday.focusMinutesLogged} min", AccentCyan, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Routines Today", "${everyday.routinesDoneToday}/${everyday.totalRoutines}", TextPrimary, Modifier.weight(1f))
            MetricCard("Interruptions", everyday.totalInterruptions.toString(), AccentAmber, Modifier.weight(1f))
        }

        SectionTitle("In-Game Measures (Averages Across Sessions)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Hit Rate", Analytics.formatPct(cogSummary.avgHitRate), AccentCyan, Modifier.weight(1f))
            MetricCard("Omission Rate", Analytics.formatPct(cogSummary.avgOmissionRate), AccentAmber, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Commission Rate", Analytics.formatPct(cogSummary.avgCommissionRate), AccentAmber, Modifier.weight(1f))
            MetricCard("Avg d'", Analytics.formatNum(cogSummary.avgDPrime), AccentCyan, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard("Tap RT Med.", "${Analytics.formatNum(cogSummary.avgTapRtMedianMs, 0)} ms", TextPrimary, Modifier.weight(1f))
            MetricCard("Drops / Pauses", "${cogSummary.totalFrameDrops} / ${cogSummary.totalPauses}", TextPrimary, Modifier.weight(1f))
        }

        TrendChart(
            title = "Hit Rate Over Time",
            subtitle = "In-game target & go-prompt hits",
            points = ordered.mapIndexedNotNull { idx, s -> s.hitRate?.let { ChartPoint("#${idx + 1}", (it * 100.0).toFloat()) } },
            minVal = 0f,
            maxVal = 100f,
            lineColor = AccentCyan,
            unit = "%"
        )

        TrendChart(
            title = "Difficulty Progression (1.0 – 10.0)",
            subtitle = "Ending level per session (fixed protocols stay flat)",
            points = ordered.mapIndexed { idx, s -> ChartPoint("#${idx + 1}", s.endingDifficulty.toFloat()) },
            minVal = 1f,
            maxVal = 10f,
            lineColor = AccentEmerald
        )

        if (wmSummaries.isNotEmpty()) {
            MetricCard("N-Back Working Memory", "${wmSummaries.size} run(s) · Latest ${wmSummaries.first().accuracyPct}%", AccentEmerald, Modifier.fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val csv = onExportCsv()
                            ExportHelper.shareTextFile(context, "focusdrive_sessions.csv", "text/csv", "FocusDrive Sessions CSV", csv, "Share Sessions CSV")
                        }
                    }
                },
                enabled = sessions.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(4.dp))
                Text("CSV File", color = TextPrimary, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val json = onExportJson()
                            ExportHelper.shareTextFile(context, "focusdrive_backup.json", "application/json", "FocusDrive Backup JSON", json, "Share Backup JSON")
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(4.dp))
                Text("JSON File", color = TextPrimary, fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66083344), RoundedCornerShape(12.dp))
                .border(1.dp, AccentCyan, RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenResearch)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Science, contentDescription = null, tint = AccentCyan)
                Column {
                    Text("Research Mode", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Consent confirmation, fixed difficulty, raw events & audit log", color = TextMuted, fontSize = 11.sp)
                }
            }
            Text("Open", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        SectionTitle("Session History (${sessions.size})")
        if (sessions.isEmpty()) {
            Button(
                onClick = onStartTraining,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Start First Session", fontWeight = FontWeight.Bold) }
        } else {
            sessions.forEach { s ->
                Row(
                    modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${s.presetLabel} · ${if (s.isResearchSession) "Research" else "Practice"} · FP ${s.focusPoints}",
                            color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Hit ${Analytics.formatPct(s.hitRate)} · d' ${Analytics.formatNum(s.dPrime)} · Lv ${String.format(Locale.US, "%.1f", s.endingDifficulty)}",
                            color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(onClick = { onDeleteSession(s.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AccentRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        DisclaimerCard(SessionAnalytics.NON_CLINICAL_NOTICE)
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    tiltStatusMessage: String,
    sessionCount: Int,
    onUpdateSettings: (AppSettings) -> Unit,
    onRecenterTilt: () -> Unit,
    onOpenResearch: () -> Unit,
    onExportJson: suspend () -> String,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showConfirm by remember { mutableStateOf(false) }

    ScreenShell(title = "Settings", subtitle = "Controls, accessibility, offline data & Research Mode", onBack = onBack) {
        // Research Mode entry card directly behind Settings (Step 3.3)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x44083344), RoundedCornerShape(12.dp))
                .border(1.dp, AccentCyan, RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenResearch)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Science, contentDescription = null, tint = AccentCyan)
                Column {
                    Text("Research Mode", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Participant ID, consent checkbox, fixed difficulty & FileProvider export", color = TextMuted, fontSize = 11.sp)
                }
            }
            Text("Open", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tiltStatusMessage, color = TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onRecenterTilt) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Recenter Tilt", color = AccentCyan, fontSize = 12.sp)
            }
        }

        SectionTitle("Steering & Sensitivity")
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
            valueRange = 1f..10f, steps = 8,
            colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
        )
        Text("Tilt Sensitivity: ${settings.tiltSensitivity}/10", color = TextPrimary, fontSize = 13.sp)
        Slider(
            value = settings.tiltSensitivity.toFloat(),
            onValueChange = { onUpdateSettings(settings.copy(tiltSensitivity = it.toInt())) },
            valueRange = 1f..10f, steps = 8,
            colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
        )

        SectionTitle("Staircase & Personalisation")
        ToggleCard {
            ToggleRow("Auto-adaptive Staircase", "20-resolved-trial window, ±0.1 step", settings.personalisation.autoAdaptEnabled) {
                onUpdateSettings(settings.copy(personalisation = settings.personalisation.copy(autoAdaptEnabled = it)))
            }
            ToggleRow("Gentle check-in reminders", "Optional low-priority offline WorkManager reminder", settings.gentleRemindersEnabled) {
                onUpdateSettings(settings.copy(gentleRemindersEnabled = it))
            }
        }
        val capVal = settings.personalisation.userOverrideLevel?.toFloat() ?: 10f
        Text("Difficulty Ceiling Override: Lv ${String.format(Locale.US, "%.0f", capVal)}", color = TextPrimary, fontSize = 13.sp)
        Slider(
            value = capVal,
            onValueChange = { v ->
                val rounded = v.toInt().toDouble()
                onUpdateSettings(
                    settings.copy(
                        personalisation = settings.personalisation.copy(
                            userOverrideLevel = if (rounded >= 10.0) null else rounded
                        )
                    )
                )
            },
            valueRange = 2f..10f, steps = 7,
            colors = SliderDefaults.colors(thumbColor = AccentEmerald, activeTrackColor = AccentEmerald)
        )

        SectionTitle("Accessibility & Calm Feedback")
        ToggleCard {
            ToggleRow("High contrast palette", "Boost text & border contrast", settings.highContrast) {
                onUpdateSettings(settings.copy(highContrast = it))
            }
            ToggleRow("Reduced motion", "Also honours Android Remove Animations setting", settings.reducedMotion) {
                onUpdateSettings(settings.copy(reducedMotion = it))
            }
            ToggleRow("Audio cues", "Offline synthesized tones", settings.soundEnabled) {
                onUpdateSettings(settings.copy(soundEnabled = it))
            }
            ToggleRow("Haptic feedback", "Vibration on hits and collisions", settings.hapticsEnabled) {
                onUpdateSettings(settings.copy(hapticsEnabled = it))
            }
            ToggleRow("Reverse thumb buttons", "Left-handed layout", settings.leftHandedLayout) {
                onUpdateSettings(settings.copy(leftHandedLayout = it))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val json = onExportJson()
                            ExportHelper.shareTextFile(context, "focusdrive_backup.json", "application/json", "FocusDrive Backup JSON", json, "Share Backup JSON")
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Backup JSON File", color = TextPrimary, fontSize = 12.sp) }
            OutlinedButton(onClick = { showConfirm = true }, enabled = sessionCount > 0, modifier = Modifier.weight(1f)) {
                Text("Clear ($sessionCount)", color = AccentRose, fontSize = 12.sp)
            }
        }

        DisclaimerCard(SessionAnalytics.NON_CLINICAL_NOTICE)
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = SurfacePanel,
            title = { Text("Clear all session history?", color = TextPrimary) },
            text = { Text("This deletes all $sessionCount locally saved sessions and raw events.", color = TextMuted) },
            confirmButton = {
                TextButton(onClick = { onClearHistory(); showConfirm = false }) { Text("Clear", color = AccentRose) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

@Composable
private fun ScreenShell(title: String, subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060B14))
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
private fun ToggleCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(14.dp)).border(1.dp, BorderSlate, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun SelectableChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(42.dp)
            .background(if (selected) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) AccentCyan else BorderSlate, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) AccentCyan else Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun DisclaimerCard(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF0A1322), RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp)
    ) { Text(text, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp) }
}
