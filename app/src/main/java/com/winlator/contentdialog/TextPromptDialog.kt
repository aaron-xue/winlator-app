package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.winlator.R
import com.winlator.ui.WinlatorTextField

class TextPromptDialog(
    anchor: View,
    title: String,
    initialText: String?,
    private val callback: (String) -> Unit,
) : ComposeConfigDialog(anchor, title) {

    private var text by mutableStateOf(initialText ?: "")

    override fun onConfirm() {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) callback(trimmed)
    }

    @Composable
    override fun DialogContent() {
        WinlatorTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = context.getString(R.string.untitled),
        )
    }
}