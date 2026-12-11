package com.winlator.contentdialog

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
import com.winlator.core.KeyValueSet
import com.winlator.xenvironment.RootFS

class VKD3DConfigDialog(anchor: View) : ComposeConfigDialog(
    anchor,
    "VKD3D " + anchor.context.getString(R.string.configuration),
) {
    private val config = KeyValueSet(anchor.tag)
    private val featureLevelOptions = context.resources.getStringArray(R.array.d3d_feature_level_entries)

    private var selectedVersion by mutableStateOf(config.get("version"))
    private var featureLevelPosition by mutableStateOf(
        featureLevelOptions.indexOfFirst { it.equals(config.get("featureLevel", DEFAULT_FEATURE_LEVEL), ignoreCase = true) }.coerceAtLeast(0),
    )

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("version", selectedVersion)
        newConfig.put("featureLevel", featureLevelOptions[featureLevelPosition])
        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        ComponentVersionSelector(
            type = GeneralComponents.Type.VKD3D,
            installMode = GeneralComponents.InstallMode.BOTH,
            label = context.getString(R.string.version),
            initialVersion = config.get("version"),
            defaultVersion = DefaultVersion.VKD3D,
            onSelectedVersion = { selectedVersion = it },
        )

        DropdownField(
            label = context.getString(R.string.d3d_feature_level),
            options = featureLevelOptions.toList(),
            selectedIndex = featureLevelPosition,
            onSelected = { featureLevelPosition = it },
        )
    }

    companion object {
        const val DEFAULT_FEATURE_LEVEL = "12.1"

        @JvmStatic
        fun setEnvVars(config: KeyValueSet, envVars: EnvVars) {
            envVars.put("DXVK_LOG_LEVEL", "none")
            envVars.put("VKD3D_DEBUG", "none")
            envVars.put("VKD3D_CONFIG", "skip_application_workarounds,no_upload_hvv,nodxr,no_staggered_submit")
            envVars.put("DXVK_STATE_CACHE_PATH", RootFS.getDosUserCachePath())
            envVars.put("VKD3D_FEATURE_LEVEL", config.get("featureLevel", DEFAULT_FEATURE_LEVEL).replace(".", "_"))
            envVars.put("VKD3D_SHADER_CACHE_PATH", RootFS.getDosUserCachePath())
        }
    }
}