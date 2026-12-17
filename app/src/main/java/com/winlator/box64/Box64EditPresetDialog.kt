package com.winlator.box64

import android.view.View
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.winlator.R
import com.winlator.contentdialog.ComposeConfigDialog
import com.winlator.core.AppUtils
import com.winlator.core.EnvVars
import com.winlator.core.FileUtils
import com.winlator.core.StringUtils
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.WinlatorSwitch
import com.winlator.ui.WinlatorTextField
import org.json.JSONArray
import org.json.JSONException
import java.util.Locale

class Box64EditPresetDialog(
    anchor: View,
    presetId: String?,
) : ComposeConfigDialog(anchor, anchor.context.getString(R.string.box64_preset)) {

    private data class EnvVarItem(
        val name: String,
        val values: List<String>,
        val toggleSwitch: Boolean,
        val defaultValue: String,
    )

    private val preset = presetId?.let { Box64PresetManager.getPreset(context, it) }
    private val readonly = preset != null && !preset.isCustom

    private var name by mutableStateOf(
        preset?.name ?: (context.getString(R.string.preset) + "-" + Box64PresetManager.getNextPresetId(context)),
    )

    private val envVarItems = loadEnvVarItems()
    private val presetEnvVars = preset?.let { Box64PresetManager.getEnvVars(context, it.id) }
    private val envVarValues = mutableStateListOf<String>().apply {
        envVarItems.forEach { item ->
            add(presetEnvVars?.let { if (it.has(item.name)) it.get(item.name) else null } ?: item.defaultValue)
        }
    }

    private fun loadEnvVarItems(): List<EnvVarItem> {
        val items = ArrayList<EnvVarItem>()
        try {
            val data = JSONArray(FileUtils.readString(context, "box64/env_vars.json"))
            for (i in 0 until data.length()) {
                val item = data.getJSONObject(i)
                val name = item.getString("name")
                val valuesArray = item.getJSONArray("values")
                val values = (0 until valuesArray.length()).map { valuesArray.getString(it) }
                items.add(
                    EnvVarItem(
                        name = name,
                        values = values,
                        toggleSwitch = item.optBoolean("toggleSwitch", false),
                        defaultValue = item.getString("defaultValue"),
                    ),
                )
            }
        }
        catch (e: JSONException) {
        }
        return items
    }

    override fun onConfirm() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return

        val envVars = EnvVars()
        envVarItems.forEachIndexed { index, item -> envVars.put(item.name, envVarValues[index]) }
        Box64PresetManager.editPreset(context, preset?.id, trimmedName.replace(Regex("[,\\|]+"), ""), envVars)
    }

    @Composable
    override fun DialogContent() {
        WinlatorFieldLabel(context.getString(R.string.name))
        WinlatorTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = context.getString(R.string.untitled),
            enabled = !readonly,
        )

        WinlatorGroupTitle(context.getString(R.string.environment_variables), Modifier.padding(top = 16.dp))
        envVarItems.forEachIndexed { index, item ->
            EnvVarRow(
                item = item,
                value = envVarValues[index],
                enabled = !readonly,
                onValueChange = { envVarValues[index] = it },
            )
        }
    }

    @Composable
    private fun EnvVarRow(
        item: EnvVarItem,
        value: String,
        enabled: Boolean,
        onValueChange: (String) -> Unit,
    ) {
        val view = LocalView.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(4.dp))
                WinlatorActionIconButton(
                    iconRes = R.drawable.icon_help,
                    contentDescription = null,
                    onClick = {
                        val suffix = item.name.replace("BOX64_", "").lowercase(Locale.ENGLISH)
                        val help = StringUtils.getString(context, "box64_env_var_help__$suffix") ?: item.name
                        AppUtils.showHelpBox(context, view, help)
                    },
                )
            }

            Spacer(Modifier.width(8.dp))

            if (item.toggleSwitch) {
                WinlatorSwitch(
                    checked = value == "1",
                    onCheckedChange = { onValueChange(if (it) "1" else "0") },
                    enabled = enabled,
                )
            }
            else {
                WinlatorDropdown(
                    items = item.values,
                    selectedIndex = item.values.indexOf(value).coerceAtLeast(0),
                    onSelect = { onValueChange(item.values[it]) },
                    modifier = Modifier.width(96.dp),
                    enabled = enabled,
                )
            }
        }
    }
}