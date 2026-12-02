package dev.adam.grokbotglyphs.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF050505)
private val Paper = Color(0xFFF4F1EA)
private val Muted = Color(0xFFB7B1A6)
private val Card = Color(0xFF141414)
private val Orange = Color(0xFFE85D14)

private val Colors = darkColorScheme(
    background = Ink,
    surface = Card,
    surfaceVariant = Color(0xFF1C1C1C),
    onBackground = Paper,
    onSurface = Paper,
    onSurfaceVariant = Muted,
    primary = Orange,
    onPrimary = Color(0xFF1A0A04),
    secondary = Color(0xFFF2A324),
    onSecondary = Color(0xFF1A1004),
    outline = Color(0xFF33302C),
)

@Composable
fun GrokGlyphTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
