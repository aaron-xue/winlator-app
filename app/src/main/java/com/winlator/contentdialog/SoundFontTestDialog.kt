package com.winlator.contentdialog

import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.winlator.R
import com.winlator.core.GeneralComponents
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.widget.SimplePianoKeyboard
import com.winlator.winhandler.MIDIHandler

class SoundFontTestDialog(
    anchor: View,
    soundfont: String,
) : ComposeConfigDialog(anchor, soundfont) {

    override val showConfirmButton: Boolean get() = false

    private val soundfontPath = GeneralComponents.getDefinitivePath(GeneralComponents.Type.SOUNDFONT, context, soundfont)

    private val midiHandler = MIDIHandler(null).apply {
        init()
        loadSoundFont(soundfontPath)
    }

    private val channelItems = context.resources.getStringArray(R.array.midi_channel_entries).toList()
    private val instrumentItems = MIDIHandler.getInstrumentNames().toList()

    private var channelPosition by mutableStateOf(0)
    private var instrumentPosition by mutableStateOf(0)

    private val channel: Int
        get() = if (channelPosition == 1) 9 else 0

    override fun onConfirm() {
    }

    @Composable
    override fun DialogContent() {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(100.dp)) {
                WinlatorFieldLabel(context.getString(R.string.channel))
                WinlatorDropdown(
                    items = channelItems,
                    selectedIndex = channelPosition,
                    onSelect = {
                        channelPosition = it
                        midiHandler.programChange(channel, instrumentPosition)
                    },
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                WinlatorFieldLabel(context.getString(R.string.instrument))
                WinlatorDropdown(
                    items = instrumentItems,
                    selectedIndex = instrumentPosition,
                    onSelect = {
                        instrumentPosition = it
                        midiHandler.programChange(0, it)
                    },
                )
            }
        }

        AndroidView(
            factory = { ctx ->
                SimplePianoKeyboard(ctx).apply {
                    setOnKeyListener(object : SimplePianoKeyboard.OnKeyListener {
                        override fun onKeyDown(index: Int) {
                            midiHandler.noteOn(channel, index + 60, 100)
                        }

                        override fun onKeyUp(index: Int) {
                            midiHandler.noteOff(channel, index + 60)
                        }
                    })
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(top = 8.dp),
        )
    }
}