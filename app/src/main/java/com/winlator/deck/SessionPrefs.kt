package com.winlator.deck

import android.content.Context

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
}