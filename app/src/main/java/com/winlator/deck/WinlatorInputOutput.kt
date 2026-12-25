package com.winlator.deck

import com.winlator.xserver.Pointer
import com.winlator.xserver.XKeycode
import com.winlator.xserver.XServer
import kotlin.math.abs

/**
 * Adapts the deck input router's generic key / button / pointer / scroll events to Winlator's X
 * server injection interface. Deck key codes are Linux evdev keycodes (1..255); Winlator's X server
 * uses X11 keycodes, which for the standard keyboard are exactly `evdev + 8`.
 */
class WinlatorInputOutput(private val xServer: XServer) : InputOutput {
    private val keyByX11 = XKeycode.values().associateBy { it.id.toInt() }
    private var pendingX = 0f
    private var pendingY = 0f

    override fun key(code: Int, down: Boolean) {
        val keycode = keyByX11[code + 8] ?: return
        if (down) xServer.injectKeyPress(keycode) else xServer.injectKeyRelease(keycode)
    }

    override fun button(code: Int, down: Boolean) {
        val button = when (code) {
            272 -> Pointer.Button.BUTTON_LEFT
            273 -> Pointer.Button.BUTTON_RIGHT
            274 -> Pointer.Button.BUTTON_MIDDLE
            else -> return
        }
        if (down) xServer.injectPointerButtonPress(button) else xServer.injectPointerButtonRelease(button)
    }

    override fun pointer(dx: Float, dy: Float) {
        if (!dx.isFinite() || !dy.isFinite()) return
        pendingX += dx
        pendingY += dy
        val ix = pendingX.toInt()
        val iy = pendingY.toInt()
        if (ix != 0 || iy != 0) {
            xServer.injectPointerMoveDelta(ix, iy)
            pendingX -= ix
            pendingY -= iy
        }
    }

    override fun scroll(steps: Int) {
        if (steps == 0) return
        val button = if (steps > 0) Pointer.Button.BUTTON_SCROLL_UP else Pointer.Button.BUTTON_SCROLL_DOWN
        repeat(abs(steps).coerceAtMost(8)) {
            xServer.injectPointerButtonPress(button)
            xServer.injectPointerButtonRelease(button)
        }
    }

    override fun scrollHorizontal(steps: Int) {
        if (steps == 0) return
        val button = if (steps > 0) Pointer.Button.BUTTON_SCROLL_CLICK_RIGHT else Pointer.Button.BUTTON_SCROLL_CLICK_LEFT
        repeat(abs(steps).coerceAtMost(8)) {
            xServer.injectPointerButtonPress(button)
            xServer.injectPointerButtonRelease(button)
        }
    }

    override fun command(command: InputCommand) {
        // Winlator exposes its own menu / keyboard toggles; deck commands have no direct equivalent here.
    }

    override fun requestMotion() {
        // Motion (gyro) is only meaningful for physical controllers, which Winlator handles separately.
    }
}