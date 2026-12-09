package com.winlator

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.container.Shortcut
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.ShortcutSettingsDialog
import com.winlator.core.AppUtils
import com.winlator.core.ArrayUtils
import com.winlator.core.FileUtils
import com.winlator.core.PreloaderDialog
import com.winlator.core.UnitUtils
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.WinlatorCard
import com.winlator.ui.theme.WinlatorTheme
import java.io.File
import java.util.Stack
import java.util.concurrent.Executors
import kotlin.math.max

class ShortcutsFragment : Fragment() {
    enum class ViewStyle { LIST, GRID }

    private lateinit var preloaderDialog: PreloaderDialog
    private lateinit var preferences: SharedPreferences
    private lateinit var manager: ContainerManager
    private var clipboard: Clipboard? = null
    private var currentViewStyle by mutableStateOf(ViewStyle.GRID)
    private val folderStack = Stack<Shortcut>()

    private var itemsList by mutableStateOf<List<Shortcut>>(emptyList())
    private var showPasteButton by mutableStateOf(false)
    private var showAddShortcutDialog by mutableStateOf(false)

    private class Clipboard(
        var targetDir: File?,
        val files: Array<File>,
        val cutMode: Boolean,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
        preloaderDialog = PreloaderDialog(requireActivity())
        preferences = PreferenceManager.getDefaultSharedPreferences(requireActivity())
        manager = ContainerManager(requireActivity())
        currentViewStyle = ViewStyle.valueOf(preferences.getString("shortcuts_view_style", "GRID")!!)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    FileManagerContent()
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.shortcuts)
        refreshContent()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.shortcuts_menu, menu)
        refreshViewStyleMenuItem(menu.findItem(R.id.menu_item_view_style))
    }

    fun refreshContent() {
        itemsList = loadItems()
    }

    private fun loadItems(): List<Shortcut> {
        val selectedFolder = if (folderStack.isNotEmpty()) folderStack.peek() else null
        return manager.loadShortcuts(selectedFolder)
    }

    @Composable
    private fun FileManagerContent() {
        Box(Modifier.fillMaxSize()) {
            if (itemsList.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_items_to_display),
                    fontSize = 24.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else if (currentViewStyle == ViewStyle.LIST) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(itemsList) { item -> ItemView(item, ViewStyle.LIST) }
                }
            }
            else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridSpanCount()),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(itemsList) { item -> ItemView(item, ViewStyle.GRID) }
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showPasteButton) {
                    FloatingActionButton(
                        onClick = { pasteFiles() },
                        containerColor = MaterialTheme.colorScheme.primary,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.icon_paste),
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
                FloatingActionButton(
                    onClick = { addShortcut() },
                    containerColor = MaterialTheme.colorScheme.primary,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_add),
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }

            if (showAddShortcutDialog) {
                AddShortcutDialog(onDismiss = { showAddShortcutDialog = false })
            }
        }
    }

    private fun gridSpanCount(): Int {
        return max(2, (AppUtils.getScreenWidth() / UnitUtils.dpToPx(200f)).toInt())
    }

    fun onBackPressed(): Boolean {
        clearClipboard()
        return onOptionsMenuClicked()
    }

    fun onOptionsMenuClicked(): Boolean {
        if (folderStack.isNotEmpty()) {
            folderStack.pop()
            refreshContent()
            if (folderStack.isEmpty()) {
                val actionBar = (requireActivity() as AppCompatActivity).supportActionBar
                actionBar?.setHomeAsUpIndicator(R.drawable.icon_settings)
                actionBar?.title = getString(R.string.shortcuts)
            }
            return true
        }
        return false
    }

    fun onOrientationChanged() {
        refreshContent()
    }

    private fun refreshViewStyleMenuItem(menuItem: MenuItem) {
        if (currentViewStyle == ViewStyle.LIST) menuItem.setIcon(R.drawable.icon_action_bar_grid)
        else menuItem.setIcon(R.drawable.icon_action_bar_list)
    }

    private fun setViewStyle(viewStyle: ViewStyle) {
        currentViewStyle = viewStyle
        refreshContent()
    }

    private fun instantiateClipboard(files: Array<File>, cutMode: Boolean) {
        clipboard = Clipboard(null, files, cutMode)
        showPasteButton = true
    }

    private fun instantiateClipboard(shortcut: Shortcut, cutMode: Boolean) {
        clearClipboard()
        var files = arrayOf(File(shortcut.file.parentFile, shortcut.file.name))
        if (shortcut.file.isFile && !shortcut.isLinkPath()) {
            val linkFile = shortcut.getLinkFile()
            files = ArrayUtils.concat(files, arrayOf(File(linkFile.parentFile, linkFile.name)))
        }

        instantiateClipboard(files, cutMode)
    }

    private fun pasteFiles() {
        if (folderStack.isEmpty()) {
            clearClipboard()
            AppUtils.showToast(requireContext(), R.string.you_cannot_paste_files_here)
            return
        }

        clipboard?.targetDir = folderStack.peek().file

        val clip = clipboard ?: return
        val activity = requireActivity()
        for (file in clip.files) {
            val targetFile = File(clip.targetDir, file.name)
            if (targetFile.exists()) {
                AppUtils.showToast(activity, R.string.there_already_file_with_that_name)
                return
            }
        }

        preloaderDialog.show(R.string.copying_files)
        Executors.newSingleThreadExecutor().execute {
            for (originFile in clip.files) {
                if (originFile.exists()) {
                    val targetFile = File(clip.targetDir, originFile.name)
                    if (FileUtils.copy(originFile, targetFile) && clip.cutMode) FileUtils.delete(originFile)
                }
            }
            activity.runOnUiThread {
                clearClipboard()
                refreshContent()
                preloaderDialog.close()
            }
        }
    }

    private fun clearClipboard() {
        if (clipboard != null) {
            clipboard = null
            showPasteButton = false
        }
    }

    private fun addShortcut() {
        if (manager.containers.isEmpty()) {
            AppUtils.showToast(requireContext(), R.string.file_manager_no_containers)
            return
        }
        showAddShortcutDialog = true
    }

    @Composable
    private fun AddShortcutDialog(onDismiss: () -> Unit) {
        val activity = requireActivity() as BaseActivity
        val containers = manager.containers
        val folderContainer = if (folderStack.isNotEmpty()) folderStack.peek().container else null

        var selectedExePath by remember { mutableStateOf<String?>(null) }
        var gameName by remember { mutableStateOf("") }
        var selectedContainer by remember { mutableStateOf(folderContainer ?: containers.firstOrNull()) }
        var containerMenuExpanded by remember { mutableStateOf(false) }

        val canAdd = selectedExePath != null && selectedContainer != null && gameName.isNotBlank()

        Dialog(onDismissRequest = onDismiss) {
            WinlatorCard {
                Text(
                    text = stringResource(R.string.add_game),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable {
                            DirectoryPickerDialog.showFile(
                                activity = activity,
                                initialPath = selectedExePath,
                                title = getString(R.string.select_executable),
                                allowedExtensions = DirectoryPickerDialog.ExecutableExtensions,
                                onSelected = { path ->
                                    selectedExePath = path
                                    if (gameName.isBlank()) gameName = FileUtils.getBasename(path)
                                },
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_open),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = selectedExePath ?: stringResource(R.string.select_executable),
                        color = if (selectedExePath == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = gameName,
                    onValueChange = { gameName = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )

                if (folderContainer == null && containers.size > 1) {
                    Spacer(Modifier.height(8.dp))

                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable { containerMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = selectedContainer?.name ?: stringResource(R.string.container),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = containerMenuExpanded,
                            onDismissRequest = { containerMenuExpanded = false },
                        ) {
                            containers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = {
                                        selectedContainer = c
                                        containerMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text(stringResource(R.string.cancel), fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val container = selectedContainer
                            val exePath = selectedExePath
                            if (container != null && exePath != null) {
                                activity.createShortcut(container, exePath, gameName.trim())
                                refreshContent()
                                onDismiss()
                            }
                        },
                        enabled = canAdd,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text(stringResource(R.string.add), fontSize = 14.sp)
                    }
                }
            }
        }
    }

    @Composable
    private fun ItemView(item: Shortcut, viewStyle: ViewStyle) {
        val icon: Painter = if (item.icon != null) {
            BitmapPainter(item.icon.asImageBitmap())
        }
        else painterResource(if (item.file.isDirectory) R.drawable.container_folder else R.drawable.container_file_link)

        FileManagerItem(
            viewStyle = viewStyle,
            icon = icon,
            iconTint = if (item.icon != null) Color.Unspecified else LocalContentColor.current,
            title = item.name,
            subtitle = item.container.name,
            runIconRes = if (item.file.isDirectory) R.drawable.icon_open else R.drawable.icon_run,
            onRun = { runFromShortcut(item) },
            menuItems = {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_settings), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = {
                        clearClipboard()
                        ShortcutSettingsDialog(this@ShortcutsFragment, item).show()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_copy), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { instantiateClipboard(item, false) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cut)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_cut), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { instantiateClipboard(item, true) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_remove), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = {
                        clearClipboard()
                        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_remove_this_file) {
                            item.remove()
                            refreshContent()
                        }
                    },
                )
            },
        )
    }

    @Composable
    private fun FileManagerItem(
        viewStyle: ViewStyle,
        icon: Painter,
        iconTint: Color,
        title: String,
        subtitle: String?,
        runIconRes: Int,
        onRun: () -> Unit,
        menuItems: @Composable () -> Unit,
    ) {
        var menuExpanded by remember { mutableStateOf(false) }
        if (viewStyle == ViewStyle.LIST) {
            WinlatorCard(
                modifier = Modifier.clickable(onClick = onRun),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(runIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp, 36.dp).clickable(onClick = onRun),
                    )
                    Spacer(Modifier.width(2.dp))
                    Box {
                        Icon(
                            painter = painterResource(R.drawable.icon_list_item_menu),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp, 36.dp).clickable { menuExpanded = true },
                        )
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            menuItems()
                        }
                    }
                }
            }
        }
        else {
            WinlatorCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clickable(onClick = onRun),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(runIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp, 36.dp).clickable(onClick = onRun),
                        )
                        Box {
                            Icon(
                                painter = painterResource(R.drawable.icon_list_item_menu),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp, 36.dp).clickable { menuExpanded = true },
                            )
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                menuItems()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onOptionsItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_item_view_style -> {
                setViewStyle(if (currentViewStyle == ViewStyle.GRID) ViewStyle.LIST else ViewStyle.GRID)
                preferences.edit().putString("shortcuts_view_style", currentViewStyle.name).apply()
                refreshViewStyleMenuItem(menuItem)
                return true
            }
            else -> return super.onOptionsItemSelected(menuItem)
        }
    }

    private fun runFromShortcut(shortcut: Shortcut) {
        val activity = requireActivity() as AppCompatActivity

        if (shortcut.file.isDirectory) {
            folderStack.push(shortcut)
            refreshContent()

            activity.supportActionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_back)
            activity.supportActionBar?.title = shortcut.name
        }
        else {
            val intent = Intent(activity, XServerDisplayActivity::class.java)
            intent.putExtra("container_id", shortcut.container.id)
            intent.putExtra("shortcut_path", shortcut.file.path)
            activity.startActivity(intent)
        }
    }
}