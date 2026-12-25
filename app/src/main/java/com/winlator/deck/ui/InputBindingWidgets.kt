package com.winlator.deck.ui

import android.view.KeyEvent
import android.view.Window
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.winlator.R
import com.winlator.deck.InputAction
import com.winlator.deck.InputCommand
import com.winlator.deck.PadKit
import com.winlator.deck.PhysicalInputKey
import com.winlator.deck.pcKeyLabel

@Composable
internal fun actionLabel(action: InputAction, kit: PadKit? = null): String {
    val context = LocalContext.current
    return when (action) {
        is InputAction.Native -> action.target?.let { stringResource(R.string.input_native_target, kit?.label(it) ?: it.label) } ?: stringResource(R.string.input_native)
        InputAction.Disabled -> stringResource(R.string.input_disabled)
        is InputAction.Keys -> action.codes.joinToString(" + ") { pcKeyLabel(context, it) }
        is InputAction.MouseButton -> stringResource(when (action.code) { 272 -> R.string.input_mouse_left; 273 -> R.string.input_mouse_right; else -> R.string.input_mouse_middle })
        is InputAction.Command -> commandLabel(action.command)
        is InputAction.Directions -> listOf(action.up, action.right, action.down, action.left).joinToString(" / ") { pcKeyLabel(context, it) }
        is InputAction.Pointer -> stringResource(R.string.input_pointer)
        is InputAction.Scroll -> stringResource(if (action.horizontal) R.string.input_scroll_horizontal else R.string.input_scroll_vertical)
    }
}

@Composable
internal fun commandLabel(command: InputCommand) = stringResource(when (command) {
    InputCommand.MENU -> R.string.input_command_menu
    InputCommand.KEYBOARD -> R.string.input_command_keyboard
    InputCommand.STEAM -> R.string.input_command_steam
    InputCommand.QUICK_ACCESS -> R.string.input_command_qam
    InputCommand.GAME_ZOOM_IN -> R.string.input_command_zoom_in
    InputCommand.GAME_ZOOM_OUT -> R.string.input_command_zoom_out
})

@Composable
internal fun InputCaptureDialog(onDismiss: () -> Unit, onPick: (PhysicalInputKey) -> Unit) {
    val confirmFocus = remember { FocusRequester() }
    var captured by remember { mutableStateOf<PhysicalInputKey?>(null) }
    var capturedDevice by remember { mutableIntStateOf(-1) }
    var ready by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.input_capture)) },
        properties = DialogProperties(dismissOnBackPress = ready),
        text = {
            CaptureShortcutKeys { event ->
                if (ready) {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onDismiss()
                        true
                    } else false
                } else {
                    val key = PhysicalInputKey.capture(event)
                    if (key == null) false else {
                        if (captured == null && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                            captured = key
                            capturedDevice = event.deviceId
                        } else if (captured == key && capturedDevice == event.deviceId && event.action == KeyEvent.ACTION_UP) ready = true
                        true
                    }
                }
            }
            Column {
                Text(captured?.label ?: stringResource(R.string.input_capture_hint))
                if (captured != null) Text(stringResource(R.string.input_capture_confirm), Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = ready, modifier = Modifier.focusRequester(confirmFocus), onClick = { captured?.let(onPick) }) { Text(stringResource(R.string.ctrl_edit)) }
            LaunchedEffect(ready) { if (ready) confirmFocus.requestFocus() }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.gesture_cancel)) }
            if (ready) TextButton(onClick = { captured = null; ready = false }) { Text(stringResource(R.string.input_capture_retry)) }
        })
}

@Composable
internal fun CaptureShortcutKeys(onKey: (KeyEvent) -> Boolean) {
    val currentOnKey by rememberUpdatedState(onKey)
    val window = (LocalView.current.parent as DialogWindowProvider).window
    DisposableEffect(window) {
        val previous = window.callback
        window.callback = object : Window.Callback by previous {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                currentOnKey(event) || previous.dispatchKeyEvent(event)
        }
        onDispose { window.callback = previous }
    }
}