package com.focusdrive.app.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.BreathPhase
import com.focusdrive.app.game.FocusSessionEngine
import com.focusdrive.app.game.FocusSessionLog
import com.focusdrive.app.game.FocusTimerPhase
import com.focusdrive.app.game.FocusTimerState
import com.focusdrive.app.game.RoutineItem
import com.focusdrive.app.game.ScreenId
import com.focusdrive.app.game.TaskItem
import com.focusdrive.app.game.TaskPriority
import com.focusdrive.app.game.UserProfile
import com.focusdrive.app.game.WorkingMemoryEngine
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    profile: UserProfile,
    sessionCount: Int,
    openTasksCount: Int,
    focusMinutesToday: Int,
    onStartQuick: () -> Unit,
    onNavigate: (ScreenId) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD9060B14), Color(0x88060B14), Color(0xEE060B14))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .padding(bottom = 78.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusDriveLogo()
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { onNavigate(ScreenId.INSTRUCTIONS) }) {
                        Icon(Icons.Default.Info, contentDescription = "Instructions", tint = TextMuted)
                    }
                    IconButton(onClick = { onNavigate(ScreenId.PROFILE) }) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = AccentCyan)
                    }
                    IconButton(onClick = { onNavigate(ScreenId.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Calm attention training & everyday focus support.",
                    color = TextPrimary,
                    fontSize = 29.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Real-time 3D motion-sensor training, practical task breakdown, flexible focus blocks, and transparent offline measurement.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartQuick,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Start 3D Training", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(ScreenId.FOCUS) },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Focus Block", color = TextPrimary)
                    }
                }

                // Minimal overview cards (cognitive vs everyday kept strictly distinct)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Training", "$sessionCount runs", AccentCyan, Modifier.weight(1f).clickable { onNavigate(ScreenId.PROGRESS) })
                    MetricCard("Open Tasks", "$openTasksCount", AccentEmerald, Modifier.weight(1f).clickable { onNavigate(ScreenId.PLAN) })
                    MetricCard("Focus Min", "$focusMinutesToday", TextPrimary, Modifier.weight(1f).clickable { onNavigate(ScreenId.FOCUS) })
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Driver: ${profile.displayName} · Offline-first (Room local storage)", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                Text(
                    "Experimental cognitive-training & self-management app. Not an FDA-cleared medical device and does not diagnose or treat ADHD.",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun PlanScreen(
    tasks: List<TaskItem>,
    routines: List<RoutineItem>,
    onAddTask: (String, TaskPriority, Int, String) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onAddSubTask: (TaskItem, String) -> Unit,
    onToggleSubTask: (TaskItem, String) -> Unit,
    onUpdateResumeCue: (TaskItem, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleRoutine: (RoutineItem) -> Unit,
    onAddRoutine: (String, String, Int) -> Unit,
    onResetRoutines: () -> Unit,
    onQuickStartFocus: (String, Int) -> Unit
) {
    var newTitle by remember { mutableStateOf("") }
    var newFirstStep by remember { mutableStateOf("") }
    var newMinutes by remember { mutableIntStateOf(15) }
    var newPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var showAddForm by remember { mutableStateOf(false) }
    var newRoutineTitle by remember { mutableStateOf("") }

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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Plan & Routines", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Break complex tasks down & resume after interruptions", color = TextMuted, fontSize = 11.sp)
            }
            Button(
                onClick = { showAddForm = !showAddForm },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(if (showAddForm) "Close" else "Task", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (showAddForm) {
            Column(
                modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(14.dp)).border(1.dp, AccentCyan, RoundedCornerShape(14.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Task title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newFirstStep,
                    onValueChange = { newFirstStep = it },
                    label = { Text("Smallest first step (optional, aids initiation)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    TaskPriority.entries.forEach { p ->
                        val active = p == newPriority
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(if (active) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(8.dp))
                                .clickable { newPriority = p },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(p.label, color = if (active) AccentCyan else TextMuted, fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(5, 15, 25, 45).forEach { mins ->
                        val active = mins == newMinutes
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(if (active) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, if (active) AccentEmerald else BorderSlate, RoundedCornerShape(8.dp))
                                .clickable { newMinutes = mins },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${mins}m", color = if (active) AccentEmerald else TextMuted, fontSize = 11.sp)
                        }
                    }
                }
                Button(
                    onClick = {
                        onAddTask(newTitle, newPriority, newMinutes, newFirstStep)
                        newTitle = ""
                        newFirstStep = ""
                        showAddForm = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Task", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Tasks list
        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(16.dp)
            ) {
                Text("No tasks yet. Add one small step to reduce friction when getting started.", color = TextMuted, fontSize = 12.sp)
            }
        } else {
            tasks.forEach { task ->
                TaskCard(
                    task = task,
                    onToggleTask = { onToggleTask(task) },
                    onAddSubTask = { sub -> onAddSubTask(task, sub) },
                    onToggleSubTask = { sid -> onToggleSubTask(task, sid) },
                    onUpdateResumeCue = { cue -> onUpdateResumeCue(task, cue) },
                    onStart2Min = { onQuickStartFocus(task.title, 2) },
                    onStartFull = { onQuickStartFocus(task.title, task.estimatedMinutes.coerceIn(5, 60)) },
                    onDelete = { onDeleteTask(task.id) }
                )
            }
        }

        // Daily Routines section
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily Routines", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onResetRoutines) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(4.dp))
                Text("Reset Day", color = TextMuted, fontSize = 11.sp)
            }
        }

        routines.forEach { r ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfacePanel, RoundedCornerShape(10.dp))
                    .border(1.dp, if (r.completedToday) AccentEmerald else BorderSlate, RoundedCornerShape(10.dp))
                    .clickable { onToggleRoutine(r) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(
                        if (r.completedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (r.completedToday) AccentEmerald else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            r.title,
                            color = if (r.completedToday) TextMuted else TextPrimary,
                            fontSize = 13.sp,
                            textDecoration = if (r.completedToday) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text("${r.timeOfDay} · ${r.durationMinutes} min", color = TextMuted, fontSize = 10.sp)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newRoutineTitle,
                onValueChange = { newRoutineTitle = it },
                label = { Text("Add routine step") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Button(
                onClick = {
                    if (newRoutineTitle.isNotBlank()) {
                        onAddRoutine(newRoutineTitle, "Anytime", 5)
                        newRoutineTitle = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SurfacePanel, contentColor = AccentCyan),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: TaskItem,
    onToggleTask: () -> Unit,
    onAddSubTask: (String) -> Unit,
    onToggleSubTask: (String) -> Unit,
    onUpdateResumeCue: (String) -> Unit,
    onStart2Min: () -> Unit,
    onStartFull: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var subInput by remember { mutableStateOf("") }
    var cueInput by remember(task.resumeCue) { mutableStateOf(task.resumeCue) }

    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> AccentRose
        TaskPriority.MEDIUM -> AccentAmber
        TaskPriority.LOW -> AccentEmerald
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfacePanel, RoundedCornerShape(12.dp))
            .border(1.dp, if (task.completed) Color(0x5534D399) else BorderSlate, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).clickable { expanded = !expanded }) {
                Checkbox(
                    checked = task.completed,
                    onCheckedChange = { onToggleTask() },
                    colors = CheckboxDefaults.colors(checkedColor = AccentEmerald, checkmarkColor = BgObsidian)
                )
                Column {
                    Text(
                        task.title,
                        color = if (task.completed) TextMuted else TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        "${task.priority.label} · ${task.estimatedMinutes} min" + if (task.subtasks.isNotEmpty()) " · ${task.subtasks.count { it.done }}/${task.subtasks.size} steps" else "",
                        color = priorityColor.copy(alpha = 0.85f),
                        fontSize = 10.sp
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }

        if (task.resumeCue.isNotBlank() && !expanded) {
            Text("Resume at: ${task.resumeCue}", color = AccentCyan, fontSize = 11.sp)
        }

        if (expanded) {
            task.subtasks.forEach { st ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onToggleSubTask(st.id) }.padding(vertical = 2.dp)
                ) {
                    Icon(
                        if (st.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (st.done) AccentEmerald else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        st.title,
                        color = if (st.done) TextMuted else TextPrimary,
                        fontSize = 12.sp,
                        textDecoration = if (st.done) TextDecoration.LineThrough else TextDecoration.None
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = subInput,
                    onValueChange = { subInput = it },
                    label = { Text("Add step") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                TextButton(onClick = {
                    if (subInput.isNotBlank()) {
                        onAddSubTask(subInput)
                        subInput = ""
                    }
                }) { Text("Add", color = AccentCyan) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = cueInput,
                    onValueChange = { cueInput = it },
                    label = { Text("Where I left off (interruption cue)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                TextButton(onClick = { onUpdateResumeCue(cueInput) }) { Text("Save", color = AccentEmerald) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onStart2Min, modifier = Modifier.weight(1f)) {
                    Text("2-min Start", color = AccentEmerald, fontSize = 11.sp)
                }
                Button(
                    onClick = onStartFull,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian)
                ) {
                    Text("Focus ${task.estimatedMinutes}m", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun FocusScreen(
    timer: FocusTimerState,
    focusLogs: List<FocusSessionLog>,
    onStart: (String, Int, Int) -> Unit,
    onPauseResume: () -> Unit,
    onLogInterruption: (String) -> Unit,
    onEndAndSave: () -> Unit
) {
    var taskLabel by remember(timer.taskTitle) { mutableStateOf(timer.taskTitle) }
    var focusMin by remember { mutableIntStateOf(timer.plannedFocusMinutes) }
    var breakMin by remember { mutableIntStateOf(timer.plannedBreakMinutes) }
    var noteInput by remember { mutableStateOf("") }
    var showBreathing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060B14))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Focus & Self-Regulation", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Flexible blocks, distraction recovery & calm resets — no punitive streaks", color = TextMuted, fontSize = 11.sp)
        }

        // Circular progress timer
        val ringColor = when (timer.phase) {
            FocusTimerPhase.BREAK -> AccentEmerald
            FocusTimerPhase.PAUSED -> AccentAmber
            FocusTimerPhase.COMPLETE -> AccentEmerald
            else -> AccentCyan
        }
        val animProgress by animateFloatAsState(
            targetValue = if (timer.phase == FocusTimerPhase.IDLE) 0f else timer.progressFraction,
            animationSpec = tween(durationMillis = 350),
            label = "focusRing"
        )

        Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                drawArc(
                    color = BorderSlate,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animProgress,
                    useCenter = false,
                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    timer.phase.name,
                    color = ringColor,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    Analytics.formatDuration(timer.remainingSec),
                    color = TextPrimary,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text("Interruptions: ${timer.interruptions}", color = TextMuted, fontSize = 11.sp)
            }
        }

        if (timer.phase == FocusTimerPhase.IDLE || timer.phase == FocusTimerPhase.COMPLETE) {
            OutlinedTextField(
                value = taskLabel,
                onValueChange = { taskLabel = it },
                label = { Text("What are you focusing on?") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(10, 15, 25, 45).forEach { m ->
                    val active = focusMin == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .background(if (active) Color(0x66083344) else SurfacePanel, RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(10.dp))
                            .clickable { focusMin = m },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${m}m", color = if (active) AccentCyan else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(3, 5, 10).forEach { b ->
                    val active = breakMin == b
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(if (active) Color(0x44064E3B) else SurfacePanel, RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) AccentEmerald else BorderSlate, RoundedCornerShape(10.dp))
                            .clickable { breakMin = b },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Break ${b}m", color = if (active) AccentEmerald else TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Button(
                onClick = { onStart(taskLabel, focusMin, breakMin) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("Start ${focusMin}m Focus Block", fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPauseResume,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(if (timer.phase == FocusTimerPhase.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null)
                    Text(if (timer.phase == FocusTimerPhase.PAUSED) "Resume" else "Pause", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onEndAndSave,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("End & Log", color = TextPrimary)
                }
            }

            // Neutral distraction recovery logger
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Return cue if distracted") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        onLogInterruption(noteInput)
                        noteInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SurfacePanel, contentColor = AccentAmber),
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Log", fontSize = 12.sp)
                }
            }
        }

        // Optional Box Breathing Reset Card
        OutlinedButton(onClick = { showBreathing = !showBreathing }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.SelfImprovement, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(if (showBreathing) "Hide 4-4-4-4 Attention Reset" else "Optional Attention Reset (Breathing)", color = TextPrimary)
        }
        if (showBreathing) {
            BoxBreathingCard()
        }

        if (focusLogs.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent Focus Blocks", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                focusLogs.take(5).forEach { l ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(10.dp)).border(1.dp, BorderSlate, RoundedCornerShape(10.dp)).padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(l.taskTitle, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${l.elapsedMinutes}m / ${l.plannedMinutes}m · ${l.interruptions} interruption(s)", color = TextMuted, fontSize = 11.sp)
                        }
                        Text(if (l.completed) "Done" else "Logged", color = if (l.completed) AccentEmerald else AccentAmber, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxBreathingCard() {
    var elapsed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsed++
        }
    }
    val phase = FocusSessionEngine.breathingPhaseAt(elapsed)
    val circleColor = when (phase) {
        BreathPhase.INHALE -> AccentCyan
        BreathPhase.HOLD_IN -> AccentEmerald
        BreathPhase.EXHALE -> Color(0xFF38BDF8)
        BreathPhase.HOLD_OUT -> TextMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfacePanel, RoundedCornerShape(14.dp))
            .border(1.dp, circleColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(62.dp).background(circleColor.copy(alpha = 0.18f), CircleShape).border(2.dp, circleColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("${4 - (elapsed % 4)}s", color = circleColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Column {
            Text(phase.label, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(phase.instruction, color = TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun WorkingMemoryDialog(
    onDismiss: () -> Unit,
    onComplete: (nLevel: Int, hits: Int, misses: Int, fa: Int, cr: Int, rts: List<Int>) -> Unit
) {
    var nLevel by remember { mutableIntStateOf(1) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var sequence by remember { mutableStateOf(emptyList<WorkingMemoryEngine.NBackSequenceItem>()) }
    var index by remember { mutableIntStateOf(0) }
    var trialStartMs by remember { mutableStateOf(0L) }
    var responded by remember { mutableStateOf(false) }
    var hits by remember { mutableIntStateOf(0) }
    var misses by remember { mutableIntStateOf(0) }
    var fa by remember { mutableIntStateOf(0) }
    var cr by remember { mutableIntStateOf(0) }
    val rts = remember { mutableListOf<Int>() }

    LaunchedEffect(running, index) {
        if (!running) return@LaunchedEffect
        val item = sequence.getOrNull(index) ?: return@LaunchedEffect
        trialStartMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L
        responded = false
        delay(2200L)
        if (!responded) {
            if (item.isMatch) misses++ else cr++
        }
        if (index + 1 < sequence.size) {
            index++
        } else {
            running = false
            finished = true
            onComplete(nLevel, hits, misses, fa, cr, rts.toList())
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(20.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Working Memory (N-Back)", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (!running && !finished) {
                Text("Tap MATCH when the letter matches the one shown $nLevel step(s) earlier.", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1, 2).forEach { lvl ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .background(if (nLevel == lvl) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(10.dp))
                                .border(1.dp, if (nLevel == lvl) AccentCyan else BorderSlate, RoundedCornerShape(10.dp))
                                .clickable { nLevel = lvl },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$lvl-Back", color = if (nLevel == lvl) AccentCyan else TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Button(
                    onClick = {
                        hits = 0; misses = 0; fa = 0; cr = 0; rts.clear()
                        sequence = WorkingMemoryEngine.generateSequence(length = 16, nLevel = nLevel)
                        index = 0
                        running = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Start 16-Trial Run", fontWeight = FontWeight.Bold)
                }
            } else if (running) {
                val item = sequence.getOrNull(index)
                Text("Trial ${index + 1} / ${sequence.size}", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Box(
                    modifier = Modifier.size(110.dp).background(SurfaceDeep, RoundedCornerShape(18.dp)).border(2.dp, AccentCyan, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item?.symbol ?: "", color = TextPrimary, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        if (!responded && item != null) {
                            responded = true
                            val rt = ((SystemClock.elapsedRealtimeNanos() / 1_000_000L) - trialStartMs).toInt()
                            if (item.isMatch) { hits++; rts.add(rt) } else { fa++ }
                        }
                    },
                    enabled = !responded,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (responded) "Recorded" else "MATCH ($nLevel-Back)", fontWeight = FontWeight.Bold)
                }
            } else {
                val total = (hits + misses + fa + cr).coerceAtLeast(1)
                val acc = ((hits + cr) * 100) / total
                Text("Complete · $acc% accuracy", color = AccentEmerald, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Hits $hits · Misses $misses · False Alarms $fa", color = TextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
            if (!running && !finished) {
                TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) }
            }
        }
    }
}
