package com.iprotator.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7C8CFF),
    onPrimary = Color(0xFF0B1020),
    primaryContainer = Color(0xFF2A3290),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFF39D0B5),
    onSecondary = Color(0xFF05241E),
    secondaryContainer = Color(0xFF12463D),
    onSecondaryContainer = Color(0xFFB5F5E7),
    tertiary = Color(0xFFF5B25A),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE6E9F5),
    surface = Color(0xFF121A2E),
    onSurface = Color(0xFFE6E9F5),
    surfaceVariant = Color(0xFF1C2742),
    onSurfaceVariant = Color(0xFFA9B3CF),
    outline = Color(0xFF3A4568),
    error = Color(0xFFFF7A7A),
    onError = Color(0xFF3B0909),
    errorContainer = Color(0xFF5A1C1C),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun IPRotatorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
