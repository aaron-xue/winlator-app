package com.winlator

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.winlator.core.AppUtils
import com.winlator.core.DefaultVersion
import com.winlator.core.GeneralComponents
import com.winlator.core.MmkvPreferences
import com.winlator.core.Network
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.GamepadKeyHint
import com.winlator.ui.SettingsPaneFocusBridge
import com.winlator.ui.controllerConfirm
import com.winlator.ui.controllerL1
import com.winlator.ui.controllerR1
import com.winlator.ui.controllerX
import com.winlator.ui.controllerY
import com.winlator.ui.requestFocusWhenReady
import com.winlator.ui.winlatorFocusRing
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorGroupTitle
import com.winlator.ui.theme.WinlatorTheme
import kotlinx.coroutines.launch

class ComponentsFragment : Fragment() {
    private val types = listOf(
        GeneralComponents.Type.BOX64,
        GeneralComponents.Type.TURNIP,
        GeneralComponents.Type.DXVK,
        GeneralComponents.Type.VKD3D,
        GeneralComponents.Type.WINED3D,
        GeneralComponents.Type.ADRENOTOOLS_DRIVER,
    )

    private var currentType by mutableStateOf(GeneralComponents.Type.BOX64)
    private val typeStates = linkedMapOf<GeneralComponents.Type, ComponentTypeState>()
    private var darkTheme = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkTheme = MmkvPreferences.getDefault().getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = requireContext()

        types.forEach { typeStates[it] = ComponentTypeState() }
        loadVersions(GeneralComponents.Type.BOX64)
        loadRemote(GeneralComponents.Type.BOX64)

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    val state = typeStates.getValue(currentType)
                    ComponentsScreen(
                        types = types,
                        currentType = currentType,
                        installed = state.installed,
                        remote = state.remote,
                        onTypeSelected = ::selectType,
                        onDownloadItem = ::downloadItem,
                        onRemove = ::remove,
                        onRefresh = ::refresh,
                        onInstallFromFile = ::installFromFile,
                    )
                }
            }
        }
    }

    private fun selectType(type: GeneralComponents.Type) {
        if (type == currentType) return
        currentType = type
        val state = typeStates.getValue(type)
        if (state.installed.isEmpty()) loadVersions(type)
        if (!state.remoteLoaded) loadRemote(type)
    }

    private fun loadVersions(type: GeneralComponents.Type) {
        GeneralComponents.loadVersions(type, controllerFor(type), "", defaultVersion(type))
    }

    private fun loadRemote(type: GeneralComponents.Type) {
        val state = typeStates.getValue(type)
        if (type == GeneralComponents.Type.ADRENOTOOLS_DRIVER) {
            state.remoteLoaded = true
            return
        }
        state.loadingRemote = true
        ComponentsRefreshState.refreshing.value = true
        ComponentsRefreshState.loadFailed.value = false
        viewLifecycleOwner.lifecycleScope.launch {
            val filenames = Network.downloadString(GeneralComponents.getRemoteComponentUrls(type, "index.txt"))
            if (filenames == null) {
                ComponentsRefreshState.loadFailed.value = true
            } else {
                val remote = filenames
                    .split("\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { RemoteComponent(it, GeneralComponents.parseDisplayText(type, it)) }
                    .sortedBy { it.displayName }
                state.remote.clear()
                state.remote.addAll(remote)
                state.remoteLoaded = true
            }
            state.loadingRemote = false
            ComponentsRefreshState.refreshing.value = false
        }
    }

    private fun controllerFor(type: GeneralComponents.Type): TypeController = TypeController(type)

    private fun defaultVersion(type: GeneralComponents.Type): String = when (type) {
        GeneralComponents.Type.BOX64 -> DefaultVersion.BOX64
        GeneralComponents.Type.TURNIP -> DefaultVersion.TURNIP
        GeneralComponents.Type.DXVK -> DefaultVersion.DXVK()
        GeneralComponents.Type.VKD3D -> DefaultVersion.VKD3D
        GeneralComponents.Type.WINED3D -> DefaultVersion.WINED3D
        GeneralComponents.Type.ADRENOTOOLS_DRIVER -> "System"
        else -> ""
    }

    fun installFromFile() {
        val activity = requireActivity()
        val context = requireContext()
        DirectoryPickerDialog.showFile(
            activity = activity,
            title = getString(R.string.install_component),
            allowedExtensions = setOf("tzst", "zip"),
            onSelected = { path ->
                val detectedType = if (path.substringAfterLast('/').endsWith(".zip", ignoreCase = true)) {
                    GeneralComponents.Type.ADRENOTOOLS_DRIVER
                }
                else GeneralComponents.detectComponentTypeFromFile(path)

                if (detectedType == null || detectedType !in types) {
                    AppUtils.showToast(context, R.string.unable_to_install_component)
                    return@showFile
                }
                selectType(detectedType)
                if (detectedType == GeneralComponents.Type.ADRENOTOOLS_DRIVER) {
                    GeneralComponents.installComponentFromFilePath(detectedType, controllerFor(detectedType), defaultVersion(detectedType), path)
                }
                else GeneralComponents.installComponentFromRawFile(detectedType, controllerFor(detectedType), defaultVersion(detectedType), path)
            },
        )
    }

    fun refresh() {
        val type = currentType
        loadVersions(type)
        loadRemote(type)
    }

    private fun downloadItem(filename: String) {
        val type = currentType
        GeneralComponents.downloadComponentFile(type, filename, controllerFor(type), defaultVersion(type))
    }

    private fun remove(identifier: String) {
        val type = currentType
        typeStates.getValue(type).selected = identifier
        GeneralComponents.removeComponent(type, controllerFor(type), identifier, defaultVersion(type))
    }

    private inner class TypeController(private val type: GeneralComponents.Type) : GeneralComponents.ComponentVersionController {
        override fun getContext(): Context = requireContext()

        override fun getSelectedItem(): String = typeStates.getValue(type).selected

        override fun onVersionsChanged(items: ArrayList<String>, selectedItem: String) {
            val state = typeStates.getValue(type)
            state.installed.clear()
            state.installed.addAll(items)
            state.selected = selectedItem
        }
    }

    private class ComponentTypeState {
        val installed = mutableStateListOf<String>()
        val remote = mutableStateListOf<RemoteComponent>()
        var selected by mutableStateOf("")
        var loadingRemote by mutableStateOf(false)
        var remoteLoaded by mutableStateOf(false)
    }
}

object ComponentsRefreshState {
    val refreshing = mutableStateOf(false)
    val loadFailed = mutableStateOf(false)
}

private data class RemoteComponent(val filename: String, val displayName: String)

@Composable
private fun ComponentsScreen(
    types: List<GeneralComponents.Type>,
    currentType: GeneralComponents.Type,
    installed: List<String>,
    remote: List<RemoteComponent>,
    onTypeSelected: (GeneralComponents.Type) -> Unit,
    onDownloadItem: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRefresh: () -> Unit,
    onInstallFromFile: () -> Unit,
) {
    val remoteNotInstalled = remote.filter { item -> installed.none { it.equals(item.displayName, ignoreCase = true) } }
    val currentIndex = types.indexOf(currentType)
    val previousType = types[(currentIndex - 1 + types.size) % types.size]
    val nextType = types[(currentIndex + 1) % types.size]

    Box(
        Modifier
            .fillMaxSize()
            .controllerL1 { onTypeSelected(previousType) }
            .controllerR1 { onTypeSelected(nextType) }
            .controllerX { onRefresh() }
            .controllerY { onInstallFromFile() },
    ) {
        val firstItemFocus = remember { FocusRequester() }
        val focusRightRequest = SettingsPaneFocusBridge.focusRightRequest.value
        LaunchedEffect(focusRightRequest) {
            if (focusRightRequest > 0) {
                firstItemFocus.requestFocusWhenReady()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GamepadKeyHint("L1")
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    types.forEachIndexed { index, type ->
                        TypeChip(
                            title = typeDisplayName(type),
                            selected = type == currentType,
                            onClick = { onTypeSelected(type) },
                            focusRequester = if (index == 0) firstItemFocus else null,
                        )
                    }
                }
                GamepadKeyHint("R1")
            }

            WinlatorCard {
                WinlatorGroupTitle(typeDisplayName(currentType))

                if (installed.isEmpty() && remoteNotInstalled.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_items_to_display),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    installed.forEach { name ->
                        ComponentRow(
                            name = name,
                            installed = true,
                            removable = !GeneralComponents.isBuiltinComponent(currentType, name),
                            onRemove = { onRemove(name) },
                            onDownload = {},
                        )
                    }
                    remoteNotInstalled.forEach { item ->
                        ComponentRow(
                            name = item.displayName,
                            installed = false,
                            removable = false,
                            onRemove = {},
                            onDownload = { onDownloadItem(item.filename) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeChip(title: String, selected: Boolean, onClick: () -> Unit, focusRequester: FocusRequester? = null) {
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Text(
        text = title,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
            .winlatorFocusRing(interactionSource, shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun ComponentRow(
    name: String,
    installed: Boolean,
    removable: Boolean,
    onRemove: () -> Unit,
    onDownload: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (installed) {
            Text(
                text = stringResource(R.string.installed),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
            if (removable) {
                val removeShape = RoundedCornerShape(8.dp)
                val removeInteractionSource = remember { MutableInteractionSource() }
                Icon(
                    painter = painterResource(R.drawable.icon_remove),
                    contentDescription = stringResource(R.string.remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(removeShape)
                        .winlatorFocusRing(removeInteractionSource, removeShape)
                        .clickable(interactionSource = removeInteractionSource, indication = null, onClick = onRemove)
                        .controllerConfirm { onRemove() }
                        .padding(8.dp),
                )
            }
        } else {
            DownloadButton(onClick = onDownload)
        }
    }
}

@Composable
private fun DownloadButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), shape)
            .winlatorFocusRing(interactionSource, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.download),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
fun RefreshButton(onClick: () -> Unit) {
    val refreshing = ComponentsRefreshState.refreshing.value
    val loadFailed = ComponentsRefreshState.loadFailed.value
    val tint = if (loadFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick, enabled = !refreshing)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.5.dp,
                color = tint,
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.icon_refresh),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.refresh),
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun InstallFromFileButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.30f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_install),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.install_from_file),
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun typeDisplayName(type: GeneralComponents.Type): String = when (type) {
    GeneralComponents.Type.BOX64 -> "Box64"
    GeneralComponents.Type.TURNIP -> "Turnip"
    GeneralComponents.Type.DXVK -> "DXVK"
    GeneralComponents.Type.VKD3D -> "VKD3D"
    GeneralComponents.Type.WINED3D -> "WineD3D"
    GeneralComponents.Type.ADRENOTOOLS_DRIVER -> "Adrenotools Driver"
    else -> type.name
}