package com.winlator.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.R

// WinNative 风格配色
val WinlatorAccent = Color(0xFF1A9FFF)
val WinlatorAccentBright = Color(0xFF29B6F6)
val WinlatorTextPrimary = Color(0xFFF0F4FF)
val WinlatorTextSecondary = Color(0xFF9CB0C7)

/** 当前是否使用深色主题，供组件按主题选择配色。 */
val LocalDarkTheme = staticCompositionLocalOf { true }

private val DarkColorScheme = darkColorScheme(
    primary = WinlatorAccent,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0E2438),
    onPrimaryContainer = Color(0xFFB3E5FC),
    secondary = Color(0xFF7A8FA8),
    onSecondary = Color(0xFF11111C),
    secondaryContainer = Color(0xFF1C1C2A),
    onSecondaryContainer = WinlatorTextPrimary,
    tertiary = WinlatorAccentBright,
    onTertiary = Color(0xFF11111C),
    background = Color(0xFF11111C),
    onBackground = WinlatorTextPrimary,
    surface = Color(0xFF1C1C2A),
    onSurface = WinlatorTextPrimary,
    surfaceVariant = Color(0xFF21212A),
    onSurfaceVariant = WinlatorTextSecondary,
    outline = Color(0xFF2A2A3A),
    outlineVariant = Color(0xFF21212A),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF3A2125),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceTint = WinlatorAccent,
    inverseSurface = Color(0xFFF0F4FF),
    inverseOnSurface = Color(0xFF18181D),
    inversePrimary = Color(0xFF00639B),
    scrim = Color(0xFF000000),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0288D1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3E5FC),
    onPrimaryContainer = Color(0xFF00334D),
    secondary = Color(0xFF607D8B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3DCE0),
    onSecondaryContainer = Color(0xFF263238),
    tertiary = Color(0xFF039BE5),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE3E8EE),
    onSurfaceVariant = Color(0xFF5F6B76),
    outline = Color(0xFFC4CDD6),
    outlineVariant = Color(0xFFE3E8EE),
    error = Color(0xFFE53935),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surfaceTint = Color(0xFF0288D1),
    inverseSurface = Color(0xFF1A1C1E),
    inverseOnSurface = Color(0xFFF4F6FA),
    inversePrimary = Color(0xFF80D8FF),
    scrim = Color(0xFF000000),
)

private val WinlatorFontFamily = FontFamily(
    Font(R.font.inter_medium, FontWeight.Light),
    Font(R.font.inter_medium, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_medium, FontWeight.SemiBold),
    Font(R.font.inter_medium, FontWeight.Bold),
)

private val BaseTypography = Typography()

private val WinlatorTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = WinlatorFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = WinlatorFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = WinlatorFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = WinlatorFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = WinlatorFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = WinlatorFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = WinlatorFontFamily),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = WinlatorFontFamily),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = WinlatorFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = WinlatorFontFamily, fontSize = 16.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = WinlatorFontFamily, fontSize = 14.sp),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = WinlatorFontFamily, fontSize = 12.sp),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = WinlatorFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = WinlatorFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = WinlatorFontFamily),
)

private val WinlatorShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun WinlatorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = WinlatorTypography,
            shapes = WinlatorShapes,
            content = content,
        )
    }
}