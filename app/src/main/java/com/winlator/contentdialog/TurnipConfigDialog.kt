package com.winlator.contentdialog

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.winlator.R
import com.winlator.core.DefaultVersion
import com.winlator.core.DropdownField
import com.winlator.core.EnvVars
import com.winlator.core.GeneralComponents
import com.winlator.core.GPUHelper
import com.winlator.core.KeyValueSet
import com.winlator.core.StringUtils

class TurnipConfigDialog(anchor: View) : ComposeConfigDialog(
    anchor,
    "Turnip " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val maxDeviceMemoryOptions = context.resources.getStringArray(R.array.max_device_memory_entries)
    private val presentModeOptions = context.resources.getStringArray(R.array.present_mode_entries)

    private var selectedVersion by mutableStateOf(config.get("version"))
    private var maxDeviceMemoryPosition by mutableStateOf(
        maxDeviceMemoryOptions.indexOfFirst { StringUtils.parseMemorySize(it) == config.get("maxDeviceMemory", "0") }.coerceAtLeast(0),
    )
    private var directRendering by mutableStateOf(config.getBoolean("directRendering", true))
    private var presentModePosition by mutableStateOf(
        config.getInt("presentMode", DEFAULT_PRESENT_MODE.ordinal).coerceIn(0, presentModeOptions.lastIndex),
    )

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("version", StringUtils.parseNumber(selectedVersion))
        newConfig.put("maxDeviceMemory", StringUtils.parseMemorySize(maxDeviceMemoryOptions[maxDeviceMemoryPosition]))
        newConfig.put("directRendering", if (directRendering) "1" else "0")
        newConfig.put("presentMode", presentModePosition)
        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        ComponentVersionSelector(
            type = GeneralComponents.Type.TURNIP,
            label = context.getString(R.string.version),
            initialVersion = config.get("version"),
            defaultVersion = DefaultVersion.TURNIP,
            onSelectedVersion = { selectedVersion = it },
        )

        DropdownField(
            label = context.getString(R.string.max_device_memory),
            options = maxDeviceMemoryOptions.toList(),
            selectedIndex = maxDeviceMemoryPosition,
            onSelected = { maxDeviceMemoryPosition = it },
        )

        DropdownField(
            label = context.getString(R.string.present_mode),
            options = presentModeOptions.toList(),
            selectedIndex = presentModePosition,
            onSelected = { presentModePosition = it },
        )

        SwitchRow(
            label = context.getString(R.string.enable_direct_rendering),
            checked = directRendering,
            onCheckedChange = { directRendering = it },
        )
    }

    companion object {
        private val DEFAULT_PRESENT_MODE = GPUHelper.VkPresentMode.MAILBOX

        private fun isForceSYSMEM(context: Context): Boolean {
            val modelId = GPUHelper.getAdrenoModelId(context).toInt()
            return modelId >= 700 && modelId != 710 && modelId != 720 && modelId != 732
        }

        private fun isForceGMEM(context: Context): Boolean {
            val modelId = GPUHelper.getAdrenoModelId(context).toInt()
            return modelId == 710 || modelId == 720 || modelId == 732
        }

        @JvmStatic
        fun setEnvVars(context: Context, config: KeyValueSet, envVars: EnvVars) {
            val maxDeviceMemory = config.get("maxDeviceMemory", "0")
            if (maxDeviceMemory != "0") envVars.put("TU_OVERRIDE_HEAP_SIZE", maxDeviceMemory)
            if (config.getBoolean("directRendering", true)) envVars.put("MESA_VK_WSI_NATIVE_MEM_IMPORTED", "1")

            val presentModeIdx = config.getInt("presentMode", DEFAULT_PRESENT_MODE.ordinal)
            val presentMode = GPUHelper.VkPresentMode.values()[presentModeIdx].value()
            envVars.put("MESA_VK_WSI_PRESENT_MODE", presentMode)

            val tuDebug = envVars.get("TU_DEBUG")
            if (isForceSYSMEM(context) && !tuDebug.contains("sysmem")) {
                envVars.put("TU_DEBUG", (if (tuDebug.isNotEmpty()) tuDebug + "," else "") + "sysmem")
            } else if (isForceGMEM(context) && !tuDebug.contains("gmem")) {
                envVars.put("TU_DEBUG", (if (tuDebug.isNotEmpty()) tuDebug + "," else "") + "gmem")
            }
            envVars.put("TU_DEBUG", (if (tuDebug.isNotEmpty()) tuDebug + "," else "") + "deck_emu")

            if (GPUHelper.getAdrenoModelId(context).toInt() == 740) {
                val fdDevFeatures = envVars.get("FD_DEV_FEATURES")
                if (!fdDevFeatures.contains("enable_tp_ubwc_flag_hint")) {
                    envVars.put("FD_DEV_FEATURES", (if (fdDevFeatures.isNotEmpty()) "$fdDevFeatures:" else "") + "enable_tp_ubwc_flag_hint=1")
                }
            }
        }
    }
}