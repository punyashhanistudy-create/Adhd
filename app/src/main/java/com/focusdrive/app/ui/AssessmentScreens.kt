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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.AssessmentRunnerUiState
import com.focusdrive.app.game.Analytics
import com.focusdrive.assessment.AssessmentProtocol
import com.focusdrive.assessment.AssessmentProtocols
import com.focusdrive.cognitive.CognitiveDomain
import com.focusdrive.persistence.AssessmentSessionRecord
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun AssessmentHubScreen(
    onSelectProtocol: (AssessmentProtocol) -> Unit,
    onOpenDashboard: () -> Unit,
    onBack: () -> Unit
) {
    ScreenShell(
        title = "Assessment Mode",
        subtitle = "Standardised fixed-protocol battery (v${AssessmentProtocols.PROTOCOL_VERSION})",
        onBack = onBack
    ) {
        DisclaimerCard(
            "Fixed difficulty · Fixed timing · Zero adaptive adjustment. Practice trials run separately from scored trials. Results are experimental cognitive-task measurements stored locally — NOT a medical diagnosis or clinical ADHD norm."
        )

        AssessmentProtocols.ALL_PROTOCOLS.forEach { protocol ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfacePanel, RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (protocol.isExperimentalBeta) AccentAmber.copy(alpha = 0.55f) else BorderSlate,
                        RoundedCornerShape(14.dp)
                    )
                    .testTag("protocol_${protocol.id}")
                    .clickable { onSelectProtocol(protocol) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        protocol.title,
                        color = TextPrimary,
                        fontFamily = OxaniumFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (protocol.isExperimentalBeta) "BETA" else "v${protocol.version}",
                        color = if (protocol.isExperimentalBeta) AccentAmber else AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier
                            .background(
                                if (protocol.isExperimentalBeta) Color(0x33F59E0B) else Color(0x3322D3EE),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(protocol.subtitle, color = TextSecondary, fontSize = 12.sp)
                Text(
                    "Practice ${protocol.practiceTrials} · Scored ${protocol.scoredTrials} · Show ${protocol.showMs}ms · Window ${protocol.responseWindowMs}ms · Fixed Lv ${protocol.fixedDifficulty.toInt()}",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        OutlinedButton(
            onClick = onOpenDashboard,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("assessment_hub_dashboard_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("View Separate Assessment Reports", color = TextPrimary)
        }
    }
}

@Composable
fun AssessmentRunnerScreen(
    state: AssessmentRunnerUiState,
    onBeginPhase: () -> Unit,
    onRespond: (String) -> Unit,
    onStimulusTimeout: () -> Unit,
    onAbort: () -> Unit
) {
    val protocol = state.protocol
    val item = state.currentItem

    // Deterministic fixed-timing window scheduler (uses monotonic onset in ViewModel)
    LaunchedEffect(state.awaitingIntro, state.inGap, state.currentIndex, state.totalItems) {
        if (state.awaitingIntro || item == null) return@LaunchedEffect
        if (state.inGap) {
            delay(protocol.isiGapMs)
            onStimulusTimeout()
        } else {
            delay(protocol.responseWindowMs)
            onStimulusTimeout()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        protocol.title,
                        color = TextPrimary,
                        fontFamily = OxaniumFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            state.awaitingIntro -> "Protocol v${protocol.version} · Fixed Lv ${protocol.fixedDifficulty.toInt()}"
                            item?.isPractice == true -> "PRACTICE TRIAL (unscored) · ${state.currentIndex + 1}/${protocol.practiceTrials}"
                            else -> "SCORED TRIAL · ${state.scoredCompleted + 1}/${protocol.scoredTrials}"
                        },
                        color = if (item?.isPractice == true) AccentAmber else AccentCyan,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
                OutlinedButton(
                    onClick = onAbort,
                    modifier = Modifier.height(48.dp).testTag("assessment_abort_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "End early", tint = AccentRose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("End", color = AccentRose, fontSize = 12.sp)
                }
            }

            if (!state.awaitingIntro) {
                LinearProgressIndicator(
                    progress = { (state.currentIndex.toFloat() / maxOf(1, state.totalItems).toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = if (item?.isPractice == true) AccentAmber else AccentCyan,
                    trackColor = BorderSlate
                )
            }

            // Center stimulus or standardised instructions
            if (state.awaitingIntro) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfacePanel, RoundedCornerShape(18.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Standardised Instructions",
                        color = AccentCyan,
                        fontFamily = OxaniumFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        protocol.instructions,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "First: ${protocol.practiceTrials} unscored practice items.\nNext: ${protocol.scoredTrials} scored trials at fixed timing (${protocol.showMs}ms show / ${protocol.responseWindowMs}ms window).",
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onBeginPhase,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("assessment_start_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Start Practice & Assessment", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        item?.ruleLabel ?: "",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(SurfacePanel, RoundedCornerShape(22.dp))
                            .border(
                                2.dp,
                                if (state.inGap) BorderSlate else Color(item?.colourHex ?: 0xFF22D3EE),
                                RoundedCornerShape(22.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.inGap || item == null) {
                            Text("+", color = TextMuted, fontSize = 42.sp, fontFamily = JetBrainsMonoFontFamily)
                        } else {
                            Text(
                                item.glyphLabel,
                                color = Color(item.colourHex),
                                fontSize = if (protocol.domain == CognitiveDomain.SELECTIVE_ATTENTION) 34.sp else 54.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = OxaniumFontFamily,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Response controls (separate channels for 2-choice vs single-response paradigms)
            if (!state.awaitingIntro) {
                val twoChoice = protocol.domain == CognitiveDomain.SELECTIVE_ATTENTION ||
                    protocol.domain == CognitiveDomain.COGNITIVE_FLEXIBILITY
                if (twoChoice) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onRespond("LEFT") },
                            enabled = !state.inGap,
                            modifier = Modifier.weight(1f).height(64.dp).testTag("assessment_left_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = SurfacePanel, contentColor = AccentCyan),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                if (protocol.domain == CognitiveDomain.SELECTIVE_ATTENTION) "◄ LEFT" else "CYAN / ●",
                                fontFamily = OxaniumFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Button(
                            onClick = { onRespond("RIGHT") },
                            enabled = !state.inGap,
                            modifier = Modifier.weight(1f).height(64.dp).testTag("assessment_right_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = SurfacePanel, contentColor = AccentAmber),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                if (protocol.domain == CognitiveDomain.SELECTIVE_ATTENTION) "RIGHT ►" else "AMBER / ◆",
                                fontFamily = OxaniumFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = { onRespond("TAP") },
                        enabled = !state.inGap,
                        modifier = Modifier.fillMaxWidth().height(72.dp).testTag("assessment_tap_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            if (protocol.domain == CognitiveDomain.WORKING_MEMORY) "MATCH" else "TAP",
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun AssessmentResultsScreen(
    record: AssessmentSessionRecord,
    onRunAgain: () -> Unit,
    onOpenDashboard: () -> Unit,
    onBack: () -> Unit
) {
    val m = record.metrics
    ScreenShell(
        title = if (record.interrupted) "Assessment Interrupted" else "Assessment Complete",
        subtitle = "${record.domain.displayName} · Protocol ${record.protocolId} v${record.protocolVersion} · Seed ${record.seed}",
        onBack = onBack
    ) {
        if (record.isExperimentalBeta) {
            DisclaimerCard("EXPERIMENTAL BETA MODULE: Working-memory N-back results are exploratory and excluded from the core battery until formal psychometric validation.")
        }
        if (record.interrupted) {
            DisclaimerCard("Session ended early. Completed scored trials were preserved immutably and remaining/active trials were flagged as interrupted.")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                "Accuracy",
                m.accuracy?.let { String.format(Locale.US, "%.1f%%", it * 100.0) } ?: "—",
                AccentEmerald,
                Modifier.weight(1f)
            )
            MetricCard(
                "Hit Rate",
                m.hitRate?.let { String.format(Locale.US, "%.1f%%", it * 100.0) } ?: "—",
                AccentCyan,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                "Omissions",
                m.omissionRate?.let { String.format(Locale.US, "%.1f%%", it * 100.0) } ?: "—",
                AccentAmber,
                Modifier.weight(1f)
            )
            MetricCard(
                "Commissions",
                m.commissionRate?.let { String.format(Locale.US, "%.1f%%", it * 100.0) } ?: "—",
                AccentRose,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                "Median RT",
                m.medianRtMs?.let { String.format(Locale.US, "%.0f ms", it) } ?: "—",
                TextPrimary,
                Modifier.weight(1f)
            )
            MetricCard(
                "RT SD / CV",
                if (m.rtStandardDeviationMs != null && m.rtCoefficientOfVariation != null) {
                    String.format(Locale.US, "%.0f / %.2f", m.rtStandardDeviationMs, m.rtCoefficientOfVariation)
                } else "—",
                TextPrimary,
                Modifier.weight(1f)
            )
        }

        if (m.congruencyInterferenceMs != null || m.switchCostMs != null || m.vigilanceDecrementPct != null || m.dPrime != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                m.dPrime?.let {
                    MetricCard("d' (log-linear)", String.format(Locale.US, "%.2f", it), AccentCyan, Modifier.weight(1f))
                }
                m.congruencyInterferenceMs?.let {
                    MetricCard("Interference", String.format(Locale.US, "%+.0f ms", it), AccentAmber, Modifier.weight(1f))
                }
                m.switchCostMs?.let {
                    MetricCard("Switch Cost", String.format(Locale.US, "%+.0f ms", it), AccentAmber, Modifier.weight(1f))
                }
                m.vigilanceDecrementPct?.let {
                    MetricCard("Vigilance Δ", String.format(Locale.US, "%+.1f%%", it), if (it > 10.0) AccentAmber else AccentEmerald, Modifier.weight(1f))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(12.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Data Quality & Exclusion Audit", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Valid scored: ${m.validTrialCount} · Excluded: ${m.excludedTrialCount} · Premature (<150ms): ${m.prematureCount} · Late (>3000ms): ${m.lateOutlierCount}",
                color = TextMuted,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
            Text(
                "Invalid ts: ${m.invalidTimestampCount} · Duplicates: ${m.duplicateCount} · Interrupted: ${m.interruptedCount} · Speed-accuracy flag: ${if (m.speedAccuracyTradeOff) "YES" else "No"}",
                color = TextMuted,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
            Text(
                "Date: ${Analytics.formatShortDate(record.dateIso)} · Input: ${record.inputMethod} · Fixed Lv ${record.fixedDifficulty.toInt()}",
                color = TextSecondary,
                fontSize = 11.sp
            )
        }

        DisclaimerCard("Assessment records are stored separately from adaptive training history and never generate a diagnostic ADHD label or proprietary TOVA score.")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onRunAgain,
                modifier = Modifier.weight(1f).height(50.dp).testTag("assessment_run_again_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Run Again", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
            }
            OutlinedButton(
                onClick = onOpenDashboard,
                modifier = Modifier.weight(1f).height(50.dp).testTag("assessment_open_dashboard_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Reports", color = TextPrimary)
            }
        }
    }
}

@Composable
fun PrivacyScreen(
    localProfileId: String,
    storedTrials: Int,
    onExportJson: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    ScreenShell(
        title = "Privacy & Data Control",
        subtitle = "Offline-first · Zero cloud uploads · No third-party analytics",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfacePanel, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(20.dp))
                Text("Local-Only Storage", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text("Pseudonymous Local ID: $localProfileId", color = AccentCyan, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
            Text("Immutable Trial Rows Stored: $storedTrials", color = TextSecondary, fontSize = 12.sp)
            Text(
                "All cognitive assessment results, adaptive training sessions, raw trial timestamps, and motor baselines remain exclusively on your device in local SQLite storage. FocusDrive requests no internet, camera, microphone, location, or storage permissions and includes no ad or tracking SDKs.",
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
        Button(
            onClick = onExportJson,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("privacy_export_json_button"),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Export Complete Local JSON Backup", fontWeight = FontWeight.Bold, fontFamily = OxaniumFontFamily)
        }
        OutlinedButton(
            onClick = onClearAll,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("privacy_wipe_all_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Delete All Local Records Permanently", color = AccentRose)
        }
        DisclaimerCard("Data Retention: Records remain locally until you delete them or uninstall the app. FocusDrive is an experimental educational platform — not an FDA-cleared medical device.")
    }
}
