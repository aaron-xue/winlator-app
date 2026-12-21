package com.winlator

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.Fragment
import com.winlator.core.MmkvPreferences
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.container.Shortcut
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.ShortcutSettingsDialog
import com.winlator.core.AppUtils
import com.winlator.core.ArrayUtils
import com.winlator.core.FileUtils
import com.winlator.core.PreloaderDialog
import com.winlator.core.WineUtils
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.GamepadDispatcher
import com.winlator.ui.GamepadKeyHint
import com.winlator.ui.HomeScreenState
import com.winlator.ui.WinlatorCard
import com.winlator.ui.WinlatorFilledButton
import com.winlator.ui.WinlatorOutlinedButton
import com.winlator.ui.WinlatorTextField
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.win32.MSLink
import java.io.File
import java.util.Stack
import java.util.concurrent.Executors

class ShortcutsFragment : Fragment() {
    private lateinit var preloaderDialog: PreloaderDialog
    private lateinit var preferences: SharedPreferences
    private lateinit var manager: ContainerManager
    private var clipboard: Clipboard? = null
    private val folderStack = Stack<Shortcut>()

    private var itemsList by mutableStateOf<List<Shortcut>>(emptyList())
    private var selectedIndex by mutableStateOf(0)
    private var showPasteButton by mutableStateOf(false)
    private var showAddShortcutDialog by mutableStateOf(false)
    private var settingsMenuExpanded by mutableStateOf(false)

    private class Clipboard(
        var targetDir: File?,
        val files: Array<File>,
        val cutMode: Boolean,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preloaderDialog = PreloaderDialog(requireActivity())
        preferences = MmkvPreferences.getDefault()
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        refreshContent()
    }

    override fun onResume() {
        super.onResume()
        manager.reload()
        refreshContent()
        GamepadDispatcher.setHandler(::handleGamepadKey)
    }

    override fun onPause() {
        super.onPause()
        GamepadDispatcher.setHandler(null)
    }

    fun refreshContent() {
        itemsList = loadItems()
        HomeScreenState.hasShortcuts.value = itemsList.isNotEmpty()
    }

    private fun loadItems(): List<Shortcut> {
        val selectedFolder = if (folderStack.isNotEmpty()) folderStack.peek() else null
        return manager.loadShortcuts(selectedFolder)
    }

    @Composable
    private fun FileManagerContent() {
        val selected = itemsList.getOrNull(selectedIndex)
        LaunchedEffect(itemsList.size) {
            selectedIndex = selectedIndex.coerceIn(0, (itemsList.size - 1).coerceAtLeast(0))
        }

        Box(Modifier.fillMaxSize()) {
            ShortcutBackground(selected)

            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                if (itemsList.isEmpty()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val wide = maxWidth > maxHeight * 1.25f
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (wide) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ShortcutShelf()
                                    Spacer(Modifier.width(36.dp))
                                    ShortcutEmptyCopy(Alignment.Start, TextAlign.Start)
                                }
                            }
                            else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    ShortcutShelf()
                                    Spacer(Modifier.height(26.dp))
                                    ShortcutEmptyCopy(Alignment.CenterHorizontally, TextAlign.Center)
                                }
                            }
                        }
                    }
                }
                else {
                    Spacer(Modifier.height(66.dp))
                    ShortcutRow(itemsList, selectedIndex) { selectedIndex = it }
                    Spacer(Modifier.weight(1f))
                    selected?.let { item ->
                        ShortcutDetails(
                            item = item,
                            onRun = { runFromShortcut(item) },
                            menuItems = { ShortcutMenuItems(item) },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GamepadKeyHint("X")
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
            }

            if (showAddShortcutDialog) {
                AddShortcutDialog(onDismiss = { showAddShortcutDialog = false })
            }
        }
    }

    @Composable
    private fun ShortcutBackground(item: Shortcut?) {
        if (item == null) return
        val bitmap = item.icon?.asImageBitmap()
        Box(Modifier.fillMaxSize()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.15f)
                        .blur(32.dp, BlurredEdgeTreatment.Unbounded),
                    contentScale = ContentScale.Crop,
                    alpha = 0.6f,
                )
            }
            else {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(coverColors(item.name).map { it.copy(alpha = 0.45f) })
                    )
                )
                Text(
                    text = item.name.take(1).ifEmpty { "?" },
                    fontSize = 180.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.10f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xEE0E0E0F), 0.65f to Color(0x220E0E0F))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to MaterialTheme.colorScheme.background)))
        }
    }

    @Composable
    private fun ShortcutRow(
        items: List<Shortcut>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
    ) {
        val state = rememberLazyListState()
        LaunchedEffect(selectedIndex) {
            if (items.isNotEmpty()) state.animateScrollToItem((selectedIndex - 2).coerceIn(0, items.size - 1))
        }
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
            contentPadding = PaddingValues(end = 80.dp),
            modifier = Modifier.fillMaxWidth().height(132.dp),
        ) {
            itemsIndexed(items) { index, item ->
                val size by animateDpAsState(if (index == selectedIndex) 128.dp else 88.dp, label = "tileSize")
                ShortcutTile(item, index == selectedIndex, Modifier.size(size)) { onSelect(index) }
            }
        }
    }

    @Composable
    private fun ShortcutTile(
        item: Shortcut,
        selected: Boolean,
        modifier: Modifier,
        onClick: () -> Unit,
    ) {
        val shape = RoundedCornerShape(14.dp)
        val bitmap = item.icon?.asImageBitmap()
        val isFolder = item.file.isDirectory
        Box(
            modifier = modifier
                .clip(shape)
                .background(Brush.linearGradient(coverColors(item.name)))
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) Color.White else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    shape,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = item.name,
                    modifier = Modifier.padding(2.dp).fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            else {
                Text(
                    text = item.name.take(1).ifEmpty { "?" },
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            if (isFolder) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.container_folder),
                        contentDescription = stringResource(R.string.container),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(5.dp).size(12.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun ShortcutDetails(
        item: Shortcut,
        onRun: () -> Unit,
        menuItems: @Composable () -> Unit,
    ) {
        val isFolder = item.file.isDirectory
        Column(Modifier.widthIn(max = 640.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.container.name,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onRun)
                        .padding(horizontal = 30.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(if (isFolder) R.drawable.icon_open else R.drawable.icon_run),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isFolder) R.string.open_directory else R.string.run),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                GamepadKeyHint("A")
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { settingsMenuExpanded = true }
                        .padding(11.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_settings),
                        contentDescription = stringResource(R.string.settings),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                    DropdownMenu(expanded = settingsMenuExpanded, onDismissRequest = { settingsMenuExpanded = false }) {
                        menuItems()
                    }
                }
                GamepadKeyHint("Y")
            }
        }
    }

    @Composable
    private fun ShortcutEmptyCopy(align: Alignment.Horizontal, textAlign: TextAlign) {
        Column(horizontalAlignment = align) {
            Text(
                text = stringResource(R.string.no_items_to_display),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = textAlign,
            )
        }
    }

    @Composable
    private fun ShortcutShelf() {
        val side = 62.dp
        val slot = 94.dp
        val gap = 12.dp
        val rowWidth = side * 2 + slot + gap * 2
        val boardGap = 10.dp
        val boardHeight = 6.dp
        val halo = 168.dp

        Box(Modifier.size(rowWidth, slot + boardGap + boardHeight)) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = slot / 2 - halo / 2)
                    .size(halo)
                    .background(Brush.radialGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), Color.Transparent)))
            )
            Row(
                Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                ShortcutShelfCard(side, -11f, 0.55f)
                ShortcutShelfSlot(slot)
                ShortcutShelfCard(side, 11f, 0.55f)
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(boardHeight)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f),
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
                            )
                        )
                    )
            )
        }
    }

    @Composable
    private fun ShortcutShelfSlot(size: Dp) {
        val radius = size * 0.15f
        val shape = RoundedCornerShape(radius)
        val onSurface = MaterialTheme.colorScheme.onSurface
        val dashColor = onSurface.copy(alpha = 0.45f)
        Box(
            Modifier
                .size(size)
                .background(Brush.linearGradient(listOf(onSurface.copy(alpha = 0.16f), onSurface.copy(alpha = 0.07f))), shape)
                .drawBehind {
                    drawRoundRect(
                        color = dashColor,
                        topLeft = Offset.Zero,
                        size = this.size,
                        cornerRadius = CornerRadius(radius.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f)),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.VideogameAsset,
                contentDescription = null,
                modifier = Modifier.size(size * 0.36f),
                tint = onSurface.copy(alpha = 0.85f),
            )
        }
    }

    @Composable
    private fun ShortcutShelfCard(size: Dp, tilt: Float, alpha: Float) {
        val shape = RoundedCornerShape(size * 0.15f)
        val onSurface = MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .size(size)
                .rotate(tilt)
                .background(Brush.linearGradient(listOf(onSurface.copy(alpha = 0.20f), onSurface.copy(alpha = 0.09f))), shape, alpha)
                .border(1.dp, onSurface.copy(alpha = 0.35f), shape),
        )
    }

    private fun coverColors(name: String): List<Color> {
        val palette = listOf(
            Color(0xFF1A9FFF),
            Color(0xFF7C4DFF),
            Color(0xFF00BCD4),
            Color(0xFF26A69A),
            Color(0xFFFF7043),
            Color(0xFFE91E63),
        )
        val base = palette[Math.floorMod(name.hashCode(), palette.size)]
        return listOf(base, base.copy(alpha = 0.55f))
    }

    fun onBackPressed(): Boolean {
        clearClipboard()
        return onOptionsMenuClicked()
    }

    fun onOptionsMenuClicked(): Boolean {
        if (folderStack.isNotEmpty()) {
            folderStack.pop()
            selectedIndex = 0
            refreshContent()
            if (folderStack.isEmpty()) {
                (requireActivity() as AppCompatActivity).supportActionBar?.setDisplayHomeAsUpEnabled(false)
            }
            return true
        }
        return false
    }

    fun onOrientationChanged() {
        refreshContent()
    }

    private fun handleGamepadKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return false
        return when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> {
                itemsList.getOrNull(selectedIndex)?.let { runFromShortcut(it) } != null
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (itemsList.getOrNull(selectedIndex) != null) {
                    settingsMenuExpanded = true
                    true
                }
                else {
                    startActivity(Intent(requireContext(), SettingsActivity::class.java))
                    true
                }
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                addShortcut()
                true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> onBackPressed()
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (itemsList.isNotEmpty() && selectedIndex > 0) {
                    selectedIndex--
                    true
                }
                else false
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (itemsList.isNotEmpty() && selectedIndex < itemsList.size - 1) {
                    selectedIndex++
                    true
                }
                else false
            }
            else -> false
        }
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

                WinlatorTextField(
                    value = gameName,
                    onValueChange = { gameName = it },
                    placeholder = stringResource(R.string.name),
                    modifier = Modifier.fillMaxWidth(),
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
                    WinlatorOutlinedButton(
                        text = stringResource(R.string.cancel),
                        onClick = onDismiss,
                        tone = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    WinlatorFilledButton(
                        text = stringResource(R.string.add),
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
                    )
                }
            }
        }
    }

    @Composable
    private fun ShortcutMenuItems(item: Shortcut) {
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
        if (!item.file.isDirectory) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.file_location)) },
                leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_folder_open), null, tint = MaterialTheme.colorScheme.primary) },
                onClick = { openFileLocation(item) },
            )
        }
    }

    private fun openFileLocation(shortcut: Shortcut) {
        val linkInfo = MSLink.extractLinkInfo(shortcut.linkFile) ?: return
        val startPath = FileUtils.getDirname(WineUtils.dosToUnixPath(linkInfo.targetPath, shortcut.container))
        (requireActivity() as BaseActivity).openFileManager(shortcut.container, startPath)
    }

    private fun runFromShortcut(shortcut: Shortcut) {
        val activity = requireActivity() as AppCompatActivity

        if (shortcut.file.isDirectory) {
            folderStack.push(shortcut)
            selectedIndex = 0
            refreshContent()

            activity.supportActionBar?.setDisplayHomeAsUpEnabled(true)
            activity.supportActionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_back)
        }
        else {
            val intent = Intent(activity, XServerDisplayActivity::class.java)
            intent.putExtra("container_id", shortcut.container.id)
            intent.putExtra("shortcut_path", shortcut.file.path)
            activity.startActivity(intent)
        }
    }
}