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
import androidx.compose.ui.platform.testTag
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
import java.util.Locale

@Composable
fun GameplayHud(
    hud: HudSnapshot,
    settings: AppSettings,
    onSteerCenter: () -> Unit,
    onSteerHoldStart: (Int) -> Unit,
    onSteerHoldEnd: () -> Unit,
    onRecenterTilt: () -> Unit,
    onTapPrompt: () -> Unit,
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
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        String.format(Locale.US, "Lv %d · Trial %d/%d · %d%%", hud.currentBlockLevel, hud.trialIndex, hud.blockTrialCount, hud.accuracy),
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        hud.speedMsLabel,
                        color = TextMuted,
                        fontSize = 9.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }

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
                            fontWeight = FontWeight.Bold,
                            fontFamily = OxaniumFontFamily
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hud.tiltActive) {
                        HudIconButton(
                            onClick = onRecenterTilt,
                            tint = AccentCyan,
                            testTag = "hud_recenter_button"
                        ) {
                            Icon(Icons.Default.Explore, contentDescription = "Recenter tilt", tint = AccentCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                    HudIconButton(onClick = onMuteToggle, testTag = "hud_mute_button") {
                        Icon(
                            if (settings.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (settings.soundEnabled) "Mute audio" else "Unmute audio",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HudIconButton(onClick = onPauseToggle, testTag = "hud_pause_button") {
                        Icon(
                            if (hud.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (hud.isPaused) "Resume" else "Pause",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val bannerText = hud.ruleBannerText
                if (bannerText != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                            .background(Color(0xEB081C30), RoundedCornerShape(10.dp))
                            .border(1.dp, AccentCyan, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(bannerText, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    hud.feedback?.let { fb ->
                        val border = when (fb.kind) {
                            FeedbackKind.HIT -> AccentEmerald
                            FeedbackKind.RULE_SWITCH -> AccentCyan
                            FeedbackKind.MISS -> AccentAmber
                            else -> AccentRose
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .background(Color(0xD90B1624), RoundedCornerShape(8.dp))
                                .border(1.dp, border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(fb.text, color = border, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                hud.activePrompt?.takeIf { !hud.isPaused }?.let { prompt ->
                    val border = if (prompt.isNoGo) AccentRose else Color(prompt.rule.colorHex)
                    val remainingFrac = ((prompt.expiresAtMs - System.currentTimeMillis()).toFloat() / prompt.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .align(if (prompt.sideLeft) Alignment.TopStart else Alignment.TopEnd)
                            .padding(
                                top = screenH * 0.14f,
                                start = 14.dp,
                                end = 14.dp
                            )
                            .size(88.dp)
                            .background(if (prompt.isNoGo) Color(0xEB380816) else Color(0xEB061C1C), RoundedCornerShape(16.dp))
                            .border(2.dp, border, RoundedCornerShape(16.dp))
                            .testTag("tap_prompt_button")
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
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(4.dp)
                                .background(BorderSlate, RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(54.dp * remainingFrac)
                                    .height(4.dp)
                                    .background(border, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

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
                        "Score ${hud.score} · Streak ${hud.streak}",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        "Hits ${hud.targetHits} · Err ${hud.collisions + hud.falseAlarms + hud.nogoErrors}",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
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
                        HoldSteerButton("Left", isLeft = true, testTag = "steer_left_button", modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(-1) }, onUp = onSteerHoldEnd)
                        CenterButton(modifier = Modifier.weight(0.8f), onClick = onSteerCenter)
                        HoldSteerButton("Right", isLeft = false, testTag = "steer_right_button", modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(1) }, onUp = onSteerHoldEnd)
                    } else {
                        HoldSteerButton("Right", isLeft = false, testTag = "steer_right_button", modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(1) }, onUp = onSteerHoldEnd)
                        CenterButton(modifier = Modifier.weight(0.8f), onClick = onSteerCenter)
                        HoldSteerButton("Left", isLeft = true, testTag = "steer_left_button", modifier = Modifier.weight(1f), onDown = { onSteerHoldStart(-1) }, onUp = onSteerHoldEnd)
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
                Text(
                    "Session Paused",
                    color = TextPrimary,
                    fontFamily = OxaniumFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    String.format(Locale.US, "%s left · Lv %.1f/10 · Score %d", Analytics.formatDuration(hud.remainingSec), hud.difficulty, hud.score),
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Hits", hud.targetHits.toString(), AccentEmerald, Modifier.weight(1f))
                    MetricCard("Misses", hud.targetMisses.toString(), AccentAmber, Modifier.weight(1f))
                    MetricCard("Obs.", hud.collisions.toString(), AccentRose, Modifier.weight(1f))
                }
                Button(
                    onClick = onPauseToggle,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_resume_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgObsidian),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Resume Training", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_restart_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Restart Session", color = TextPrimary)
                }
                OutlinedButton(
                    onClick = onEndAndSave,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("End & Save Summary", color = AccentAmber)
                }
                TextButton(
                    onClick = onQuitHome,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_quit_button")
                ) {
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
    testTag: String = "",
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(Color(0xD6060B14), RoundedCornerShape(12.dp))
            .border(1.dp, tint, RoundedCornerShape(12.dp))
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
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
    testTag: String,
    modifier: Modifier,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Row(
        modifier = modifier
            .height(58.dp)
            .background(Color(0xDE0A1322), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF475569), RoundedCornerShape(14.dp))
            .testTag(testTag)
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
            .testTag("steer_center_button")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("CENTER", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
    }
}
