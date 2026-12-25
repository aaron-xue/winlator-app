package com.winlator.deck

import android.content.Context
import com.winlator.deck.ui.CustomThemeColors
import com.winlator.deck.ui.Themes

object SessionPrefs {
    const val CONTROLLER_DECK = "deck"
    const val CONTROLLER_STEAM = "steamcontroller"
    const val CONTROLLER_SWITCH_PRO = "switchpro"
    const val CONTROLLER_XBOX360 = "xbox360"
    const val CONTROLLER_DS4 = "dualshock4"
    const val CONTROLLER_DUALSENSE = "dualsense"
    const val CONTROLLER_NONE = "none"

    const val OSC_AUTO = "auto"
    const val OSC_ALWAYS = "always"
    const val OSC_STEAM_QAM = "steam-qam"
    const val OSC_NEVER = "never"
    const val OSC_STEAM_TOUCH = "steam-touch"

    const val TOUCH_PAD = "touchpad"
    const val TOUCH_DIRECT = "direct"
    const val TOUCH_GESTURES = "gestures"
    const val TOUCH_OFF = "off"

    const val SURFACE_STICK = "stick"
    const val SURFACE_TRACKPAD = "trackpad"

    private fun prefs(context: Context) = context.getSharedPreferences("winlator-deck", Context.MODE_PRIVATE)

    fun lowLatency(context: Context): Boolean = prefs(context).getBoolean("lowLatency", false)

    fun steamController(context: Context): String =
        prefs(context).getString("steamController", CONTROLLER_XBOX360) ?: CONTROLLER_XBOX360

    fun oscMode(context: Context, steamSession: Boolean = true): String =
        prefs(context).getString("oscMode", OSC_AUTO) ?: OSC_AUTO

    fun oscRearButtons(context: Context): Boolean = prefs(context).getBoolean("oscRearButtons", false)

    fun oscTrackpads(context: Context): Boolean = prefs(context).getBoolean("oscTrackpads", false)

    fun gamepadSurface(context: Context, right: Boolean): String =
        prefs(context).getString(if (right) "surface.right" else "surface.left", null)
            ?: if (right) SURFACE_TRACKPAD else SURFACE_STICK

    // Theme
    fun theme(context: Context): String =
        prefs(context).getString("theme", Themes.GRAPHITE) ?: Themes.GRAPHITE

    fun setTheme(context: Context, theme: String) {
        prefs(context).edit().putString("theme", theme).apply()
    }

    fun gradientColors(context: Context): Pair<Int, Int> {
        val p = prefs(context)
        val primary = p.getInt("gradientPrimary", Themes.DEFAULT_PRIMARY)
        val secondary = p.getInt("gradientSecondary", Themes.DEFAULT_SECONDARY)
        return primary to secondary
    }

    fun setGradientColors(context: Context, primary: Int, secondary: Int) {
        prefs(context).edit().putInt("gradientPrimary", primary).putInt("gradientSecondary", secondary).apply()
    }

    fun gradientFromSystem(context: Context): Boolean =
        prefs(context).getBoolean("gradientFromSystem", false)

    fun setGradientFromSystem(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("gradientFromSystem", on).apply()
    }

    fun rgbSpeed(context: Context): Int =
        prefs(context).getInt("rgbSpeed", Themes.DEFAULT_RGB_SPEED)

    fun setRgbSpeed(context: Context, speed: Int) {
        prefs(context).edit().putInt("rgbSpeed", speed).apply()
    }

    fun customRgbEnabled(context: Context): Boolean =
        prefs(context).getBoolean("customRgbEnabled", false)

    fun setCustomRgbEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("customRgbEnabled", enabled).apply()
    }

    fun trueBlackHighlight(context: Context): Int =
        prefs(context).getInt("trueBlackHighlight", Themes.DEFAULT_HIGHLIGHT)

    fun setTrueBlackHighlight(context: Context, highlight: Int) {
        prefs(context).edit().putInt("trueBlackHighlight", highlight).apply()
    }

    fun customThemeColors(context: Context): CustomThemeColors {
        val p = prefs(context)
        if (!p.contains("customBackground")) return CustomThemeColors()
        return CustomThemeColors(
            background = p.getInt("customBackground", 0xFF0A0B0D.toInt()),
            surface = p.getInt("customSurface", 0xFF121417.toInt()),
            surfaceVariant = p.getInt("customSurfaceVariant", 0xFF1A1D22.toInt()),
            line = p.getInt("customLine", 0xFF262A31.toInt()),
            line2 = p.getInt("customLine2", 0xFF343A43.toInt()),
            onBackground = p.getInt("customOnBackground", 0xFFF2F4F7.toInt()),
            onSurfaceVariant = p.getInt("customOnSurfaceVariant", 0xFF9AA3AF.toInt()),
            primary = p.getInt("customPrimary", 0xFF1A9FFF.toInt()),
            onPrimary = p.getInt("customOnPrimary", 0xFF03111F.toInt()),
            signal = p.getInt("customSignal", 0xFF1A9FFF.toInt()),
            good = p.getInt("customGood", 0xFF4CD37F.toInt()),
            error = p.getInt("customError", 0xFFFF8A80.toInt()),
            warning = p.getInt("customWarning", 0xFFFFB547.toInt()),
        )
    }

    fun setCustomThemeColors(context: Context, colors: CustomThemeColors) {
        prefs(context).edit()
            .putInt("customBackground", colors.background)
            .putInt("customSurface", colors.surface)
            .putInt("customSurfaceVariant", colors.surfaceVariant)
            .putInt("customLine", colors.line)
            .putInt("customLine2", colors.line2)
            .putInt("customOnBackground", colors.onBackground)
            .putInt("customOnSurfaceVariant", colors.onSurfaceVariant)
            .putInt("customPrimary", colors.primary)
            .putInt("customOnPrimary", colors.onPrimary)
            .putInt("customSignal", colors.signal)
            .putInt("customGood", colors.good)
            .putInt("customError", colors.error)
            .putInt("customWarning", colors.warning)
            .apply()
    }
}