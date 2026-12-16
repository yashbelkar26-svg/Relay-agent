package com.relayagent.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgOled = Color(0xFF0B141A)
val SurfaceCard = Color(0xFF111B21)
val SurfaceElevated = Color(0xFF202C33)
val TextPrimary = Color(0xFFE9EDEF)
val TextSecondary = Color(0xFF8696A0)
val AccentEmerald = Color(0xFF00A884)
val AccentInstagram = Color(0xFFF472B6)

private val DarkColors = darkColorScheme(
    primary = AccentEmerald,
    secondary = AccentInstagram,
    background = BgOled,
    surface = SurfaceCard,
    surfaceVariant = SurfaceElevated,
    onPrimary = BgOled,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun RelayAgentTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
