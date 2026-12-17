package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.winlator.R
import com.winlator.core.KeyValueSet
import com.winlator.inputcontrols.ExternalController
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.ui.WinlatorCheckBoxRow
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.winhandler.GamepadPlayerConfig

class GamepadPlayerConfigDialog(
    anchor: View,
    number: Byte,
) : ComposeConfigDialog(
    anchor,
    anchor.context.getString(R.string.player) + " #" + (number + 1),
) {
    private val config = KeyValueSet(anchor.tag)
    private var manager: InputControlsManager? = null

    private var mode by mutableStateOf(config.getInt("mode"))
    private var selectedName by mutableStateOf(config.get("name"))
    private var enableVibration by mutableStateOf(config.getBoolean("vibration"))

    private fun buildSourceItems(mode: Int): List<String> {
        val items = ArrayList<String>()
        items.add(context.getString(R.string.auto))
        if (mode == GamepadPlayerConfig.MODE_EXTERNAL_CONTROLLER.toInt()) {
            for (controller in ExternalController.getControllers()) items.add(controller.name)
        }
        else {
            if (manager == null) manager = InputControlsManager(context)
            for (profile in manager!!.getProfiles()) {
                profile.loadElements(null)
                if (profile.isVirtualGamepad) items.add(profile.name)
            }
        }
        return items
    }

    private fun changeMode(newMode: Int) {
        if (mode == newMode) return
        mode = newMode
        if (!buildSourceItems(newMode).contains(selectedName)) selectedName = ""
    }

    override fun onConfirm() {
        val newConfig = KeyValueSet()
        newConfig.put("mode", mode)
        newConfig.put("name", selectedName)
        newConfig.put("vibration", if (enableVibration) "1" else "0")
        anchor.tag = newConfig.toString()
    }

    @Composable
    override fun DialogContent() {
        WinlatorFieldLabel(context.getString(R.string.mode))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.clickable { changeMode(GamepadPlayerConfig.MODE_EXTERNAL_CONTROLLER.toInt()) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = mode == GamepadPlayerConfig.MODE_EXTERNAL_CONTROLLER.toInt(),
                    onClick = { changeMode(GamepadPlayerConfig.MODE_EXTERNAL_CONTROLLER.toInt()) },
                )
                Text(context.getString(R.string.external_controller), color = MaterialTheme.colorScheme.onSurface)
            }
            Row(
                modifier = Modifier.clickable { changeMode(GamepadPlayerConfig.MODE_CONTROLS_PROFILE.toInt()) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = mode == GamepadPlayerConfig.MODE_CONTROLS_PROFILE.toInt(),
                    onClick = { changeMode(GamepadPlayerConfig.MODE_CONTROLS_PROFILE.toInt()) },
                )
                Text(context.getString(R.string.controls_profile), color = MaterialTheme.colorScheme.onSurface)
            }
        }

        Spacer(Modifier.height(8.dp))

        val items = remember(mode) { buildSourceItems(mode) }
        WinlatorDropdown(
            items = items,
            selectedIndex = items.indexOf(selectedName).coerceAtLeast(0),
            onSelect = { selectedName = items.getOrElse(it) { "" } },
            modifier = Modifier.fillMaxWidth(),
        )

        WinlatorCheckBoxRow(
            text = context.getString(R.string.enable_vibration),
            checked = enableVibration,
            onCheckedChange = { enableVibration = it },
            rowClickable = true,
        )
    }
}