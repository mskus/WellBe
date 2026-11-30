package com.wellbe.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6B5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6EFE8),
    onPrimaryContainer = Color(0xFF0E372E),
    secondary = Color(0xFF4F635D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EEEC),
    onSecondaryContainer = Color(0xFF1D2C28),
    background = Color(0xFFF8FAF9),
    onBackground = Color(0xFF181D1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181D1B),
    surfaceVariant = Color(0xFFEDF2F0),
    onSurfaceVariant = Color(0xFF4A5552)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF88CEBE),
    onPrimary = Color(0xFF0A372D),
    primaryContainer = Color(0xFF1E4F44),
    onPrimaryContainer = Color(0xFFD6EFE8),
    secondary = Color(0xFFB3C7C1),
    onSecondary = Color(0xFF21342F),
    secondaryContainer = Color(0xFF2B3B37),
    onSecondaryContainer = Color(0xFFDCEBE6),
    background = Color(0xFF111514),
    onBackground = Color(0xFFE6ECEA),
    surface = Color(0xFF181D1C),
    onSurface = Color(0xFFE6ECEA),
    surfaceVariant = Color(0xFF232B29),
    onSurfaceVariant = Color(0xFFABB7B3)
)

@Composable
fun WellBeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
