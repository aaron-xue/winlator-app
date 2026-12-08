package com.winlator

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Environment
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.winlator.contentdialog.ContentDialog
import com.winlator.core.AppUtils
import com.winlator.core.FileUtils
import com.winlator.core.HttpUtils
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.inputcontrols.ExternalController
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.widget.InputControlsView
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class InputControlsFragment(private val selectedProfileId: Int) : Fragment() {
    companion object {
        private const val INPUT_CONTROLS_URL = "https://raw.githubusercontent.com/brunodev85/winlator/main/input_controls/%s"
    }

    private lateinit var manager: InputControlsManager
    private var currentProfile by mutableStateOf<ControlsProfile?>(null)
    private var profiles by mutableStateOf<List<ControlsProfile>>(emptyList())
    private var controllers by mutableStateOf<List<ExternalController>>(emptyList())
    private var importProfileCallback: ((ControlsProfile) -> Unit)? = null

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
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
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
                        onImportDownload = ::downloadProfileList,
                        onExportProfile = ::exportProfile,
                        onOpenControlsEditor = ::openControlsEditor,
                        onControllerClick = ::openControllerBindings,
                        onControllerRemove = ::removeController,
                        onCursorSpeedChanged = ::onCursorSpeedChanged,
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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == MainActivity.OPEN_FILE_REQUEST_CODE.toInt() && resultCode == Activity.RESULT_OK) {
            try {
                val importedProfile = manager.importProfile(JSONObject(FileUtils.readString(requireContext(), data?.data)))
                importProfileCallback?.invoke(importedProfile)
            }
            catch (e: Exception) {
                AppUtils.showToast(requireContext(), R.string.unable_to_import_profile)
            }
            importProfileCallback = null
        }
    }

    private fun selectProfile(profile: ControlsProfile?) {
        currentProfile = profile
        controllers = loadControllers()
    }

    private fun addProfile() {
        val context = requireContext()
        ContentDialog.prompt(context, R.string.profile_name, null) { name ->
            currentProfile = manager.createProfile(name)
            profiles = manager.getProfiles()
            controllers = loadControllers()
        }
    }

    private fun editProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            ContentDialog.prompt(context, R.string.profile_name, profile.name) { name ->
                profile.name = name
                profile.save()
                profiles = manager.getProfiles()
            }
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun duplicateProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            ContentDialog.confirm(context, R.string.do_you_want_to_duplicate_this_profile) {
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
            ContentDialog.confirm(context, R.string.do_you_want_to_remove_this_profile) {
                manager.removeProfile(profile)
                currentProfile = null
                profiles = manager.getProfiles()
                controllers = loadControllers()
            }
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
    }

    private fun openProfileFile() {
        importProfileCallback = { importedProfile ->
            currentProfile = importedProfile
            profiles = manager.getProfiles()
            controllers = loadControllers()
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        requireActivity().startActivityFromFragment(this, intent, MainActivity.OPEN_FILE_REQUEST_CODE.toInt())
    }

    private fun downloadSelectedProfiles(items: Array<String>, positions: ArrayList<Int>) {
        val activity = requireActivity() as MainActivity
        activity.preloaderDialog.show(R.string.downloading_file)
        currentProfile = null
        val processedItemCount = AtomicInteger()

        for (position in positions) {
            HttpUtils.download(String.format(INPUT_CONTROLS_URL, items[position])) { content ->
                try {
                    if (content != null) manager.importProfile(JSONObject(content))
                }
                catch (e: JSONException) {}
                if (processedItemCount.incrementAndGet() == positions.size) {
                    activity.runOnUiThread {
                        activity.preloaderDialog.close()
                        profiles = manager.getProfiles()
                        controllers = loadControllers()
                    }
                }
            }
        }
    }

    private fun downloadProfileList() {
        val activity = requireActivity() as MainActivity
        activity.preloaderDialog.show(R.string.loading)
        HttpUtils.download(String.format(INPUT_CONTROLS_URL, "index.txt")) { content ->
            activity.runOnUiThread {
                activity.preloaderDialog.close()
                if (content != null) {
                    val items = content.split("\n").toTypedArray()
                    ContentDialog.showSelectionList(activity, R.string.import_profile, items, true) { positions ->
                        if (positions.isNotEmpty()) {
                            ContentDialog.confirm(activity, R.string.do_you_want_to_download_the_selected_profiles) {
                                downloadSelectedProfiles(items, positions)
                            }
                        }
                    }
                }
                else AppUtils.showToast(activity, R.string.a_network_error_occurred)
            }
        }
    }

    private fun exportProfile() {
        val context = requireContext()
        val profile = currentProfile
        if (profile != null) {
            val exportedFile = manager.exportProfile(profile)
            if (exportedFile != null) {
                val path = exportedFile.path.substring(exportedFile.path.indexOf(Environment.DIRECTORY_DOWNLOADS))
                AppUtils.showToast(context, context.getString(R.string.profile_exported_to) + " " + path)
            }
        }
        else AppUtils.showToast(context, R.string.no_profile_selected)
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
        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_remove_this_controller) {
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
    onImportDownload: () -> Unit,
    onExportProfile: () -> Unit,
    onOpenControlsEditor: () -> Unit,
    onControllerClick: (ExternalController) -> Unit,
    onControllerRemove: (ExternalController) -> Unit,
    onCursorSpeedChanged: (Float) -> Unit,
    onOverlayOpacityChanged: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
            )
        }

        WinlatorCard {
            WinlatorGroupTitle(stringResource(R.string.mouse))

            Text(
                text = stringResource(R.string.cursor_speed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            var cursorSpeed by remember(currentProfile) { mutableStateOf((currentProfile?.getCursorSpeed() ?: 1f) * 100f) }
            Slider(
                value = cursorSpeed,
                onValueChange = { cursorSpeed = it },
                valueRange = 10f..250f,
                onValueChangeFinished = { onCursorSpeedChanged(cursorSpeed) },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.overlay_opacity),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            var overlayOpacity by remember { mutableStateOf(initialOverlayOpacity) }
            Slider(
                value = overlayOpacity,
                onValueChange = { overlayOpacity = it },
                valueRange = 10f..100f,
                steps = 17,
                onValueChangeFinished = { onOverlayOpacityChanged(overlayOpacity) },
                modifier = Modifier.fillMaxWidth(),
            )

            CheckBoxRow(
                text = stringResource(R.string.disable_mouse_input),
                checked = currentProfile?.isDisableMouseInput ?: false,
                onCheckedChange = { checked ->
                    currentProfile?.let {
                        it.setDisableMouseInput(checked)
                        it.save()
                    }
                },
            )

            CheckBoxRow(
                text = stringResource(R.string.hide_mouse_cursor),
                checked = currentProfile?.isHideMouseCursor ?: false,
                enabled = currentProfile != null,
                onCheckedChange = { checked ->
                    currentProfile?.let {
                        it.setHideMouseCursor(checked)
                        it.save()
                    }
                },
            )
        }

        WinlatorCard {
            Row(Modifier.fillMaxWidth()) {
                var importMenuExpanded by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { importMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_profile))
                    }
                    DropdownMenu(
                        expanded = importMenuExpanded,
                        onDismissRequest = { importMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_file)) },
                            leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_folder_open), null) },
                            onClick = { importMenuExpanded = false; onImportOpenFile() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.download_file)) },
                            leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_download), null) },
                            onClick = { importMenuExpanded = false; onImportDownload() },
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onExportProfile,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.export_profile))
                }
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onOpenControlsEditor,
                modifier = Modifier
                    .width(240.dp)
                    .align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.controls_editor))
            }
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
) {
    var profileMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                    .clickable { profileMenuExpanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentProfile?.name ?: "-- ${stringResource(R.string.select_profile)} --",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = profileMenuExpanded,
                onDismissRequest = { profileMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("-- ${stringResource(R.string.select_profile)} --") },
                    onClick = { profileMenuExpanded = false; onProfileSelected(null) },
                )
                profiles.forEach { profile ->
                    DropdownMenuItem(
                        text = { Text(profile.name) },
                        onClick = { profileMenuExpanded = false; onProfileSelected(profile) },
                    )
                }
            }
        }

        ActionIconButton(R.drawable.icon_add, onAddProfile)
        ActionIconButton(R.drawable.icon_edit, onEditProfile)
        ActionIconButton(R.drawable.icon_duplicate, onDuplicateProfile)
        ActionIconButton(R.drawable.icon_remove, onRemoveProfile)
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
private fun CheckBoxRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ControllerListItem(
    controller: ExternalController,
    bindingsText: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                color = MaterialTheme.colorScheme.primary,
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(40.dp, 36.dp)
                    .clickable(onClick = onRemove),
            )
        }
    }
}