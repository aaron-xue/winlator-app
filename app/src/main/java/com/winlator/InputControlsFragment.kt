package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import com.winlator.core.MmkvPreferences
import com.winlator.contentdialog.ComposeConfirmDialog
import com.winlator.contentdialog.TextPromptDialog
import com.winlator.core.AppUtils
import com.winlator.core.FileUtils
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.inputcontrols.ExternalController
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.WinlatorActionIconButton
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorCheckBoxRow
import com.winlator.ui.WinlatorColorPicker
import com.winlator.ui.WinlatorDimens
import com.winlator.ui.WinlatorDropdown
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.SettingsPaneFocusBridge
import com.winlator.ui.requestFocusWhenReady
import com.winlator.ui.WinlatorOutlinedButton
import com.winlator.ui.WinlatorSlider
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.widget.InputControlsView
import org.json.JSONObject
import java.io.File
import java.util.Locale

class InputControlsFragment(private val selectedProfileId: Int) : Fragment() {
    private lateinit var manager: InputControlsManager
    private var currentProfile by mutableStateOf<ControlsProfile?>(null)
    private var profiles by mutableStateOf<List<ControlsProfile>>(emptyList())
    private var controllers by mutableStateOf<List<ExternalController>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(false)
        manager = InputControlsManager(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.input_controls)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        currentProfile = if (selectedProfileId > 0) manager.getProfile(selectedProfileId) else null
        profiles = manager.getProfiles()
        controllers = loadControllers()

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    InputControlsScreen(
                        currentProfile = currentProfile,
                        profiles = profiles,
                        controllers = controllers,
                        initialOverlayOpacity = preferences.getFloat("overlay_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY) * 100f,
                        onProfileSelected = ::selectProfile,
                        onAddProfile = ::addProfile,
                        onEditProfile = ::editProfile,
                        onDuplicateProfile = ::duplicateProfile,
                        onRemoveProfile = ::removeProfile,
                        onImportOpenFile = ::openProfileFile,
                        onExportProfile = ::exportProfile,
                        onOpenControlsEditor = ::openControlsEditor,
                        onControllerClick = ::openControllerBindings,
                        onControllerRemove = ::removeController,
                        onCursorSpeedChanged = ::onCursorSpeedChanged,
                        onCursorScaleChanged = ::onCursorScaleChanged,
                        onCursorColorChanged = ::onCursorColorChanged,
                        onMoveCursorToTouchpointChanged = ::onMoveCursorToTouchpointChanged,
                        onCapturePointerOnExternalMouseChanged = ::onCapturePointerOnExternalMouseChanged,
                        onMouseAccelerationChanged = ::onMouseAccelerationChanged,
                        onMouseAccelerationAmountChanged = ::onMouseAccelerationAmountChanged,
                        onOverlayOpacityChanged = { value ->
                            preferences.edit().putFloat("overlay_opacity", value / 100f).apply()
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controllers = loadControllers()
    }

    private fun selectProfile(profile: ControlsProfile?) {
        currentProfile = profile
        controllers = loadControllers()
    }

    private fun addProfile() {
        val context = requireContext()
        TextPromptDialog(requireView(), context.getString(R.string.profile_name), null) { name ->
            currentProfile = manager.createProfile(name)
            profiles = manager.getProfiles()
            controllers = loadControllers()
        }.show()
    }

    private fun editProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            TextPromptDialog(requireView(), context.getString(R.string.profile_name), profile.name) { name ->
                profile.name = name
                profile.save()
                profiles = manager.getProfiles()
            }.show()
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun duplicateProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            ComposeConfirmDialog.show(context, R.string.do_you_want_to_duplicate_this_profile) {
                currentProfile = manager.duplicateProfile(profile)
                profiles = manager.getProfiles()
                controllers = loadControllers()
            }
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun removeProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            ComposeConfirmDialog.show(context, R.string.do_you_want_to_remove_this_profile) {
                manager.removeProfile(profile)
                currentProfile = null
                profiles = manager.getProfiles()
                controllers = loadControllers()
            }
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun openProfileFile() {
        val context = requireContext()
        DirectoryPickerDialog.showFile(
            activity = requireActivity(),
            title = context.getString(R.string.import_profile),
            allowedExtensions = setOf("icp"),
            onSelected = { path ->
                try {
                    val importedProfile = manager.importProfile(JSONObject(FileUtils.readString(File(path))))
                    currentProfile = importedProfile
                    profiles = manager.getProfiles()
                    controllers = loadControllers()
                }
                catch (e: Exception) {
                    AppUtils.showToast(context, R.string.unable_to_import_profile)
                }
            },
        )
    }

    private fun exportProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile == null) {
            AppUtils.showToast(context, R.string.no_profile_selected)
            return
        }
        DirectoryPickerDialog.show(
            activity = requireActivity(),
            title = context.getString(R.string.export_profile),
            onSelected = { dirPath ->
                val exportedFile = manager.exportProfile(profile, File(dirPath))
                if (exportedFile != null) {
                    AppUtils.showToast(context, context.getString(R.string.profile_exported_to) + " " + exportedFile.path)
                }
            },
        )
    }

    private fun openControlsEditor() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            val intent = Intent(context, ControlsEditorActivity::class.java)
            intent.putExtra("profile_id", profile.id)
            context.startActivity(intent)
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun openControllerBindings(controller: ExternalController) {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            val intent = Intent(context, ExternalControllerBindingsActivity::class.java)
            intent.putExtra("profile_id", profile.id)
            intent.putExtra("controller_id", controller.id)
            context.startActivity(intent)
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun removeController(controller: ExternalController) {
        ComposeConfirmDialog.show(requireContext(), R.string.do_you_want_to_remove_this_controller) {
            currentProfile?.removeController(controller)
            currentProfile?.save()
            controllers = loadControllers()
        }
    }

    private fun onCursorSpeedChanged(percent: Float) {
        currentProfile?.let {
            it.setCursorSpeed(Math.round(percent) / 100f)
            it.save()
        }
    }

    private fun onCursorScaleChanged(percent: Float) {
        currentProfile?.let {
            it.setCursorScale(percent / 100f)
            it.save()
        }
    }

    private fun onCursorColorChanged(color: Int) {
        currentProfile?.let {
            it.setCursorColor(color)
            it.save()
        }
    }

    private fun onMoveCursorToTouchpointChanged(enabled: Boolean) {
        currentProfile?.let {
            it.setMoveCursorToTouchpoint(enabled)
            it.save()
        }
    }

    private fun onCapturePointerOnExternalMouseChanged(enabled: Boolean) {
        currentProfile?.let {
            it.setCapturePointerOnExternalMouse(enabled)
            it.save()
        }
    }

    private fun onMouseAccelerationChanged(enabled: Boolean) {
        currentProfile?.let {
            it.setMouseAcceleration(enabled)
            it.save()
        }
    }

    private fun onMouseAccelerationAmountChanged(value: Float) {
        currentProfile?.let {
            it.setMouseAccelerationAmount(value)
            it.save()
        }
    }

    private fun loadControllers(): List<ExternalController> {
        val connectedControllers = ExternalController.getControllers()
        val result = ArrayList<ExternalController>()
        currentProfile?.loadControllers()?.let { result.addAll(it) }
        for (controller in connectedControllers) {
            if (!result.contains(controller)) result.add(controller)
        }
        return result
    }
}

private val cursorColorPalette = listOf(0xffffff, 0x000000, 0x651fff, 0xffea00, 0xff9100, 0xf50057, 0x00b0ff, 0x1de9b6)

@Composable
private fun InputControlsScreen(
    currentProfile: ControlsProfile?,
    profiles: List<ControlsProfile>,
    controllers: List<ExternalController>,
    initialOverlayOpacity: Float,
    onProfileSelected: (ControlsProfile?) -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: () -> Unit,
    onDuplicateProfile: () -> Unit,
    onRemoveProfile: () -> Unit,
    onImportOpenFile: () -> Unit,
    onExportProfile: () -> Unit,
    onOpenControlsEditor: () -> Unit,
    onControllerClick: (ExternalController) -> Unit,
    onControllerRemove: (ExternalController) -> Unit,
    onCursorSpeedChanged: (Float) -> Unit,
    onCursorScaleChanged: (Float) -> Unit,
    onCursorColorChanged: (Int) -> Unit,
    onMoveCursorToTouchpointChanged: (Boolean) -> Unit,
    onCapturePointerOnExternalMouseChanged: (Boolean) -> Unit,
    onMouseAccelerationChanged: (Boolean) -> Unit,
    onMouseAccelerationAmountChanged: (Float) -> Unit,
    onOverlayOpacityChanged: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val firstItemFocus = remember { FocusRequester() }
        val focusRightRequest = SettingsPaneFocusBridge.focusRightRequest.value
        LaunchedEffect(focusRightRequest) {
            if (focusRightRequest > 0) {
                firstItemFocus.requestFocusWhenReady()
            }
        }

        WinlatorCard {
            WinlatorGroupTitle(stringResource(R.string.profile))

            ProfileRow(
                currentProfile = currentProfile,
                profiles = profiles,
                onProfileSelected = onProfileSelected,
                onAddProfile = onAddProfile,
                onEditProfile = onEditProfile,
                onDuplicateProfile = onDuplicateProfile,
                onRemoveProfile = onRemoveProfile,
                focusRequester = firstItemFocus,
            )
        }

        WinlatorCard {
            Row(Modifier.fillMaxWidth()) {
                WinlatorOutlinedButton(
                    text = stringResource(R.string.import_profile),
                    onClick = onImportOpenFile,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(WinlatorDimens.InlineSpacing))
                WinlatorOutlinedButton(
                    text = stringResource(R.string.export_profile),
                    onClick = onExportProfile,
                    modifier = Modifier.weight(1f),
                    enabled = currentProfile != null,
                )
            }

            Spacer(Modifier.height(8.dp))

            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                WinlatorOutlinedButton(
                    text = stringResource(R.string.controls_editor),
                    onClick = onOpenControlsEditor,
                    enabled = currentProfile != null,
                )
            }
        }

        WinlatorCard {
            WinlatorGroupTitle(stringResource(R.string.mouse))

            Text(
                text = stringResource(R.string.cursor_speed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            var cursorSpeed by remember(currentProfile) { mutableStateOf((currentProfile?.getCursorSpeed() ?: 1f) * 100f) }
            WinlatorSlider(
                value = cursorSpeed,
                onValueChange = { cursorSpeed = it },
                valueRange = 10f..250f,
                onValueChangeFinished = { onCursorSpeedChanged(cursorSpeed) },
                modifier = Modifier.fillMaxWidth(),
                enabled = currentProfile != null,
            )

            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cursor_size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    var cursorScale by remember(currentProfile) { mutableStateOf((currentProfile?.getCursorScale() ?: 1f) * 100f) }
                    WinlatorSlider(
                        value = cursorScale,
                        onValueChange = { cursorScale = it },
                        valueRange = 100f..200f,
                        steps = 19,
                        onValueChangeFinished = { onCursorScaleChanged(cursorScale) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = currentProfile != null,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.color),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    var cursorColor by remember(currentProfile) { mutableStateOf(currentProfile?.getCursorColor() ?: 0xffffff) }
                    WinlatorColorPicker(
                        color = cursorColor,
                        onColorChange = { color ->
                            cursorColor = color
                            onCursorColorChanged(color)
                        },
                        palette = cursorColorPalette,
                        modifier = Modifier.width(84.dp),
                        enabled = currentProfile != null,
                    )
                }
            }

            Text(
                text = stringResource(R.string.overlay_opacity),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            var overlayOpacity by remember { mutableStateOf(initialOverlayOpacity) }
            WinlatorSlider(
                value = overlayOpacity,
                onValueChange = { overlayOpacity = it },
                valueRange = 10f..100f,
                steps = 17,
                onValueChangeFinished = { onOverlayOpacityChanged(overlayOpacity) },
                modifier = Modifier.fillMaxWidth(),
                enabled = currentProfile != null,
            )

            var moveCursorToTouchpoint by remember(currentProfile) { mutableStateOf(currentProfile?.isMoveCursorToTouchpoint ?: false) }
            CheckBoxRow(
                text = stringResource(R.string.move_cursor_to_touchpoint),
                checked = moveCursorToTouchpoint,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    moveCursorToTouchpoint = checked
                    onMoveCursorToTouchpointChanged(checked)
                },
            )

            var capturePointerOnExternalMouse by remember(currentProfile) { mutableStateOf(currentProfile?.isCapturePointerOnExternalMouse ?: true) }
            CheckBoxRow(
                text = stringResource(R.string.capture_pointer_on_external_mouse),
                checked = capturePointerOnExternalMouse,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    capturePointerOnExternalMouse = checked
                    onCapturePointerOnExternalMouseChanged(checked)
                },
            )

            var mouseAcceleration by remember(currentProfile) { mutableStateOf(currentProfile?.isMouseAcceleration ?: false) }
            CheckBoxRow(
                text = stringResource(R.string.mouse_acceleration),
                checked = mouseAcceleration,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    mouseAcceleration = checked
                    onMouseAccelerationChanged(checked)
                },
            )

            if (mouseAcceleration) {
                Text(
                    text = stringResource(R.string.acceleration_amount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                var mouseAccelerationAmount by remember(currentProfile) { mutableStateOf(currentProfile?.getMouseAccelerationAmount() ?: 1.5f) }
                WinlatorSlider(
                    value = mouseAccelerationAmount,
                    onValueChange = { mouseAccelerationAmount = it },
                    valueRange = 1.0f..2.0f,
                    steps = 19,
                    onValueChangeFinished = { onMouseAccelerationAmountChanged(mouseAccelerationAmount) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = currentProfile != null,
                )
            }

            var disableMouseInput by remember(currentProfile) { mutableStateOf(currentProfile?.isDisableMouseInput ?: false) }
            CheckBoxRow(
                text = stringResource(R.string.disable_mouse_input),
                checked = disableMouseInput,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    disableMouseInput = checked
                    currentProfile?.let {
                        it.setDisableMouseInput(checked)
                        it.save()
                    }
                },
            )

            var hideMouseCursor by remember(currentProfile) { mutableStateOf(currentProfile?.isHideMouseCursor ?: false) }
            CheckBoxRow(
                text = stringResource(R.string.hide_mouse_cursor),
                checked = hideMouseCursor,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    hideMouseCursor = checked
                    currentProfile?.let {
                        it.setHideMouseCursor(checked)
                        it.save()
                    }
                },
            )

            var simTouchScreen by remember(currentProfile) { mutableStateOf(currentProfile?.isSimTouchScreen ?: false) }
            CheckBoxRow(
                text = stringResource(R.string.simulate_touch_screen),
                checked = simTouchScreen,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    simTouchScreen = checked
                    currentProfile?.let {
                        it.setSimTouchScreen(checked)
                        it.save()
                    }
                },
            )
        }

        WinlatorCard {
            WinlatorGroupTitle(stringResource(R.string.external_controllers))

            if (controllers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.no_items_to_display),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else {
                val bindingsText = stringResource(R.string.bindings).lowercase(Locale.ENGLISH)
                controllers.forEach { controller ->
                    ControllerListItem(
                        controller = controller,
                        bindingsText = bindingsText,
                        enabled = currentProfile != null,
                        onClick = { onControllerClick(controller) },
                        onRemove = { onControllerRemove(controller) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    currentProfile: ControlsProfile?,
    profiles: List<ControlsProfile>,
    onProfileSelected: (ControlsProfile?) -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: () -> Unit,
    onDuplicateProfile: () -> Unit,
    onRemoveProfile: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val placeholder = "-- ${stringResource(R.string.select_profile)} --"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WinlatorDropdown(
            items = listOf(placeholder) + profiles.map { it.name },
            selectedIndex = currentProfile?.let { p ->
                val index = profiles.indexOfFirst { it.id == p.id }
                if (index >= 0) index + 1 else 0
            } ?: 0,
            onSelect = { index ->
                onProfileSelected(if (index == 0) null else profiles[index - 1])
            },
            modifier = Modifier.weight(1f).then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
            ),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(WinlatorDimens.InlineSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIconButton(R.drawable.icon_add, onClick = onAddProfile)
            ActionIconButton(R.drawable.icon_edit, enabled = currentProfile != null, onClick = onEditProfile)
            ActionIconButton(R.drawable.icon_duplicate, enabled = currentProfile != null, onClick = onDuplicateProfile)
            ActionIconButton(R.drawable.icon_remove, enabled = currentProfile != null, onClick = onRemoveProfile)
        }
    }
}

@Composable
private fun ActionIconButton(iconRes: Int, enabled: Boolean = true, onClick: () -> Unit) {
    WinlatorActionIconButton(iconRes = iconRes, onClick = onClick, enabled = enabled)
}

@Composable
private fun CheckBoxRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    WinlatorCheckBoxRow(
        text = text,
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
    )
}

@Composable
private fun ControllerListItem(
    controller: ExternalController,
    bindingsText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_gamepad),
            contentDescription = null,
            tint = if (controller.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(36.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = controller.name,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${controller.controllerBindingCount} $bindingsText",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (controller.controllerBindingCount > 0) {
            Icon(
                painter = painterResource(R.drawable.icon_remove),
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                modifier = Modifier
                    .size(40.dp, 36.dp)
                    .clickable(enabled = enabled, onClick = onRemove),
            )
        }
    }
}