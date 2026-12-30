package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.winlator.R
import com.winlator.core.GPUHelper
import com.winlator.core.GeneralComponents
import com.winlator.core.KeyValueSet
import com.winlator.core.StringUtils
import com.winlator.ui.WinlatorCheckBoxRow
import com.winlator.ui.WinlatorComponentVersionSelector
import com.winlator.ui.WinlatorDropdownField
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.ui.WinlatorMultiSelectDropdown
import com.winlator.xenvironment.components.VortekRendererComponent

class VortekConfigDialog(anchor: View) : ComposeConfigDialog(
    anchor,
    "Vortek " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val vkVersionOptions = context.resources.getStringArray(R.array.vk_version_entries)
    private val presentModeOptions = context.resources.getStringArray(R.array.present_mode_entries)
    private val maxDeviceMemoryOptions = context.resources.getStringArray(R.array.max_device_memory_entries)
    private val resourceMemoryTypeOptions = context.resources.getStringArray(R.array.resource_memory_type_entries)
    private val imageCacheSizeOptions = context.resources.getStringArray(R.array.image_cache_size_entries)
    private val deviceExtensions = GPUHelper.vkGetDeviceExtensions().toList()

    private var selectedAdrenotoolsDriver by mutableStateOf(config.get("adrenotoolsDriver"))
    private var vkVersionPosition by mutableStateOf(
        vkVersionOptions.indexOfFirst { it.equals(config.get("vkMaxVersion", DEFAULT_VK_MAX_VERSION), ignoreCase = true) }.coerceAtLeast(0),
    )
    private var presentModePosition by mutableStateOf(
        config.getInt("presentMode", DEFAULT_PRESENT_MODE.ordinal).coerceIn(0, presentModeOptions.lastIndex),
    )
    private var maxDeviceMemoryPosition by mutableStateOf(
        maxDeviceMemoryOptions.indexOfFirst { StringUtils.parseMemorySize(it) == config.get("maxDeviceMemory", "0") }.coerceAtLeast(0),
    )
    private var resourceMemoryTypePosition by mutableStateOf(
        config.getInt("resourceMemoryType").coerceIn(0, resourceMemoryTypeOptions.lastIndex),
    )
    private var selectedExtensions by mutableStateOf(resolveSelectedExtensions())
    private var imageCacheSizePosition by mutableStateOf(
        imageCacheSizeOptions.indexOfFirst { StringUtils.parseNumber(it) == config.get("imageCacheSize", VortekRendererComponent.IMAGE_CACHE_SIZE.toString()) }.coerceAtLeast(0),
    )
    private var asyncPipelineCreationChecked by mutableStateOf(config.getBoolean("asyncPipelineCreation"))

    private fun resolveSelectedExtensions(): Set<String> {
        var value = config.get("exposedDeviceExtensions", "all")
        if (value.contains("|")) value = "all"
        return if (value == "all") {
            deviceExtensions.toSet()
        } else {
            val items = value.split(":").filter { it.isNotEmpty() }
            if (items.size > 1) items.toSet() else deviceExtensions.toSet()
        }
    }

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("adrenotoolsDriver", selectedAdrenotoolsDriver)
        newConfig.put("vkMaxVersion", vkVersionOptions[vkVersionPosition])
        newConfig.put("maxDeviceMemory", StringUtils.parseMemorySize(maxDeviceMemoryOptions[maxDeviceMemoryPosition]))
        newConfig.put("imageCacheSize", StringUtils.parseNumber(imageCacheSizeOptions[imageCacheSizePosition]))
        newConfig.put("resourceMemoryType", resourceMemoryTypePosition)
        newConfig.put("presentMode", presentModePosition)
        newConfig.put("asyncPipelineCreation", asyncPipelineCreationChecked)

        if (selectedExtensions.isNotEmpty()) {
            newConfig.put(
                "exposedDeviceExtensions",
                if (selectedExtensions.size == deviceExtensions.size) "all" else selectedExtensions.joinToString(":"),
            )
        }

        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        WinlatorComponentVersionSelector(
            type = GeneralComponents.Type.ADRENOTOOLS_DRIVER,
            label = context.getString(R.string.adrenotools_driver),
            initialVersion = config.get("adrenotoolsDriver"),
            defaultVersion = "System",
            onSelectedVersion = { selectedAdrenotoolsDriver = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.vulkan_version),
            options = vkVersionOptions.toList(),
            selectedIndex = vkVersionPosition,
            onSelected = { vkVersionPosition = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.present_mode),
            options = presentModeOptions.toList(),
            selectedIndex = presentModePosition,
            onSelected = { presentModePosition = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.max_device_memory),
            options = maxDeviceMemoryOptions.toList(),
            selectedIndex = maxDeviceMemoryPosition,
            onSelected = { maxDeviceMemoryPosition = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.resource_memory_type),
            options = resourceMemoryTypeOptions.toList(),
            selectedIndex = resourceMemoryTypePosition,
            onSelected = { resourceMemoryTypePosition = it },
        )

        WinlatorFieldLabel(context.getString(R.string.exposed_extensions))
        WinlatorMultiSelectDropdown(
            items = deviceExtensions,
            selectedItems = selectedExtensions,
            onToggle = { item ->
                selectedExtensions = if (item in selectedExtensions) selectedExtensions - item else selectedExtensions + item
            },
            modifier = Modifier.fillMaxWidth(),
        )

        WinlatorDropdownField(
            label = context.getString(R.string.image_cache_size),
            options = imageCacheSizeOptions.toList(),
            selectedIndex = imageCacheSizePosition,
            onSelected = { imageCacheSizePosition = it },
        )

        WinlatorCheckBoxRow(
            text = context.getString(R.string.async_pipeline_creation),
            checked = asyncPipelineCreationChecked,
            onCheckedChange = { asyncPipelineCreationChecked = it },
        )
    }

    companion object {
        @JvmField
        val DEFAULT_PRESENT_MODE: GPUHelper.VkPresentMode = GPUHelper.VkPresentMode.MAILBOX

        @JvmField
        val DEFAULT_VK_MAX_VERSION: String =
            "${GPUHelper.vkVersionMajor(VortekRendererComponent.VK_MAX_VERSION)}.${GPUHelper.vkVersionMinor(VortekRendererComponent.VK_MAX_VERSION)}"

        @JvmStatic
        fun isRequireRestart(oldGraphicsDriverConfig: String, newGraphicsDriverConfig: String): Boolean {
            if (oldGraphicsDriverConfig != newGraphicsDriverConfig) {
                val oldAdrenotoolsDriver = KeyValueSet(oldGraphicsDriverConfig).get("adrenotoolsDriver")
                val newAdrenotoolsDriver = KeyValueSet(newGraphicsDriverConfig).get("adrenotoolsDriver")
                return oldAdrenotoolsDriver.isNotEmpty() && newAdrenotoolsDriver.isNotEmpty() &&
                    newAdrenotoolsDriver != oldAdrenotoolsDriver
            }
            return false
        }
    }
}