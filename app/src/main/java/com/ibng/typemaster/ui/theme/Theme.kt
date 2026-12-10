package com.ibng.typemaster.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5E9E),
    onPrimary = Color.White,
    secondary = Color(0xFF4A6572),
    background = Color(0xFFF6F8FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE3E9EF),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFDAD6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CC2F5),
    onPrimary = Color(0xFF00315A),
    secondary = Color(0xFFB0C6D3),
    background = Color(0xFF111418),
    surface = Color(0xFF1A1E24),
    surfaceVariant = Color(0xFF2A3038),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5C1A1A)
)

@Composable
fun TypeMasterTheme(themeMode: String = "system", content: @Composable () -> Unit) {
    val dark = when (themeMode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
