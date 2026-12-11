package com.winlator.contentdialog

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.winlator.R
import com.winlator.core.DropdownField
import com.winlator.core.EnvVars
import com.winlator.core.KeyValueSet
import com.winlator.core.StringUtils

class VirGLConfigDialog(anchor: View) : ComposeConfigDialog(
    anchor,
    "VirGL " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val glVersionOptions = context.resources.getStringArray(R.array.opengl_version_entries)

    private var glVersionPosition by mutableStateOf(
        glVersionOptions.indexOfFirst { StringUtils.parseIdentifier(it) == config.get("glVersion", DEFAULT_GL_VERSION) }.coerceAtLeast(0),
    )
    private var disableVertexArrayBGRA by mutableStateOf(config.getBoolean("disableVertexArrayBGRA", true))

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("glVersion", StringUtils.parseNumber(glVersionOptions[glVersionPosition]))
        newConfig.put("disableVertexArrayBGRA", if (disableVertexArrayBGRA) "1" else "0")
        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        DropdownField(
            label = context.getString(R.string.opengl_version),
            options = glVersionOptions.toList(),
            selectedIndex = glVersionPosition,
            onSelected = { glVersionPosition = it },
        )

        SwitchRow(
            label = context.getString(R.string.disable_vertex_array_bgra),
            checked = disableVertexArrayBGRA,
            onCheckedChange = { disableVertexArrayBGRA = it },
        )
    }

    companion object {
        const val DEFAULT_GL_VERSION = "3.1"

        @JvmStatic
        fun setEnvVars(config: KeyValueSet, envVars: EnvVars) {
            val disabledExtensions = arrayListOf("GL_KHR_debug")
            if (config.getBoolean("disableVertexArrayBGRA", true)) disabledExtensions.add("GL_EXT_vertex_array_bgra")

            var mesaExtensionOverride = ""
            for (disabledExtension in disabledExtensions) {
                mesaExtensionOverride += (if (mesaExtensionOverride.isNotEmpty()) " " else "") + "-" + disabledExtension
            }

            if (mesaExtensionOverride.isNotEmpty()) envVars.put("MESA_EXTENSION_OVERRIDE", mesaExtensionOverride)
            envVars.put("MESA_GL_VERSION_OVERRIDE", config.get("glVersion", DEFAULT_GL_VERSION))
        }
    }
}