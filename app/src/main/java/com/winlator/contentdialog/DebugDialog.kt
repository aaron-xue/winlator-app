package com.winlator.contentdialog

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.winlator.R
import com.winlator.core.AppUtils
import com.winlator.core.Callback
import com.winlator.ui.SessionDrawerStyle
import com.winlator.ui.controllerBack
import com.winlator.ui.controllerConfirm
import com.winlator.ui.theme.WinlatorTheme
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

private val LocalPaneScale = staticCompositionLocalOf { 1f }

private val DrawerAccent = SessionDrawerStyle.Accent
private val DrawerTextPrimary = SessionDrawerStyle.TextPrimary
private val DrawerTextSecondary = SessionDrawerStyle.TextSecondary
private val PaneSurface = SessionDrawerStyle.PaneSurface
private val PaneInnerResting = SessionDrawerStyle.PaneInnerResting
private val RestingCardBorder = SessionDrawerStyle.RestingCardBorder

private fun computePaneScale(availableHeight: Dp): Float =
    (availableHeight.value / SessionDrawerStyle.PaneScaleReferenceHeightDp)
        .coerceIn(SessionDrawerStyle.PaneScaleMin, 1f)

class DebugDialog(context: Context) : Dialog(context, R.style.ContentDialog), Callback<String> {
    companion object {
        private const val MAX_LINES = 2000
        private const val FLUSH_INTERVAL_MS = 200L
        private const val FILE_PROVIDER_AUTHORITY = "com.winlator.FileProvider"
    }

    private val activityContext: Context = context

    private val mainHandler = Handler(Looper.getMainLooper())

    private val lines = mutableStateListOf<String>()
    private val pausedState = mutableStateOf(false)

    private val buffer = Collections.synchronizedList(ArrayList<String>(MAX_LINES))
    @Volatile private var paused = false

    private val flushPending = AtomicBoolean(false)
    private val flushRunnable = Runnable {
        flushPending.set(false)
        flush()
    }

    private var cachedSecond = -1L
    private var cachedPrefix = ""

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setCancelable(true)
        setCanceledOnTouchOutside(false)
    }

    override fun show() {
        if (!isShowing) {
            setContentView(createComposeView())
            window?.let { window ->
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                window.setDimAmount(0f)
                WindowCompat.setDecorFitsSystemWindows(window, false)
            }
        }
        super.show()
        window?.decorView?.post {
            window?.let { hideSystemBars(it) }
        }
    }

    private fun createComposeView(): ComposeView {
        val owner = activityContext
        return ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (owner is LifecycleOwner) setViewTreeLifecycleOwner(owner)
            if (owner is SavedStateRegistryOwner) setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                WinlatorTheme(darkTheme = true) {
                    LogsPanelContent()
                }
            }
        }
    }

    override fun call(line: String) {
        if (paused) return
        val stamped = synchronized(this) {
            val second = System.currentTimeMillis() / 1000L
            if (second != cachedSecond) {
                cachedSecond = second
                cachedPrefix = "[${DateFormat.format("HH:mm:ss", second * 1000L)}]  "
            }
            cachedPrefix + line.replace("\n", "")
        }
        synchronized(buffer) {
            buffer.add(stamped)
            while (buffer.size > MAX_LINES) buffer.removeAt(0)
        }
        if (flushPending.compareAndSet(false, true)) {
            mainHandler.postDelayed(flushRunnable, FLUSH_INTERVAL_MS)
        }
    }

    private fun flush() {
        val snapshot = synchronized(buffer) { ArrayList(buffer) }
        lines.clear()
        lines.addAll(snapshot)
    }

    private fun togglePause() {
        paused = !paused
        pausedState.value = paused
    }

    private fun clearLogs() {
        synchronized(buffer) { buffer.clear() }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            lines.clear()
        } else {
            mainHandler.post { lines.clear() }
        }
    }

    private fun shareLogs() {
        Thread {
            try {
                val snapshot = synchronized(buffer) { ArrayList(buffer) }
                if (snapshot.isEmpty()) {
                    AppUtils.showToast(context, R.string.logs_share_empty)
                    return@Thread
                }
                val file = File(context.filesDir, "winlator_logs.txt")
                file.writeText(snapshot.joinToString("\n") + "\n")
                mainHandler.post {
                    try {
                        val uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, context.getString(R.string.logs_share))
                        )
                    } catch (e: Exception) {
                        AppUtils.showToast(context, R.string.logs_share_failed)
                    }
                }
            } catch (e: Exception) {
                AppUtils.showToast(context, R.string.logs_share_failed)
            }
        }.start()
    }

    private fun hideSystemBars(window: Window) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    @Composable
    private fun LogsPanelContent() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismiss() },
                )
                .controllerBack(onBack = { dismiss() }),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.8f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PaneSurface)
                    .border(1.dp, RestingCardBorder, RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                val paneScale = computePaneScale(maxHeight)
                CompositionLocalProvider(LocalPaneScale provides paneScale) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = (12f * paneScale).dp,
                                vertical = (10f * paneScale).dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy((10f * paneScale).dp),
                    ) {
                        LogsPaneHeader(
                            paused = pausedState.value,
                            lineCount = lines.size,
                            onClear = ::clearLogs,
                            onTogglePause = ::togglePause,
                            onShare = ::shareLogs,
                            onClose = { dismiss() },
                        )
                        LogsPaneList(
                            lines = lines,
                            paused = pausedState.value,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogsPaneHeader(
    paused: Boolean,
    lineCount: Int,
    onClear: () -> Unit,
    onTogglePause: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.logs),
                color = DrawerTextPrimary,
                fontSize = (16f * paneScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text =
                    if (paused) {
                        stringResource(R.string.logs_paused) +
                            " · " +
                            stringResource(R.string.logs_line_count, lineCount)
                    } else {
                        stringResource(R.string.logs_line_count, lineCount)
                    },
                color = if (paused) DrawerAccent else DrawerTextSecondary,
                fontSize = (11f * paneScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LogsPaneActionTile(
            icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
            contentDescription =
                if (paused) {
                    stringResource(R.string.logs_resume)
                } else {
                    stringResource(R.string.logs_pause)
                },
            onClick = onTogglePause,
        )
        LogsPaneActionTile(
            icon = Icons.Outlined.DeleteSweep,
            contentDescription = stringResource(R.string.logs_clear),
            onClick = onClear,
        )
        LogsPaneActionTile(
            icon = Icons.Outlined.Share,
            contentDescription = stringResource(R.string.logs_share),
            onClick = onShare,
        )

        CloseButton(onClick = onClose)
    }
}

@Composable
private fun LogsPaneActionTile(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val tint by animateColorAsState(
        targetValue = if (pressed) DrawerAccent else DrawerTextPrimary,
        animationSpec = tween(120),
        label = "logsActionTileTint",
    )
    Box(
        modifier = Modifier
            .size((38f * paneScale).dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .controllerConfirm { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((24f * paneScale).dp),
        )
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val tint by animateColorAsState(
        targetValue = if (pressed) DrawerAccent else DrawerTextPrimary,
        animationSpec = tween(120),
        label = "logsCloseTint",
    )
    Box(
        modifier = Modifier
            .size((38f * paneScale).dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .controllerConfirm { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.cancel),
            tint = tint,
            modifier = Modifier.size((24f * paneScale).dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LogsPaneList(
    lines: List<String>,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    val paneScale = LocalPaneScale.current
    val shape = RoundedCornerShape((10f * paneScale).dp)
    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current

    var selecting by remember { mutableStateOf(false) }
    var selectedIndices by remember { mutableStateOf(setOf<Int>()) }

    LaunchedEffect(lines.size, paused) {
        if (!paused && lines.isNotEmpty()) {
            listState.scrollToItem((lines.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(lines.size) {
        selectedIndices = selectedIndices.filter { it < lines.size }.toSet()
    }

    fun clearSelection() {
        selecting = false
        selectedIndices = emptySet()
    }

    fun copySelected() {
        val text = selectedIndices.sorted().joinToString("\n") { lines[it] }
        if (text.isNotEmpty()) {
            clipboardManager.setText(AnnotatedString(text))
        }
        clearSelection()
    }

    fun selectAll() {
        selectedIndices = lines.indices.toSet()
        selecting = true
    }

    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = selecting && selectedIndices.isNotEmpty(),
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PaneInnerResting.copy(alpha = 0.95f))
                    .padding(horizontal = (12f * paneScale).dp, vertical = (6f * paneScale).dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((12f * paneScale).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.selected_count, selectedIndices.size),
                        color = DrawerTextSecondary,
                        fontSize = (11f * paneScale).sp,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape((6f * paneScale).dp))
                            .background(DrawerAccent.copy(alpha = 0.12f))
                            .clickable { selectAll() }
                            .controllerConfirm { selectAll() }
                            .padding(horizontal = (10f * paneScale).dp, vertical = (4f * paneScale).dp),
                    ) {
                        Text(
                            text = stringResource(R.string.common_ui_select_all),
                            color = DrawerAccent,
                            fontSize = (11f * paneScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape((6f * paneScale).dp))
                            .background(DrawerAccent)
                            .clickable { copySelected() }
                            .controllerConfirm { copySelected() }
                            .padding(horizontal = (10f * paneScale).dp, vertical = (4f * paneScale).dp),
                    ) {
                        Text(
                            text = stringResource(R.string.copy),
                            color = Color.White,
                            fontSize = (11f * paneScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape((6f * paneScale).dp))
                            .background(Color.Transparent)
                            .clickable { clearSelection() }
                            .controllerConfirm { clearSelection() }
                            .padding(horizontal = (10f * paneScale).dp, vertical = (4f * paneScale).dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = DrawerTextSecondary,
                            fontSize = (11f * paneScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape),
        ) {
            if (lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_items_to_display),
                    color = DrawerTextSecondary,
                    fontSize = (12f * paneScale).sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (24f * paneScale).dp),
                    textAlign = TextAlign.Center,
                )
            } else {
                Box {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = (10f * paneScale).dp,
                            vertical = (8f * paneScale).dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy((1f * paneScale).dp),
                    ) {
                        itemsIndexed(lines) { index, line ->
                            val isSelected = index in selectedIndices
                            val bgColor =
                                if (isSelected) {
                                    DrawerAccent.copy(alpha = 0.18f)
                                } else {
                                    Color.Transparent
                                }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bgColor, RoundedCornerShape((3f * paneScale).dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (selecting) {
                                                selectedIndices =
                                                    if (isSelected) {
                                                        selectedIndices - index
                                                    } else {
                                                        selectedIndices + index
                                                    }
                                                if (selectedIndices.isEmpty()) {
                                                    selecting = false
                                                }
                                            } else {
                                                clearSelection()
                                            }
                                        },
                                        onLongClick = {
                                            selecting = true
                                            selectedIndices = setOf(index)
                                        },
                                    ),
                            ) {
                                Text(
                                    text = line,
                                    color = DrawerTextPrimary,
                                    fontSize = (11f * paneScale).sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = (14f * paneScale).sp,
                                    letterSpacing = 0.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}