package com.foxden.foxmusic

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Obsidian = Color(0xFF121212)
val Elevated = Color(0xFF1E1E1E)
val FoxOrange = Color(0xFFFF6B00)
val FoxAmber = Color(0xFFFFB300)
val TextMuted = Color(0xFFB0B0B0)

private val FoxColors = darkColorScheme(
    primary = FoxOrange,
    onPrimary = Color.Black,
    secondary = FoxAmber,
    onSecondary = Color.Black,
    background = Obsidian,
    onBackground = Color(0xFFF0F0F0),
    surface = Obsidian,
    onSurface = Color(0xFFF0F0F0),
    surfaceVariant = Elevated,
    onSurfaceVariant = TextMuted,
)

@Composable
fun FoxMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FoxColors, content = content)
}
