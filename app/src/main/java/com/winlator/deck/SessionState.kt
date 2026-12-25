package com.winlator.deck

object SessionState {
    @Volatile var mode = SessionService.MODE_STEAM
    @Volatile var running = false
    @Volatile var suspended = false
    @Volatile var sessionId: String? = null
    @Volatile var steamUi: String? = null
    @Volatile var program: String? = null
    @Volatile @JvmStatic var deckPad = false
}