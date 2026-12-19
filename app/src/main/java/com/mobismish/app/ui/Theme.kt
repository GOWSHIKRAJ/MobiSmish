package com.mobismish.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B5C5A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3E8E5),
    onPrimaryContainer = Color(0xFF00201F),
    secondaryContainer = Color(0xFFD6E5E3),
    onSecondaryContainer = Color(0xFF10201F),
    background = Color(0xFFFAFDFC),
    onBackground = Color(0xFF191C1C),
    surface = Color(0xFFFAFDFC),
    onSurface = Color(0xFF191C1C),
    surfaceVariant = Color(0xFFE3EBEA),
    onSurfaceVariant = Color(0xFF3F4948),
    surfaceContainerLow = Color(0xFFF2F8F7),
    surfaceContainer = Color(0xFFEDF4F3),
    surfaceContainerHigh = Color(0xFFE8F0EF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD3CE),
    onPrimary = Color(0xFF003735),
    primaryContainer = Color(0xFF0B504E),
    onPrimaryContainer = Color(0xFFC3E8E5),
    secondaryContainer = Color(0xFF324B49),
    onSecondaryContainer = Color(0xFFD6E5E3),
    background = Color(0xFF101414),
    onBackground = Color(0xFFE0E3E2),
    surface = Color(0xFF101414),
    onSurface = Color(0xFFE0E3E2),
    surfaceVariant = Color(0xFF263130),
    onSurfaceVariant = Color(0xFFBEC9C7),
    surfaceContainerLow = Color(0xFF171D1D),
    surfaceContainer = Color(0xFF1B2222),
    surfaceContainerHigh = Color(0xFF1F2827),
)

/** Fixed colours, not wallpaper colours, so that scam warnings always look the same. */
@Composable
fun MobiSmishTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
