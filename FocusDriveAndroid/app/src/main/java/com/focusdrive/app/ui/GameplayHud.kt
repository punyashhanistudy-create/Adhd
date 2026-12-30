package com.focusdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusdrive.app.game.Analytics
import com.focusdrive.app.game.AppSettings
import com.focusdrive.app.game.FeedbackKind
import com.focusdrive.app.game.HudSnapshot
import com.focusdrive.app.game.MovementMode
import com.focusdrive.app.game.SessionPhase

@Composable
fun GameplayHud(
    hud: HudSnapshot,
    settings: AppSettings,
    onSteerCenter: () -> Unit,
    onSteerHoldStart: (Int) -> Unit,
    onSteerHoldEnd: () -> Unit,
    onRecenterTilt: () -> Unit,
    onTapPrompt: () -> Unit,
    onWmMatchTap: () -> Unit,
    onPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit,
    onRestart: () -> Unit,
    onEndAndSave: () -> Unit,
    onQuitHome: () -> Unit
) {
    val hudPanelBg = Color(0xD6060B14)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenH = maxHeight

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD perimeter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .background(hudPanelBg, RoundedCornerShape(12.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (hud.phase == SessionPhase.WARMUP) "WARM-UP" else "TRAINING",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        Analytics.formatDuration(hud.remainingSec),
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        String.format(
                            java.util.Locale.US,
                            if (hud.fixedDifficultyUsed) "FIX %.1f · %d%%" else "Lv %.1f/10 · %d%%",
                            hud.difficulty,
                            hud.hitRatePct
                        ),
                        color = if (hud.isResearchSession) AccentEmerald else AccentCyan,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Active target rule
                Row(
                    modifier = Modifier
                        .background(hudPanelBg, RoundedCornerShape(12.dp))
                        .border(1.5.dp, Color(hud.activeRule.colorHex), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShapeGlyph(shape = hud.activeRule.shape, colorHex = hud.activeRule.colorHex, sizeDp = 26.dp)
                    Column {
                        Text("TARGET", color = TextMuted, fontSize = 9.sp, letterSpacing = 1.sp)
                        Text(
                            hud.activeRule.shortLabel,
                            color = Color(hud.activeRule.colorHex),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hud.tiltActive) {
                        HudIconButton(onClick = onRecenterTilt, tint = AccentCyan) {
                            Icon(Icons.Default.Explore, contentDescription = "Recenter tilt", tint = AccentCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                    HudIconButton(onClick = onMuteToggle) {
                        Icon(
                            if (settings.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = "Mute",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HudIconButton(onClick = onPauseToggle) {
                        Icon(
                            if (hud.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = "Pause",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Middle: Calm feedback, break hints, flank Go/No-Go prompt (premature taps & drag handled by FocusDriveGlView)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val bannerText = hud.ruleBannerText
                if (bannerText != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .background(Color(0xEB081C30), RoundedCornerShape(10.dp))
                            .border(1.dp, AccentCyan, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(bannerText, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    hud.feedback?.let { fb ->
                        val border = when (fb.kind) {
                            FeedbackKind.HIT, FeedbackKind.WM_HIT -> AccentEmerald
                            FeedbackKind.RULE_SWITCH, FeedbackKind.BREAK_HINT -> AccentCyan
                            FeedbackKind.MISS -> AccentAmber
                            else -> Color(0xFF94A3B8) // Calm neutral slate for errors (no strobing red)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .background(Color(0xD90B1624), RoundedCornerShape(8.dp))
                                .border(1.dp, border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(fb.text, color = border, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                hud.activePrompt?.takeIf { !hud.isPaused }?.let { prompt ->
                    val border = if (prompt.isNoGo) AccentRose else Color(prompt.rule.colorHex)
                    val remainingFrac = prompt.remainingFraction.coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .align(if (prompt.sideLeft) Alignment.TopStart else Alignment.TopEnd)
                            .padding(top = screenH * 0.14f, start = 14.dp, end = 14.dp)
                            .size(86.dp)
                            .background(if (prompt.isNoGo) Color(0xEB2A0E18) else Color(0xEB061C1C), RoundedCornerShape(16.dp))
                            .border(2.dp, border, RoundedCornerShape(16.dp))
                            .clickable(onClick = onTapPrompt),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ShapeGlyph(
                            shape = if (prompt.isNoGo) null else prompt.rule.shape,
                            isNoGo = prompt.isNoGo,
                            colorHex = prompt.rule.colorHex,
                            sizeDp = 30.dp
                        )
                        Text(
                            if (prompt.isNoGo) "NO-GO" else "TAP!",
                            color = border,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(4.dp)
                                .background(Color(0xFF1E293B), RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(52.dp * remainingFrac)
                                    .height(4.dp)
                                    .background(border, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }

                // Optional 1-Back Working Memory match badge
                hud.activeWmCue?.takeIf { !hud.isPaused && !it.responded }?.let { cue ->
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .background(Color(0xEB0A1828), RoundedCornerShape(14.dp))
                            .border(1.5.dp, AccentEmerald, RoundedCornerShape(14.dp))
                            .clickable(onClick = onWmMatchTap)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("1-BACK · TAP IF MATCH", color = TextMuted, fontSize = 9.sp, letterSpacing = 1.sp)
                        Text(cue.symbol, color = AccentEmerald, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Bottom touch dock + Focus Points (additive-only cosmetic progress)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Focus Points ${hud.focusPoints} · Best ${hud.personalBestPoints}",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "Hits ${hud.targetHits} · Streak ${hud.streak}",
                        color = AccentEmerald,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                if (settings.movementMode == MovementMode.ANALOG) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(Color(0xAA1E293B), RoundedCornerShape(3.dp))
                    ) {
                        val knobW = 28.dp
                        val travel = maxWidth - knobW
                        val norm01 = ((hud.lateralNorm + 1f) / 2f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .offset(x = travel * norm01)
                                .width(knobW)
                                .height(5.dp)
                                .background(AccentCyan, RoundedCornerShape(3.dp))
                        )
                    }
                }

                val leftFirst = !settings.leftHandedLayout
                Row(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leftFirst) {
                        HoldSteerButton("Left", isLeft = true, modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(-1) }, onUp = onSteerHoldEnd)
                        CenterButton(modifier = Modifier.weight(0.8f), onClick = onSteerCenter)
                        HoldSteerButton("Right", isLeft = false, modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(1) }, onUp = onSteerHoldEnd)
                    } else {
                        HoldSteerButton("Right", isLeft = false, modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(1) }, onUp = onSteerHoldEnd)
                        CenterButton(modifier = Modifier.weight(0.8f), onClick = onSteerCenter)
                        HoldSteerButton("Left", isLeft = true, modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(-1) }, onUp = onSteerHoldEnd)
                    }
                }
            }
        }
    }

    if (hud.isPaused) {
        Dialog(onDismissRequest = onPauseToggle) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfacePanel, RoundedCornerShape(20.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(20.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Session Paused", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    String.format(java.util.Locale.US, "%s left · Lv %.1f/10 · Focus Points %d", Analytics.formatDuration(hud.remainingSec), hud.difficulty, hud.focusPoints),
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Target Hits", hud.targetHits.toString(), AccentEmerald, Modifier.weight(1f))
                    MetricCard("Omissions", hud.targetOmissions.toString(), AccentAmber, Modifier.weight(1f))
                    MetricCard("Barriers", hud.collisions.toString(), TextPrimary, Modifier.weight(1f))
                }
                Button(
                    onClick = onPauseToggle,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Resume", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Restart Session", color = TextPrimary)
                }
                OutlinedButton(
                    onClick = onEndAndSave,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("End & Save Summary", color = AccentAmber)
                }
                TextButton(onClick = onQuitHome, modifier = Modifier.fillMaxWidth()) {
                    Text("Exit to Home without saving", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun HudIconButton(
    onClick: () -> Unit,
    tint: Color = BorderSlate,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(Color(0xD6060B14), RoundedCornerShape(12.dp))
            .border(1.dp, tint, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun HoldSteerButton(
    label: String,
    isLeft: Boolean,
    modifier: Modifier,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Row(
        modifier = modifier
            .height(58.dp)
            .background(Color(0xDE0A1322), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF475569), RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onDown()
                        tryAwaitRelease()
                        onUp()
                    }
                )
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLeft) Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = AccentCyan)
        Text(label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (!isLeft) Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AccentCyan)
    }
}

@Composable
private fun CenterButton(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(58.dp)
            .background(Color(0xD40A1322), RoundedCornerShape(14.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("CENTER", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
    }
}
