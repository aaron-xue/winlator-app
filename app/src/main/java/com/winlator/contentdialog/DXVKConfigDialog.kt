package com.winlator.contentdialog

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.winlator.R
import com.winlator.container.DXWrappers
import com.winlator.core.DefaultVersion
import com.winlator.core.DropdownField
import com.winlator.core.EnvVars
import com.winlator.core.FileUtils
import com.winlator.core.GeneralComponents
import com.winlator.core.KeyValueSet
import com.winlator.core.StringUtils
import com.winlator.widget.GPUCardAdapter
import com.winlator.xenvironment.RootFS
import java.io.File
import java.util.Locale

class DXVKConfigDialog(private val graphicsDriver: String, anchor: View) : ComposeConfigDialog(
    anchor,
    "DXVK " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val maxDeviceMemoryOptions = context.resources.getStringArray(R.array.max_device_memory_entries)
    private val ddrawWrapperOptions = context.resources.getStringArray(R.array.ddraw_wrapper_entries)
    private val gpuCards: List<GPUCardAdapter.GPUCard> = run {
        val adapter = GPUCardAdapter(context, android.R.layout.simple_spinner_dropdown_item, R.string.none)
        (0 until adapter.count).map { adapter.getItem(it)!! }
    }

    private var selectedVersion by mutableStateOf(config.get("version"))
    private var maxDeviceMemoryPosition by mutableStateOf(
        maxDeviceMemoryOptions.indexOfFirst { StringUtils.parseMemorySize(it) == config.get("maxDeviceMemory", "0") }.coerceAtLeast(0),
    )
    private var ddrawWrapperPosition by mutableStateOf(
        ddrawWrapperOptions.indexOfFirst { StringUtils.parseIdentifier(it) == config.get("ddrawWrapper", DXWrappers.WINED3D) }.coerceAtLeast(0),
    )
    private var customDevicePosition by mutableStateOf(resolveCustomDevicePosition())

    private fun resolveCustomDevicePosition(): Int {
        val customDevice = config.get("customDevice")
        if (!customDevice.contains(":")) return 0
        return try {
            val deviceId = customDevice.split(":")[0].toInt(16)
            gpuCards.indexOfFirst { it.deviceId == deviceId }.coerceAtLeast(0)
        } catch (e: NumberFormatException) {
            0
        }
    }

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("version", selectedVersion)
        newConfig.put("maxDeviceMemory", StringUtils.parseMemorySize(maxDeviceMemoryOptions[maxDeviceMemoryPosition]))

        val ddrawWrapper = StringUtils.parseIdentifier(ddrawWrapperOptions[ddrawWrapperPosition])
        if (ddrawWrapper != DXWrappers.WINED3D) newConfig.put("ddrawWrapper", ddrawWrapper)

        val gpuCard = gpuCards[customDevicePosition]
        if (gpuCard.deviceId > 0) {
            newConfig.put(
                "customDevice",
                String.format(Locale.ENGLISH, "%04x", gpuCard.deviceId) + ":" +
                    String.format(Locale.ENGLISH, "%04x", gpuCard.vendorId) + ":" + gpuCard.name,
            )
        }

        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        ComponentVersionSelector(
            type = GeneralComponents.Type.DXVK,
            installMode = GeneralComponents.InstallMode.BOTH,
            label = context.getString(R.string.version),
            initialVersion = config.get("version"),
            defaultVersion = DefaultVersion.DXVK(graphicsDriver),
            onSelectedVersion = { selectedVersion = it },
        )

        DropdownField(
            label = context.getString(R.string.max_device_memory),
            options = maxDeviceMemoryOptions.toList(),
            selectedIndex = maxDeviceMemoryPosition,
            onSelected = { maxDeviceMemoryPosition = it },
        )

        DropdownField(
            label = context.getString(R.string.custom_device),
            options = gpuCards.map { it.name },
            selectedIndex = customDevicePosition,
            onSelected = { customDevicePosition = it },
        )

        DropdownField(
            label = context.getString(R.string.ddraw_wrapper),
            options = ddrawWrapperOptions.toList(),
            selectedIndex = ddrawWrapperPosition,
            onSelected = { ddrawWrapperPosition = it },
        )
    }

    companion object {
        @JvmStatic
        fun setEnvVars(context: Context, config: KeyValueSet, envVars: EnvVars, fpsLimit: Int) {
            if (config.get("version").contains("async")) envVars.put("DXVK_ASYNC", "1")
            envVars.put("DXVK_STATE_CACHE_PATH", RootFS.getDosUserCachePath())
            envVars.put("DXVK_LOG_LEVEL", "none")

            val rootDir = RootFS.find(context).rootDir
            val dxvkConfigFile = File(rootDir, RootFS.USER_CONFIG_PATH + "/dxvk.conf")

            FileUtils.delete(dxvkConfigFile)
            val content = getDXVKConfigContent(config, fpsLimit)
            if (FileUtils.writeString(dxvkConfigFile, content)) {
                envVars.put("DXVK_CONFIG_FILE", RootFS.getDosUserConfigPath() + "\\dxvk.conf")
            }
        }

        private fun getDXVKConfigContent(config: KeyValueSet, fpsLimit: Int): String {
            var content = ""

            val maxDeviceMemory = config.get("maxDeviceMemory")
            if (maxDeviceMemory.isNotEmpty() && maxDeviceMemory != "0") {
                content += "dxgi.maxDeviceMemory = $maxDeviceMemory\n"
                content += "dxgi.maxSharedMemory = $maxDeviceMemory\n"
            }

            if (fpsLimit > 0) {
                content += "dxgi.maxFrameRate = $fpsLimit\n"
                content += "d3d9.maxFrameRate = $fpsLimit\n"
            }

            val customDevice = config.get("customDevice")
            if (customDevice.contains(":")) {
                val parts = customDevice.split(":")
                content += "dxgi.customDeviceId = ${parts[0]}\n"
                content += "dxgi.customVendorId = ${parts[1]}\n"

                content += "d3d9.customDeviceId = ${parts[0]}\n"
                content += "d3d9.customVendorId = ${parts[1]}\n"

                content += "dxgi.customDeviceDesc = \"${parts[2]}\"\n"
                content += "d3d9.customDeviceDesc = \"${parts[2]}\"\n"
            }

            content += "d3d11.constantBufferRangeCheck = \"True\"\n\n"

            content += "[GTA5.exe]\n"
            content += "dxgi.maxDeviceMemory = 512\n"
            content += "dxgi.maxSharedMemory = 512\n"
            return content
        }
    }
}