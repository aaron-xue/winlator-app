package com.winlator.contentdialog

import android.app.Dialog
import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import com.winlator.core.MmkvPreferences
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.launch
import com.winlator.R
import com.winlator.SettingsFragment
import com.winlator.ShortcutsFragment
import com.winlator.box64.Box64PresetManager
import com.winlator.container.Container
import com.winlator.container.DXWrapperPicker
import com.winlator.container.DXWrappers
import com.winlator.container.GraphicsDriverPicker
import com.winlator.container.GraphicsDrivers
import com.winlator.container.Shortcut
import com.winlator.core.AndroidViewWrap
import com.winlator.core.AppUtils
import com.winlator.core.DropdownField
import com.winlator.core.DropdownSelector
import com.winlator.core.EnvVars
import com.winlator.core.EnvVarsTab
import com.winlator.core.EnvVarsState
import com.winlator.core.FieldLabel
import com.winlator.core.FileUtils
import com.winlator.core.HorizontalSectionMenu
import com.winlator.core.KeyValueSet
import com.winlator.core.Sidebar
import com.winlator.core.StringUtils
import com.winlator.core.WinComponentState
import com.winlator.core.WinComponentsTab
import com.winlator.core.WineUtils
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorCheckBoxRow
import com.winlator.ui.WinlatorFilledButton
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.WinlatorOutlinedButton
import com.winlator.ui.WinlatorSwitch
import com.winlator.ui.WinlatorTextField
import com.winlator.ui.GamepadKeyHint
import com.winlator.ui.SettingsPaneFocusBridge
import com.winlator.ui.controllerBack
import com.winlator.ui.controllerConfirm
import com.winlator.ui.controllerY
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.ui.winlatorFocusRing

import com.winlator.win32.MSLink
import com.winlator.win32.PEParser
import com.winlator.winhandler.GamepadHandler
import java.io.File

class ShortcutSettingsDialog(
    private val fragment: ShortcutsFragment,
    private val shortcut: Shortcut,
) {
    private var dialog: Dialog? = null
    private var onDismissCallback: (() -> Unit)? = null
    private val inputControlsManager by lazy { InputControlsManager(fragment.requireContext()) }

    fun show(onDismiss: (() -> Unit)? = null) {
        onDismissCallback = onDismiss
        val activity = fragment.requireActivity()
        if (dialog != null || activity.isFinishing || activity.isDestroyed) return

        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        val d = Dialog(activity, R.style.ContentDialog)
        dialog = d
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setCancelable(true)
        d.setCanceledOnTouchOutside(false)
        d.setOnDismissListener {
            dialog = null
            onDismissCallback?.invoke()
        }

        val composeView = ComposeView(activity)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        composeView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        if (activity is LifecycleOwner) composeView.setViewTreeLifecycleOwner(activity)
        if (activity is SavedStateRegistryOwner) composeView.setViewTreeSavedStateRegistryOwner(activity)

        composeView.setContent {
            WinlatorTheme(darkTheme = darkTheme) {
                SettingsContent(onClose = { d.dismiss() })
            }
        }

        d.setContentView(composeView)
        d.window?.let { window -> applyFullscreen(window) }

        d.show()

        d.window?.decorView?.post {
            d.window?.let { window -> hideSystemBars(window) }
        }
    }

    private fun applyFullscreen(window: Window) {
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
    }

    private fun hideSystemBars(window: Window) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    @Composable
    private fun SettingsContent(onClose: () -> Unit) {
        val context = fragment.requireContext()
        val view = LocalView.current

        val screenSizeOptions = context.resources.getStringArray(R.array.screen_size_entries).toList()
        val audioDriverOptions = context.resources.getStringArray(R.array.audio_driver_entries).toList()
        val dinputMapperTypeOptions = context.resources.getStringArray(R.array.dinput_mapper_type_entries).toList()
        val winComponentOptions = context.resources.getStringArray(R.array.wincomponent_entries).toList()
        val box64Presets = Box64PresetManager.getPresets(context)

        val extraArgsMenuOptions = remember {
            listOf(
                "-force-gfx-direct",
                "-force-d3d11-singlethreaded",
                "-force-dx9",
                "-force-d3d9",
                "-force-d3d11",
                "/d3d9",
            )
        }

        // Name
        var name by remember { mutableStateOf(shortcut.name) }

        // Exec args
        var execArgs by remember { mutableStateOf(shortcut.getExtra("execArgs")) }

        // Screen size
        val screenSizeValue = shortcut.getExtra("screenSize", shortcut.container.screenSize)
        var screenSizePosition by remember { mutableStateOf(resolveScreenSizePosition(screenSizeOptions, screenSizeValue)) }
        val customScreenSize = remember { resolveScreenSizeCustom(screenSizeOptions, screenSizeValue) }
        var customWidth by remember { mutableStateOf(customScreenSize.first) }
        var customHeight by remember { mutableStateOf(customScreenSize.second) }

        // Graphics driver
        val oldGraphicsDriverConfig = shortcut.getExtra("graphicsDriverConfig", shortcut.container.graphicsDriverConfig)
        val selectedGraphicsDriver = shortcut.getExtra("graphicsDriver", shortcut.container.graphicsDriver)
        val vulkanDriverOptions = remember { GraphicsDrivers.getItems("Vulkan").toList() }
        val openglDriverOptions = remember { GraphicsDrivers.getItems("OpenGL").toList() }
        val graphicsDriverIdentifiers = remember { GraphicsDrivers.parseIdentifiers(selectedGraphicsDriver) }
        val graphicsDriverConfigs = remember { GraphicsDrivers.parseConfigs(selectedGraphicsDriver, oldGraphicsDriverConfig) }
        var vulkanDriverPosition by remember {
            mutableStateOf(vulkanDriverOptions.indexOfFirst { it == GraphicsDrivers.getName(graphicsDriverIdentifiers[0]) }.coerceAtLeast(0))
        }
        var openglDriverPosition by remember {
            mutableStateOf(openglDriverOptions.indexOfFirst { it == GraphicsDrivers.getName(graphicsDriverIdentifiers[1]) }.coerceAtLeast(0))
        }
        val vulkanDriverConfigAnchor = remember { View(context).apply { tag = graphicsDriverConfigs[0].toString() } }
        val openglDriverConfigAnchor = remember { View(context).apply { tag = graphicsDriverConfigs[1].toString() } }

        // DX wrapper
        val oldDXWrapperConfig = shortcut.getExtra("dxwrapperConfig", shortcut.container.dxWrapperConfig)
        val selectedDXWrapper = shortcut.getExtra("dxwrapper", shortcut.container.dxWrapper)
        val direct3DWrapperOptions = remember { listOf(DXWrappers.getName(DXWrappers.WINED3D), DXWrappers.getName(DXWrappers.DXVK)) }
        val directX12WrapperOptions = remember { listOf(DXWrappers.getName(DXWrappers.VKD3D)) }
        val parsedDXWrapper = remember { DXWrappers.parseIdentifier(selectedDXWrapper) }
        val dxWrapperConfigs = remember { DXWrappers.parseConfigs(selectedDXWrapper, oldDXWrapperConfig) }
        var direct3DWrapperPosition by remember {
            mutableStateOf(direct3DWrapperOptions.indexOfFirst { it == DXWrappers.getName(parsedDXWrapper) }.coerceAtLeast(0))
        }
        var directX12WrapperPosition by remember { mutableStateOf(0) }
        val direct3DWrapperConfigAnchor = remember { View(context).apply { tag = dxWrapperConfigs[0].toString() } }
        val directX12WrapperConfigAnchor = remember { View(context).apply { tag = dxWrapperConfigs[1].toString() } }

        // Audio driver
        val audioDriverIdentifier = shortcut.getExtra("audioDriver", shortcut.container.audioDriver)
        var audioDriverPosition by remember {
            mutableStateOf(audioDriverOptions.indexOfFirst { StringUtils.parseIdentifier(it) == audioDriverIdentifier }.coerceAtLeast(0))
        }
        val audioDriverConfigAnchor = remember {
            View(context).apply {
                tag = shortcut.getExtra("audioDriverConfig", shortcut.container.audioDriverConfig)
            }
        }

        // Box64 preset
        val defaultBox64Preset = shortcut.getExtra("box64Preset", shortcut.container.box64Preset)
        var box64PresetPosition by remember {
            mutableStateOf(box64Presets.indexOfFirst { it.id == defaultBox64Preset }.coerceAtLeast(0))
        }

        // Controls profile
        val controlsProfiles = inputControlsManager.getProfiles(true)
        val controlsProfileOptions = run {
            val values = ArrayList<String>()
            values.add(context.getString(R.string.none))
            for (profile in controlsProfiles) values.add(profile.getName())
            values
        }
        var controlsProfilePosition by remember {
            mutableStateOf(resolveControlsProfilePosition(controlsProfiles, shortcut.getExtra("controlsProfile", "0")))
        }

        val selectedControlsProfile = if (controlsProfilePosition > 0) controlsProfiles[controlsProfilePosition - 1] else null

        // DInput mapper type
        var dinputMapperTypePosition by remember {
            mutableStateOf(
                shortcut.getExtra("dinputMapperType", GamepadHandler.DINPUT_MAPPER_TYPE_XINPUT.toString())
                    .toIntOrNull() ?: GamepadHandler.DINPUT_MAPPER_TYPE_XINPUT.toInt()
            )
        }

        // Move cursor to touchpoint
        var moveCursorToTouchpoint by remember {
            val extra = shortcut.getExtra("moveCursorToTouchpoint")
            mutableStateOf(
                when {
                    extra.isNotEmpty() -> extra == "1"
                    selectedControlsProfile != null -> selectedControlsProfile.isMoveCursorToTouchpoint
                    else -> MmkvPreferences.getDefault().getBoolean("move_cursor_to_touchpoint", false)
                }
            )
        }

        // Simulate touch screen
        var simTouchScreen by remember {
            val extra = shortcut.getExtra("simTouchScreen")
            mutableStateOf(
                when {
                    extra.isNotEmpty() -> extra == "1"
                    selectedControlsProfile != null -> selectedControlsProfile.isSimTouchScreen
                    else -> false
                }
            )
        }

        // Disable mouse input
        var disableMouseInput by remember {
            val extra = shortcut.getExtra("disableMouseInput")
            mutableStateOf(
                when {
                    extra.isNotEmpty() -> extra == "1"
                    selectedControlsProfile != null -> selectedControlsProfile.isDisableMouseInput
                    else -> false
                }
            )
        }

        // Hide mouse cursor
        var hideMouseCursor by remember {
            val extra = shortcut.getExtra("hideMouseCursor")
            mutableStateOf(
                when {
                    extra.isNotEmpty() -> extra == "1"
                    selectedControlsProfile != null -> selectedControlsProfile.isHideMouseCursor
                    else -> false
                }
            )
        }

        // Force fullscreen
        var forceFullscreen by remember { mutableStateOf(shortcut.getExtra("forceFullscreen", "0") == "1") }

        // FPS limit
        val fpsLimitValues = listOf("0", "24", "30", "60", "120")
        val fpsLimitOptions = context.resources.getStringArray(R.array.max_framerate_entries).toList()
        var fpsLimitPosition by remember {
            mutableStateOf(
                fpsLimitValues.indexOf(
                    shortcut.getExtra("fpsLimit", shortcut.container.getExtra("fpsLimit", Container.DEFAULT_FPS_LIMIT))
                ).coerceAtLeast(0)
            )
        }

        // Frame generation
        val frameGenMultiplierOptions = listOf(2, 3, 4)
        val frameGenFlowScaleOptions = listOf(25, 50, 75, 100)
        var frameGenerationEnabled by remember {
            mutableStateOf(
                shortcut.getExtra("frameGeneration", shortcut.container.getExtra("frameGeneration", Container.DEFAULT_FRAME_GENERATION)) == "1"
            )
        }
        var frameGenerationMultiplierPosition by remember {
            mutableStateOf(
                frameGenMultiplierOptions.indexOf(
                    (shortcut.getExtra("frameGenerationMultiplier", shortcut.container.getExtra("frameGenerationMultiplier", Container.DEFAULT_FRAME_GENERATION_MULTIPLIER))).toIntOrNull() ?: 2
                ).coerceAtLeast(0)
            )
        }
        var frameGenerationFlowScalePosition by remember {
            mutableStateOf(
                frameGenFlowScaleOptions.indexOf(
                    (shortcut.getExtra("frameGenerationFlowScale", shortcut.container.getExtra("frameGenerationFlowScale", Container.DEFAULT_FRAME_GENERATION_FLOW_SCALE))).toIntOrNull() ?: 75
                ).coerceAtLeast(0)
            )
        }

        // Win components
        val winComponents = remember {
            mutableStateListOf<WinComponentState>().apply {
                val src = shortcut.getExtra("wincomponents", shortcut.container.winComponents)
                for (entry in KeyValueSet(src)) {
                    val componentName = entry[0]
                    val label = StringUtils.getString(context, componentName) ?: componentName
                    add(WinComponentState(componentName, label, entry[1].toIntOrNull() ?: 0))
                }
            }
        }

        // Env vars
        val envVarsState = remember {
            EnvVarsState(EnvVars(shortcut.getExtra("envVars")))
        }

        var selectedSection by remember { mutableStateOf(0) }
        val scope = rememberCoroutineScope()
        val firstContentFocus = remember { FocusRequester() }

        fun getScreenSize(): String {
            val value = screenSizeOptions[screenSizePosition]
            if (screenSizePosition == 0) {
                var result = Container.DEFAULT_SCREEN_SIZE
                val strWidth = customWidth.trim()
                val strHeight = customHeight.trim()
                if (strWidth.matches(Regex("[0-9]+")) && strHeight.matches(Regex("[0-9]+"))) {
                    val width = strWidth.toInt()
                    val height = strHeight.toInt()
                    if (width % 2 == 0 && height % 2 == 0) return width.toString() + "x" + height
                }
                return result
            }
            return StringUtils.parseIdentifier(value)
        }

        fun getWinComponents(): String {
            val result = ArrayList<String>()
            for (component in winComponents) {
                result.add(component.name + "=" + component.value)
            }
            return result.joinToString(",")
        }

        fun onConfirm() {
            val enteredName = name.trim()
            val graphicsDriver = listOf(
                StringUtils.parseIdentifier(vulkanDriverOptions[vulkanDriverPosition]),
                StringUtils.parseIdentifier(openglDriverOptions[openglDriverPosition]),
            ).joinToString(",")
            val dxWrapper = StringUtils.parseIdentifier(direct3DWrapperOptions[direct3DWrapperPosition])
            val dxWrapperConfig = "${direct3DWrapperConfigAnchor.tag}|${directX12WrapperConfigAnchor.tag}"
            val graphicsDriverConfig = "${vulkanDriverConfigAnchor.tag}|${openglDriverConfigAnchor.tag}"
            val audioDriverConfig = audioDriverConfigAnchor.tag.toString()
            val audioDriver = StringUtils.parseIdentifier(audioDriverOptions[audioDriverPosition])
            val screenSize = getScreenSize()

            shortcut.putExtra("execArgs", if (execArgs.isNotEmpty()) execArgs else null)
            shortcut.putExtra("screenSize", if (screenSize != shortcut.container.screenSize) screenSize else null)
            shortcut.putExtra("graphicsDriver", if (graphicsDriver != shortcut.container.graphicsDriver) graphicsDriver else null)
            shortcut.putExtra("dxwrapper", if (dxWrapper != shortcut.container.dxWrapper) dxWrapper else null)
            shortcut.putExtra("dxwrapperConfig", if (dxWrapperConfig != shortcut.container.dxWrapperConfig) dxWrapperConfig else null)
            shortcut.putExtra("graphicsDriverConfig", if (graphicsDriverConfig != shortcut.container.graphicsDriverConfig) graphicsDriverConfig else null)
            shortcut.putExtra("audioDriver", if (audioDriver != shortcut.container.audioDriver) audioDriver else null)
            shortcut.putExtra("audioDriverConfig", if (audioDriverConfig != shortcut.container.audioDriverConfig) audioDriverConfig else null)
            shortcut.putExtra("forceFullscreen", if (forceFullscreen) "1" else null)

            val frameGeneration = if (frameGenerationEnabled) "1" else "0"
            val frameGenerationMultiplier = frameGenMultiplierOptions[frameGenerationMultiplierPosition].toString()
            val frameGenerationFlowScale = frameGenFlowScaleOptions[frameGenerationFlowScalePosition].toString()
            val fpsLimit = fpsLimitValues[fpsLimitPosition]
            shortcut.putExtra("fpsLimit", if (fpsLimit != shortcut.container.getExtra("fpsLimit", Container.DEFAULT_FPS_LIMIT)) fpsLimit else null)
            shortcut.putExtra("frameGeneration", if (frameGeneration != shortcut.container.getExtra("frameGeneration", Container.DEFAULT_FRAME_GENERATION)) frameGeneration else null)
            shortcut.putExtra("frameGenerationMultiplier", if (frameGenerationMultiplier != shortcut.container.getExtra("frameGenerationMultiplier", Container.DEFAULT_FRAME_GENERATION_MULTIPLIER)) frameGenerationMultiplier else null)
            shortcut.putExtra("frameGenerationFlowScale", if (frameGenerationFlowScale != shortcut.container.getExtra("frameGenerationFlowScale", Container.DEFAULT_FRAME_GENERATION_FLOW_SCALE)) frameGenerationFlowScale else null)

            val winComponentsStr = getWinComponents()
            shortcut.putExtra("wincomponents", if (winComponentsStr != shortcut.container.winComponents) winComponentsStr else null)

            val envVars = envVarsState.toEnvVars().toString()
            shortcut.putExtra("envVars", if (envVars.isNotEmpty()) envVars else null)

            val box64Preset = box64Presets[box64PresetPosition].id
            shortcut.putExtra("box64Preset", if (box64Preset != shortcut.container.box64Preset) box64Preset else null)

            val controlsProfile = if (controlsProfilePosition > 0) controlsProfiles[controlsProfilePosition - 1].id else 0
            shortcut.putExtra("controlsProfile", if (controlsProfile > 0) controlsProfile.toString() else null)

            val dinputMapperType = dinputMapperTypePosition
            shortcut.putExtra("dinputMapperType", if (dinputMapperType != GamepadHandler.DINPUT_MAPPER_TYPE_XINPUT.toInt()) dinputMapperType.toString() else null)

            val selectedProfile = if (controlsProfilePosition > 0) controlsProfiles[controlsProfilePosition - 1] else null

            val moveCursorToTouchpointDefault = selectedProfile?.isMoveCursorToTouchpoint
                ?: MmkvPreferences.getDefault().getBoolean("move_cursor_to_touchpoint", false)
            shortcut.putExtra("moveCursorToTouchpoint", if (moveCursorToTouchpoint != moveCursorToTouchpointDefault) (if (moveCursorToTouchpoint) "1" else "0") else null)

            val simTouchScreenDefault = selectedProfile?.isSimTouchScreen ?: false
            shortcut.putExtra("simTouchScreen", if (simTouchScreen != simTouchScreenDefault) (if (simTouchScreen) "1" else "0") else null)

            val disableMouseInputDefault = selectedProfile?.isDisableMouseInput ?: false
            shortcut.putExtra("disableMouseInput", if (disableMouseInput != disableMouseInputDefault) (if (disableMouseInput) "1" else "0") else null)

            val hideMouseCursorDefault = selectedProfile?.isHideMouseCursor ?: false
            shortcut.putExtra("hideMouseCursor", if (hideMouseCursor != hideMouseCursorDefault) (if (hideMouseCursor) "1" else "0") else null)

            shortcut.saveData()
            if (shortcut.name != enteredName && enteredName.isNotEmpty()) renameShortcut(enteredName)

            val requireRestart = graphicsDriver == GraphicsDrivers.VORTEK && VortekConfigDialog.isRequireRestart(oldGraphicsDriverConfig, graphicsDriverConfig)
            if (requireRestart) ComposeConfirmDialog.show(context, R.string.the_settings_have_been_changed_do_you_want_to_restart_the_app) { AppUtils.restartApplication(context) }

            onClose()
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .controllerBack(onBack = onClose)
                .controllerY { onConfirm() }
        ) {
            Column(
                Modifier
                    .fillMaxSize()
            ) {
                // Header
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WinlatorActionIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = context.getString(R.string.cancel),
                        onClick = onClose,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    Text(
                        shortcut.name,
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        GamepadKeyHint("Y", modifier = Modifier.padding(end = 6.dp))
                        WinlatorFilledButton(
                            text = context.getString(R.string.ok),
                            onClick = { onConfirm() },
                        )
                    }
                }

                val compact = LocalConfiguration.current.screenWidthDp < 600
                val focusManager = LocalFocusManager.current
                val sections = listOf(
                    context.getString(R.string.general) to Icons.Outlined.Tune,
                    context.getString(R.string.win_components) to Icons.Outlined.Extension,
                    context.getString(R.string.environment_variables) to Icons.Outlined.Code,
                    context.getString(R.string.input_controls) to Icons.Outlined.SportsEsports,
                    context.getString(R.string.advanced) to Icons.Outlined.Settings,
                )

                val sectionContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    val focusManager = LocalFocusManager.current
                    Box(
                        contentModifier
                            .onKeyEvent { event ->
                                val keyEvent = event.nativeKeyEvent
                                if (keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) {
                                    when (keyEvent.keyCode) {
                                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                                            if (!focusManager.moveFocus(FocusDirection.Left)) {
                                                SettingsPaneFocusBridge.focusLeftRequest.value++
                                            }
                                            true
                                        }
                                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                                            SettingsPaneFocusBridge.focusLeftRequest.value++
                                            true
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (selectedSection) {
                                0 -> {
                                    WinlatorCard {
                                        WinlatorGroupTitle(context.getString(R.string.general))
                                        FieldLabel(context.getString(R.string.name))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            WinlatorTextField(
                                                value = name,
                                                onValueChange = { name = it },
                                                modifier = Modifier.weight(1f).focusRequester(firstContentFocus),
                                            )
                                            Box {
                                                var nameMenuExpanded by remember { mutableStateOf(false) }
                                                var nameMenuOptions by remember { mutableStateOf<List<String>?>(null) }
                                                WinlatorActionIconButton(
                                                    iconRes = R.drawable.icon_menu,
                                                    onClick = {
                                                        if (nameMenuOptions == null) nameMenuOptions = loadNameMenuOptions(context)
                                                        if (!nameMenuOptions.isNullOrEmpty()) nameMenuExpanded = true
                                                    },
                                                )
                                                val options = nameMenuOptions
                                                if (options != null) {
                                                    DropdownMenu(expanded = nameMenuExpanded, onDismissRequest = { nameMenuExpanded = false }) {
                                                        options.forEach { option ->
                                                            DropdownMenuItem(
                                                                text = { Text(option) },
                                                                onClick = {
                                                                    name = option
                                                                    nameMenuExpanded = false
                                                                },
                                                                modifier = Modifier.controllerConfirm {
                                                                    name = option
                                                                    nameMenuExpanded = false
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        FieldLabel(context.getString(R.string.screen_size))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DropdownSelector(
                                                options = screenSizeOptions,
                                                selectedIndex = screenSizePosition,
                                                onSelected = { screenSizePosition = it },
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (screenSizePosition == 0) {
                                                WinlatorTextField(
                                                    value = customWidth,
                                                    onValueChange = { customWidth = it },
                                                    modifier = Modifier.width(78.dp),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    placeholder = context.getString(R.string.width),
                                                )
                                                Text("x", Modifier.align(Alignment.CenterVertically), fontWeight = FontWeight.Bold)
                                                WinlatorTextField(
                                                    value = customHeight,
                                                    onValueChange = { customHeight = it },
                                                    modifier = Modifier.width(78.dp),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    placeholder = context.getString(R.string.height),
                                                )
                                            }
                                        }

                                        FieldLabel(context.getString(R.string.graphics_driver))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DriverSelectionCell(
                                                label = "Vulkan",
                                                options = vulkanDriverOptions,
                                                selectedIndex = vulkanDriverPosition,
                                                onSelected = { vulkanDriverPosition = it },
                                                onOpenConfig = { GraphicsDriverPicker.showGraphicsDriverConfigDialog(StringUtils.parseIdentifier(vulkanDriverOptions[vulkanDriverPosition]), vulkanDriverConfigAnchor) },
                                                modifier = Modifier.weight(1f),
                                            )
                                            DriverSelectionCell(
                                                label = "OpenGL",
                                                options = openglDriverOptions,
                                                selectedIndex = openglDriverPosition,
                                                onSelected = { openglDriverPosition = it },
                                                onOpenConfig = { GraphicsDriverPicker.showGraphicsDriverConfigDialog(StringUtils.parseIdentifier(openglDriverOptions[openglDriverPosition]), openglDriverConfigAnchor) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }

                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            FieldLabel(context.getString(R.string.dxwrapper), Modifier.weight(1f, fill = false))
                                            Spacer(Modifier.width(4.dp))
                                            WinlatorActionIconButton(
                                                iconRes = R.drawable.icon_help,
                                                contentDescription = null,
                                                onClick = { AppUtils.showHelpBox(context, view, R.string.dxwrapper_help_content) },
                                            )
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DriverSelectionCell(
                                                label = "Direct3D",
                                                options = direct3DWrapperOptions,
                                                selectedIndex = direct3DWrapperPosition,
                                                onSelected = { index ->
                                                    val newId = StringUtils.parseIdentifier(direct3DWrapperOptions[index])
                                                    val oldId = StringUtils.parseIdentifier(direct3DWrapperOptions[direct3DWrapperPosition])
                                                    if (newId != oldId) direct3DWrapperConfigAnchor.tag = ""
                                                    direct3DWrapperPosition = index
                                                },
                                                onOpenConfig = { DXWrapperPicker.showDXWrapperConfigDialog(StringUtils.parseIdentifier(direct3DWrapperOptions[direct3DWrapperPosition]), StringUtils.parseIdentifier(vulkanDriverOptions[vulkanDriverPosition]), direct3DWrapperConfigAnchor) },
                                                modifier = Modifier.weight(1f),
                                            )
                                            DriverSelectionCell(
                                                label = "DirectX 12",
                                                options = directX12WrapperOptions,
                                                selectedIndex = directX12WrapperPosition,
                                                onSelected = { directX12WrapperPosition = it },
                                                onOpenConfig = { DXWrapperPicker.showDXWrapperConfigDialog(StringUtils.parseIdentifier(directX12WrapperOptions[directX12WrapperPosition]), StringUtils.parseIdentifier(vulkanDriverOptions[vulkanDriverPosition]), directX12WrapperConfigAnchor) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }

                                        FieldLabel(context.getString(R.string.audio_driver))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DropdownSelector(
                                                options = audioDriverOptions,
                                                selectedIndex = audioDriverPosition,
                                                onSelected = { audioDriverPosition = it },
                                                modifier = Modifier.weight(1f),
                                            )
                                            WinlatorActionIconButton(
                                                icon = Icons.Filled.Settings,
                                                contentDescription = null,
                                                onClick = { AudioDriverConfigDialog(audioDriverConfigAnchor).show() },
                                            )
                                        }
                                    }

                                    WinlatorCard {
                                        WinlatorGroupTitle(context.getString(R.string.performance))
                                        DropdownField(
                                            label = context.getString(R.string.fps_limit),
                                            options = fpsLimitOptions,
                                            selectedIndex = fpsLimitPosition,
                                            onSelected = { fpsLimitPosition = it },
                                        )

                                        val frameGenRowInteractionSource = remember { MutableInteractionSource() }
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                                .winlatorFocusRing(frameGenRowInteractionSource, RoundedCornerShape(8.dp))
                                                .clickable(interactionSource = frameGenRowInteractionSource, indication = null) { frameGenerationEnabled = !frameGenerationEnabled }
                                                .controllerConfirm { frameGenerationEnabled = !frameGenerationEnabled }
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                context.getString(R.string.frame_generation),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            WinlatorSwitch(checked = frameGenerationEnabled, onCheckedChange = { frameGenerationEnabled = it })
                                        }

                                        DropdownField(
                                            label = context.getString(R.string.frame_generation_multiplier),
                                            options = frameGenMultiplierOptions.map { "${it}x" },
                                            selectedIndex = frameGenerationMultiplierPosition,
                                            onSelected = { frameGenerationMultiplierPosition = it },
                                            enabled = frameGenerationEnabled,
                                        )

                                        DropdownField(
                                            label = context.getString(R.string.frame_generation_flow_scale),
                                            options = frameGenFlowScaleOptions.map {
                                                when {
                                                    it <= 25 -> context.getString(R.string.frame_generation_flow_low)
                                                    it <= 50 -> context.getString(R.string.frame_generation_flow_medium)
                                                    it <= 75 -> context.getString(R.string.frame_generation_flow_high)
                                                    else -> context.getString(R.string.frame_generation_flow_ultra)
                                                }
                                            },
                                            selectedIndex = frameGenerationFlowScalePosition,
                                            onSelected = { frameGenerationFlowScalePosition = it },
                                            enabled = frameGenerationEnabled,
                                        )
                                    }
                                }
                                1 -> WinComponentsTab(winComponents, winComponentOptions, shortcut.container, fragment.requireActivity())
                                2 -> EnvVarsTab(envVarsState)
                                3 -> {
                                    WinlatorCard {
                                        WinlatorGroupTitle(context.getString(R.string.input_controls))
                                        DropdownField(
                                            label = context.getString(R.string.profile),
                                            options = controlsProfileOptions,
                                            selectedIndex = controlsProfilePosition,
                                            onSelected = {
                                                controlsProfilePosition = it
                                                val profile = if (it > 0) controlsProfiles[it - 1] else null
                                                moveCursorToTouchpoint = profile?.isMoveCursorToTouchpoint ?: MmkvPreferences.getDefault().getBoolean("move_cursor_to_touchpoint", false)
                                                simTouchScreen = profile?.isSimTouchScreen ?: false
                                                disableMouseInput = profile?.isDisableMouseInput ?: false
                                                hideMouseCursor = profile?.isHideMouseCursor ?: false
                                            },
                                        )
                                        DropdownField(
                                            label = context.getString(R.string.directinput_mapper_type),
                                            options = dinputMapperTypeOptions,
                                            selectedIndex = dinputMapperTypePosition,
                                            onSelected = { dinputMapperTypePosition = it },
                                        )
                                        WinlatorCheckBoxRow(
                                            text = context.getString(R.string.move_cursor_to_touchpoint),
                                            checked = moveCursorToTouchpoint,
                                            onCheckedChange = { moveCursorToTouchpoint = it },
                                            rowClickable = true,
                                        )
                                        WinlatorCheckBoxRow(
                                            text = context.getString(R.string.simulate_touch_screen),
                                            checked = simTouchScreen,
                                            onCheckedChange = { simTouchScreen = it },
                                            rowClickable = true,
                                        )
                                        WinlatorCheckBoxRow(
                                            text = context.getString(R.string.disable_mouse_input),
                                            checked = disableMouseInput,
                                            onCheckedChange = { disableMouseInput = it },
                                            rowClickable = true,
                                        )
                                        WinlatorCheckBoxRow(
                                            text = context.getString(R.string.hide_mouse_cursor),
                                            checked = hideMouseCursor,
                                            onCheckedChange = { hideMouseCursor = it },
                                            rowClickable = true,
                                        )
                                    }
                                }
                                4 -> {
                                    WinlatorCard {
                                        WinlatorGroupTitle(context.getString(R.string.box64))
                                        DropdownField(
                                            label = context.getString(R.string.box64_preset),
                                            options = box64Presets.map { it.name },
                                            selectedIndex = box64PresetPosition,
                                            onSelected = { box64PresetPosition = it },
                                        )
                                    }

                                    WinlatorCard {
                                        WinlatorGroupTitle(context.getString(R.string.system))
                                        FieldLabel(context.getString(R.string.exec_arguments))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            WinlatorTextField(
                                                value = execArgs,
                                                onValueChange = { execArgs = it },
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box {
                                                var extraArgsMenuExpanded by remember { mutableStateOf(false) }
                                                WinlatorActionIconButton(
                                                    iconRes = R.drawable.icon_menu,
                                                    onClick = { extraArgsMenuExpanded = true },
                                                )
                                                DropdownMenu(expanded = extraArgsMenuExpanded, onDismissRequest = { extraArgsMenuExpanded = false }) {
                                                    extraArgsMenuOptions.forEach { value ->
                                                        DropdownMenuItem(
                                                            text = { Text(value) },
                                                            onClick = {
                                                                if (!execArgs.contains(value)) {
                                                                    execArgs = if (execArgs.isNotEmpty()) "$execArgs $value" else value
                                                                }
                                                                extraArgsMenuExpanded = false
                                                            },
                                                            modifier = Modifier.controllerConfirm {
                                                                if (!execArgs.contains(value)) {
                                                                    execArgs = if (execArgs.isNotEmpty()) "$execArgs $value" else value
                                                                }
                                                                extraArgsMenuExpanded = false
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        WinlatorCheckBoxRow(
                                            text = context.getString(R.string.force_fullscreen),
                                            checked = forceFullscreen,
                                            onCheckedChange = { forceFullscreen = it },
                                            rowClickable = true,
                                        )
                                    }
                                }
                            }

                        }
                    }
                }

                if (compact) {
                    Column(Modifier.weight(1f).fillMaxWidth()) {
                        HorizontalSectionMenu(
                            labels = sections.map { it.first },
                            selectedIndex = selectedSection,
                            onSelected = {
                                selectedSection = it
                                scope.launch {
                                    withFrameNanos { }
                                    focusManager.moveFocus(FocusDirection.Down)
                                }
                            },
                        )
                        sectionContent(Modifier.weight(1f).fillMaxWidth())
                    }
                } else {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        Sidebar(
                            sections = sections,
                            selectedIndex = selectedSection,
                            onSelected = {
                                selectedSection = it
                                scope.launch {
                                    withFrameNanos { }
                                    focusManager.moveFocus(FocusDirection.Right)
                                }
                            },
                            modifier = Modifier.width(220.dp).fillMaxHeight(),
                        )
                        Box(
                            Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        sectionContent(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }

    private fun renameShortcut(newName: String) {
        val cleanedName = StringUtils.clearReservedChars(newName)
        val parent = shortcut.file.parentFile ?: return
        var newFile = File(parent, cleanedName + ".desktop")
        if (!newFile.isFile) shortcut.file.renameTo(newFile)

        val linkFile = File(parent, shortcut.name + ".lnk")
        if (linkFile.isFile) {
            newFile = File(parent, cleanedName + ".lnk")
            if (!newFile.isFile) linkFile.renameTo(newFile)
        }
        fragment.refreshContent()
    }

    private fun resolveScreenSizePosition(options: List<String>, value: String): Int {
        for (i in options.indices) {
            if (StringUtils.parseIdentifier(options[i]) == value) return i
        }
        return 0
    }

    private fun resolveScreenSizeCustom(options: List<String>, value: String): Pair<String, String> {
        for (i in options.indices) {
            if (StringUtils.parseIdentifier(options[i]) == value) return "" to ""
        }
        val parts = value.split("x")
        return (parts.getOrElse(0) { "" }) to (parts.getOrElse(1) { "" })
    }

    private fun resolveControlsProfilePosition(profiles: List<ControlsProfile>, selectedValue: String): Int {
        val selectedId = selectedValue.toIntOrNull() ?: 0
        for (i in profiles.indices) {
            if (profiles[i].id == selectedId) return i + 1
        }
        return 0
    }

    private fun loadNameMenuOptions(context: Context): List<String> {
        val options = ArrayList<String>()
        val linkInfo = MSLink.extractLinkInfo(shortcut.linkFile)
        if (linkInfo != null) {
            val peFile = File(WineUtils.dosToUnixPath(linkInfo.targetPath, shortcut.container))
            val fileVersionInfo = PEParser.getFileVersionInfo(peFile)

            if (fileVersionInfo != null) {
                if (fileVersionInfo.FileDescription.isNotEmpty()) options.add(fileVersionInfo.FileDescription)
                if (fileVersionInfo.ProductName.isNotEmpty() &&
                    fileVersionInfo.ProductName != fileVersionInfo.FileDescription) options.add(fileVersionInfo.ProductName)
                if (fileVersionInfo.OriginalFilename.isNotEmpty()) {
                    val origName = FileUtils.getBasename(fileVersionInfo.OriginalFilename)
                    if (origName.isNotEmpty() && origName != fileVersionInfo.FileDescription) options.add(origName)
                }
            }

            val exeBasename = FileUtils.getBasename(peFile.name)
            if (exeBasename.isNotEmpty() && options.none { it.equals(exeBasename, ignoreCase = true) }) {
                options.add(exeBasename)
            }
        }
        return options
    }
}

@Composable
internal fun DriverSelectionCell(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    onOpenConfig: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        FieldLabel(label)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DropdownSelector(
                options = options,
                selectedIndex = selectedIndex,
                onSelected = onSelected,
                modifier = Modifier.weight(1f),
            )
            WinlatorActionIconButton(
                icon = Icons.Filled.Settings,
                contentDescription = null,
                onClick = onOpenConfig,
            )
        }
    }
}