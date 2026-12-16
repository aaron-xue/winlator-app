package com.winlator.core

/**
 * Bridges the in-container dependency installer flow:
 * - The component installer starts XServerDisplayActivity in dependency-install mode and
 *   then blocks on [await].
 * - XServerDisplayActivity reports the guest program exit status via [complete] right before
 *   its activity is destroyed, which releases [await].
 */
object DependencyInstallBridge {
    private const val STATE_IDLE = 0
    private const val STATE_INSTALLING = 1
    private const val STATE_DONE = 2
    private const val POLL_INTERVAL_MS = 100L

    @Volatile private var state = STATE_IDLE
    @Volatile private var exitStatus = 0

    /** Human-readable status shown in the launch dialog while the installer runs. */
    @Volatile private var installStatusText: String? = null

    /** Label for the current msiexec standard action, shown in front of the percentage. */
    @Volatile private var installActionText: String? = null

    /** Install progress in 0..100 reported by the installer, or -1 when unknown. */
    @Volatile private var installProgress: Int = -1

    fun begin() {
        exitStatus = 0
        installStatusText = null
        installActionText = null
        installProgress = -1
        state = STATE_INSTALLING
    }

    fun complete(status: Int) {
        exitStatus = status
        state = STATE_DONE
    }

    fun await(timeoutMs: Long): Int? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (state != STATE_DONE) {
            if (System.currentTimeMillis() >= deadline) return null
            Thread.sleep(POLL_INTERVAL_MS)
        }
        return exitStatus
    }

    fun reset() {
        exitStatus = 0
        installStatusText = null
        installActionText = null
        installProgress = -1
        state = STATE_IDLE
    }

    @JvmStatic
    fun updateStatus(text: String?) {
        installStatusText = text
    }

    @JvmStatic
    fun getStatus(): String? = installStatusText

    @JvmStatic
    fun updateAction(text: String?) {
        installActionText = text
    }

    @JvmStatic
    fun getAction(): String? = installActionText

    @JvmStatic
    fun updateProgress(percent: Int) {
        installProgress = percent
    }

    @JvmStatic
    fun getProgress(): Int = installProgress
}