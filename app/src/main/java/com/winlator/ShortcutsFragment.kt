package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.winlator.container.Shortcut
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.CreateFolderDialog
import com.winlator.contentdialog.ShortcutSettingsDialog
import com.winlator.core.AppUtils
import com.winlator.core.ArrayUtils
import java.io.File

class ShortcutsFragment : BaseFileManagerFragment<Shortcut>() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentViewStyle = ViewStyle.valueOf(preferences.getString("shortcuts_view_style", "GRID")!!)
    }

    override fun loadItems(): List<Shortcut> {
        val selectedFolder = if (folderStack.isNotEmpty()) folderStack.peek() else null
        return manager.loadShortcuts(selectedFolder)
    }

    override fun getHomeTitle(): String = getString(R.string.shortcuts)

    override fun getHomeIndicatorRes(): Int = R.drawable.icon_settings

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.shortcuts_menu, menu)
        refreshViewStyleMenuItem(menu.findItem(R.id.menu_item_view_style))
    }

    @Composable
    override fun ItemView(item: Shortcut, viewStyle: ViewStyle) {
        val icon = if (item.icon != null) {
            BitmapPainter(item.icon.asImageBitmap())
        }
        else painterResource(if (item.file.isDirectory) R.drawable.container_folder else R.drawable.container_file_link)

        FileManagerItem(
            viewStyle = viewStyle,
            icon = icon,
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

    private fun createFolder() {
        clearClipboard()
        if (manager.containers.isEmpty()) return
        val createFolderDialog = CreateFolderDialog(manager)
        createFolderDialog.setOnCreateFolderListener { container, name ->
            val desktopDir = File(container.userDir, "Desktop")
            val parent = if (folderStack.isNotEmpty()) folderStack.peek().file else desktopDir
            val file = File(parent, name)
            if (file.isDirectory) {
                AppUtils.showToast(requireContext(), R.string.there_already_file_with_that_name)
            }
            else {
                file.mkdir()
                refreshContent()
            }
        }
        createFolderDialog.show()
    }

    override fun pasteFiles() {
        if (folderStack.isEmpty()) {
            clearClipboard()
            AppUtils.showToast(requireContext(), R.string.you_cannot_paste_files_here)
            return
        }

        clipboard?.targetDir = folderStack.peek().file
        super.pasteFiles()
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

    override fun onOptionsItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_item_view_style -> {
                setViewStyle(if (currentViewStyle == ViewStyle.GRID) ViewStyle.LIST else ViewStyle.GRID)
                preferences.edit().putString("shortcuts_view_style", currentViewStyle.name).apply()
                refreshViewStyleMenuItem(menuItem)
                return true
            }
            R.id.menu_item_new_folder -> {
                createFolder()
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