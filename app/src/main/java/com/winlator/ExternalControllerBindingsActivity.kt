package com.winlator

import android.os.Bundle
import android.view.KeyEvent
import android.view.MenuItem
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.appcompat.widget.Toolbar
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.winlator.core.AppUtils
import com.winlator.core.MmkvPreferences
import com.winlator.inputcontrols.Binding
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.inputcontrols.ExternalController
import com.winlator.inputcontrols.ExternalControllerBinding
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.math.Mathf
import com.winlator.ui.ProvideGamepadState
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.theme.WinlatorTheme
import kotlinx.coroutines.launch

class ExternalControllerBindingsActivity : BaseActivity() {
    private lateinit var profile: ControlsProfile
    private lateinit var controller: ExternalController

    private val listState = LazyListState()
    private val bindingsVersion = mutableIntStateOf(0)
    private val highlightKeyCode = mutableIntStateOf(KeyEvent.KEYCODE_UNKNOWN)
    private val highlightTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        AppUtils.setActivityTheme(this)
        super.onCreate(savedInstanceState)

        val profileId = intent.getIntExtra("profile_id", 0)
        profile = InputControlsManager.loadProfile(this, ControlsProfile.getProfileFile(this, profileId))
        val controllerId = intent.getStringExtra("controller_id")

        controller = profile.getController(controllerId) ?: profile.addController(controllerId).also { profile.save() }

        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        setContent {
            ProvideGamepadState {
                WinlatorTheme(darkTheme = darkTheme) {
                    val toolbarBackground = MaterialTheme.colorScheme.surface
                    val toolbarContentColor = MaterialTheme.colorScheme.onSurface
                    val bindingCount = bindingsVersion.value.let { controller.controllerBindingCount }

                    Column(Modifier.fillMaxSize()) {
                        BindingsToolbar(
                            title = controller.name,
                            background = toolbarBackground,
                            contentColor = toolbarContentColor,
                            onToolbarReady = { toolbar ->
                                setSupportActionBar(toolbar)
                                supportActionBar?.setDisplayHomeAsUpEnabled(true)
                                supportActionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_back)
                            },
                        )

                        Box(Modifier.fillMaxSize()) {
                            if (bindingCount == 0) {
                                Text(
                                    text = stringResource(R.string.press_any_button_on_your_controller),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                )
                            }
                            else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(
                                        count = bindingCount,
                                        key = { index -> controller.getControllerBindingAt(index).keyCodeForAxis },
                                    ) { index ->
                                        val item = controller.getControllerBindingAt(index)
                                        ControllerBindingRow(
                                            item = item,
                                            highlight = item.keyCodeForAxis == highlightKeyCode.value,
                                            highlightTick = highlightTick.value,
                                            onRemove = { removeBinding(item) },
                                            onBindingChanged = { binding -> updateBinding(item, binding) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun notifyBindingsChanged() {
        bindingsVersion.value++
    }

    private fun removeBinding(item: ExternalControllerBinding) {
        controller.removeControllerBinding(item)
        profile.save()
        notifyBindingsChanged()
    }

    private fun updateBinding(item: ExternalControllerBinding, binding: Binding) {
        if (binding != item.binding) {
            item.binding = binding
            profile.save()
            notifyBindingsChanged()
        }
    }

    private fun updateControllerBinding(keyCode: Int, binding: Binding) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return

        val controllerBinding = controller.getControllerBinding(keyCode)
        val position: Int
        if (controllerBinding == null) {
            val newBinding = ExternalControllerBinding()
            newBinding.setKeyCode(keyCode)
            newBinding.binding = binding
            controller.addControllerBinding(newBinding)
            profile.save()
            notifyBindingsChanged()
            position = controller.getPosition(newBinding)
        }
        else {
            position = controller.getPosition(controllerBinding)
            highlightKeyCode.value = keyCode
            highlightTick.value++
        }
        lifecycleScope.launch { listState.scrollToItem(position) }
    }

    private fun processJoystickInput() {
        var keyCode = KeyEvent.KEYCODE_UNKNOWN
        var binding = Binding.NONE
        val axes = intArrayOf(
            MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z,
            MotionEvent.AXIS_RZ, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y,
        )
        val state = controller.gamepadState
        val values = floatArrayOf(
            state.thumbLX, state.thumbLY, state.thumbRX, state.thumbRY,
            state.getDPadX().toFloat(), state.getDPadY().toFloat(),
        )

        for (i in axes.indices) {
            val sign = Mathf.sign(values[i])
            if (sign.toInt() != 0) {
                val positive = sign > 0
                binding = when (axes[i]) {
                    MotionEvent.AXIS_X, MotionEvent.AXIS_Z ->
                        if (positive) Binding.MOUSE_MOVE_RIGHT else Binding.MOUSE_MOVE_LEFT
                    MotionEvent.AXIS_Y, MotionEvent.AXIS_RZ ->
                        if (positive) Binding.MOUSE_MOVE_DOWN else Binding.MOUSE_MOVE_UP
                    MotionEvent.AXIS_HAT_X ->
                        if (positive) Binding.KEY_D else Binding.KEY_A
                    MotionEvent.AXIS_HAT_Y ->
                        if (positive) Binding.KEY_S else Binding.KEY_W
                    else -> binding
                }
                keyCode = ExternalControllerBinding.getKeyCodeForAxis(axes[i], sign)
                break
            }
        }

        updateControllerBinding(keyCode, binding)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.deviceId == controller.deviceId) {
            if (controller.updateStateFromMotionEvent(event)) {
                val state = controller.gamepadState
                if (state.isPressed(ExternalController.IDX_BUTTON_L2.toInt())) updateControllerBinding(KeyEvent.KEYCODE_BUTTON_L2, Binding.NONE)
                if (state.isPressed(ExternalController.IDX_BUTTON_R2.toInt())) updateControllerBinding(KeyEvent.KEYCODE_BUTTON_R2, Binding.NONE)
                processJoystickInput()
            }
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.deviceId == controller.deviceId) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                updateControllerBinding(event.keyCode, Binding.NONE)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        finish()
        return true
    }
}

@Composable
private fun BindingsToolbar(
    title: String,
    background: Color,
    contentColor: Color,
    onToolbarReady: (Toolbar) -> Unit,
) {
    AndroidView(
        factory = { context ->
            Toolbar(context).apply {
                id = R.id.Toolbar
                this.title = title
                setBackgroundColor(background.toArgb())
                setTitleTextColor(contentColor.toArgb())
                val density = context.resources.displayMetrics.density
                setContentInsetsAbsolute((16f * density).toInt(), (16f * density).toInt())
                onToolbarReady(this)
            }
        },
        update = { toolbar ->
            toolbar.setTitleTextColor(contentColor.toArgb())
            toolbar.setBackgroundColor(background.toArgb())
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ControllerBindingRow(
    item: ExternalControllerBinding,
    highlight: Boolean,
    highlightTick: Int,
    onRemove: () -> Unit,
    onBindingChanged: (Binding) -> Unit,
) {
    val highlightAnimatable = remember(item) { Animatable(0f) }
    LaunchedEffect(highlightTick) {
        if (highlight) {
            highlightAnimatable.snapTo(0.4f)
            highlightAnimatable.animateTo(0f, tween(durationMillis = 200))
        }
    }
    val highlightBackground = MaterialTheme.colorScheme.primary.copy(alpha = highlightAnimatable.value)

    val typeOptions = listOf(
        stringResource(R.string.keyboard),
        stringResource(R.string.mouse),
        stringResource(R.string.gamepad),
    )

    val initialTypeIndex = when {
        item.binding.isKeyboard -> 0
        item.binding.isMouse -> 1
        else -> 2
    }
    var typeIndex by remember(item) { mutableIntStateOf(initialTypeIndex) }

    val (bindingLabels, bindingValues) = when (typeIndex) {
        0 -> Binding.keyboardBindingLabels().toList() to Binding.keyboardBindingValues().toList()
        1 -> Binding.mouseBindingLabels().toList() to Binding.mouseBindingValues().toList()
        else -> Binding.gamepadBindingLabels().toList() to Binding.gamepadBindingValues().toList()
    }
    val bindingIndex = bindingValues.indexOf(item.binding).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        WinlatorDropdown(
            items = typeOptions,
            selectedIndex = typeIndex,
            onSelect = { typeIndex = it },
            modifier = Modifier.width(140.dp),
        )
        Spacer(Modifier.width(8.dp))
        WinlatorDropdown(
            items = bindingLabels,
            selectedIndex = bindingIndex,
            onSelect = { index ->
                val binding = bindingValues[index]
                if (binding != item.binding) onBindingChanged(binding)
            },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        WinlatorActionIconButton(
            iconRes = R.drawable.icon_remove,
            onClick = onRemove,
            contentDescription = stringResource(R.string.remove),
        )
    }
}