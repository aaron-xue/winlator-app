package com.winlator.core

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.preference.PreferenceManager
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.winlator.BaseActivity
import com.winlator.R
import com.winlator.SettingsFragment
import com.winlator.box64.Box64Preset
import com.winlator.box64.Box64PresetManager
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.container.DXWrapperPicker
import com.winlator.container.DXWrappers
import com.winlator.container.GraphicsDriverPicker
import com.winlator.container.GraphicsDrivers
import com.winlator.contentdialog.AddEnvVarDialog
import com.winlator.contentdialog.AudioDriverConfigDialog
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.ComposeConfirmDialog
import com.winlator.contentdialog.VortekConfigDialog
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.GamepadKeyHint
import com.winlator.ui.WinlatorActionButton
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorColorPicker
import com.winlator.ui.WinlatorDimens
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorFieldLabel
import com.winlator.ui.WinlatorFilledButton
import com.winlator.ui.WinlatorMultiSelectDropdown
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.WinlatorOutlinedButton
import com.winlator.ui.WinlatorRadioRow
import com.winlator.ui.WinlatorSeekBar
import com.winlator.ui.WinlatorSwitch
import com.winlator.ui.WinlatorTextField
import com.winlator.ui.SettingsPaneFocusBridge
import com.winlator.ui.controllerConfirm
import com.winlator.ui.controllerRight
import com.winlator.ui.controllerY
import com.winlator.ui.requestFocusWhenReady
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.ui.winlatorFocusRing
import com.winlator.widget.EnvVarsView
import com.winlator.widget.FrameRating
import com.winlator.win32.MSLogFont
import com.winlator.win32.WinVersions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

class ContainerSettingsComposeDialog(
    private val activity: Activity,
    private val containerId: Int,
) {
    companion object {
        private const val DEFAULT_HUD_ELEMENTS_MASK = 0x2FF
    }

    private val manager = ContainerManager(activity)
    private val preloaderDialog = PreloaderDialog(activity)

    private var container: Container? = null
    private var dialog: Dialog? = null
    private var onDismissCallback: (() -> Unit)? = null

    private val isEditMode: Boolean get() = container != null

    private val hudElementOrder = listOf(1, 2, 3, 8, 4, 5, 6, 0, 7, 9)

    private fun hudElementLabel(index: Int): String =
        when (index) {
            0 -> activity.getString(R.string.hud_element_fps)
            1 -> activity.getString(R.string.hud_element_renderer)
            2 -> activity.getString(R.string.hud_element_gpu)
            3 -> activity.getString(R.string.hud_element_cpu)
            4 -> activity.getString(R.string.hud_element_ram)
            5 -> activity.getString(R.string.hud_element_battery)
            6 -> activity.getString(R.string.hud_element_temp)
            7 -> activity.getString(R.string.hud_element_graph)
            8 -> activity.getString(R.string.hud_element_cpu_temp)
            9 -> activity.getString(R.string.hud_element_time)
            else -> ""
        }

    @Composable
    private fun HudElementChip(
        label: String,
        checked: Boolean,
        onClick: () -> Unit,
    ) {
        val shape = RoundedCornerShape(12.dp)
        val interactionSource = remember { MutableInteractionSource() }
        Row(
            modifier =
                Modifier
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        1.dp,
                        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape,
                    )
                    .winlatorFocusRing(interactionSource, shape)
                    .clickable(interactionSource = interactionSource, indication = null) { onClick() }
                    .controllerConfirm { onClick() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (checked) MaterialTheme.colorScheme.primary else Color(0x1A000000)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    fun show(onDismiss: (() -> Unit)? = null) {
        onDismissCallback = onDismiss
        if (dialog != null || activity.isFinishing || activity.isDestroyed) return

        container = if (containerId > 0) manager.getContainerById(containerId) else null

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

        // 窗口显示后再隐藏系统栏，避免状态栏/导航栏残留（不改窗口尺寸，防止跳变）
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

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun SettingsContent(onClose: () -> Unit) {
        val context = activity
        val view = LocalView.current
        val currentContainer = container

        val screenSizeOptions = context.resources.getStringArray(R.array.screen_size_entries).toList()
        val audioDriverOptions = context.resources.getStringArray(R.array.audio_driver_entries).toList()
        val startupSelectionOptions = context.resources.getStringArray(R.array.startup_selection_entries).toList()
        val desktopBackgroundTypeOptions = context.resources.getStringArray(R.array.desktop_background_type_entries).toList()
        val systemFontOptions = context.resources.getStringArray(R.array.system_font_entries).toList()
        val mouseWarpOptions = listOf(
            context.getString(R.string.disable),
            context.getString(R.string.enable),
            context.getString(R.string.force),
        )
        val winComponentOptions = context.resources.getStringArray(R.array.wincomponent_entries).toList()

        val wineInfos = WineInstaller.getInstalledWineInfos(context)
        val box64Presets = Box64PresetManager.getPresets(context)
        val winVersions = WinVersions.getWinVersions().toList()
        val driveLetters = (0 until Container.MAX_DRIVE_LETTERS.toInt()).map { ('D'.code + it).toChar().toString() + ":" }
        val containers = manager.containers

        val defaultWinVersionPosition = winVersions.indexOfFirst { it.version == WinVersions.DEFAULT_VERSION }.coerceAtLeast(0)

        // Name
        var name by remember {
            mutableStateOf(if (isEditMode) currentContainer?.name ?: "" else context.getString(R.string.container) + "-" + manager.nextContainerId)
        }

        // Screen size
        val screenSizeValue = if (isEditMode) currentContainer?.screenSize ?: Container.DEFAULT_SCREEN_SIZE else Container.DEFAULT_SCREEN_SIZE
        var screenSizePosition by remember { mutableStateOf(resolveScreenSizePosition(screenSizeOptions, screenSizeValue)) }
        val customScreenSize = remember { resolveScreenSizeCustom(screenSizeOptions, screenSizeValue) }
        var customWidth by remember { mutableStateOf(customScreenSize.first) }
        var customHeight by remember { mutableStateOf(customScreenSize.second) }

        // Wine version
        var wineVersionPosition by remember {
            mutableStateOf(
                if (isEditMode) wineInfos.indexOfFirst { it.toString() == WineInfo.fromIdentifier(context, currentContainer?.wineVersion ?: "").toString() }.coerceAtLeast(0)
                else 0
            )
        }

        // Graphics driver
        val oldGraphicsDriverConfig = if (isEditMode) currentContainer?.graphicsDriverConfig ?: "" else ""
        val selectedGraphicsDriver = if (isEditMode) currentContainer?.graphicsDriver ?: "" else GraphicsDrivers.getDefaultDriver(context)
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
        val oldDXWrapperConfig = if (isEditMode) currentContainer?.getDXWrapperConfig() ?: "" else ""
        val selectedDXWrapper = if (isEditMode) currentContainer?.getDXWrapper() ?: "" else Container.DEFAULT_DXWRAPPER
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
        val audioDriverIdentifier = if (isEditMode) currentContainer?.audioDriver ?: "" else Container.DEFAULT_AUDIO_DRIVER
        var audioDriverPosition by remember {
            mutableStateOf(audioDriverOptions.indexOfFirst { StringUtils.parseIdentifier(it) == audioDriverIdentifier }.coerceAtLeast(0))
        }
        val audioDriverConfigAnchor = remember {
            View(context).apply {
                tag = if (isEditMode) currentContainer?.audioDriverConfig ?: "" else ""
            }
        }

        // HUD
        var hudEnabled by remember {
            mutableStateOf(MmkvPreferences.getDefault().getBoolean("fps_monitor_enabled", false))
        }
        val hudPreferences = remember { PreferenceManager.getDefaultSharedPreferences(context) }
        var hudScale by remember {
            mutableStateOf(hudPreferences.getFloat(FrameRating.PREF_HUD_SCALE, 1.0f) * 100f)
        }
        var hudAlpha by remember {
            mutableStateOf(hudPreferences.getFloat(FrameRating.PREF_HUD_ALPHA, 1.0f) * 100f)
        }
        val hudElements = remember {
            val mask = hudPreferences.getInt(FrameRating.PREF_HUD_ELEMENTS, DEFAULT_HUD_ELEMENTS_MASK)
            mutableStateListOf<Boolean>().apply {
                for (i in 0..9) add((mask and (1 shl i)) != 0)
            }
        }

        // Frame generation
        val frameGenMultiplierOptions = listOf(2, 3, 4)
        val frameGenFlowScaleOptions = listOf(25, 50, 75, 100)
        var frameGenerationEnabled by remember {
            mutableStateOf(
                if (isEditMode) currentContainer?.getExtra("frameGeneration", Container.DEFAULT_FRAME_GENERATION) == "1"
                else Container.DEFAULT_FRAME_GENERATION == "1"
            )
        }
        var frameGenerationMultiplierPosition by remember {
            mutableStateOf(
                frameGenMultiplierOptions.indexOf(
                    (if (isEditMode) currentContainer?.getExtra("frameGenerationMultiplier", Container.DEFAULT_FRAME_GENERATION_MULTIPLIER)
                    else Container.DEFAULT_FRAME_GENERATION_MULTIPLIER)?.toIntOrNull() ?: 2
                ).coerceAtLeast(0)
            )
        }
        var frameGenerationFlowScalePosition by remember {
            mutableStateOf(
                frameGenFlowScaleOptions.indexOf(
                    (if (isEditMode) currentContainer?.getExtra("frameGenerationFlowScale", Container.DEFAULT_FRAME_GENERATION_FLOW_SCALE)
                    else Container.DEFAULT_FRAME_GENERATION_FLOW_SCALE)?.toIntOrNull() ?: 75
                ).coerceAtLeast(0)
            )
        }

        // FPS limit
        val fpsLimitValues = listOf("0", "24", "30", "60", "120")
        val fpsLimitOptions = context.resources.getStringArray(R.array.max_framerate_entries).toList()
        var fpsLimitPosition by remember {
            mutableStateOf(
                fpsLimitValues.indexOf((if (isEditMode) currentContainer?.getExtra("fpsLimit", Container.DEFAULT_FPS_LIMIT) else Container.DEFAULT_FPS_LIMIT)).coerceAtLeast(0)
            )
        }

        // Startup selection
        var startupSelectionPosition by remember {
            mutableStateOf(
                if (isEditMode) {
                    val old = currentContainer?.startupSelection ?: -1
                    if (old.toInt() != -1) old.toInt() else Container.STARTUP_SELECTION_ESSENTIAL.toInt()
                } else Container.STARTUP_SELECTION_ESSENTIAL.toInt()
            )
        }

        // Box64 preset
        val defaultBox64Preset = if (isEditMode) currentContainer?.box64Preset ?: Box64Preset.DEFAULT else context.preferencesBox64Preset()
        var box64PresetPosition by remember {
            mutableStateOf(box64Presets.indexOfFirst { it.id == defaultBox64Preset }.coerceAtLeast(0))
        }

        // CPU lists
        val numProcessors = Runtime.getRuntime().availableProcessors()
        val cpuSelection = remember {
            val src = if (isEditMode) currentContainer?.getCPUList(true) ?: Container.getFallbackCPUList() else Container.getFallbackCPUList()
            mutableStateListOf<Boolean>().apply { addAll(parseCpuList(src, numProcessors)) }
        }
        val cpuSelectionWoW64 = remember {
            val src = if (isEditMode) currentContainer?.getCPUListWoW64(true) ?: Container.getFallbackCPUList() else Container.getFallbackCPUList()
            mutableStateListOf<Boolean>().apply { addAll(parseCpuList(src, numProcessors)) }
        }

        // Desktop theme
        val desktopTheme = WineThemeManager.ThemeInfo(
            if (isEditMode) currentContainer?.desktopTheme ?: WineThemeManager.DEFAULT_DESKTOP_THEME else WineThemeManager.DEFAULT_DESKTOP_THEME
        )
        var desktopThemeLight by remember { mutableStateOf(desktopTheme.theme == WineThemeManager.Theme.LIGHT) }
        var desktopBackgroundTypePosition by remember { mutableStateOf(desktopTheme.backgroundType.ordinal) }
        var desktopBackgroundColor by remember { mutableStateOf(desktopTheme.backgroundColor) }
        var desktopWallpaperId by remember { mutableStateOf(desktopTheme.wallpaperId) }

        // Wine configuration registry values
        val wineConfig = remember {
            val containerDir = if (isEditMode) currentContainer?.rootDir else null
            val userRegFile = File(containerDir, ".wine/user.reg")
            var fontPosition = systemFontOptions.indexOf("Noto Sans SC").coerceAtLeast(0)
            var dpi = 96
            var mouseWarpPosition = 0
            WineRegistryEditor(userRegFile).use { registryEditor ->
                if (isEditMode) {
                    val msLogFont = MSLogFont().fromByteArray(registryEditor.getHexValues("Control Panel\\Desktop\\WindowMetrics", "CaptionFont"))
                    fontPosition = systemFontOptions.indexOfFirst { it == msLogFont.faceName }.takeIf { it >= 0 } ?: systemFontOptions.indexOf("Noto Sans SC").coerceAtLeast(0)
                }
                dpi = registryEditor.getDwordValue("Control Panel\\Desktop", "LogPixels", 96) ?: 96
                mouseWarpPosition = mouseWarpOptions.indexOfFirst { it == registryEditor.getStringValue("Software\\Wine\\DirectInput", "MouseWarpOverride", "disable") }.coerceAtLeast(0)
            }
            WineConfig(fontPosition, dpi, mouseWarpPosition)
        }
        var systemFontPosition by remember { mutableStateOf(wineConfig.fontPosition) }
        var dpi by remember { mutableStateOf(wineConfig.dpi.toFloat()) }
        var mouseWarpOverridePosition by remember { mutableStateOf(wineConfig.mouseWarpPosition) }

        // Windows version (advanced section)
        var selectedSection by remember { mutableStateOf(0) }
        val scope = rememberCoroutineScope()
        val firstContentFocus = remember { FocusRequester() }
        var winVersionPosition by remember { mutableStateOf(defaultWinVersionPosition) }
        var winVersionOldPosition by remember { mutableStateOf(-1) }

        LaunchedEffect(selectedSection) {
            if (selectedSection == 5 && winVersionOldPosition == -1) {
                val loaded = withContext(Dispatchers.IO) { loadWinVersionPosition(currentContainer, winVersions, defaultWinVersionPosition) }
                winVersionPosition = loaded
                winVersionOldPosition = loaded
            }
        }

        // Win components
        val winComponents = remember {
            mutableStateListOf<WinComponentState>().apply {
                val src = if (isEditMode) currentContainer?.winComponents ?: Container.DEFAULT_WINCOMPONENTS else Container.DEFAULT_WINCOMPONENTS
                for (entry in KeyValueSet(src)) {
                    val componentName = entry[0]
                    val label = StringUtils.getString(context, componentName) ?: componentName
                    add(WinComponentState(componentName, label, entry[1].toIntOrNull() ?: 0))
                }
            }
        }

        // Env vars
        val envVarsState = remember {
            EnvVarsState(EnvVars(if (isEditMode) currentContainer?.envVars ?: Container.DEFAULT_ENV_VARS else Container.DEFAULT_ENV_VARS))
        }

        // Drives
        val drives = remember {
            mutableStateListOf<DriveState>().apply {
                val src = if (isEditMode) currentContainer?.drives ?: Container.DEFAULT_DRIVES else Container.DEFAULT_DRIVES
                for (drive in Container.drivesIterator(src)) {
                    add(DriveState(drive.letter + ":", drive.path))
                }
            }
        }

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

        fun getDrives(): String {
            var result = ""
            for (drive in drives) {
                val path = drive.path.replace(":", "").trim()
                if (path.isNotEmpty()) result += drive.letter + path
            }
            return result
        }

        fun getDesktopTheme(): String {
            val type = WineThemeManager.BackgroundType.values()[desktopBackgroundTypePosition]
            val theme = if (desktopThemeLight) WineThemeManager.Theme.LIGHT else WineThemeManager.Theme.DARK
            var result = theme.toString() + "," + type + "," + String.format(Locale.ENGLISH, "#%06X", desktopBackgroundColor and 0xFFFFFF)
            if (type == WineThemeManager.BackgroundType.IMAGE) {
                val selectedSource = desktopWallpaperId
                val wallpaperId = if (selectedSource != WineThemeManager.DEFAULT_WALLPAPER_ID && selectedSource.startsWith("wallpaper-")) selectedSource else "0"
                val userWallpaperFile = WineThemeManager.getUserWallpaperFile(context)
                result += "," + (if (userWallpaperFile.isFile && selectedSource == "user-wallpaper") userWallpaperFile.lastModified() else wallpaperId)
            }
            return result
        }

        fun saveWineRegistryKeys(target: Container) {
            val userRegFile = File(target.rootDir, ".wine/user.reg")
            WineRegistryEditor(userRegFile).use { registryEditor ->
                WineUtils.setSystemFont(registryEditor, systemFontOptions[systemFontPosition])
                registryEditor.setDwordValue("Control Panel\\Desktop", "LogPixels", dpi.toInt())
                val mouseWarpOverrideValues = arrayOf("disable", "enable", "force")
                registryEditor.setStringValue("Software\\Wine\\DirectInput", "MouseWarpOverride", mouseWarpOverrideValues[mouseWarpOverridePosition])
                registryEditor.setStringValue("Software\\Wine\\Direct3D", "shader_backend", "glsl")
                registryEditor.setStringValue("Software\\Wine\\Direct3D", "UseGLSL", "enabled")
            }

            if (winVersionOldPosition != -1 && winVersionOldPosition != winVersionPosition) {
                WineUtils.setWinVersion(target, winVersionPosition)
            }
        }

        fun onConfirm() {
            val enteredName = name
            val screenSize = getScreenSize()
            val envVars = envVarsState.toEnvVars().toString()
            val graphicsDriver = listOf(
                StringUtils.parseIdentifier(vulkanDriverOptions[vulkanDriverPosition]),
                StringUtils.parseIdentifier(openglDriverOptions[openglDriverPosition]),
            ).joinToString(",")
            val dxWrapper = StringUtils.parseIdentifier(direct3DWrapperOptions[direct3DWrapperPosition])
            val dxWrapperConfig = "${direct3DWrapperConfigAnchor.tag}|${directX12WrapperConfigAnchor.tag}"
            val graphicsDriverConfig = "${vulkanDriverConfigAnchor.tag}|${openglDriverConfigAnchor.tag}"
            val audioDriverConfig = audioDriverConfigAnchor.tag.toString()
            val audioDriver = StringUtils.parseIdentifier(audioDriverOptions[audioDriverPosition])
            val winComponentsStr = getWinComponents()
            val drivesStr = getDrives()
            var hudElementsMask = 0
            for (i in 0..9) if (hudElements[i]) hudElementsMask = hudElementsMask or (1 shl i)
            val cpuList = cpuSelection.indices.filter { cpuSelection[it] }.joinToString(",")
            val cpuListWoW64 = cpuSelectionWoW64.indices.filter { cpuSelectionWoW64[it] }.joinToString(",")
            val startupSelection = startupSelectionPosition.toByte()
            val box64Preset = box64Presets[box64PresetPosition].id
            val desktopThemeStr = getDesktopTheme()
            val frameGeneration = if (frameGenerationEnabled) "1" else "0"
            val frameGenerationMultiplier = frameGenMultiplierOptions[frameGenerationMultiplierPosition].toString()
            val frameGenerationFlowScale = frameGenFlowScaleOptions[frameGenerationFlowScalePosition].toString()
            val fpsLimit = fpsLimitValues[fpsLimitPosition]

            hudPreferences.edit()
                .putFloat(FrameRating.PREF_HUD_SCALE, hudScale / 100f)
                .putFloat(FrameRating.PREF_HUD_ALPHA, hudAlpha / 100f)
                .putInt(FrameRating.PREF_HUD_ELEMENTS, hudElementsMask)
                .apply()
            MmkvPreferences.getDefault().edit().putBoolean("fps_monitor_enabled", hudEnabled).apply()

            if (isEditMode) {
                val c = currentContainer ?: return
                c.name = enteredName
                c.screenSize = screenSize
                c.envVars = envVars
                c.setCPUList(cpuList)
                c.setCPUListWoW64(cpuListWoW64)
                c.graphicsDriver = graphicsDriver
                c.setDXWrapper(dxWrapper)
                c.setDXWrapperConfig(dxWrapperConfig)
                c.graphicsDriverConfig = graphicsDriverConfig
                c.audioDriver = audioDriver
                c.audioDriverConfig = audioDriverConfig
                c.winComponents = winComponentsStr
                c.drives = drivesStr
                c.startupSelection = startupSelection
                c.box64Preset = box64Preset
                c.desktopTheme = desktopThemeStr
                c.putExtra("frameGeneration", frameGeneration)
                c.putExtra("frameGenerationMultiplier", frameGenerationMultiplier)
                c.putExtra("frameGenerationFlowScale", frameGenerationFlowScale)
                c.putExtra("fpsLimit", fpsLimit)
                c.saveData()

                saveWineRegistryKeys(c)

                val requireRestart = graphicsDriver == GraphicsDrivers.VORTEK && VortekConfigDialog.isRequireRestart(oldGraphicsDriverConfig, graphicsDriverConfig)
                if (requireRestart) ComposeConfirmDialog.show(context, R.string.the_settings_have_been_changed_do_you_want_to_restart_the_app) { AppUtils.restartApplication(context) }

                onClose()
            } else {
                val data = JSONObject()
                data.put("name", enteredName)
                data.put("screenSize", screenSize)
                data.put("envVars", envVars)
                data.put("cpuList", cpuList)
                data.put("cpuListWoW64", cpuListWoW64)
                data.put("graphicsDriver", graphicsDriver)
                data.put("dxwrapper", dxWrapper)
                data.put("dxwrapperConfig", dxWrapperConfig)
                data.put("graphicsDriverConfig", graphicsDriverConfig)
                data.put("audioDriver", audioDriver)
                data.put("audioDriverConfig", audioDriverConfig)
                data.put("wincomponents", winComponentsStr)
                data.put("drives", drivesStr)
                data.put("startupSelection", startupSelection)
                data.put("box64Preset", box64Preset)
                data.put("desktopTheme", desktopThemeStr)

                val extraData = JSONObject()
                extraData.put("frameGeneration", frameGeneration)
                extraData.put("frameGenerationMultiplier", frameGenerationMultiplier)
                extraData.put("frameGenerationFlowScale", frameGenerationFlowScale)
                extraData.put("fpsLimit", fpsLimit)
                data.put("extraData", extraData)

                if (wineInfos.size > 1) {
                    data.put("wineVersion", wineInfos[wineVersionPosition].identifier())
                }

                preloaderDialog.show(R.string.creating_container)
                manager.createContainerAsync(data) { created ->
                    if (created != null) {
                        container = created
                        saveWineRegistryKeys(created)
                    }
                    preloaderDialog.close()
                    onClose()
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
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
                        context.getString(if (isEditMode) R.string.edit_container else R.string.new_container),
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        GamepadKeyHint("Y")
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
                    context.getString(R.string.wine_configuration) to Icons.Outlined.Science,
                    context.getString(R.string.win_components) to Icons.Outlined.Extension,
                    context.getString(R.string.environment_variables) to Icons.Outlined.Code,
                    context.getString(R.string.drives) to Icons.Outlined.Storage,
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
                                        WinlatorTextField(
                                            value = name,
                                            onValueChange = { name = it },
                                            modifier = Modifier.fillMaxWidth().focusRequester(firstContentFocus),
                                        )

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

                                        if (wineInfos.size > 1) {
                                            DropdownField(
                                                label = context.getString(R.string.wine_version),
                                                options = wineInfos.map { it.toString() },
                                                selectedIndex = wineVersionPosition,
                                                onSelected = { wineVersionPosition = it },
                                                enabled = !isEditMode,
                                            )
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
                                        WinlatorGroupTitle(context.getString(R.string.hud))
                                        val hudRowInteractionSource = remember { MutableInteractionSource() }
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                                .winlatorFocusRing(hudRowInteractionSource, RoundedCornerShape(8.dp))
                                                .clickable(interactionSource = hudRowInteractionSource, indication = null) { hudEnabled = !hudEnabled }
                                                .controllerConfirm { hudEnabled = !hudEnabled }
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                context.getString(R.string.hud_enable),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            WinlatorSwitch(checked = hudEnabled, onCheckedChange = { hudEnabled = it })
                                        }

                                        if (hudEnabled) {
                                            FieldLabel(context.getString(R.string.hud_scale))
                                            WinlatorSeekBar(
                                                value = hudScale,
                                                onValueChange = { hudScale = it },
                                                valueRange = 50f..200f,
                                                step = 10f,
                                                suffix = "%",
                                            )

                                            FieldLabel(context.getString(R.string.hud_opacity))
                                            WinlatorSeekBar(
                                                value = hudAlpha,
                                                onValueChange = { hudAlpha = it },
                                                valueRange = 20f..100f,
                                                step = 5f,
                                                suffix = "%",
                                            )

                                            FieldLabel(context.getString(R.string.hud_elements))
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                hudElementOrder.forEach { index ->
                                                    HudElementChip(
                                                        label = hudElementLabel(index),
                                                        checked = hudElements[index],
                                                        onClick = { hudElements[index] = !hudElements[index] },
                                                    )
                                                }
                                            }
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
                                1 -> WineConfigurationTab(
                                    light = desktopThemeLight,
                                    onLightChange = { desktopThemeLight = it },
                                    backgroundTypeOptions = desktopBackgroundTypeOptions,
                                    backgroundTypePosition = desktopBackgroundTypePosition,
                                    onBackgroundTypeChange = { desktopBackgroundTypePosition = it },
                                    backgroundColor = desktopBackgroundColor,
                                    onBackgroundColorChange = { desktopBackgroundColor = it },
                                    wallpaperId = desktopWallpaperId,
                                    onWallpaperIdChange = { desktopWallpaperId = it },
                                    systemFontOptions = systemFontOptions,
                                    systemFontPosition = systemFontPosition,
                                    onSystemFontChange = { systemFontPosition = it },
                                    dpi = dpi,
                                    onDpiChange = { dpi = it },
                                    mouseWarpOptions = mouseWarpOptions,
                                    mouseWarpOverridePosition = mouseWarpOverridePosition,
                                    onMouseWarpOverrideChange = { mouseWarpOverridePosition = it },
                                )
                                2 -> WinComponentsTab(winComponents, winComponentOptions, currentContainer, context)
                                3 -> EnvVarsTab(envVarsState)
                                4 -> DrivesTab(
                                    drives = drives,
                                    driveLetters = driveLetters,
                                    containers = containers,
                                    activity = context,
                                    onAddDrive = {
                                        if (drives.size < Container.MAX_DRIVE_LETTERS.toInt()) {
                                            drives.add(DriveState(driveLetters[drives.size], ""))
                                        }
                                    },
                                    onRemoveDrive = { drives.remove(it) },
                                )
                                5 -> AdvancedTab(
                                    box64Presets = box64Presets.map { it.name },
                                    box64PresetPosition = box64PresetPosition,
                                    onBox64PresetChange = { box64PresetPosition = it },
                                    startupSelectionOptions = startupSelectionOptions,
                                    startupSelectionPosition = startupSelectionPosition,
                                    onStartupSelectionChange = { startupSelectionPosition = it },
                                    winVersions = winVersions.map { it.toString() },
                                    winVersionPosition = winVersionPosition,
                                    onWinVersionChange = { winVersionPosition = it },
                                    winVersionEnabled = if (isEditMode) winVersionOldPosition != -1 else true,
                                    cpuSelection = cpuSelection,
                                    onCpuToggle = { cpuSelection[it] = !cpuSelection[it] },
                                    cpuSelectionWoW64 = cpuSelectionWoW64,
                                    onCpuToggleWoW64 = { cpuSelectionWoW64[it] = !cpuSelectionWoW64[it] },
                                )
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

    private fun loadWinVersionPosition(target: Container?, winVersions: List<WinVersions.WinVersion>, defaultPosition: Int): Int {
        if (target == null) return defaultPosition
        val systemRegFile = File(target.rootDir, ".wine/system.reg")
        if (!systemRegFile.isFile) return defaultPosition

        var position = defaultPosition
        WineRegistryEditor(systemRegFile).use { registryEditor ->
            var productName = registryEditor.getStringValue("Software\\Microsoft\\Windows NT\\CurrentVersion", "ProductName", "")
            productName = productName.replace(Regex("(Microsoft )|( Pro)"), "")
            for (i in winVersions.indices) {
                if (winVersions[i].description == productName) {
                    position = i
                    break
                }
            }
        }
        return position
    }

    private fun Context.preferencesBox64Preset(): String =
        MmkvPreferences.getDefault().getString("box64_preset", Box64Preset.DEFAULT) ?: Box64Preset.DEFAULT
}

private data class WineConfig(val fontPosition: Int, val dpi: Int, val mouseWarpPosition: Int)

internal class WinComponentState(val name: String, val label: String, initialValue: Int) {
    var value by mutableStateOf(initialValue)
}

private val GITHUB_RELEASE_MIRRORS = listOf(
    "https://mirror.ghproxy.com/",
    "https://ghfast.top/",
)

private fun githubReleaseUrls(asset: String): List<String> {
    val direct = "https://github.com/aaron-xue/winlator/releases/download/wine_addons/$asset"
    return GITHUB_RELEASE_MIRRORS.map { it + direct } + direct
}

private data class RuntimeEnvComponent(
    val id: String,
    val title: String,
    val urls: List<String>,
)

private class RuntimeEnvComponentState(
    val id: String,
    val title: String,
    val urls: List<String>,
    initialInstalled: Boolean,
) {
    var installed by mutableStateOf(initialInstalled)
    var installing by mutableStateOf(false)
}

private fun installRuntimeComponentOnline(
    state: RuntimeEnvComponentState,
    container: Container?,
    activity: Activity,
    scope: CoroutineScope,
    context: Context,
) {
    val targetContainer = container ?: return
    val cacheDir = File(activity.cacheDir, "wn-runtime-install")
    cacheDir.mkdirs()
    val archive = File(cacheDir, state.id + ".tzst")

    state.installing = true
    HttpUtils.download(activity, state.urls, archive) { success ->
        if (!success) {
            state.installing = false
            showRuntimeError(context, context.getString(R.string.unable_to_download_file))
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val extractDir = File(cacheDir, state.id)
                        extractDir.deleteRecursively()
                        extractDir.mkdirs()

                        ArchiveExtractor.extract(archive, extractDir, {}) { true }
                        executeRuntimeManifest(activity, targetContainer, state, extractDir)
                    }
                    state.installed = true
                } catch (e: Exception) {
                    showRuntimeError(context, e.message)
                } finally {
                    state.installing = false
                }
            }
        }
    }
}

private fun installRuntimeComponentLocal(
    state: RuntimeEnvComponentState,
    container: Container?,
    activity: Activity,
    scope: CoroutineScope,
    context: Context,
) {
    val targetContainer = container ?: return
    DirectoryPickerDialog.showFile(
        activity = activity,
        allowedExtensions = setOf("wcp", "xz", "txz", "tzst"),
        onSelected = { path ->
            scope.launch {
                state.installing = true
                try {
                    withContext(Dispatchers.IO) {
                        val cacheDir = File(activity.cacheDir, "wn-runtime-install")
                        cacheDir.mkdirs()
                        val extractDir = File(cacheDir, state.id)
                        extractDir.deleteRecursively()
                        extractDir.mkdirs()

                        ArchiveExtractor.extract(File(path), extractDir, {}) { true }
                        executeRuntimeManifest(activity, targetContainer, state, extractDir)
                    }
                    state.installed = true
                } catch (e: Exception) {
                    showRuntimeError(context, e.message)
                } finally {
                    state.installing = false
                }
            }
        },
    )
}

private fun executeRuntimeManifest(
    activity: Activity,
    container: Container,
    state: RuntimeEnvComponentState,
    extractDir: File,
) {
    val ymlFile = extractDir.walkTopDown().firstOrNull {
        it.isFile && it.extension.equals("yml", ignoreCase = true)
    } ?: throw RuntimeException(activity.getString(R.string.unable_to_install_component))

    RuntimeComponentInstaller(activity, container, state.id, ymlFile.readText(), extractDir).run()
}

private fun isRuntimeComponentInstalled(container: Container?, id: String): Boolean {
    return container != null && File(container.rootDir, RuntimeComponentInstaller.INSTALLED_DIR + "/" + id).isFile
}

private fun showRuntimeError(context: Context, message: String?) {
    val dialog = ContentDialog(context)
    dialog.setMessage(message ?: context.getString(R.string.unable_to_install_component), R.drawable.content_dialog_type_alert)
    dialog.findViewById<View>(R.id.BTCancel).setVisibility(View.GONE)
    dialog.show()
}

private class DriveState(initialLetter: String, initialPath: String) {
    var letter by mutableStateOf(initialLetter)
    var path by mutableStateOf(initialPath)
}

@Composable
internal fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    WinlatorFieldLabel(text, modifier)
}

@Composable
internal fun DropdownField(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FieldLabel(label)
    DropdownSelector(options, selectedIndex, onSelected, modifier, enabled)
}

@Composable
internal fun DropdownSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    WinlatorDropdown(
        items = options,
        selectedIndex = selectedIndex,
        onSelect = onSelected,
        modifier = modifier,
        enabled = enabled,
    )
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
        WinlatorFieldLabel(label)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WinlatorDropdown(
                items = options,
                selectedIndex = selectedIndex,
                onSelect = onSelected,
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

@Composable
internal fun AndroidViewWrap(view: View) {
    AndroidView(
        factory = { view },
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(),
    )
}

@Composable
private fun WineConfigurationTab(
    light: Boolean,
    onLightChange: (Boolean) -> Unit,
    backgroundTypeOptions: List<String>,
    backgroundTypePosition: Int,
    onBackgroundTypeChange: (Int) -> Unit,
    backgroundColor: Int,
    onBackgroundColorChange: (Int) -> Unit,
    wallpaperId: String,
    onWallpaperIdChange: (String) -> Unit,
    systemFontOptions: List<String>,
    systemFontPosition: Int,
    onSystemFontChange: (Int) -> Unit,
    dpi: Float,
    onDpiChange: (Float) -> Unit,
    mouseWarpOptions: List<String>,
    mouseWarpOverridePosition: Int,
    onMouseWarpOverrideChange: (Int) -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.desktop))
            FieldLabel(context.getString(R.string.theme))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WinlatorRadioRow(
                    text = context.getString(R.string.light),
                    selected = light,
                    onClick = { onLightChange(true) },
                )
                Spacer(Modifier.width(16.dp))
                WinlatorRadioRow(
                    text = context.getString(R.string.dark),
                    selected = !light,
                    onClick = { onLightChange(false) },
                )
            }

            FieldLabel(context.getString(R.string.background))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DropdownSelector(
                    options = backgroundTypeOptions,
                    selectedIndex = backgroundTypePosition,
                    onSelected = onBackgroundTypeChange,
                    modifier = Modifier.weight(1f),
                )
                if (backgroundTypePosition == WineThemeManager.BackgroundType.COLOR.ordinal) {
                    WinlatorColorPicker(
                        color = backgroundColor,
                        onColorChange = onBackgroundColorChange,
                        modifier = Modifier.width(96.dp),
                    )
                } else if (backgroundTypePosition == WineThemeManager.BackgroundType.IMAGE.ordinal) {
                    WallpaperPicker(
                        selectedSource = wallpaperId,
                        onSourceChange = onWallpaperIdChange,
                        modifier = Modifier.width(96.dp),
                    )
                }
            }

            DropdownField(
                label = context.getString(R.string.system_font),
                options = systemFontOptions,
                selectedIndex = systemFontPosition,
                onSelected = onSystemFontChange,
            )

            FieldLabel(context.getString(R.string.dpi_font_size))
            WinlatorSeekBar(
                value = dpi,
                onValueChange = onDpiChange,
                valueRange = 96f..240f,
                step = 24f,
                suffix = " dpi",
            )
        }

        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.directinput))
            DropdownField(
                label = context.getString(R.string.mouse_warp_override),
                options = mouseWarpOptions,
                selectedIndex = mouseWarpOverridePosition,
                onSelected = onMouseWarpOverrideChange,
            )
        }
    }
}

private fun loadWallpaperBitmap(context: Context, source: String, userWallpaperFile: File): Bitmap? = when {
    source == "user-wallpaper" && userWallpaperFile.isFile -> BitmapFactory.decodeFile(userWallpaperFile.path)
    source.startsWith("wallpaper-") -> ImageUtils.getBitmapFromAsset(context, "wallpapers/$source/image.png")
    else -> null
}

@Composable
private fun WallpaperPicker(
    selectedSource: String,
    onSourceChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    val userWallpaperFile = remember { WineThemeManager.getUserWallpaperFile(context) }
    val previewBitmap = remember(selectedSource, userWallpaperFile.path) {
        loadWallpaperBitmap(context, selectedSource, userWallpaperFile)
    }

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .controllerConfirm { expanded = true }
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val imageBitmap = previewBitmap?.asImageBitmap()
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.icon_image_picker),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "\u25BE",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Column(Modifier.padding(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sources = buildList {
                        add("wallpaper-1")
                        add("wallpaper-2")
                        add("wallpaper-3")
                        if (userWallpaperFile.isFile) add("user-wallpaper")
                    }
                    sources.forEach { source ->
                        key(source) {
                            val itemBitmap = remember(source, userWallpaperFile.path) {
                                loadWallpaperBitmap(context, source, userWallpaperFile)
                            }
                            val selected = source == selectedSource
                            val itemShape = RoundedCornerShape(6.dp)
                            val itemInteraction = remember { MutableInteractionSource() }
                            val itemFocused = itemInteraction.collectIsFocusedAsState().value
                            val highlighted = itemFocused || selected
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(itemShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        if (highlighted) 2.dp else 1.dp,
                                        if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        itemShape,
                                    )
                                    .winlatorFocusRing(itemInteraction, itemShape)
                                    .clickable(interactionSource = itemInteraction, indication = null) {
                                        expanded = false
                                        onSourceChange(source)
                                    }
                                    .controllerConfirm {
                                        expanded = false
                                        onSourceChange(source)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val itemImageBitmap = itemBitmap?.asImageBitmap()
                                if (itemImageBitmap != null) {
                                    Image(
                                        bitmap = itemImageBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (source == "user-wallpaper") {
                                    val removeInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .winlatorFocusRing(removeInteraction, CircleShape)
                                            .clickable(interactionSource = removeInteraction, indication = null) {
                                                FileUtils.delete(userWallpaperFile)
                                                expanded = false
                                                onSourceChange(WineThemeManager.DEFAULT_WALLPAPER_ID)
                                            }
                                            .controllerConfirm {
                                                FileUtils.delete(userWallpaperFile)
                                                expanded = false
                                                onSourceChange(WineThemeManager.DEFAULT_WALLPAPER_ID)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    Modifier
                        .padding(vertical = 8.dp)
                        .fillMaxWidth()
                        .height(WinlatorDimens.DividerThickness)
                        .background(MaterialTheme.colorScheme.outline),
                )

                WinlatorActionButton(
                    text = context.getString(R.string.browse),
                    onClick = {
                        val baseActivity = context as? BaseActivity
                        if (baseActivity != null) {
                            DirectoryPickerDialog.showFile(
                                activity = baseActivity,
                                allowedExtensions = setOf("png", "jpg", "jpeg", "webp", "bmp"),
                                onSelected = { path ->
                                    val bitmap = ImageUtils.getBitmapFromFile(path, 1280)
                                    if (bitmap != null) {
                                        ImageUtils.save(bitmap, userWallpaperFile, Bitmap.CompressFormat.PNG, 100)
                                        onSourceChange("user-wallpaper")
                                    }
                                    expanded = false
                                },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun WinComponentsTab(
    components: List<WinComponentState>,
    options: List<String>,
    container: Container?,
    activity: Activity,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val directX = components.filter { it.name.startsWith("direct") || it.name.startsWith("x") }
    val general = components.filter { !(it.name.startsWith("direct") || it.name.startsWith("x")) }

    val runtimeComponents = remember {
        listOf(
            RuntimeEnvComponent("wine-mono", "wine-mono", githubReleaseUrls("wine-mono.tzst")),
            RuntimeEnvComponent("wine-gecko", "wine-gecko", githubReleaseUrls("wine-gecko.tzst")),
            RuntimeEnvComponent("PhysX", "PhysX", githubReleaseUrls("PhysX.tzst")),
            RuntimeEnvComponent("xnafx40-redist", "xnafx40-redist", githubReleaseUrls("xnafx40-redist.tzst")),
        )
    }
    val runtimeStates = remember(container) {
        runtimeComponents.map {
            RuntimeEnvComponentState(it.id, it.title, it.urls, isRuntimeComponentInstalled(container, it.id))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.directx))
            ComponentDropdownGrid(directX, options)
        }

        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.general))
            ComponentDropdownGrid(general, options)
        }

        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.runtime_environment))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                runtimeStates.chunked(2).forEach { rowStates ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowStates.forEach { state ->
                            RuntimeEnvComponentTile(
                                state = state,
                                container = container,
                                activity = activity,
                                scope = scope,
                                context = context,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowStates.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentDropdownGrid(
    components: List<WinComponentState>,
    options: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        components.chunked(2).forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowItems.forEach { component ->
                    Column(Modifier.weight(1f)) {
                        DropdownField(
                            label = component.label,
                            options = options,
                            selectedIndex = component.value,
                            onSelected = { component.value = it },
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RuntimeEnvComponentTile(
    state: RuntimeEnvComponentState,
    container: Container?,
    activity: Activity,
    scope: CoroutineScope,
    context: Context,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    Column(
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(12.dp),
    ) {
        Text(
            state.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(WinlatorDimens.CompactControlHeight),
            contentAlignment = Alignment.CenterStart,
        ) {
            when {
                state.installing -> Text(
                    context.getString(R.string.installing_system_files),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                state.installed -> Text(
                    context.getString(R.string.installed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                else -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WinlatorOutlinedButton(
                        text = context.getString(R.string.install_online),
                        onClick = { installRuntimeComponentOnline(state, container, activity, scope, context) },
                        modifier = Modifier.weight(1f),
                        minWidth = 0.dp,
                    )
                    WinlatorOutlinedButton(
                        text = context.getString(R.string.install_from_file),
                        onClick = { installRuntimeComponentLocal(state, container, activity, scope, context) },
                        modifier = Modifier.weight(1f),
                        minWidth = 0.dp,
                    )
                }
            }
        }
    }
}

private fun findKnownEnvVar(name: String): Array<String>? =
    EnvVarsView.knownEnvVars.firstOrNull { it[0] == name }

private fun normalizeEnvVarValue(name: String, value: String): String {
    val known = findKnownEnvVar(name) ?: return value
    return when (known.getOrNull(1)) {
        "CHECKBOX" -> if (value == "1" || value == "true") known[3] else known[2]
        "SELECT" -> {
            val options = known.drop(2)
            if (value in options) value else (options.firstOrNull() ?: value)
        }
        "SELECT_MULTIPLE" -> {
            val options = known.drop(2)
            val selected = value.split(",").filter { it.isNotEmpty() && it in options }.toSet()
            options.filter { it in selected }.joinToString(",")
        }
        else -> value
    }
}

class EnvVarEntry(val name: String, initialValue: String) {
    var value by mutableStateOf(initialValue)
}

class EnvVarsState(initial: EnvVars) {
    val entries = mutableStateListOf<EnvVarEntry>()

    init {
        initial.forEach { name -> entries.add(EnvVarEntry(name, normalizeEnvVarValue(name, initial.get(name)))) }
    }

    val isEmpty: Boolean get() = entries.isEmpty()

    fun containsName(name: String): Boolean = entries.any { it.name == name }

    fun add(name: String, value: String) {
        if (containsName(name)) return
        entries.add(EnvVarEntry(name, normalizeEnvVarValue(name, value)))
    }

    fun remove(name: String) {
        entries.removeAll { it.name == name }
    }

    fun toEnvVars(): EnvVars {
        val envVars = EnvVars()
        for (entry in entries) {
            val value = entry.value.trim().replace(" ", "")
            if (value.isNotEmpty()) envVars.put(entry.name, value)
        }
        return envVars
    }
}

@Composable
internal fun EnvVarsTab(state: EnvVarsState) {
    val context = LocalContext.current
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinlatorCard {
            if (state.isEmpty) {
                Text(
                    context.getString(R.string.no_items_to_display),
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.entries.forEach { entry ->
                        key(entry.name) {
                            EnvVarRow(entry, state)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                WinlatorOutlinedButton(
                    text = context.getString(R.string.add),
                    onClick = { AddEnvVarDialog(view) { name, value -> state.add(name, value) }.show() },
                )
            }
        }
    }
}

@Composable
private fun EnvVarRow(entry: EnvVarEntry, state: EnvVarsState) {
    val context = LocalContext.current
    val known = findKnownEnvVar(entry.name)
    val type = known?.getOrNull(1) ?: "TEXT"
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier.width(100.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (type) {
                "CHECKBOX" -> {
                    val k = known!!
                    val checked = entry.value == k[3]
                    WinlatorSwitch(
                        checked = checked,
                        onCheckedChange = { checkedValue -> entry.value = if (checkedValue) k[3] else k[2] },
                    )
                }
                "SELECT" -> {
                    val options = known!!.drop(2)
                    val selectedIndex = options.indexOf(entry.value).coerceAtLeast(0)
                    WinlatorDropdown(
                        items = options,
                        selectedIndex = selectedIndex,
                        onSelect = { entry.value = options[it] },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                "SELECT_MULTIPLE" -> {
                    val options = known!!.drop(2)
                    val selected = entry.value.split(",").filter { it.isNotEmpty() }.toSet()
                    WinlatorMultiSelectDropdown(
                        items = options,
                        selectedItems = selected,
                        onToggle = { item ->
                            val newSelected = if (item in selected) selected - item else selected + item
                            entry.value = options.filter { it in newSelected }.joinToString(",")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    WinlatorTextField(
                        value = entry.value,
                        onValueChange = { entry.value = it },
                        keyboardOptions = if (type == "NUMBER") KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        WinlatorActionIconButton(
            iconRes = R.drawable.icon_remove,
            onClick = { state.remove(entry.name) },
            contentDescription = context.getString(R.string.remove),
        )
    }
}

@Composable
private fun DrivesTab(
    drives: List<DriveState>,
    driveLetters: List<String>,
    containers: List<Container>,
    activity: Activity,
    onAddDrive: () -> Unit,
    onRemoveDrive: (DriveState) -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinlatorCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                Text(context.getString(R.string.letter), Modifier.width(100.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(context.getString(R.string.target_path), Modifier.width(100.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (drives.isEmpty()) {
                Text(
                    context.getString(R.string.no_items_to_display),
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (drive in drives) {
                    DriveRow(drive, driveLetters, containers, activity, onRemoveDrive)
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                WinlatorOutlinedButton(
                    text = context.getString(R.string.add),
                    onClick = onAddDrive,
                )
            }
        }
    }
}

@Composable
private fun DriveRow(
    drive: DriveState,
    driveLetters: List<String>,
    containers: List<Container>,
    activity: Activity,
    onRemove: (DriveState) -> Unit,
) {
    val context = LocalContext.current
    var searchExpanded by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DropdownSelector(
            options = driveLetters,
            selectedIndex = driveLetters.indexOf(drive.letter).coerceAtLeast(0),
            onSelected = { drive.letter = driveLetters[it] },
            modifier = Modifier.width(100.dp),
        )

        WinlatorTextField(
            value = drive.path,
            onValueChange = { drive.path = it },
            modifier = Modifier.weight(1f),
        )

        Box {
            WinlatorActionIconButton(
                icon = Icons.Filled.Search,
                contentDescription = null,
                onClick = { searchExpanded = true },
            )
            DropdownMenu(expanded = searchExpanded, onDismissRequest = { searchExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(context.getString(R.string.common_ui_select_folder)) },
                    onClick = {
                        searchExpanded = false
                        DirectoryPickerDialog.show(activity = activity) { path -> drive.path = path }
                    },
                )
                DropdownMenuItem(
                    text = { Text(context.getString(R.string.downloads)) },
                    onClick = {
                        searchExpanded = false
                        drive.path = AppUtils.DIRECTORY_DOWNLOADS
                    },
                )
                DropdownMenuItem(
                    text = { Text(context.getString(R.string.internal_storage)) },
                    onClick = {
                        searchExpanded = false
                        drive.path = AppUtils.INTERNAL_STORAGE
                    },
                )
                containers.forEach { container ->
                    DropdownMenuItem(
                        text = { Text(container.name + " (Drive C:)") },
                        onClick = {
                            searchExpanded = false
                            drive.path = container.rootDir.path + "/.wine/drive_c"
                        },
                    )
                }
            }
        }

        WinlatorActionIconButton(R.drawable.icon_remove, onClick = { onRemove(drive) })
    }
}

@Composable
private fun AdvancedTab(
    box64Presets: List<String>,
    box64PresetPosition: Int,
    onBox64PresetChange: (Int) -> Unit,
    startupSelectionOptions: List<String>,
    startupSelectionPosition: Int,
    onStartupSelectionChange: (Int) -> Unit,
    winVersions: List<String>,
    winVersionPosition: Int,
    onWinVersionChange: (Int) -> Unit,
    winVersionEnabled: Boolean,
    cpuSelection: List<Boolean>,
    onCpuToggle: (Int) -> Unit,
    cpuSelectionWoW64: List<Boolean>,
    onCpuToggleWoW64: (Int) -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.box64))
            DropdownField(
                label = context.getString(R.string.box64_preset),
                options = box64Presets,
                selectedIndex = box64PresetPosition,
                onSelected = onBox64PresetChange,
            )
        }

        WinlatorCard {
            WinlatorGroupTitle(context.getString(R.string.system))
            DropdownField(
                label = context.getString(R.string.startup_selection),
                options = startupSelectionOptions,
                selectedIndex = startupSelectionPosition,
                onSelected = onStartupSelectionChange,
            )
            DropdownField(
                label = context.getString(R.string.windows_version),
                options = winVersions,
                selectedIndex = winVersionPosition,
                onSelected = onWinVersionChange,
                enabled = winVersionEnabled,
            )

            FieldLabel(context.getString(R.string.processor_affinity))
            CpuAffinitySelector(checked = cpuSelection, onToggle = onCpuToggle)

            FieldLabel(context.getString(R.string.processor_affinity_32_bit_apps))
            CpuAffinitySelector(checked = cpuSelectionWoW64, onToggle = onCpuToggleWoW64)
        }
    }
}

private fun parseCpuList(cpuList: String?, numProcessors: Int): List<Boolean> {
    val checked = cpuList?.split(",")?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
    return (0 until numProcessors).map { it in checked }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CpuAffinitySelector(
    checked: List<Boolean>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        checked.indices.forEach { index ->
            CpuAffinityChip(
                label = "CPU$index",
                checked = checked[index],
                onClick = { onToggle(index) },
            )
        }
    }
}

@Composable
private fun CpuAffinityChip(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape,
            )
            .winlatorFocusRing(interactionSource, shape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .controllerConfirm { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (checked) MaterialTheme.colorScheme.primary else Color(0x1A000000)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun Sidebar(
    sections: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemFocusRequesters = remember { sections.map { FocusRequester() } }
    val inputModeManager = LocalInputModeManager.current
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        sections.forEachIndexed { index, (label, icon) ->
            SidebarItem(
                label = label,
                icon = icon,
                selected = selectedIndex == index,
                focusRequester = itemFocusRequesters[index],
                focusOnUp = itemFocusRequesters[(index - 1 + sections.size) % sections.size],
                focusOnDown = itemFocusRequesters[(index + 1) % sections.size],
                onClick = { onSelected(index) },
            )
        }
    }
    LaunchedEffect(Unit) {
        itemFocusRequesters.first().requestFocusWhenReady(inputModeManager = inputModeManager)
    }

    val focusLeftRequest = SettingsPaneFocusBridge.focusLeftRequest.value
    LaunchedEffect(focusLeftRequest) {
        if (focusLeftRequest > 0) {
            itemFocusRequesters[selectedIndex].requestFocusWhenReady(inputModeManager = inputModeManager)
        }
    }
}

@Composable
internal fun SidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    focusOnUp: FocusRequester? = null,
    focusOnDown: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .winlatorFocusRing(interactionSource, shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties {
                if (focusOnUp != null) up = focusOnUp
                if (focusOnDown != null) down = focusOnDown
            }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .controllerConfirm { onClick() }
            .controllerRight { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = contentColor)
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
        )
    }
}

@Composable
internal fun HorizontalSectionMenu(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
) {
    val itemFocusRequesters = remember { labels.map { FocusRequester() } }
    val inputModeManager = LocalInputModeManager.current
    LazyRow(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(labels.size) { index ->
            val selected = selectedIndex == index
            val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            val shape = RoundedCornerShape(8.dp)
            val interactionSource = remember { MutableInteractionSource() }
            Text(
                labels[index],
                Modifier
                    .clip(shape)
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .winlatorFocusRing(interactionSource, shape)
                    .then(Modifier.focusRequester(itemFocusRequesters[index]))
                    .focusProperties {
                        left = itemFocusRequesters[(index - 1 + labels.size) % labels.size]
                        right = itemFocusRequesters[(index + 1) % labels.size]
                    }
                    .clickable(interactionSource = interactionSource, indication = null) { onSelected(index) }
                    .controllerConfirm { onSelected(index) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = contentColor,
            )
        }
    }
    LaunchedEffect(Unit) {
        itemFocusRequesters.first().requestFocusWhenReady(inputModeManager = inputModeManager)
    }
}