package com.centromedia.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF04201C),
    secondary = Color(0xFF7DD3FC), background = Color(0xFF0E1116), onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF161B22), onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1F2630), onSurfaceVariant = Color(0xFF9AA5B1),
    outline = Color(0xFF2B3340)
)
private val Light = lightColorScheme(
    primary = Color(0xFF0F766E), secondary = Color(0xFF0369A1),
    background = Color(0xFFF6F8FA), surface = Color(0xFFFFFFFF)
)

@Composable
fun CentroTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
