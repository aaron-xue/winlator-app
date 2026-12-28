package com.winlator.deck

import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.graphics.toArgb
import com.winlator.core.FileUtils
import com.winlator.deck.ui.Themes
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.xserver.XServer
import java.io.File

/**
 * Hosts the deck on-screen controls inside Winlator: builds the bridge, router and view, and wires an existing
 * [ControlsProfile] (`.icp`) into the deck renderer via [WinlatorLayouts].
 */
class DeckControlsHost(context: Context, private val xServer: XServer, fakeInputDir: File) {
    private val padBridge = PadBridge(fakeInputDir)
    private val router = InputRouter(WinlatorInputOutput(xServer))
    val view: OnScreenControls = OnScreenControls(context, padBridge)
    private var activeProfile: ControlsProfile? = null

    init {
        padBridge.setInputRouter(router)
        padBridge.setGamepadSink { state -> writeGamepadState(state) }
    }

    /** Loads and renders an `.icp` profile, or hides the overlay when it cannot be imported. */
    fun showProfile(profile: ControlsProfile?) {
        activeProfile = profile
        val imported = profile?.let { importProfile(it) }
        val layout = imported?.first
        router.setProfile(buildProfile(imported?.second))
        view.updateLayout(layout)
        applyTheme(layout?.theme)
        view.visibility = if (layout == null) View.GONE else View.VISIBLE
    }

    /** Applies the profile's own theme (or the global fallback) to the rendered controls. */
    fun applyTheme(themeId: String? = null) {
        val p = themeId?.let { Themes.paletteFor(view.context, it) } ?: Themes.current(view.context)
        view.applyTheme(p.primary.toArgb(), p.onPrimary.toArgb(), p.surface.toArgb(), p.line.toArgb(),
            p.onBackground.toArgb(), p.onSurfaceVariant.toArgb(), p.surfaceVariant.toArgb(), p.line2.toArgb(), p.background.toArgb())
    }

    /** Routes the virtual gamepad state back through Winlator's native gamepad UDP path. */
    private fun writeGamepadState(state: PadState) {
        val winHandler = xServer.winHandler ?: return
        val profile = activeProfile ?: return
        val gs = profile.gamepadState
        gs.thumbLX = state.leftX
        gs.thumbLY = state.leftY
        gs.thumbRX = state.rightX
        gs.thumbRY = state.rightY
        gs.triggerL = state.leftTrigger
        gs.triggerR = state.rightTrigger
        gs.dpad[0] = state.up
        gs.dpad[1] = state.right
        gs.dpad[2] = state.down
        gs.dpad[3] = state.left
        var buttons = 0
        for (i in 0..9) if (state.isDown(i)) buttons = buttons or (1 shl i)
        gs.buttons = buttons.toShort()
        winHandler.gamepadHandler.sendGamepadState(profile)
    }

    fun hide() {
        activeProfile = null
        router.setProfile(InputProfile.defaults(InputProfile.GAME))
        view.updateLayout(null)
        view.visibility = View.GONE
    }

    /** Forwards touches that miss every on-screen control to [target] (Winlator's touchpad). */
    fun setTouchMissTarget(target: View?) {
        view.onTouchMiss = if (target == null) null else { event: MotionEvent -> target.onTouchEvent(event) }
    }

    fun release() = view.releaseAll()

    private fun importProfile(profile: ControlsProfile): Pair<SavedInputLayout, SavedInputBindings>? {
        val raw = runCatching {
            FileUtils.readString(ControlsProfile.getProfileFile(view.context, profile.id))
        }.getOrNull() ?: return null
        return WinlatorLayouts.import(
            raw, profile.getName() ?: "Profile", InputLayoutScreen.MAIN,
            xServer.screenInfo.width.toInt(), xServer.screenInfo.height.toInt(),
        )
    }

    private fun buildProfile(bindings: SavedInputBindings?): InputProfile {
        if (bindings == null) return InputProfile.defaults(InputProfile.GAME)
        return InputProfile(
            id = InputProfile.GAME,
            keys = bindings.keys,
            elements = mapOf(InputRole.PRIMARY to bindings.elements),
            clicks = mapOf(InputRole.PRIMARY to bindings.clicks),
        )
    }
}