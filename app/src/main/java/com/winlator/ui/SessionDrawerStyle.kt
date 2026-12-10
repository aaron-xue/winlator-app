package com.winlator.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// WinNative SessionDrawerStyle 配色（完全对齐）
object SessionDrawerStyle {
    const val SheetAlpha = 0.86f
    const val SurfaceAlpha = 0.72f
    const val PressedAlpha = 0.88f
    const val GradientLift = 0.014f

    val Accent = Color(0xFF2196F3)
    val ActiveAccent = Color(0xFF29B6F6)
    val FocusFill = Color(0xFF0E2438)
    val TextPrimary = Color(0xFFF0F4FF).copy(alpha = 0.88f)
    val TextSecondary = Color(0xFF7A8FA8).copy(alpha = 0.82f)
    val Outline = Color(0xFF2A2A3A)
    val Background = Color(0xFF18181D).copy(alpha = SheetAlpha)
    val PaneSurface = Color(0xFF18181D).copy(alpha = SheetAlpha)
    val PaneSurfacePressed = Color(0xFF232B3A).copy(alpha = PressedAlpha)
    val TopRailSurface = Color(0xFF1C1C2A).copy(alpha = SheetAlpha)
    val TileResting = Color(0xFF20283A).copy(alpha = SurfaceAlpha)
    val TileExitResting = Color(0xFF3A2125).copy(alpha = SurfaceAlpha)
    val TileExitPressed = Color(0xFF4A2A30).copy(alpha = PressedAlpha)
    val PaneInnerResting = Color(0xFF161622).copy(alpha = SurfaceAlpha)
    val PaneInnerPressed = Color(0xFF242B3A).copy(alpha = PressedAlpha)
    val RestingCardBorder = Color(0xFF2A2A3A).copy(alpha = 0.72f)
    val DisabledCardBorder = Color(0xFF202033).copy(alpha = 0.58f)
    val ActiveCardBorder = ActiveAccent
    val GlassExitTint = Color(0xFFE07B6B)
    val Divider = Color(0xFF2A2A3A).copy(alpha = 0.6f)

    val Width = 300.dp
    val StartPadding = 6.dp
    val VerticalPadding = 6.dp
    const val PaneScaleMin = 0.78f
    const val PaneScaleReferenceHeightDp = 520f
}