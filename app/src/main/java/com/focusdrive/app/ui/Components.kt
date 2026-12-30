package com.focusdrive.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusdrive.app.game.StimulusShape
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun FocusDriveLogo(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(32.dp)) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = AccentCyan.copy(alpha = 0.25f),
                style = Stroke(width = 2.5f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawLine(AccentCyan, Offset(w * 0.26f, h * 0.80f), Offset(w * 0.44f, h * 0.24f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(AccentCyan, Offset(w * 0.74f, h * 0.80f), Offset(w * 0.56f, h * 0.24f), strokeWidth = 3f, cap = StrokeCap.Round)
            val ship = Path().apply {
                moveTo(w * 0.50f, h * 0.30f)
                lineTo(w * 0.65f, h * 0.68f)
                lineTo(w * 0.50f, h * 0.60f)
                lineTo(w * 0.35f, h * 0.68f)
                close()
            }
            drawPath(ship, color = AccentEmerald)
        }
        Row {
            Text(
                "FOCUS",
                color = TextPrimary,
                fontFamily = OxaniumFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                "DRIVE",
                color = AccentCyan,
                fontFamily = OxaniumFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }
    }
}

@Composable
fun ShapeGlyph(
    shape: StimulusShape? = null,
    isNoGo: Boolean = false,
    isObstacle: Boolean = false,
    colorHex: Long = 0xFF34D399,
    sizeDp: Dp = 32.dp
) {
    val tint = Color(colorHex)
    val desc = when {
        isNoGo -> "No-Go octagon"
        isObstacle -> "Hazard barrier"
        shape == StimulusShape.ORB -> "Sphere target"
        shape == StimulusShape.PRISM -> "Hex prism target"
        else -> "Diamond target"
    }
    Canvas(
        modifier = Modifier
            .size(sizeDp)
            .semantics { contentDescription = desc }
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.36f
        when {
            isNoGo -> {
                val p = Path()
                for (i in 0 until 8) {
                    val a = (i * 45.0 - 22.5) * PI / 180.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                drawPath(p, color = AccentRose)
                drawLine(Color.White, Offset(cx - r * 0.42f, cy - r * 0.42f), Offset(cx + r * 0.42f, cy + r * 0.42f), strokeWidth = 3f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx + r * 0.42f, cy - r * 0.42f), Offset(cx - r * 0.42f, cy + r * 0.42f), strokeWidth = 3f, cap = StrokeCap.Round)
            }
            isObstacle -> {
                drawRoundRect(
                    color = AccentRose,
                    topLeft = Offset(w * 0.14f, h * 0.30f),
                    size = Size(w * 0.72f, h * 0.36f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRect(color = Color(0xFF334155), topLeft = Offset(w * 0.16f, h * 0.66f), size = Size(w * 0.12f, h * 0.22f))
                drawRect(color = Color(0xFF334155), topLeft = Offset(w * 0.72f, h * 0.66f), size = Size(w * 0.12f, h * 0.22f))
            }
            shape == StimulusShape.ORB -> {
                drawCircle(color = tint.copy(alpha = 0.22f), radius = r * 1.25f, center = Offset(cx, cy))
                drawCircle(color = tint, radius = r * 0.9f, center = Offset(cx, cy))
            }
            shape == StimulusShape.PRISM -> {
                val p = Path()
                for (i in 0 until 6) {
                    val a = (i * 60.0 - 90.0) * PI / 180.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                drawPath(p, color = tint)
            }
            else -> {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.85f, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.85f, cy)
                    close()
                }
                drawPath(p, color = tint)
            }
        }
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    accent: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SurfacePanel, RoundedCornerShape(12.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(label, color = TextMuted, fontSize = 11.sp, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            color = accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = OxaniumFontFamily
        )
    }
}

data class ChartPoint(val label: String, val value: Float)

@Composable
fun TrendChart(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    minVal: Float,
    maxVal: Float,
    lineColor: Color,
    unit: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfacePanel, RoundedCornerShape(14.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))

        if (points.isEmpty()) {
            Text(
                "No data recorded yet. Complete a session to populate this chart.",
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            val range = max(0.01f, maxVal - minVal)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .semantics { contentDescription = "$title chart with ${points.size} points" }
            ) {
                val w = size.width
                val h = size.height
                for (i in 0..3) {
                    val gy = h * (i / 3f)
                    drawLine(
                        color = BorderSlate,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.2f
                    )
                }
                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size == 1) w / 2f else w * (idx.toFloat() / (points.size - 1))
                    val norm = ((pt.value - minVal) / range).coerceIn(0f, 1f)
                    val y = h - norm * (h - 18f) - 9f
                    Offset(x, y)
                }
                if (coords.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(coords.first().x, h)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, h)
                        close()
                    }
                    drawPath(fillPath, color = lineColor.copy(alpha = 0.14f))

                    val path = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                }
                coords.forEach { c ->
                    drawCircle(color = BgObsidian, radius = 7.5f, center = c)
                    drawCircle(color = lineColor, radius = 5f, center = c)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${points.first().label}: ${formatChartVal(points.first().value)}$unit",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    "${points.last().label}: ${formatChartVal(points.last().value)}$unit",
                    color = lineColor,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}

private fun formatChartVal(v: Float): String {
    return if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
}

@Composable
fun ToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(description, color = TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = BgObsidian,
                checkedTrackColor = AccentCyan
            )
        )
    }
}

@Composable
fun ScreenShell(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF0060B14))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column {
                    Text(
                        title,
                        color = TextPrimary,
                        fontFamily = OxaniumFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(subtitle, color = TextMuted, fontSize = 11.sp)
                }
            }
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        color = TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (selected) Color(0x66083344) else SurfaceDeep, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) AccentCyan else BorderSlate, RoundedCornerShape(10.dp))
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) AccentCyan else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun DisclaimerCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A1322), RoundedCornerShape(12.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(text, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}
