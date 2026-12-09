package com.winlator

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.winlator.container.ContainerManager
import com.winlator.core.AppUtils
import com.winlator.core.FileUtils
import com.winlator.core.PreloaderDialog
import com.winlator.core.UnitUtils
import com.winlator.ui.WinlatorCard
import com.winlator.ui.theme.WinlatorTheme
import java.io.File
import java.util.Stack
import java.util.concurrent.Executors
import kotlin.math.max

abstract class BaseFileManagerFragment<T> : Fragment() {
    enum class ViewStyle { LIST, GRID }

    protected lateinit var preloaderDialog: PreloaderDialog
    protected lateinit var preferences: SharedPreferences
    protected lateinit var manager: ContainerManager
    protected var clipboard: Clipboard? = null
    protected var currentViewStyle by mutableStateOf(ViewStyle.GRID)
    protected val folderStack = Stack<T>()

    private var itemsList by mutableStateOf<List<T>>(emptyList())
    private var showPasteButton by mutableStateOf(false)

    protected class Clipboard(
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

            if (showPasteButton) {
                FloatingActionButton(
                    onClick = { pasteFiles() },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_paste),
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }
        }
    }

    private fun gridSpanCount(): Int {
        return max(2, (AppUtils.getScreenWidth() / UnitUtils.dpToPx(200f)).toInt())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getHomeTitle()
        refreshContent()
    }

    fun setViewStyle(viewStyle: ViewStyle) {
        this.currentViewStyle = viewStyle
        refreshContent()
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
                actionBar?.setHomeAsUpIndicator(getHomeIndicatorRes())
                actionBar?.title = getHomeTitle()
            }
            return true
        }
        return false
    }

    fun onOrientationChanged() {
        refreshContent()
    }

    fun refreshViewStyleMenuItem(menuItem: MenuItem) {
        if (currentViewStyle == ViewStyle.LIST) menuItem.setIcon(R.drawable.icon_action_bar_grid)
        else menuItem.setIcon(R.drawable.icon_action_bar_list)
    }

    open fun refreshContent() {
        itemsList = loadItems()
    }

    protected fun instantiateClipboard(files: Array<File>, cutMode: Boolean) {
        clipboard = Clipboard(null, files, cutMode)
        showPasteButton = true
    }

    protected open fun pasteFiles() {
        val clipboard = clipboard ?: return
        val activity = requireActivity()
        for (file in clipboard.files) {
            val targetFile = File(clipboard.targetDir, file.name)
            if (targetFile.exists()) {
                AppUtils.showToast(activity, R.string.there_already_file_with_that_name)
                return
            }
        }

        preloaderDialog.show(R.string.copying_files)
        Executors.newSingleThreadExecutor().execute {
            for (originFile in clipboard.files) {
                if (originFile.exists()) {
                    val targetFile = File(clipboard.targetDir, originFile.name)
                    if (FileUtils.copy(originFile, targetFile) && clipboard.cutMode) FileUtils.delete(originFile)
                }
            }
            activity.runOnUiThread {
                clearClipboard()
                refreshContent()
                preloaderDialog.close()
            }
        }
    }

    protected fun removeFile(file: File) {
        preloaderDialog.show(R.string.removing_files)
        Executors.newSingleThreadExecutor().execute {
            FileUtils.delete(file)
            requireActivity().runOnUiThread {
                clearClipboard()
                refreshContent()
                preloaderDialog.close()
            }
        }
    }

    fun clearClipboard() {
        if (clipboard != null) {
            clipboard = null
            showPasteButton = false
        }
    }

    protected abstract fun getHomeTitle(): String
    protected open fun getHomeIndicatorRes(): Int = R.drawable.icon_action_bar_back
    protected abstract fun loadItems(): List<T>

    @Composable
    protected abstract fun ItemView(item: T, viewStyle: ViewStyle)

    @Composable
    protected fun FileManagerItem(
        viewStyle: ViewStyle,
        icon: Painter,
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
                    Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp))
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
                    Icon(icon, contentDescription = null, modifier = Modifier.size(54.dp))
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
}