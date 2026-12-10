package com.winlator.renderer.framegen

data class FrameGenOptions(
    val enabled: Boolean = false,
    val multiplier: Int = DEFAULT_MULTIPLIER,
    val targetRate: Int = 0,
    val flowScale: Int = DEFAULT_FLOW_SCALE,
    val cachePath: String = "",
    val driverName: String? = null,
    val sourceRate: Int = 0,
) {
    val usable: Boolean get() = enabled && cachePath.isNotEmpty()

    companion object {
        const val DEFAULT_MULTIPLIER = 2
        const val DEFAULT_FLOW_SCALE = 70
        const val MIN_MULTIPLIER = 2
        const val MAX_MULTIPLIER = 4
        const val MIN_FLOW_SCALE = 25
        const val MAX_FLOW_SCALE = 100

        val MULTIPLIER_OPTIONS = listOf(2, 3, 4)
        val TARGET_OPTIONS = listOf(0, 60, 90, 120, 144, 165, 185)

        fun clampMultiplier(value: Int): Int = value.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)

        fun clampFlowScale(value: Int): Int = value.coerceIn(MIN_FLOW_SCALE, MAX_FLOW_SCALE)
    }
}