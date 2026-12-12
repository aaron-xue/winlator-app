package com.winlator

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.winlator.core.MmkvPreferences
import com.winlator.box64.Box64EditPresetDialog
import com.winlator.box64.Box64Preset
import com.winlator.box64.Box64PresetManager
import com.winlator.container.ContainerManager
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.GamepadPlayerConfigDialog
import com.winlator.contentdialog.SoundFontTestDialog
import com.winlator.core.AppUtils
import com.winlator.core.ArrayUtils
import com.winlator.core.DefaultVersion
import com.winlator.core.FileUtils
import com.winlator.core.GPUHelper
import com.winlator.core.GeneralComponents
import com.winlator.core.HttpUtils
import com.winlator.core.LocaleHelper
import com.winlator.core.PreloaderDialog
import com.winlator.core.StringUtils
import com.winlator.core.WineInfo
import com.winlator.core.WineInstaller
import com.winlator.services.NotificationUtils
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.widget.ColorPickerView
import com.winlator.widget.LogView
import com.winlator.winhandler.GamepadHandler
import com.winlator.xenvironment.RootFS
import com.winlator.xenvironment.RootFSInstaller
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class SettingsFragment : Fragment() {
    companion object {
        const val DEFAULT_WINE_DEBUG_CHANNELS = "warn,err,fixme"
        const val APP_THEME_LIGHT: Byte = 0
        const val APP_THEME_DARK: Byte = 1
        private const val INSTALLABLE_COMPONENTS_URL = "https://raw.githubusercontent.com/brunodev85/winlator/main/installable_components/%s"

        @JvmStatic
        @Suppress("UNUSED_PARAMETER")
        fun resetPreferenceVersions(activity: AppCompatActivity) {
            val preferences = MmkvPreferences.getDefault()
            val box64Version = preferences.getString("box64_version", DefaultVersion.BOX64)
            if (!isRunnableBox64(box64Version, activity)) {
                preferences.edit().putString("box64_version", DefaultVersion.BOX64).apply()
            }
            preferences.edit()
                .remove("current_box64_version")
                .remove("current_graphics_driver")
                .apply()
        }

        private fun isRunnableBox64(version: String?, context: Context): Boolean {
            val builtinNames = GeneralComponents.getBuiltinComponentNames(GeneralComponents.Type.BOX64)
            val installedNames = GeneralComponents.getInstalledComponentNames(GeneralComponents.Type.BOX64, context)
            return isKnownBox64Version(version, builtinNames, installedNames)
        }

        @JvmStatic
        fun isKnownBox64Version(version: String?, builtinNames: List<String>, installedNames: List<String>): Boolean {
            for (name in builtinNames) {
                if (name.equals(version, ignoreCase = true)) return true
            }
            for (name in installedNames) {
                if (StringUtils.parseIdentifier(name) == version) return true
            }
            return false
        }
    }

    private var selectWineFileCallback: ((Uri?) -> Unit)? = null
    private var selectSoundFontFileCallback: ((Uri?) -> Unit)? = null
    private lateinit var preloaderDialog: PreloaderDialog
    private lateinit var preferences: SharedPreferences
    private var midiDeviceCallbackRegistered = false

    private var cursorSpeed by mutableStateOf(100f)
    private var cursorSize by mutableStateOf(100f)
    private var cpvCursorColor: ColorPickerView? = null
    private var moveCursorToTouchpoint by mutableStateOf(false)
    private var capturePointerOnExternalMouse by mutableStateOf(true)
    private var mouseAcceleration by mutableStateOf(false)
    private var mouseAccelerationAmount by mutableStateOf(1.5f)

    private var gamepadModels by mutableStateOf<List<GamepadHandler.GamepadModel>>(emptyList())
    private var gamepadModelIndex by mutableStateOf(0)
    private val gamepadPlayerAnchors = ArrayList<View>()

    private var midiItems by mutableStateOf<List<String>>(emptyList())
    private var midiIndex by mutableStateOf(1)
    private var midiSelectedValue = "auto"

    private var soundFontItems by mutableStateOf<List<String>>(emptyList())
    private var soundFontIndex by mutableStateOf(0)

    private var languageItems by mutableStateOf<List<String>>(emptyList())
    private var languageIndex by mutableStateOf(0)
    private var oldLanguageIndex = 0
    private var appTheme by mutableStateOf(APP_THEME_DARK.toInt())
    private var oldAppTheme = APP_THEME_DARK.toInt()

    private var openAndroidBrowserFromWine by mutableStateOf(true)
    private var useAndroidClipboardOnWine by mutableStateOf(false)
    private var enableBackgroundProtection by mutableStateOf(false)
    private var enableBackgroundWakelock by mutableStateOf(false)
    private var saveMemOnRunFromSteam by mutableStateOf(true)

    private var box64VersionItems by mutableStateOf<List<String>>(emptyList())
    private var box64VersionIndex by mutableStateOf(0)
    private var box64Presets by mutableStateOf<List<Box64Preset>>(emptyList())
    private var box64PresetItems by mutableStateOf<List<String>>(emptyList())
    private var box64PresetIndex by mutableStateOf(0)

    private var enableWineDebug by mutableStateOf(false)
    private var wineDebugChannels by mutableStateOf<List<String>>(emptyList())

    private var box64LogsItems by mutableStateOf<List<String>>(emptyList())
    private var box64LogsIndex by mutableStateOf(0)
    private var saveLogsToFile by mutableStateOf(false)
    private var logFile by mutableStateOf("")
    private var defaultLogPath = ""

    private var wineInfos by mutableStateOf<List<WineInfo>>(emptyList())
    private var wineVersionIndex by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(false)
        preloaderDialog = PreloaderDialog(requireActivity())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).supportActionBar?.setTitle(R.string.settings)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == MainActivity.OPEN_FILE_REQUEST_CODE.toInt() && resultCode == Activity.RESULT_OK && data != null) {
            val uri = data.data
            if (selectWineFileCallback != null) {
                try {
                    selectWineFileCallback?.invoke(uri)
                }
                catch (e: Exception) {
                    AppUtils.showToast(requireContext(), R.string.unable_to_import_profile)
                }
                selectWineFileCallback = null
            }
            else if (selectSoundFontFileCallback != null) {
                try {
                    selectSoundFontFileCallback?.invoke(uri)
                }
                catch (e: Exception) {}
                selectSoundFontFileCallback = null
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", APP_THEME_DARK.toInt()) != APP_THEME_LIGHT.toInt()

        cursorSpeed = preferences.getFloat("cursor_speed", 1.0f) * 100
        cursorSize = preferences.getFloat("cursor_scale", 1.0f) * 100
        val colorPickerView = ColorPickerView(context)
        colorPickerView.setPalette(0xffffff, 0x000000, 0x651fff, 0xffea00, 0xff9100, 0xf50057, 0x00b0ff, 0x1de9b6)
        colorPickerView.setColor(preferences.getInt("cursor_color", 0xffffff))
        cpvCursorColor = colorPickerView

        moveCursorToTouchpoint = preferences.getBoolean("move_cursor_to_touchpoint", false)
        capturePointerOnExternalMouse = preferences.getBoolean("capture_pointer_on_external_mouse", true)
        mouseAcceleration = preferences.getBoolean("mouse_acceleration", false)
        mouseAccelerationAmount = preferences.getFloat("mouse_acceleration_amount", 1.5f)

        openAndroidBrowserFromWine = preferences.getBoolean("open_android_browser_from_wine", true)
        useAndroidClipboardOnWine = preferences.getBoolean("use_android_clipboard_on_wine", false)
        enableBackgroundProtection = preferences.getBoolean("enable_background_protection", false)
        enableBackgroundWakelock = preferences.getBoolean("enable_background_wakelock", false)
        saveMemOnRunFromSteam = preferences.getBoolean("save_mem_on_run_from_steam", true)

        enableWineDebug = preferences.getBoolean("enable_wine_debug", false)
        wineDebugChannels = (preferences.getString("wine_debug_channels", DEFAULT_WINE_DEBUG_CHANNELS) ?: DEFAULT_WINE_DEBUG_CHANNELS).split(",")

        box64LogsItems = context.resources.getStringArray(R.array.box64_logs).toList()
        box64LogsIndex = preferences.getInt("box64_logs", 0)

        saveLogsToFile = preferences.getBoolean("save_logs_to_file", false)
        defaultLogPath = LogView.getLogFile().path
        logFile = preferences.getString("log_file", defaultLogPath) ?: defaultLogPath

        val savedAppTheme = preferences.getInt("app_theme", APP_THEME_DARK.toInt())
        appTheme = savedAppTheme
        oldAppTheme = savedAppTheme

        languageItems = context.resources.getStringArray(R.array.language_entries).toList()
        languageIndex = LocaleHelper.getLocaleIndex(context)
        oldLanguageIndex = languageIndex

        midiSelectedValue = preferences.getString("midi_input_device", "auto") ?: "auto"
        loadMIDIInputDevices()
        loadSoundFont()
        loadBox64Version()
        loadBox64Presets()
        loadGamepadModels()
        loadGamepadPlayerAnchors()
        loadWineVersions()

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    SettingsScreen(
                        cursorSpeed = cursorSpeed,
                        onCursorSpeedChange = { cursorSpeed = it },
                        cursorSize = cursorSize,
                        onCursorSizeChange = { cursorSize = it },
                        colorPickerView = colorPickerView,
                        moveCursorToTouchpoint = moveCursorToTouchpoint,
                        onMoveCursorToTouchpointChange = { moveCursorToTouchpoint = it },
                        capturePointerOnExternalMouse = capturePointerOnExternalMouse,
                        onCapturePointerOnExternalMouseChange = { capturePointerOnExternalMouse = it },
                        mouseAcceleration = mouseAcceleration,
                        onMouseAccelerationChange = { mouseAcceleration = it },
                        mouseAccelerationAmount = mouseAccelerationAmount,
                        onMouseAccelerationAmountChange = { mouseAccelerationAmount = it },
                        gamepadModels = gamepadModels.map { it.name },
                        gamepadModelIndex = gamepadModelIndex,
                        onGamepadModelSelect = { gamepadModelIndex = it },
                        onGamepadPlayerClick = ::openGamepadPlayerConfig,
                        onResetGamepadPlayerConfigs = ::resetGamepadPlayerConfigs,
                        midiItems = midiItems,
                        midiIndex = midiIndex,
                        onMidiSelect = { midiIndex = it },
                        soundFontItems = soundFontItems,
                        soundFontIndex = soundFontIndex,
                        onSoundFontSelect = { soundFontIndex = it },
                        onSoundFontTest = ::testSoundFont,
                        onSoundFontInstall = ::installSoundFont,
                        onSoundFontRemove = ::removeSoundFont,
                        languageItems = languageItems,
                        languageIndex = languageIndex,
                        onLanguageSelect = { languageIndex = it },
                        appTheme = appTheme,
                        onAppThemeChange = { appTheme = it },
                        openAndroidBrowserFromWine = openAndroidBrowserFromWine,
                        onOpenAndroidBrowserFromWineChange = { openAndroidBrowserFromWine = it },
                        useAndroidClipboardOnWine = useAndroidClipboardOnWine,
                        onUseAndroidClipboardOnWineChange = { useAndroidClipboardOnWine = it },
                        enableBackgroundProtection = enableBackgroundProtection,
                        onEnableBackgroundProtectionChange = ::onEnableBackgroundProtectionChanged,
                        enableBackgroundWakelock = enableBackgroundWakelock,
                        onEnableBackgroundWakelockChange = { enableBackgroundWakelock = it },
                        saveMemOnRunFromSteam = saveMemOnRunFromSteam,
                        onSaveMemOnRunFromSteamChange = { saveMemOnRunFromSteam = it },
                        box64VersionItems = box64VersionItems,
                        box64VersionIndex = box64VersionIndex,
                        onBox64VersionSelect = { box64VersionIndex = it },
                        onBox64Install = ::installBox64,
                        onBox64InstallFromFile = ::installBox64FromFile,
                        onBox64Remove = ::removeBox64,
                        box64PresetItems = box64PresetItems,
                        box64PresetIndex = box64PresetIndex,
                        onBox64PresetSelect = { box64PresetIndex = it },
                        onAddBox64Preset = ::addBox64Preset,
                        onEditBox64Preset = ::editBox64Preset,
                        onDuplicateBox64Preset = ::duplicateBox64Preset,
                        onRemoveBox64Preset = ::removeBox64Preset,
                        enableWineDebug = enableWineDebug,
                        onEnableWineDebugChange = { enableWineDebug = it },
                        wineDebugChannels = wineDebugChannels,
                        onAddWineDebugChannel = ::addWineDebugChannel,
                        onResetWineDebugChannels = ::resetWineDebugChannels,
                        onRemoveWineDebugChannel = ::removeWineDebugChannel,
                        box64LogsItems = box64LogsItems,
                        box64LogsIndex = box64LogsIndex,
                        onBox64LogsSelect = { box64LogsIndex = it },
                        saveLogsToFile = saveLogsToFile,
                        onSaveLogsToFileChange = { saveLogsToFile = it },
                        logFile = logFile,
                        onLogFileChange = { logFile = it },
                        debugMode = MainActivity.DEBUG_MODE,
                        wineInfoLabels = wineInfos.map { it.toString() },
                        wineVersionIndex = wineVersionIndex,
                        onWineVersionSelect = { wineVersionIndex = it },
                        onWineInstall = ::selectWineFileForInstall,
                        onWineRemove = ::removeWine,
                        onReinstallSystemFiles = ::reinstallSystemFiles,
                        onConfirm = ::onConfirm,
                    )
                }
            }
        }
    }

    private fun loadSoundFont() {
        val context = requireContext()
        val items = GeneralComponents.getBuiltinComponentNames(GeneralComponents.Type.SOUNDFONT)
        items.addAll(GeneralComponents.getInstalledComponentNames(GeneralComponents.Type.SOUNDFONT, context))
        soundFontItems = items
        soundFontIndex = findComponentIndex(items, preferences.getString("soundfont", null), DefaultVersion.SOUNDFONT)
    }

    private fun loadBox64Version() {
        val context = requireContext()
        val items = GeneralComponents.getBuiltinComponentNames(GeneralComponents.Type.BOX64)
        items.addAll(GeneralComponents.getInstalledComponentNames(GeneralComponents.Type.BOX64, context))
        items.sortBy { GPUHelper.vkMakeVersion(it) }
        box64VersionItems = items
        box64VersionIndex = findComponentIndex(items, preferences.getString("box64_version", null), DefaultVersion.BOX64)
    }

    private fun findComponentIndex(items: List<String>, selectedItem: String?, defaultItem: String): Int {
        if (!selectedItem.isNullOrEmpty()) {
            val idx = items.indexOfFirst { it.equals(selectedItem, ignoreCase = true) }
            if (idx >= 0) return idx
        }
        val defaultIdx = items.indexOfFirst { it.equals(defaultItem, ignoreCase = true) }
        return if (defaultIdx >= 0) defaultIdx else 0
    }

    private fun parseComponentDisplayText(type: GeneralComponents.Type, filename: String): String {
        return filename.replace(type.name.lowercase(Locale.ENGLISH) + "-", "").replace(".tzst", "").replace(".sf2", "")
    }

    private fun installSoundFont() {
        selectSoundFontFileCallback = { uri ->
            if (uri != null) {
                val context = requireContext()
                val path = FileUtils.getFilePathFromUri(uri)
                if (path != null) {
                    val source = File(path)
                    val filename = FileUtils.getName(path)
                    val destination = File(GeneralComponents.getComponentDir(GeneralComponents.Type.SOUNDFONT, context), filename)
                    if (destination.isFile) destination.delete()
                    if (FileUtils.copy(source, destination)) {
                        loadSoundFont()
                        val displayName = filename.replace(".sf2", "")
                        val idx = soundFontItems.indexOfFirst { it.equals(displayName, ignoreCase = true) }
                        if (idx >= 0) soundFontIndex = idx
                    }
                }
            }
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        requireActivity().startActivityFromFragment(this, intent, MainActivity.OPEN_FILE_REQUEST_CODE.toInt())
    }

    private fun removeSoundFont() {
        val context = requireContext()
        val identifier = soundFontItems.getOrNull(soundFontIndex) ?: return
        if (GeneralComponents.isBuiltinComponent(GeneralComponents.Type.SOUNDFONT, identifier)) {
            AppUtils.showToast(context, R.string.you_cannot_remove_this_component_version)
            return
        }
        val source = File(GeneralComponents.getComponentDir(GeneralComponents.Type.SOUNDFONT, context), "$identifier.sf2")
        if (source.exists()) {
            ContentDialog.confirm(context, R.string.do_you_want_to_remove_this_component_version) {
                FileUtils.delete(source)
                loadSoundFont()
            }
        }
    }

    private fun testSoundFont() {
        val identifier = soundFontItems.getOrNull(soundFontIndex) ?: return
        SoundFontTestDialog(requireContext(), identifier).show()
    }

    private fun installBox64() {
        val activity = requireActivity()
        preloaderDialog.show(R.string.loading)
        HttpUtils.download(String.format(Locale.ENGLISH, INSTALLABLE_COMPONENTS_URL, "box64/index.txt")) { content ->
            activity.runOnUiThread {
                preloaderDialog.close()
                if (content != null) {
                    if (content.isEmpty()) {
                        AppUtils.showToast(activity, R.string.there_are_no_items_to_download)
                        return@runOnUiThread
                    }
                    val filenames = content.split("\n").toTypedArray()
                    val items = filenames.map { "Box64 " + parseComponentDisplayText(GeneralComponents.Type.BOX64, it) }.toTypedArray()
                    ContentDialog.showSelectionList(activity, R.string.install_component, items, false) { positions ->
                        if (positions.isNotEmpty()) downloadBox64Component(filenames[positions[0]])
                    }
                }
                else AppUtils.showToast(activity, R.string.a_network_error_occurred)
            }
        }
    }

    private fun downloadBox64Component(filename: String) {
        val activity = requireActivity()
        val context = requireContext()
        val destination = File(GeneralComponents.getComponentDir(GeneralComponents.Type.BOX64, context), filename)
        if (destination.isFile) destination.delete()
        HttpUtils.download(activity, String.format(Locale.ENGLISH, INSTALLABLE_COMPONENTS_URL, "box64/$filename"), destination) { success ->
            if (success) {
                loadBox64Version()
                val displayName = parseComponentDisplayText(GeneralComponents.Type.BOX64, filename)
                val idx = box64VersionItems.indexOfFirst { it.equals(displayName, ignoreCase = true) }
                if (idx >= 0) box64VersionIndex = idx
            }
            else AppUtils.showToast(activity, R.string.a_network_error_occurred)
        }
    }

    private fun removeBox64() {
        val context = requireContext()
        val identifier = box64VersionItems.getOrNull(box64VersionIndex) ?: return
        if (GeneralComponents.isBuiltinComponent(GeneralComponents.Type.BOX64, identifier)) {
            AppUtils.showToast(context, R.string.you_cannot_remove_this_component_version)
            return
        }
        val source = File(GeneralComponents.getComponentDir(GeneralComponents.Type.BOX64, context), "box64-$identifier.tzst")
        if (source.exists()) {
            ContentDialog.confirm(context, R.string.do_you_want_to_remove_this_component_version) {
                FileUtils.delete(source)
                loadBox64Version()
            }
        }
    }

    private fun installBox64FromFile() {
        val activity = requireActivity()
        DirectoryPickerDialog.showFile(
            activity = activity,
            title = getString(R.string.install_component),
            allowedExtensions = setOf("zip", "tzst", "xz", "zst"),
            onSelected = { path ->
                GeneralComponents.installComponentFromFilePath(
                    GeneralComponents.Type.BOX64,
                    box64ComponentVersionController(),
                    DefaultVersion.BOX64,
                    path,
                )
            },
        )
    }

    private fun box64ComponentVersionController(): GeneralComponents.ComponentVersionController {
        return object : GeneralComponents.ComponentVersionController {
            override fun getContext(): Context = requireContext()

            override fun getSelectedItem(): String = box64VersionItems.getOrNull(box64VersionIndex) ?: ""

            override fun onVersionsChanged(items: ArrayList<String>, selectedItem: String) {
                box64VersionItems = items
                box64VersionIndex = items.indexOfFirst { it.equals(selectedItem, ignoreCase = true) }.coerceAtLeast(0)
            }
        }
    }

    private fun loadBox64Presets() {
        val context = requireContext()
        val presets = Box64PresetManager.getPresets(context)
        box64Presets = presets
        box64PresetItems = presets.map { it.name }
        val selectedId = preferences.getString("box64_preset", Box64Preset.DEFAULT)
        val idx = presets.indexOfFirst { it.id == selectedId }
        box64PresetIndex = if (idx >= 0) idx else 0
    }

    private fun addBox64Preset() {
        val context = requireContext()
        val dialog = Box64EditPresetDialog(context, null)
        dialog.setOnConfirmCallback { loadBox64Presets() }
        dialog.show()
    }

    private fun editBox64Preset() {
        val context = requireContext()
        val presetId = box64Presets.getOrNull(box64PresetIndex)?.id ?: return
        val dialog = Box64EditPresetDialog(context, presetId)
        dialog.setOnConfirmCallback { loadBox64Presets() }
        dialog.show()
    }

    private fun duplicateBox64Preset() {
        val context = requireContext()
        val presetId = box64Presets.getOrNull(box64PresetIndex)?.id ?: return
        Box64PresetManager.duplicatePreset(context, presetId)
        loadBox64Presets()
        box64PresetIndex = box64Presets.size - 1
    }

    private fun removeBox64Preset() {
        val context = requireContext()
        val presetId = box64Presets.getOrNull(box64PresetIndex)?.id ?: return
        if (!presetId.startsWith(Box64Preset.CUSTOM)) {
            AppUtils.showToast(context, R.string.you_cannot_remove_this_preset)
            return
        }
        ContentDialog.confirm(context, R.string.do_you_want_to_remove_this_preset) {
            Box64PresetManager.removePreset(context, presetId)
            loadBox64Presets()
        }
    }

    private fun loadMIDIInputDevices() {
        val context = requireContext()
        val mm = context.getSystemService(Context.MIDI_SERVICE) as MidiManager
        val infos = mm.devices

        if (!midiDeviceCallbackRegistered) {
            midiDeviceCallbackRegistered = true
            mm.registerDeviceCallback(object : MidiManager.DeviceCallback() {
                override fun onDeviceAdded(device: MidiDeviceInfo) {
                    loadMIDIInputDevices()
                }

                override fun onDeviceRemoved(device: MidiDeviceInfo) {
                    loadMIDIInputDevices()
                }
            }, Handler(Looper.getMainLooper()))
        }

        val items = ArrayList<String>()
        items.add(context.getString(R.string.none))
        items.add(context.getString(R.string.auto))
        for (info in infos) {
            if (info.outputPortCount > 0) {
                items.add(info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "")
            }
        }
        midiItems = items

        midiIndex = when {
            midiSelectedValue == "none" -> 0
            midiSelectedValue == "auto" || items.none { it.equals(midiSelectedValue, ignoreCase = true) } -> 1
            else -> items.indexOfFirst { it.equals(midiSelectedValue, ignoreCase = true) }
        }
    }

    private fun loadGamepadModels() {
        val context = requireContext()
        val models = GamepadHandler.loadGamepadModels(context)
        gamepadModels = models
        val selectedModel = preferences.getString("gamepad_model", "")
        val idx = models.indexOfFirst { it.identifier() == selectedModel }
        gamepadModelIndex = if (idx >= 0) idx else 0
    }

    private fun loadGamepadPlayerAnchors() {
        val context = requireContext()
        gamepadPlayerAnchors.clear()
        for (i in 0 until 4) {
            val anchor = View(context)
            anchor.tag = preferences.getString("gamepad_player$i", "")
            gamepadPlayerAnchors.add(anchor)
        }
    }

    private fun openGamepadPlayerConfig(slot: Int) {
        if (slot < gamepadPlayerAnchors.size) {
            GamepadPlayerConfigDialog(gamepadPlayerAnchors[slot], slot.toByte()).show()
        }
    }

    private fun resetGamepadPlayerConfigs() {
        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_reset_configurations) {
            for (anchor in gamepadPlayerAnchors) anchor.tag = ""
        }
    }

    private fun loadWineVersions() {
        val context = requireContext()
        val infos = WineInstaller.getInstalledWineInfos(context)
        wineInfos = infos
        wineVersionIndex = 0
    }

    private fun selectWineFileForInstall() {
        val context = requireContext()
        selectWineFileCallback = { uri ->
            if (uri != null) {
                preloaderDialog.show(R.string.preparing_installation)
                WineInstaller.extractWineFileForInstallAsync(context, uri) { wineDir ->
                    if (wineDir != null) {
                        WineInstaller.findWineVersionAsync(context, wineDir) { wineInfo ->
                            preloaderDialog.closeOnUiThread()
                            if (wineInfo == null) {
                                AppUtils.showToast(context, R.string.unable_to_install_wine)
                            }
                            else requireActivity().runOnUiThread { showWineInstallDialog(wineInfo) }
                        }
                    }
                    else {
                        AppUtils.showToast(context, R.string.unable_to_install_wine)
                        preloaderDialog.closeOnUiThread()
                    }
                }
            }
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        requireActivity().startActivityFromFragment(this, intent, MainActivity.OPEN_FILE_REQUEST_CODE.toInt())
    }

    private fun installWine(wineInfo: WineInfo) {
        val context = requireContext()
        val installedWineDir = RootFS.find(context).getInstalledWineDir()
        val wineDir = File(installedWineDir, wineInfo.identifier())
        if (wineDir.isDirectory) {
            AppUtils.showToast(context, R.string.unable_to_install_wine)
            return
        }
        val intent = Intent(context, XServerDisplayActivity::class.java)
        intent.putExtra("generate_wineprefix", true)
        intent.putExtra("wine_info", wineInfo)
        context.startActivity(intent)
    }

    private fun showWineInstallDialog(wineInfo: WineInfo) {
        val context = requireContext()
        val dialog = ContentDialog(context, R.layout.wine_install_dialog)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setTitle(R.string.install_wine)
        dialog.setIcon(R.drawable.icon_wine)

        val etVersion = dialog.findViewById<EditText>(R.id.ETVersion)
        etVersion.setText("Wine " + wineInfo.version + (wineInfo.subversion?.let { " ($it)" } ?: ""))

        val etSize = dialog.findViewById<EditText>(R.id.ETSize)
        val totalSizeRef = AtomicLong()
        FileUtils.getSizeAsync(File(wineInfo.path)) { size ->
            totalSizeRef.addAndGet(size)
            etSize.post { etSize.setText(StringUtils.formatBytes(totalSizeRef.get())) }
        }

        dialog.setOnConfirmCallback { installWine(wineInfo) }
        dialog.show()
    }

    private fun removeInstalledWine(wineInfo: WineInfo, onSuccess: Runnable) {
        val activity = requireActivity()
        val manager = ContainerManager(activity)
        val containers = manager.getContainers()
        for (container in containers) {
            if (container.getWineVersion() == wineInfo.identifier()) {
                AppUtils.showToast(activity, R.string.unable_to_remove_this_wine_version)
                return
            }
        }

        val installedWineDir = RootFS.find(activity).getInstalledWineDir()
        val wineDir = File(wineInfo.path)
        val containerPatternFile = File(installedWineDir, "container-pattern-" + wineInfo.fullVersion() + ".tzst")

        if (!wineDir.isDirectory || !containerPatternFile.isFile) {
            AppUtils.showToast(activity, R.string.unable_to_remove_this_wine_version)
            return
        }

        preloaderDialog.show(R.string.removing_wine)
        Executors.newSingleThreadExecutor().execute {
            FileUtils.delete(wineDir)
            FileUtils.delete(containerPatternFile)
            preloaderDialog.closeOnUiThread()
            activity.runOnUiThread(onSuccess)
        }
    }

    private fun removeWine() {
        val context = requireContext()
        val wineInfo = wineInfos.getOrNull(wineVersionIndex) ?: return
        if (wineInfo != WineInfo.MAIN_WINE_INFO) {
            ContentDialog.confirm(context, R.string.do_you_want_to_remove_this_wine_version) {
                removeInstalledWine(wineInfo) { loadWineVersions() }
            }
        }
    }

    private fun reinstallSystemFiles() {
        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_reinstall_system_files) {
            RootFSInstaller.install(requireActivity() as BaseActivity)
        }
    }

    private fun addWineDebugChannel() {
        val context = requireContext()
        val jsonArray = try {
            JSONArray(FileUtils.readString(context, "wine_debug_channels.json"))
        }
        catch (e: JSONException) {
            JSONArray()
        }
        val items = ArrayUtils.toStringArray(jsonArray)
        ContentDialog.showSelectionList(context, R.string.wine_debug_channel, items, true) { positions ->
            val newList = wineDebugChannels.toMutableList()
            for (position in positions) {
                if (!newList.contains(items[position])) newList.add(items[position])
            }
            wineDebugChannels = newList
        }
    }

    private fun resetWineDebugChannels() {
        wineDebugChannels = DEFAULT_WINE_DEBUG_CHANNELS.split(",")
    }

    private fun removeWineDebugChannel(index: Int) {
        val newList = wineDebugChannels.toMutableList()
        if (index in newList.indices) newList.removeAt(index)
        wineDebugChannels = newList
    }

    private fun onEnableBackgroundProtectionChanged(checked: Boolean) {
        enableBackgroundProtection = checked
        if (!checked) enableBackgroundWakelock = false

        val context = requireContext()
        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                val tempId = "permission_trigger"
                NotificationUtils.getInstance(context.applicationContext).createNotificationChannel(context, tempId, "Permission Trigger", NotificationManager.IMPORTANCE_LOW)
                Handler(Looper.getMainLooper()).postDelayed({
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.deleteNotificationChannel(tempId)
                }, 1000)
            }
        }
    }

    private fun onConfirm() {
        val editor = preferences.edit()
        editor.putString("soundfont", soundFontItems.getOrNull(soundFontIndex) ?: "")
        editor.putString("box64_version", StringUtils.parseIdentifier(box64VersionItems.getOrNull(box64VersionIndex)))
        editor.putString("box64_preset", box64Presets.getOrNull(box64PresetIndex)?.id)
        editor.putBoolean("move_cursor_to_touchpoint", moveCursorToTouchpoint)
        editor.putBoolean("capture_pointer_on_external_mouse", capturePointerOnExternalMouse)
        editor.putBoolean("mouse_acceleration", mouseAcceleration)
        editor.putFloat("mouse_acceleration_amount", mouseAccelerationAmount)
        editor.putFloat("cursor_speed", cursorSpeed / 100.0f)
        editor.putFloat("cursor_scale", cursorSize / 100.0f)
        editor.putInt("cursor_color", cpvCursorColor?.getColor() ?: 0xffffff)
        editor.putBoolean("enable_wine_debug", enableWineDebug)
        editor.putInt("box64_logs", box64LogsIndex)
        editor.putBoolean("save_logs_to_file", saveLogsToFile)
        editor.putBoolean("open_android_browser_from_wine", openAndroidBrowserFromWine)
        editor.putBoolean("use_android_clipboard_on_wine", useAndroidClipboardOnWine)
        editor.putBoolean("enable_background_protection", enableBackgroundProtection)
        editor.putBoolean("enable_background_wakelock", enableBackgroundWakelock)
        editor.putBoolean("save_mem_on_run_from_steam", saveMemOnRunFromSteam)

        gamepadPlayerAnchors.forEachIndexed { i, anchor ->
            val config = anchor.tag.toString()
            if (config.isNotEmpty()) editor.putString("gamepad_player$i", config)
            else editor.remove("gamepad_player$i")
        }

        val gamepadModel = gamepadModels.getOrNull(gamepadModelIndex)
        if (gamepadModel != null && gamepadModel.vendorId.toInt() > 1 && gamepadModel.productId.toInt() > 1) {
            editor.putString("gamepad_model", gamepadModel.identifier())
        }
        else editor.remove("gamepad_model")

        editor.putInt("app_theme", appTheme)
        val restartApp = oldLanguageIndex != languageIndex || oldAppTheme != appTheme

        editor.putInt("lc_index", languageIndex)
        editor.putString("midi_input_device", when (midiIndex) {
            0 -> "none"
            1 -> "auto"
            else -> midiItems.getOrNull(midiIndex) ?: "auto"
        })

        val trimmedLogPath = logFile.trim()
        if (trimmedLogPath != defaultLogPath && trimmedLogPath.isNotEmpty()) {
            editor.putString("log_file", trimmedLogPath)
        }
        else editor.remove("log_file")

        if (wineDebugChannels.isNotEmpty()) {
            editor.putString("wine_debug_channels", wineDebugChannels.joinToString(","))
        }
        else if (preferences.contains("wine_debug_channels")) editor.remove("wine_debug_channels")

        if (editor.commit()) {
            if (!restartApp) {
                (requireActivity() as SettingsActivity).navigate(R.id.menu_item_containers)
            }
            else AppUtils.restartActivity(requireActivity())
        }
    }
}

@Composable
private fun SettingsScreen(
    cursorSpeed: Float,
    onCursorSpeedChange: (Float) -> Unit,
    cursorSize: Float,
    onCursorSizeChange: (Float) -> Unit,
    colorPickerView: ColorPickerView,
    moveCursorToTouchpoint: Boolean,
    onMoveCursorToTouchpointChange: (Boolean) -> Unit,
    capturePointerOnExternalMouse: Boolean,
    onCapturePointerOnExternalMouseChange: (Boolean) -> Unit,
    mouseAcceleration: Boolean,
    onMouseAccelerationChange: (Boolean) -> Unit,
    mouseAccelerationAmount: Float,
    onMouseAccelerationAmountChange: (Float) -> Unit,
    gamepadModels: List<String>,
    gamepadModelIndex: Int,
    onGamepadModelSelect: (Int) -> Unit,
    onGamepadPlayerClick: (Int) -> Unit,
    onResetGamepadPlayerConfigs: () -> Unit,
    midiItems: List<String>,
    midiIndex: Int,
    onMidiSelect: (Int) -> Unit,
    soundFontItems: List<String>,
    soundFontIndex: Int,
    onSoundFontSelect: (Int) -> Unit,
    onSoundFontTest: () -> Unit,
    onSoundFontInstall: () -> Unit,
    onSoundFontRemove: () -> Unit,
    languageItems: List<String>,
    languageIndex: Int,
    onLanguageSelect: (Int) -> Unit,
    appTheme: Int,
    onAppThemeChange: (Int) -> Unit,
    openAndroidBrowserFromWine: Boolean,
    onOpenAndroidBrowserFromWineChange: (Boolean) -> Unit,
    useAndroidClipboardOnWine: Boolean,
    onUseAndroidClipboardOnWineChange: (Boolean) -> Unit,
    enableBackgroundProtection: Boolean,
    onEnableBackgroundProtectionChange: (Boolean) -> Unit,
    enableBackgroundWakelock: Boolean,
    onEnableBackgroundWakelockChange: (Boolean) -> Unit,
    saveMemOnRunFromSteam: Boolean,
    onSaveMemOnRunFromSteamChange: (Boolean) -> Unit,
    box64VersionItems: List<String>,
    box64VersionIndex: Int,
    onBox64VersionSelect: (Int) -> Unit,
    onBox64Install: () -> Unit,
    onBox64InstallFromFile: () -> Unit,
    onBox64Remove: () -> Unit,
    box64PresetItems: List<String>,
    box64PresetIndex: Int,
    onBox64PresetSelect: (Int) -> Unit,
    onAddBox64Preset: () -> Unit,
    onEditBox64Preset: () -> Unit,
    onDuplicateBox64Preset: () -> Unit,
    onRemoveBox64Preset: () -> Unit,
    enableWineDebug: Boolean,
    onEnableWineDebugChange: (Boolean) -> Unit,
    wineDebugChannels: List<String>,
    onAddWineDebugChannel: () -> Unit,
    onResetWineDebugChannels: () -> Unit,
    onRemoveWineDebugChannel: (Int) -> Unit,
    box64LogsItems: List<String>,
    box64LogsIndex: Int,
    onBox64LogsSelect: (Int) -> Unit,
    saveLogsToFile: Boolean,
    onSaveLogsToFileChange: (Boolean) -> Unit,
    logFile: String,
    onLogFileChange: (String) -> Unit,
    debugMode: Boolean,
    wineInfoLabels: List<String>,
    wineVersionIndex: Int,
    onWineVersionSelect: (Int) -> Unit,
    onWineInstall: () -> Unit,
    onWineRemove: () -> Unit,
    onReinstallSystemFiles: () -> Unit,
    onConfirm: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WinlatorCard {
                WinlatorGroupTitle(stringResource(R.string.mouse))

                Label(R.string.cursor_speed)
                Slider(
                    value = cursorSpeed,
                    onValueChange = onCursorSpeedChange,
                    valueRange = 10f..200f,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Label(R.string.cursor_size)
                        Slider(
                            value = cursorSize,
                            onValueChange = onCursorSizeChange,
                            valueRange = 100f..200f,
                            steps = 19,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Label(R.string.color)
                        AndroidView(
                            factory = { colorPickerView },
                            modifier = Modifier.width(84.dp),
                        )
                    }
                }

                CheckBoxRow(stringResource(R.string.move_cursor_to_touchpoint), moveCursorToTouchpoint, onMoveCursorToTouchpointChange)
                CheckBoxRow(stringResource(R.string.capture_pointer_on_external_mouse), capturePointerOnExternalMouse, onCapturePointerOnExternalMouseChange)
                CheckBoxRow(stringResource(R.string.mouse_acceleration), mouseAcceleration, onMouseAccelerationChange)
                if (mouseAcceleration) {
                    Label(R.string.acceleration_amount)
                    Slider(
                        value = mouseAccelerationAmount,
                        onValueChange = onMouseAccelerationAmountChange,
                        valueRange = 1.0f..2.0f,
                        steps = 19,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            WinlatorCard {
                WinlatorGroupTitle(stringResource(R.string.game_controllers))

                Label(R.string.gamepad_model)
                DropDown(gamepadModels, gamepadModelIndex, onGamepadModelSelect)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.player),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val gamepadPlayerIcons = intArrayOf(
                            R.drawable.gamepad_player_1,
                            R.drawable.gamepad_player_2,
                            R.drawable.gamepad_player_3,
                            R.drawable.gamepad_player_4,
                        )
                        gamepadPlayerIcons.forEachIndexed { index, iconRes ->
                            ActionIconButton(iconRes, onClick = { onGamepadPlayerClick(index) })
                        }
                        VerticalDivider()
                        ActionIconButton(R.drawable.icon_reset, onClick = onResetGamepadPlayerConfigs)
                    }
                }
            }

            WinlatorCard {
                WinlatorGroupTitle(stringResource(R.string.sound))

                Label(R.string.midi_input_device)
                DropDown(midiItems, midiIndex, onMidiSelect)

                Label(R.string.midi_soundfont)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DropDown(soundFontItems, soundFontIndex, onSoundFontSelect, Modifier.weight(1f))
                    ActionIconButton(R.drawable.icon_piano, onClick = onSoundFontTest)
                    ActionIconButton(R.drawable.icon_install, onClick = onSoundFontInstall)
                    ActionIconButton(R.drawable.icon_remove, onClick = onSoundFontRemove)
                }
            }

            WinlatorCard {
                WinlatorGroupTitle(stringResource(R.string.system))

                Label(R.string.language)
                DropDown(languageItems, languageIndex, onLanguageSelect)

                Label(R.string.theme)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.clickable { onAppThemeChange(SettingsFragment.APP_THEME_LIGHT.toInt()) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = appTheme == SettingsFragment.APP_THEME_LIGHT.toInt(),
                            onClick = { onAppThemeChange(SettingsFragment.APP_THEME_LIGHT.toInt()) },
                        )
                        Text(stringResource(R.string.light), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        modifier = Modifier.clickable { onAppThemeChange(SettingsFragment.APP_THEME_DARK.toInt()) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = appTheme == SettingsFragment.APP_THEME_DARK.toInt(),
                            onClick = { onAppThemeChange(SettingsFragment.APP_THEME_DARK.toInt()) },
                        )
                        Text(stringResource(R.string.dark), color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                CheckBoxRow(stringResource(R.string.open_android_browser_from_wine), openAndroidBrowserFromWine, onOpenAndroidBrowserFromWineChange)
                CheckBoxRow(stringResource(R.string.use_android_clipboard_on_Wine), useAndroidClipboardOnWine, onUseAndroidClipboardOnWineChange)
                CheckBoxRow(stringResource(R.string.enable_background_protection), enableBackgroundProtection, onEnableBackgroundProtectionChange)
                if (enableBackgroundProtection) {
                    CheckBoxRow(
                        text = stringResource(R.string.enable_background_wakelock),
                        checked = enableBackgroundWakelock,
                        onCheckedChange = onEnableBackgroundWakelockChange,
                        startPadding = 24.dp,
                    )
                }
                CheckBoxRow(stringResource(R.string.save_mem_on_run_from_steam), saveMemOnRunFromSteam, onSaveMemOnRunFromSteamChange)
            }

            WinlatorCard {
                WinlatorGroupTitle(stringResource(R.string.advanced))

                Label(R.string.box64_version)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DropDown(box64VersionItems, box64VersionIndex, onBox64VersionSelect, Modifier.weight(1f))
                    var box64InstallMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        ActionIconButton(R.drawable.icon_install, onClick = { box64InstallMenuExpanded = true })
                        DropdownMenu(expanded = box64InstallMenuExpanded, onDismissRequest = { box64InstallMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.open_file)) },
                                onClick = {
                                    box64InstallMenuExpanded = false
                                    onBox64InstallFromFile()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.download_file)) },
                                onClick = {
                                    box64InstallMenuExpanded = false
                                    onBox64Install()
                                },
                            )
                        }
                    }
                    ActionIconButton(R.drawable.icon_remove, onClick = onBox64Remove)
                }

                Label(R.string.box64_preset)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DropDown(box64PresetItems, box64PresetIndex, onBox64PresetSelect, Modifier.weight(1f))
                    ActionIconButton(R.drawable.icon_add, onClick = onAddBox64Preset)
                    ActionIconButton(R.drawable.icon_edit, onClick = onEditBox64Preset)
                    ActionIconButton(R.drawable.icon_duplicate, onClick = onDuplicateBox64Preset)
                    ActionIconButton(R.drawable.icon_remove, onClick = onRemoveBox64Preset)
                }

                CheckBoxRow(stringResource(R.string.enable_wine_debug), enableWineDebug, onEnableWineDebugChange)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionIconButton(R.drawable.icon_add, onClick = onAddWineDebugChannel)
                    ActionIconButton(R.drawable.icon_reset, onClick = onResetWineDebugChannels)
                    wineDebugChannels.forEachIndexed { index, channel ->
                        ChannelChip(channel, onRemove = { onRemoveWineDebugChannel(index) })
                    }
                }

                Label(R.string.box64_logs)
                DropDown(box64LogsItems, box64LogsIndex, onBox64LogsSelect)

                CheckBoxRow(stringResource(R.string.save_logs_to_file), saveLogsToFile, onSaveLogsToFileChange)
                if (saveLogsToFile) {
                    OutlinedTextField(
                        value = logFile,
                        onValueChange = onLogFileChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        singleLine = true,
                    )
                }
            }

            if (debugMode) {
                WinlatorCard {
                    WinlatorGroupTitle(stringResource(R.string.wine_version))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DropDown(wineInfoLabels, wineVersionIndex, onWineVersionSelect, Modifier.weight(1f))
                        ActionIconButton(R.drawable.icon_install, onClick = onWineInstall)
                        ActionIconButton(R.drawable.icon_remove, onClick = onWineRemove)
                    }
                }
            }

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Button(onClick = onReinstallSystemFiles) {
                    Text(stringResource(R.string.reinstall_system_files))
                }
            }
        }

        FloatingActionButton(
            onClick = onConfirm,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
        ) {
            Icon(painterResource(R.drawable.icon_confirm), contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
private fun Label(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun DropDown(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = items.getOrElse(selectedIndex) { "" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            items.forEachIndexed { index, item ->
                DropdownMenuItem(
                    text = { Text(item) },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun ActionIconButton(iconRes: Int, onClick: () -> Unit) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .size(40.dp, 36.dp)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun VerticalDivider() {
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = 28.dp)
            .background(MaterialTheme.colorScheme.outline),
    )
}

@Composable
private fun CheckBoxRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    startPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = startPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChannelChip(channel: String, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channel,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
        )
        Icon(
            painter = painterResource(R.drawable.icon_remove),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(28.dp, 24.dp)
                .clickable(onClick = onRemove),
        )
    }
}