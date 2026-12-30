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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AuditEvent
import com.focusdrive.app.game.ConsentRecord
import com.focusdrive.app.game.ResearchLaunchConfig
import com.focusdrive.app.game.ResearchManager
import com.focusdrive.app.research.SessionAnalytics
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round

/**
 * Isolated Research Mode screen (reached via Settings or Progress).
 * Research sessions CANNOT start unless the consent/ethics confirmation checkbox is ticked.
 * Exports write files shared via FileProvider (never Intent.EXTRA_TEXT).
 */
@Composable
fun ResearchScreen(
    defaultParticipantId: String,
    consents: List<ConsentRecord>,
    auditLogs: List<AuditEvent>,
    onRotateParticipantId: () -> Unit,
    onRevokeConsent: (ConsentRecord) -> Unit,
    onLaunchResearch: (ResearchLaunchConfig) -> Unit,
    onExportSessionsCsv: suspend () -> String,
    onExportRawEventsCsv: suspend () -> String,
    onExportBundleJson: suspend () -> String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pidInput by remember(defaultParticipantId) { mutableStateOf(defaultParticipantId) }
    var consentChecked by remember { mutableStateOf(false) }
    var studyArm by remember { mutableStateOf("control") }
    var visit by remember { mutableStateOf("baseline") }
    var fixedMode by remember { mutableStateOf(true) }
    var lockedLevel by remember { mutableFloatStateOf(3.0f) }
    var durationSec by remember { mutableIntStateOf(300) }
    var seedInput by remember { mutableStateOf("") }
    var enableWm by remember { mutableStateOf(false) }
    var enableTapPrompts by remember { mutableStateOf(true) }
    var showDictionary by remember { mutableStateOf(false) }
    var showAudit by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Science, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                    Text("Research Mode", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
                Text("Protocol ${ResearchManager.PROTOCOL_VERSION} · Practice mode needs no ID", color = TextMuted, fontSize = 11.sp)
            }
        }

        // Anonymous participant ID
        Column(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Anonymous Participant ID", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onRotateParticipantId) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Generate", color = AccentCyan, fontSize = 11.sp)
                }
            }
            OutlinedTextField(
                value = pidInput,
                onValueChange = { pidInput = it },
                label = { Text("Participant ID (no names/PII)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        // Mandatory consent/ethics checkbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (consentChecked) Color(0x33064E3B) else SurfacePanel, RoundedCornerShape(12.dp))
                .border(1.dp, if (consentChecked) AccentEmerald else AccentAmber, RoundedCornerShape(12.dp))
                .clickable { consentChecked = !consentChecked }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = consentChecked,
                onCheckedChange = { consentChecked = it },
                colors = CheckboxDefaults.colors(checkedColor = AccentEmerald, checkmarkColor = BgObsidian)
            )
            Text(
                "Study team confirms valid consent/assent and ethics approval",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp
            )
        }

        // Study arm & visit
        Column(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Study Arm", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResearchManager.STUDY_ARMS.forEach { arm ->
                    val active = studyArm == arm
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .background(if (active) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                            .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(8.dp))
                            .clickable { studyArm = arm },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(arm.replaceFirstChar { it.uppercase(Locale.US) }, color = if (active) AccentCyan else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Text("Visit", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResearchManager.VISITS.forEach { v ->
                    val active = visit == v
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .background(if (active) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                            .border(1.dp, if (active) AccentEmerald else BorderSlate, RoundedCornerShape(8.dp))
                            .clickable { visit = v },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(v.replaceFirstChar { it.uppercase(Locale.US) }, color = if (active) AccentEmerald else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Text("Duration", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(60 to "1m", 300 to "5m", 600 to "10m", 900 to "15m").forEach { (sec, label) ->
                    val active = durationSec == sec
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(if (active) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                            .border(1.dp, if (active) AccentCyan else BorderSlate, RoundedCornerShape(8.dp))
                            .clickable { durationSec = sec },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (active) AccentCyan else TextMuted, fontSize = 11.sp)
                    }
                }
            }

            Text("Difficulty Mode", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .background(if (fixedMode) Color(0x44064E3B) else SurfaceDeep, RoundedCornerShape(8.dp))
                        .border(1.dp, if (fixedMode) AccentEmerald else BorderSlate, RoundedCornerShape(8.dp))
                        .clickable { fixedMode = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Fixed (Locked)", color = if (fixedMode) AccentEmerald else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .background(if (!fixedMode) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(8.dp))
                        .border(1.dp, if (!fixedMode) AccentCyan else BorderSlate, RoundedCornerShape(8.dp))
                        .clickable { fixedMode = false },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Staircase (20-trial)", color = if (!fixedMode) AccentCyan else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (fixedMode) {
                val snapped = (round(lockedLevel * 10f) / 10f)
                Text("Locked Difficulty Level: Lv ${String.format(Locale.US, "%.1f", snapped)} (1.0–10.0)", color = AccentEmerald, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Slider(
                    value = lockedLevel,
                    onValueChange = { lockedLevel = (round(it * 10f) / 10f).coerceIn(1.0f, 10.0f) },
                    valueRange = 1.0f..10.0f,
                    colors = SliderDefaults.colors(thumbColor = AccentEmerald, activeTrackColor = AccentEmerald)
                )
            }

            OutlinedTextField(
                value = seedInput,
                onValueChange = { seedInput = it },
                label = { Text("Optional RNG Seed (integer, blank = random)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            ToggleRow("Go / No-Go tap prompts (true RT)", "Logged as TAP_RESPONSE / TAP_OMISSION / TAP_AVOID", enableTapPrompts) {
                enableTapPrompts = it
            }
            ToggleRow("1-Back Working Memory cues", "Optional concurrent updating task", enableWm) {
                enableWm = it
            }
        }

        Button(
            onClick = {
                val snapped = if (fixedMode) (round(lockedLevel * 10.0) / 10.0).coerceIn(1.0, 10.0) else null
                onLaunchResearch(
                    ResearchLaunchConfig(
                        participantId = pidInput.trim(),
                        consentConfirmed = consentChecked,
                        studyArm = studyArm,
                        visit = visit,
                        durationSec = durationSec,
                        fixedDifficultyLevel = snapped,
                        optionalSeedText = seedInput,
                        enableWorkingMemory = enableWm,
                        enableTapPrompts = enableTapPrompts
                    )
                )
            },
            enabled = consentChecked,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text(
                if (consentChecked) "Start Research Session" else "Confirm Consent Checkbox to Start",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }

        // FileProvider exports (no Intent.EXTRA_TEXT)
        Text("File Exports (via FileProvider)", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val csv = onExportSessionsCsv()
                            ExportHelper.shareTextFile(
                                context,
                                "focusdrive_sessions.csv",
                                "text/csv",
                                "FocusDrive Sessions CSV",
                                csv,
                                "Share Sessions CSV"
                            )
                            exportStatus = "Shared focusdrive_sessions.csv"
                        }.onFailure { exportStatus = "Export failed: ${it.message}" }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                Text("Sessions CSV", color = TextPrimary, fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val csv = onExportRawEventsCsv()
                            ExportHelper.shareTextFile(
                                context,
                                "focusdrive_events.csv",
                                "text/csv",
                                "FocusDrive Raw Events CSV",
                                csv,
                                "Share Raw Events CSV"
                            )
                            exportStatus = "Shared focusdrive_events.csv"
                        }.onFailure { exportStatus = "Export failed: ${it.message}" }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                Text("Events CSV", color = TextPrimary, fontSize = 11.sp)
            }
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    runCatching {
                        val json = onExportBundleJson()
                        ExportHelper.shareTextFile(
                            context,
                            "focusdrive_research_bundle.json",
                            "application/json",
                            "FocusDrive Research Bundle JSON",
                            json,
                            "Share Research JSON Bundle"
                        )
                        exportStatus = "Shared focusdrive_research_bundle.json"
                    }.onFailure { exportStatus = "Export failed: ${it.message}" }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Share, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(15.dp))
            Spacer(Modifier.size(6.dp))
            Text("Share Full JSON (Sessions + Events + Data Dictionary + Audit)", color = TextPrimary, fontSize = 11.sp)
        }
        if (exportStatus != null) {
            Text(exportStatus!!, color = AccentEmerald, fontSize = 11.sp)
        }

        if (consents.isNotEmpty()) {
            Text("Consent Records (${consents.size})", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            consents.take(5).forEach { c ->
                Row(
                    modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(10.dp)).border(1.dp, BorderSlate, RoundedCornerShape(10.dp)).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${c.protocolId} · ${c.participantId}", color = TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(
                            if (c.revokedAtIso != null) "Revoked ${c.revokedAtIso}" else "Confirmed ${c.consentedAtIso}",
                            color = if (c.revokedAtIso != null) AccentRose else AccentEmerald,
                            fontSize = 10.sp
                        )
                    }
                    if (c.revokedAtIso == null) {
                        TextButton(onClick = { onRevokeConsent(c) }) {
                            Text("Revoke", color = AccentRose, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).clickable { showDictionary = !showDictionary }.padding(12.dp)
        ) {
            Text(
                if (showDictionary) "Hide Data Dictionary (${Analytics.DATA_DICTIONARY.size} fields)" else "Show Data Dictionary (${Analytics.DATA_DICTIONARY.size} fields)",
                color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (showDictionary) {
            Analytics.DATA_DICTIONARY.forEach { d ->
                Column(modifier = Modifier.fillMaxWidth().background(SurfaceDeep, RoundedCornerShape(8.dp)).padding(10.dp)) {
                    Text("${d.field} [${d.unit}] · ${d.domain}", color = TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(d.description, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().background(SurfacePanel, RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).clickable { showAudit = !showAudit }.padding(12.dp)
        ) {
            Text(
                if (showAudit) "Hide Audit Log (${auditLogs.size})" else "Show Audit Log (${auditLogs.size})",
                color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (showAudit) {
            auditLogs.take(30).forEach { a ->
                Column(modifier = Modifier.fillMaxWidth().background(SurfaceDeep, RoundedCornerShape(8.dp)).padding(8.dp)) {
                    Text("${a.ts} · ${a.action.uppercase(Locale.US)}", color = AccentCyan, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Text(a.detail, color = TextPrimary, fontSize = 11.sp)
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0A1322), RoundedCornerShape(12.dp)).border(1.dp, BorderSlate, RoundedCornerShape(12.dp)).padding(12.dp)
        ) {
            Text(SessionAnalytics.NON_CLINICAL_NOTICE, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}
