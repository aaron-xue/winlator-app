package com.winlator

import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.winlator.container.Container
import com.winlator.container.FileInfo
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.FileInfoDialog
import com.winlator.core.AppUtils
import com.winlator.core.FileUtils
import com.winlator.core.StringUtils
import com.winlator.core.WineUtils
import com.winlator.win32.MSIcon
import com.winlator.win32.MSLink
import com.winlator.win32.PEParser
import com.winlator.xenvironment.RootFS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ContainerFileManagerFragment : BaseFileManagerFragment<FileInfo> {
    private val containerId: Int
    private var startPath: String?
    private lateinit var container: Container

    constructor(containerId: Int) : this(containerId, null)

    constructor(containerId: Int, startPath: String?) {
        this.containerId = containerId
        this.startPath = startPath
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        container = manager.getContainerById(containerId)
        currentViewStyle = ViewStyle.valueOf(preferences.getString("container_file_manager_view_style", "GRID")!!)

        val path = startPath
        if (path != null) {
            setCurrentWorkingPath(WineUtils.unixToDOSPath(path, container))
            startPath = null
        }
    }

    override fun loadItems(): List<FileInfo> {
        val parent = if (folderStack.isNotEmpty()) folderStack.peek() else null
        return manager.loadFiles(container, parent)
    }

    override fun refreshContent() {
        super.refreshContent()
        updateActionBarTitle()
    }

    override fun getHomeTitle(): String = container.name

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.container_file_manager_menu, menu)
        refreshViewStyleMenuItem(menu.findItem(R.id.menu_item_view_style))
    }

    @Composable
    override fun ItemView(item: FileInfo, viewStyle: ViewStyle) {
        val context = requireContext()
        var type = item.type
        val title: String
        if (item.type == FileInfo.Type.DRIVE) {
            title = context.getString(R.string.drive) + " (" + item.name + ")"
        }
        else {
            val linkInfo = item.getLinkinfo()
            if (linkInfo != null && linkInfo.isDirectory) type = FileInfo.Type.DIRECTORY
            title = item.displayName
        }

        val subtitle: String?
        if (type == FileInfo.Type.DIRECTORY && folderStack.isNotEmpty()) {
            subtitle = item.itemCount.toString() + " " + context.getString(R.string.items)
        }
        else if (type == FileInfo.Type.FILE) {
            subtitle = StringUtils.formatBytes(item.size)
        }
        else subtitle = null

        val icon: Painter
        if (type == FileInfo.Type.FILE) {
            val loaded by produceState<Any?>(initialValue = null, item.path) {
                value = withContext(Dispatchers.IO) { getIconForFile(item) }
            }
            icon = when (val ic = loaded) {
                is Bitmap -> BitmapPainter(ic.asImageBitmap())
                is Int -> painterResource(ic)
                else -> painterResource(R.drawable.container_file)
            }
        }
        else {
            icon = painterResource(getIconForFile(item) as Int)
        }

        FileManagerItem(
            viewStyle = viewStyle,
            icon = icon,
            title = title,
            subtitle = subtitle,
            runIconRes = if (type == FileInfo.Type.FILE) R.drawable.icon_run else R.drawable.icon_open,
            onRun = { openFile(item) },
            menuItems = {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_copy), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { instantiateClipboard(item, false) },
                )
                if (folderStack.isNotEmpty()) {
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
                                removeFile(item.toFile())
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_edit), null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            clearClipboard()
                            ContentDialog.prompt(requireContext(), R.string.rename, item.name) { newName ->
                                item.renameTo(newName)
                                refreshContent()
                            }
                        },
                    )
                    if (folderStack.peek().name != "Favorites") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_to_favorites)) },
                            leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_add_favorite), null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { addFavorite(item) },
                        )
                    }
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.information)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_info), null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { FileInfoDialog(requireContext(), item, container).show() },
                )
            },
        )
    }

    private fun createFolder() {
        clearClipboard()
        if (folderStack.isEmpty()) return

        ContentDialog.prompt(requireContext(), R.string.new_folder, null) { name ->
            val file = File(folderStack.peek().toFile(), name)
            if (file.isDirectory) {
                AppUtils.showToast(requireContext(), R.string.there_already_file_with_that_name)
            }
            else {
                file.mkdir()
                refreshContent()
            }
        }
    }

    private fun instantiateClipboard(file: FileInfo, cutMode: Boolean) {
        clearClipboard()
        instantiateClipboard(arrayOf(File(file.path)), cutMode)
    }

    private fun addFavorite(file: FileInfo) {
        val context = requireContext()
        val favoritesDir = File(container.userDir, context.getString(R.string.favorites))
        val targetFile = File(favoritesDir, FileUtils.getBasename(file.name) + ".lnk")

        if (!targetFile.exists()) {
            val linkInfo = MSLink.LinkInfo()
            linkInfo.targetPath = WineUtils.unixToDOSPath(file.path, container)
            linkInfo.isDirectory = file.type == FileInfo.Type.DIRECTORY
            val success = MSLink.createFile(linkInfo, targetFile)
            if (success) AppUtils.showToast(context, R.string.file_added_to_favorites)
        }
    }

    override fun pasteFiles() {
        if (folderStack.isEmpty()) {
            clearClipboard()
            AppUtils.showToast(requireContext(), R.string.you_cannot_paste_files_here)
            return
        }

        clipboard?.targetDir = folderStack.peek().toFile()
        super.pasteFiles()
    }

    override fun onOptionsItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_item_home -> {
                folderStack.clear()
                refreshContent()
                return true
            }
            R.id.menu_item_view_style -> {
                setViewStyle(if (currentViewStyle == ViewStyle.GRID) ViewStyle.LIST else ViewStyle.GRID)
                preferences.edit().putString("container_file_manager_view_style", currentViewStyle.name).apply()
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

    private fun setCurrentWorkingPath(dosPath: String) {
        var path = StringUtils.removeEndSlash(dosPath)
        val names = path.split("\\")
        var basePath = ""

        folderStack.clear()
        for (name in names) {
            if (name.isNotEmpty()) {
                path = WineUtils.dosToUnixPath(basePath + name, container)
                if (basePath.isEmpty() && name.matches(Regex("[A-Za-z]:"))) {
                    folderStack.push(FileInfo(container, name, path, FileInfo.Type.DRIVE))
                }
                else folderStack.push(FileInfo(container, path, FileInfo.Type.DIRECTORY))
                basePath += name + "\\"
            }
        }

        updateActionBarTitle()
    }

    private fun getCurrentWorkingPath(): String {
        if (folderStack.isNotEmpty()) {
            val sb = StringBuilder()
            for (i in 0 until folderStack.size) {
                if (i > 0) sb.append("\\")
                sb.append(folderStack.elementAt(i).displayName)
            }

            if (folderStack.size == 1) sb.append("\\")
            return sb.toString()
        }
        return ""
    }

    private fun updateActionBarTitle() {
        val activity = requireActivity() as AppCompatActivity
        val actionBar = activity.supportActionBar

        if (folderStack.isNotEmpty()) {
            actionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_back)
            actionBar?.title = getCurrentWorkingPath()
        }
        else {
            actionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_menu)
            actionBar?.title = getHomeTitle()
        }
    }

    private fun openFile(file: FileInfo) {
        val activity = requireActivity()
        val linkInfo = file.getLinkinfo()
        val isFile = if (linkInfo != null) !linkInfo.isDirectory else file.type == FileInfo.Type.FILE

        if (isFile) {
            val intent = Intent(activity, XServerDisplayActivity::class.java)
            intent.putExtra("container_id", container.id)
            intent.putExtra("exec_path", file.path)
            activity.startActivity(intent)
        }
        else {
            folderStack.push(file)
            refreshContent()
        }
    }

    fun getIconForFile(file: FileInfo): Any {
        if (file.type == FileInfo.Type.DIRECTORY) {
            val context = requireContext()
            return when {
                file.path.endsWith(RootFS.USER + "/" + context.getString(R.string.documents)) -> R.drawable.container_folder_documents
                file.path.endsWith(RootFS.USER + "/" + context.getString(R.string.favorites)) -> R.drawable.container_folder_favorites
                else -> R.drawable.container_folder
            }
        }
        else if (file.type == FileInfo.Type.DRIVE) {
            return R.drawable.container_drive
        }
        else {
            val extension = FileUtils.getExtension(file.path)

            when (extension) {
                "exe" -> {
                    val bitmap = PEParser.extractIcon(file.toFile())
                    return bitmap ?: R.drawable.container_file_window
                }
                "bat" -> return R.drawable.container_file_window
                "ico" -> {
                    val bitmap = MSIcon.decodeFile(file.toFile())
                    if (bitmap != null) return bitmap
                }
                "dll" -> return R.drawable.container_file_library
                "lnk" -> {
                    val linkInfo = file.getLinkinfo()
                    if (linkInfo != null) {
                        if (linkInfo.isDirectory) {
                            return R.drawable.container_folder
                        }
                        else {
                            var targetPath = linkInfo.iconLocation ?: linkInfo.targetPath
                            targetPath = WineUtils.dosToUnixPath(targetPath, container)

                            val bitmap = if (targetPath.endsWith(".ico")) {
                                MSIcon.decodeFile(File(targetPath))
                            }
                            else PEParser.extractIcon(File(targetPath), linkInfo.iconIndex)
                            if (bitmap != null) return bitmap
                        }
                    }
                    return R.drawable.container_file_link
                }
            }

            return R.drawable.container_file
        }
    }
}