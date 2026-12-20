package com.focusdrive.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF060B14)
val SurfacePanel = Color(0xFF0D1726)
val SurfaceDeep = Color(0xFF08101C)
val BorderSlate = Color(0xFF1E293B)
val BorderActive = Color(0xFF22D3EE)
val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)
val AccentCyan = Color(0xFF22D3EE)
val AccentEmerald = Color(0xFF34D399)
val AccentAmber = Color(0xFFF59E0B)
val AccentRose = Color(0xFFF43F5E)

private val FocusDriveDarkScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF04101C),
    secondary = AccentEmerald,
    onSecondary = Color(0xFF041410),
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfacePanel,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDeep,
    onSurfaceVariant = TextMuted,
    error = AccentRose
)

@Composable
fun FocusDriveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FocusDriveDarkScheme,
        content = content
    )
}
