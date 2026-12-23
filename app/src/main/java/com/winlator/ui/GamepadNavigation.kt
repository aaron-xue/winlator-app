package com.winlator.ui

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp

/**
 * 判断某个输入设备是否为外接手柄。完全参考 WinNative 的 ControllerHelper.isControllerConnected
 * 与 ExternalController.isGameController：声明 SOURCE_GAMEPAD 即视为手柄；仅声明 SOURCE_JOYSTICK 时，
 * 还需确认设备不携带 SOURCE_MOUSE 位，否则鼠标/触控板等同时声明 JOYSTICK 的指针设备会被误判，
 * 导致未连接手柄时提示徽标也一直显示。
 */
private fun isGameControllerDevice(device: InputDevice): Boolean {
    if (device.isVirtual) return false
    val name = device.name?.lowercase() ?: ""
    if (name.contains("uinput-fpc") || name.contains("goodix_fp") || name.contains("uinput-")) {
        return false
    }
    val sources = device.sources
    return (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
        ((sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            (sources and InputDevice.SOURCE_MOUSE) == 0)
}

/**
 * 遍历所有输入设备，检测是否存在外接手柄。
 */
fun isGamepadConnected(): Boolean {
    val deviceIds = InputDevice.getDeviceIds()
    for (deviceId in deviceIds) {
        val device = InputDevice.getDevice(deviceId) ?: continue
        if (isGameControllerDevice(device)) return true
    }
    return false
}

/**
 * 全局手柄连接状态。使用单例 [mutableStateOf] 而非 CompositionLocal，因为主界面的 ComposeView
 * 是嵌套在 Activity 根 ComposeView 之外创建的，CompositionLocal 无法跨两棵 Composition 树传播；
 * 而全局 Snapshot 状态可以被任意 Composition 读取，并在手柄插拔时自动触发重组。
 */
object GamepadState {
    val connected = mutableStateOf(isGamepadConnected())

    /**
     * 当前 Compose 树的 [InputModeManager]，由 [ProvideGamepadState] 注入。
     * Android 应用默认处于触摸模式，触摸模式下 clickable 等组件会拒绝焦点，导致
     * [FocusRequester.requestFocus] 静默失败。必须先显式切换到键盘输入模式
     * （参考 DroidDeck），手柄方向键才能在左侧菜单内正常导航与循环。
     */
    var inputModeManager: InputModeManager? = null

    fun refresh() {
        connected.value = isGamepadConnected()
    }

    /**
     * 兜底：设备枚举检测可能在个别手柄上失效，但只要实际收到手柄按键事件，
     * 就说明手柄确已连接，直接置为 true，确保提示徽标及时出现。
     */
    fun markConnected() {
        if (!connected.value) connected.value = true
    }

    /**
     * 手柄已连接时退出触摸模式，切到键盘输入模式，让方向键导航与焦点请求生效。
     */
    @OptIn(ExperimentalComposeUiApi::class)
    fun ensureKeyboardMode(inputModeManager: InputModeManager? = this.inputModeManager) {
        if (!connected.value) return
        inputModeManager?.let {
            if (it.inputMode != InputMode.Keyboard) it.requestInputMode(InputMode.Keyboard)
        }
    }
}

/**
 * 等待焦点系统就绪后请求焦点。节点 attach 到 Compose 焦点树可能需要多帧，
 * 单次 [withFrameNanos] 之后 [FocusRequester.requestFocus] 会因节点尚未 attach 而静默失败。
 * 参考 DroidDeck 的做法，逐帧等待并重试，最多重试 [retries] 次，直到请求成功。
 *
 * 请求前会先退出触摸模式（[GamepadState.ensureKeyboardMode]），否则 Android 在触摸模式下
 * clickable 组件拒绝焦点，重试多少次都不会成功。
 */
suspend fun FocusRequester.requestFocusWhenReady(
    retries: Int = 8,
    inputModeManager: InputModeManager? = GamepadState.inputModeManager,
) {
    if (!GamepadState.connected.value) return
    GamepadState.ensureKeyboardMode(inputModeManager)
    repeat(retries) {
        withFrameNanos { }
        runCatching { requestFocus() }
    }
}

/**
 * 在 Compose 根节点监听手柄插拔，并实时刷新 [GamepadState.connected]。
 */
@Composable
fun ProvideGamepadState(content: @Composable () -> Unit) {
    val context = LocalContext.current
    GamepadState.inputModeManager = LocalInputModeManager.current
    DisposableEffect(context) {
        GamepadState.refresh()
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = GamepadState.refresh()
            override fun onInputDeviceRemoved(deviceId: Int) = GamepadState.refresh()
            override fun onInputDeviceChanged(deviceId: Int) = GamepadState.refresh()
        }
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        inputManager.registerInputDeviceListener(listener, null)
        onDispose { inputManager.unregisterInputDeviceListener(listener) }
    }
    content()
}

/**
 * 全局手柄按键路由。由于 Compose 的 onPreviewKeyEvent 依赖焦点，而未聚焦时事件不会分发到
 * 任意子节点，因此在 Activity 层通过 [dispatch] 将手柄按键直接转发给当前注册的处理器，
 * 确保主界面的手柄控制不依赖 Compose 焦点也能生效。
 */
object GamepadDispatcher {
    private var handler: ((KeyEvent) -> Boolean)? = null

    fun setHandler(handler: ((KeyEvent) -> Boolean)?) {
        this.handler = handler
    }

    fun dispatch(event: KeyEvent): Boolean {
        val handled = handler?.invoke(event) == true
        // 设备枚举检测可能在个别手柄上失效，只要确实收到手柄按键 / 摇杆事件，
        // 就立即刷新连接状态，确保提示徽标及时出现。
        if (handled || KeyEvent.isGamepadButton(event.keyCode) ||
            event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            GamepadState.markConnected()
            GamepadState.ensureKeyboardMode()
        }
        return handled
    }
}

/**
 * 设置界面左右分栏的焦点桥接。
 *
 * 左侧导航栏位于 Activity 根 ComposeView，右侧内容区是各 Fragment 自己的 ComposeView
 * （包裹在 AndroidView 内），两棵 Compose 焦点树互相独立，无法通过 focusProperties 直接
 * 跨分栏跳转，因此用全局 Snapshot 状态作为信号：一侧在信号递增时主动请求焦点。
 */
object SettingsPaneFocusBridge {
    /** 递增时，右侧内容区请求聚焦第一个可交互元素。 */
    val focusRightRequest = mutableStateOf(0)

    /** 递增时，左侧导航栏请求聚焦当前选中的菜单项。 */
    val focusLeftRequest = mutableStateOf(0)
}

/**
 * 手柄「A」键触发点击（参考 DroidDeck 的 controllerConfirm）。
 *
 * Compose 默认只把 DPAD_CENTER / ENTER / SPACE 映射为点击，手柄 A 键（KEYCODE_BUTTON_A）
 * 不会触发 clickable 的点击，因此这里手动拦截并触发 onClick。
 * 仅处理 A 键，避免与 Switch / Checkbox 等组件内置的方向键 / 回车 / 空格处理冲突。
 */
fun Modifier.controllerConfirm(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_A) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「右方向键」触发回调（参考 controllerConfirm）。
 *
 * 用于设置界面左右分栏：左侧导航栏项获得焦点时，按右方向键直接跳转到右侧内容区，
 * 与手柄 A 键确认一致，避免必须按 A 键才能进入右侧。
 */
fun Modifier.controllerRight(enabled: Boolean = true, onRight: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onRight()
        true
    }
}

/**
 * 手柄「X」键触发点击（参考 DroidDeck 的 controllerX）。
 */
fun Modifier.controllerX(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_X) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「Y」键触发点击（参考 DroidDeck 的 controllerY）。
 */
fun Modifier.controllerY(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_Y) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「左肩键」（L1）触发回调，常用于左右切换标签页 / 分页。
 */
fun Modifier.controllerL1(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_L1) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「右肩键」（R1）触发回调，常用于左右切换标签页 / 分页。
 */
fun Modifier.controllerR1(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_R1) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「菜单」键（Start/Menu）触发点击（参考 DroidDeck 的 menuKey）。
 */
fun Modifier.controllerMenu(enabled: Boolean = true, onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_START && keyEvent.keyCode != KeyEvent.KEYCODE_MENU) {
        false
    } else {
        if (enabled && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onClick()
        true
    }
}

/**
 * 手柄「B」键 / 系统返回键触发返回（参考 DroidDeck 的 controllerBack）。
 *
 * 使用 [onKeyEvent]（向上冒泡阶段）而非 [onPreviewKeyEvent]（向下捕获阶段）。捕获阶段会从
 * 焦点节点的根祖先开始分发，导致对话框根节点包裹的返回拦截总是先于子控件执行，无论焦点在
 * 哪里按 B 都会直接关闭界面。冒泡阶段则由焦点节点自身先处理：子控件（如输入框编辑态）消费
 * B 键后事件不会继续上传，根节点便不会误关闭；仅当没有子控件消费时才回退到根节点执行返回。
 */
fun Modifier.controllerBack(onBack: () -> Unit): Modifier = onKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != KeyEvent.KEYCODE_BUTTON_B && keyEvent.keyCode != KeyEvent.KEYCODE_BACK) {
        false
    } else {
        if (keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) onBack()
        true
    }
}

/**
 * 焦点 / 悬停高亮描边（参考 DroidDeck 的 focusRow / glideBorder）。
 *
 * 当元素获得手柄方向键焦点或鼠标悬停时，绘制主题色描边，让用户清楚当前选中的控件。
 * 需要将同一个 interactionSource 传入 clickable / selectable 才能正确采集焦点状态。
 */
@Composable
fun Modifier.winlatorFocusRing(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    enabled: Boolean = true,
): Modifier {
    val focused = interactionSource.collectIsFocusedAsState().value
    val hovered = interactionSource.collectIsHoveredAsState().value
    val highlighted = enabled && (focused || hovered)
    val color = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent
    return this.border(2.dp, color, shape)
}