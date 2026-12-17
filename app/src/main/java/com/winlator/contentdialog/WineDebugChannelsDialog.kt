package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.winlator.R
import com.winlator.ui.WinlatorCheckBoxRow

class WineDebugChannelsDialog(
    anchor: View,
    private val channels: List<String>,
    private val onSelected: (List<Int>) -> Unit,
) : ComposeConfigDialog(anchor, anchor.context.getString(R.string.wine_debug_channel)) {

    override val scrollableContent: Boolean get() = false

    private val checked = mutableStateListOf<Boolean>().apply {
        repeat(channels.size) { add(false) }
    }

    override fun onConfirm() {
        val positions = ArrayList<Int>()
        checked.forEachIndexed { index, isChecked -> if (isChecked) positions.add(index) }
        onSelected(positions)
    }

    @Composable
    override fun DialogContent() {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            itemsIndexed(channels) { index, channel ->
                WinlatorCheckBoxRow(
                    text = channel,
                    checked = checked[index],
                    onCheckedChange = { checked[index] = it },
                    rowClickable = true,
                )
            }
        }
    }
}