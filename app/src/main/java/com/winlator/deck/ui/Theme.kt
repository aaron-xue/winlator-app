package com.winlator.deck.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Editor color palette. A faithful, reduced port of DroidDeck's Palette for the layout editor. */
class Palette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val line: Color,
    val line2: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val primary2: Color,
    val onPrimary: Color,
    val signal: Color,
    val good: Color,
    val error: Color = Color(0xFFFF8A80),
    val warning: Color = Color(0xFFFFB547),
)

/** Default Graphite palette, matching DroidDeck's GRAPHITE theme used by the editor. */
val DeckPalette = Palette(
    background = Color(0xFF0A0B0D),
    surface = Color(0xFF121417),
    surfaceVariant = Color(0xFF1A1D22),
    line = Color(0xFF262A31),
    line2 = Color(0xFF343A43),
    onBackground = Color(0xFFF2F4F7),
    onSurfaceVariant = Color(0xFF9AA3AF),
    primary = Color(0xFF1A9FFF),
    primary2 = Color(0xFF1487DB),
    onPrimary = Color(0xFF03111F),
    signal = Color(0xFF1A9FFF),
    good = Color(0xFF4CD37F),
)

val LocalPalette = staticCompositionLocalOf { DeckPalette }

val Palette.onSignal: Color get() = if (signal.luminance() > 0.18f) Color(0xFF03111F) else Color.White

internal val LocalSolidPalette = staticCompositionLocalOf<Palette?> { null }
internal val LocalFrost = staticCompositionLocalOf<Any?> { null }

private fun Palette.scheme() = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    secondary = onSurfaceVariant,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onBackground,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    error = error,
)

@Composable
internal fun SolidSurfaces(content: @Composable () -> Unit) {
    val solid = LocalSolidPalette.current
    if (solid == null) content()
    else CompositionLocalProvider(LocalPalette provides solid, LocalSolidPalette provides null, LocalFrost provides null) {
        MaterialTheme(colorScheme = solid.scheme(), typography = MaterialTheme.typography, content = content)
    }
}

@Composable
fun DeckTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides DeckPalette) {
        MaterialTheme(colorScheme = DeckPalette.scheme()) {
            FocusGlideHost(content = content)
        }
    }
}