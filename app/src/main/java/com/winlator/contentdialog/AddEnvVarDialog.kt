package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.winlator.R
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.ui.WinlatorTextField
import com.winlator.widget.EnvVarsView

class AddEnvVarDialog(
    anchor: View,
    private val onAdd: (name: String, value: String) -> Unit,
) : ComposeConfigDialog(anchor, anchor.context.getString(R.string.new_environment_variable)) {

    private var name by mutableStateOf("")
    private var value by mutableStateOf("")

    override fun onConfirm() {
        val normalizedName = name.trim().replace(" ", "")
        val normalizedValue = value.trim().replace(" ", "")
        if (normalizedName.isNotEmpty()) {
            onAdd(normalizedName, normalizedValue)
        }
    }

    @Composable
    override fun DialogContent() {
        val context = LocalContext.current
        var menuExpanded by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WinlatorFieldLabel(context.getString(R.string.name))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WinlatorTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.weight(1f),
                    placeholder = context.getString(R.string.name),
                )
                WinlatorActionIconButton(
                    iconRes = R.drawable.icon_menu,
                    onClick = { menuExpanded = true },
                    modifier = Modifier.padding(start = 8.dp),
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    EnvVarsView.knownEnvVars.forEach { known ->
                        DropdownMenuItem(
                            text = { Text(known[0]) },
                            onClick = {
                                name = known[0]
                                menuExpanded = false
                            },
                        )
                    }
                }
            }
            WinlatorFieldLabel(context.getString(R.string.value))
            WinlatorTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = context.getString(R.string.value),
            )
        }
    }
}