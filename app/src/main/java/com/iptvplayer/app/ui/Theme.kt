package com.iptvplayer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFF7C9CFF),
    onPrimary = Color(0xFF0B1030),
    secondaryContainer = Color(0xFF26324D),
    onSecondaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE6E9EF),
    surface = Color(0xFF151A22),
    onSurface = Color(0xFFE6E9EF),
    surfaceVariant = Color(0xFF1F2630),
    onSurfaceVariant = Color(0xFFA7B0BE),
    error = Color(0xFFFF8A80),
)

@Composable
fun IPTVTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
