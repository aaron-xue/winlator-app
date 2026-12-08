package com.winlator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF0288D1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3F474F),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF56677A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF37424F),
    onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFF0288D1),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFF1B1E21),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF2D3238),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF37424F),
    onSurfaceVariant = Color(0xFF9E9E9E),
    error = Color(0xFFEF5350),
    onError = Color(0xFFFFFFFF),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0288D1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF455A64),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF607D8B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3DCE0),
    onSecondaryContainer = Color(0xFF424242),
    tertiary = Color(0xFF0288D1),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF424242),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF424242),
    surfaceVariant = Color(0xFFD3DCE0),
    onSurfaceVariant = Color(0xFF757575),
    error = Color(0xFFEF5350),
    onError = Color(0xFFFFFFFF),
)

@Composable
fun WinlatorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content,
    )
}