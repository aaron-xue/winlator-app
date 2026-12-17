package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.winlator.R
import com.winlator.core.KeyValueSet
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.ui.WinlatorSeekBar

class AudioDriverConfigDialog(
    anchor: View,
) : ComposeConfigDialog(
    anchor,
    anchor.context.getString(R.string.audio) + " " + anchor.context.getString(R.string.configuration),
) {
    companion object {
        @JvmField val DEFAULT_PERFORMANCE_MODE: Byte = 1
        @JvmField val DEFAULT_VOLUME: Float = 1.0f
        @JvmField val DEFAULT_LATENCY_MILLIS: Byte = 16
    }

    private val config = KeyValueSet(anchor.tag)

    private val performanceModeItems = context.resources.getStringArray(R.array.audio_performance_mode_entries).toList()

    private var performanceMode by mutableStateOf(config.getInt("performanceMode", DEFAULT_PERFORMANCE_MODE.toInt()))
    private var volume by mutableStateOf(config.getFloat("volume", DEFAULT_VOLUME) * 100)
    private var latencyMillis by mutableStateOf(config.getInt("latencyMillis", DEFAULT_LATENCY_MILLIS.toInt()).toFloat())

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("performanceMode", performanceMode)
        newConfig.put("volume", volume / 100.0f)
        newConfig.put("latencyMillis", latencyMillis.toInt())
        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        WinlatorFieldLabel(context.getString(R.string.performance_mode))
        WinlatorDropdown(
            items = performanceModeItems,
            selectedIndex = performanceMode,
            onSelect = { performanceMode = it },
            modifier = Modifier.fillMaxWidth(),
        )

        WinlatorFieldLabel(context.getString(R.string.volume))
        WinlatorSeekBar(
            value = volume,
            onValueChange = { volume = it },
            valueRange = 0f..100f,
            step = 1f,
            suffix = "%",
        )

        WinlatorFieldLabel(context.getString(R.string.average_latency))
        WinlatorSeekBar(
            value = latencyMillis,
            onValueChange = { latencyMillis = it },
            valueRange = 12f..120f,
            step = 2f,
            suffix = " ms",
        )
    }
}