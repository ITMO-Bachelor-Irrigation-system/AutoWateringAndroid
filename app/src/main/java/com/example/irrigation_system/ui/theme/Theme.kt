package com.example.irrigation_system.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Paper = Color(0xFFF6F7F1)
val Ink = Color(0xFF23342B)
val Forest = Color(0xFF405F4E)
val Muted = Color(0xFF647065)
val SoftGreen = Color(0xFFE8EDE3)
val Line = Color(0xFFDADFD5)
val White = Color(0xFFFFFFFF)

private val LightColorScheme = lightColorScheme(
    primary = Forest,
    onPrimary = White,
    primaryContainer = SoftGreen,
    onPrimaryContainer = Ink,
    secondary = Forest,
    secondaryContainer = SoftGreen,
    onSecondaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = SoftGreen,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = Color(0xFFA63930),
)

@Composable
fun Irrigation_systemTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColorScheme, typography = Typography, content = content)
}
