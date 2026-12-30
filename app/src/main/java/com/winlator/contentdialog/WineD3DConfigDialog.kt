package com.winlator.contentdialog

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.winlator.R
import com.winlator.container.DXWrappers
import com.winlator.core.DefaultVersion
import com.winlator.core.EnvVars
import com.winlator.core.GeneralComponents
import com.winlator.core.KeyValueSet
import com.winlator.core.StringUtils
import com.winlator.ui.WinlatorCheckBoxRow
import com.winlator.ui.WinlatorComponentVersionSelector
import com.winlator.ui.WinlatorDropdownField
import com.winlator.widget.GPUCardAdapter
import java.util.Locale

class WineD3DConfigDialog(anchor: View) : ComposeConfigDialog(
    anchor,
    "WineD3D " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val ddrawWrapperOptions = context.resources.getStringArray(R.array.ddraw_wrapper_entries)
    private val rendererOptions = context.resources.getStringArray(R.array.wined3d_renderer_entries)
    private val videoMemorySizeOptions = context.resources.getStringArray(R.array.video_memory_size_entries)
    private val offscreenRenderingModeOptions = listOf("Backbuffer", "FBO")
    private val gpuCards: List<GPUCardAdapter.GPUCard> = run {
        val adapter = GPUCardAdapter(context, android.R.layout.simple_spinner_dropdown_item)
        (0 until adapter.count).map { adapter.getItem(it)!! }
    }

    private var selectedVersion by mutableStateOf(config.get("version"))
    private var ddrawWrapperPosition by mutableStateOf(
        ddrawWrapperOptions.indexOfFirst { StringUtils.parseIdentifier(it) == config.get("ddrawWrapper", DXWrappers.WINED3D) }.coerceAtLeast(0),
    )
    private var rendererPosition by mutableStateOf(
        rendererOptions.indexOfFirst { StringUtils.parseIdentifier(it) == config.get("renderer", "gl") }.coerceAtLeast(0),
    )
    private var csmtChecked by mutableStateOf(config.getInt("csmt", 3) != 0)
    private var gpuNamePosition by mutableStateOf(resolveGpuNamePosition())
    private var offscreenRenderingModePosition by mutableStateOf(
        offscreenRenderingModeOptions.indexOfFirst { it.equals(config.get("OffscreenRenderingMode", "fbo"), ignoreCase = true) }.coerceAtLeast(0),
    )
    private var strictShaderMathChecked by mutableStateOf(config.getInt("strict_shader_math", 1) != 0)
    private var videoMemorySizePosition by mutableStateOf(
        videoMemorySizeOptions.indexOfFirst { StringUtils.parseMemorySize(it) == config.get("VideoMemorySize", "4096") }.coerceAtLeast(0),
    )

    private fun resolveGpuNamePosition(): Int {
        val deviceId = config.getInt("VideoPciDeviceID", 1728)
        return gpuCards.indexOfFirst { it.deviceId == deviceId }.coerceAtLeast(0)
    }

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("version", selectedVersion)
        newConfig.put("csmt", if (csmtChecked) "3" else "0")

        val ddrawWrapper = StringUtils.parseIdentifier(ddrawWrapperOptions[ddrawWrapperPosition])
        if (ddrawWrapper != DXWrappers.WINED3D) newConfig.put("ddrawWrapper", ddrawWrapper)

        val renderer = StringUtils.parseIdentifier(rendererOptions[rendererPosition])
        if (renderer != "gl") newConfig.put("renderer", renderer)

        val gpuCard = gpuCards[gpuNamePosition]
        newConfig.put("VideoPciDeviceID", gpuCard.deviceId.toString())
        newConfig.put("VideoPciVendorID", gpuCard.vendorId.toString())
        newConfig.put("OffscreenRenderingMode", offscreenRenderingModeOptions[offscreenRenderingModePosition].lowercase(Locale.ENGLISH))
        newConfig.put("strict_shader_math", if (strictShaderMathChecked) "1" else "0")
        newConfig.put("VideoMemorySize", StringUtils.parseMemorySize(videoMemorySizeOptions[videoMemorySizePosition]))

        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        WinlatorComponentVersionSelector(
            type = GeneralComponents.Type.WINED3D,
            label = context.getString(R.string.version),
            initialVersion = config.get("version"),
            defaultVersion = DefaultVersion.WINED3D,
            onSelectedVersion = { selectedVersion = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.ddraw_wrapper),
            options = ddrawWrapperOptions.toList(),
            selectedIndex = ddrawWrapperPosition,
            onSelected = { ddrawWrapperPosition = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.renderer),
            options = rendererOptions.toList(),
            selectedIndex = rendererPosition,
            onSelected = { rendererPosition = it },
        )

        WinlatorCheckBoxRow(
            text = context.getString(R.string.enable_csmt),
            checked = csmtChecked,
            onCheckedChange = { csmtChecked = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.gpu_name),
            options = gpuCards.map { it.name },
            selectedIndex = gpuNamePosition,
            onSelected = { gpuNamePosition = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.offscreen_rendering_mode),
            options = offscreenRenderingModeOptions,
            selectedIndex = offscreenRenderingModePosition,
            onSelected = { offscreenRenderingModePosition = it },
        )

        WinlatorCheckBoxRow(
            text = context.getString(R.string.enable_strict_shader_math),
            checked = strictShaderMathChecked,
            onCheckedChange = { strictShaderMathChecked = it },
        )

        WinlatorDropdownField(
            label = context.getString(R.string.video_memory_size),
            options = videoMemorySizeOptions.toList(),
            selectedIndex = videoMemorySizePosition,
            onSelected = { videoMemorySizePosition = it },
        )
    }

    companion object {
        @JvmStatic
        fun setEnvVars(config: KeyValueSet, envVars: EnvVars) {
            envVars.put(
                "WINE_D3D_CONFIG",
                listOf(
                    "renderer=" + config.get("renderer", "gl"),
                    "csmt=" + config.getHexString("csmt", 3),
                    "VideoPciDeviceID=" + config.getHexString("VideoPciDeviceID", 1728),
                    "VideoPciVendorID=" + config.getHexString("VideoPciVendorID", 4318),
                    "OffscreenRenderingMode=" + config.get("OffscreenRenderingMode", "fbo"),
                    "strict_shader_math=" + config.getHexString("strict_shader_math", 1),
                    "VideoMemorySize=" + config.get("VideoMemorySize", "4096"),
                ).joinToString(","),
            )
        }
    }
}