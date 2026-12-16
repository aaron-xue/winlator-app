package com.winlator.core

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.winlator.R
import com.winlator.container.Container
import com.winlator.container.Shortcut
import com.winlator.ui.theme.WinlatorTheme
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 打开容器时的全屏启动画面，风格对齐 WinNative 的 PreloaderDialog。
class ContainerLaunchDialog(private val activity: Activity) {
    private var dialog: Dialog? = null
    private val state = ContainerLaunchDialogState()
    private val uiHandler = Handler(Looper.getMainLooper())

    private fun create(container: Container?, shortcut: Shortcut?) {
        if (dialog != null || activity.isFinishing || activity.isDestroyed) return

        dialog = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(false)
            setCanceledOnTouchOutside(false)

            window?.let { window ->
                window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                )
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    hide(WindowInsetsCompat.Type.systemBars())
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }

            val composeView = ComposeView(activity)
            composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            composeView.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setupContainerLaunchComposeView(composeView, state, activity, container, shortcut)
            setContentView(composeView)
        }
    }

    fun show(text: String, title: String, subtitle: String, container: Container?, shortcut: Shortcut?) {
        if (dialog == null) create(container, shortcut)
        if (dialog == null) return
        state.setTitle(title)
        state.setSubtitle(subtitle)
        state.setText(text)
        if (!isShowing()) {
            runCatching { dialog?.show() }
        }
    }

    fun setText(text: String) {
        state.setText(text)
        if (!isShowing()) {
            runCatching { dialog?.show() }
        }
    }

    // Enters the indeterminate install-status presentation used by the dependency installer.
    fun showInstallStatusOnUiThread(text: String) {
        uiHandler.post {
            state.setText(text)
            state.isIndeterminate.value = true
            state.progress.value = -1
            state.installAction.value = ""
            state.showElapsed.value = false
            if (!isShowing()) {
                runCatching { dialog?.show() }
            }
        }
    }

    // The installer reported no percentage: fall back to an elapsed-time readout under the status.
    fun updateInstallStatusOnUiThread(text: String, elapsedSeconds: Long) {
        uiHandler.post {
            state.setText(text)
            state.isIndeterminate.value = true
            state.progress.value = -1
            state.installAction.value = ""
            state.showElapsed.value = true
            state.elapsedSeconds.value = elapsedSeconds
        }
    }

    // The installer reported a real percentage (parsed from the msiexec verbose log).
    fun updateInstallProgressOnUiThread(text: String, action: String?, percent: Int) {
        uiHandler.post {
            state.setText(text)
            state.isIndeterminate.value = false
            state.progress.value = percent.coerceIn(0, 100)
            state.installAction.value = action.orEmpty()
            state.showElapsed.value = false
        }
    }

    fun close() {
        runCatching { dialog?.dismiss() }
    }

    fun closeOnUiThread() {
        uiHandler.post { close() }
    }

    fun isShowing(): Boolean = dialog?.isShowing() == true
}

private class ContainerLaunchDialogState {
    val text = mutableStateOf("")
    val title = mutableStateOf("")
    val subtitle = mutableStateOf("")

    // Installer progress (dependency-install mode). When indeterminate, the progress bar keeps its
    // scanning animation and no percentage is shown; otherwise a real percentage and action label
    // replace the elapsed-time readout.
    val isIndeterminate = mutableStateOf(true)
    val progress = mutableStateOf(-1)
    val installAction = mutableStateOf("")
    val showElapsed = mutableStateOf(false)
    val elapsedSeconds = mutableStateOf(0L)

    fun setText(value: String) {
        text.value = value
    }

    fun setTitle(value: String) {
        title.value = value
    }

    fun setSubtitle(value: String) {
        subtitle.value = value
    }
}

private val BgTop = Color(0xFF07090F)
private val BgBottom = Color(0xFF0C1018)
private val TextPrimary = Color(0xFFF5F8FF)
private val TextSecondary = Color(0xFFA1B1C8)
private val TextDim = Color(0xFF65748B)
private val TrackColor = Color(0xFF202A3A)
private val AccentColor = Color(0xFF1A9FFF)

private const val MAX_LAUNCH_ICONS = 12
private const val WALL_FALLBACK_COUNT = 10
private const val WALL_DRIFT_MS = 90000

private val InterFont = FontFamily(Font(R.font.inter_medium))

@Composable
private fun ContainerLaunchDialogContent(state: ContainerLaunchDialogState, activity: Activity, container: Container?, shortcut: Shortcut?) {
    val text by state.text
    val title by state.title
    val subtitle by state.subtitle
    val isIndeterminate by state.isIndeterminate
    val progress by state.progress
    val installAction by state.installAction
    val showElapsed by state.showElapsed
    val elapsedSeconds by state.elapsedSeconds

    val icons by produceState(emptyList<ImageBitmap>(), container, shortcut) {
        value = withContext(Dispatchers.IO) { loadLaunchIcons(activity, container, shortcut) }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "launchMotion")
    val glowPulse =
        infiniteTransition.animateFloat(
            initialValue = 0.74f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(5200, easing = EaseInOut), RepeatMode.Reverse),
            label = "glowPulse",
        )
    val glowPhase =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
            label = "glowPhase",
        )

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "contentAlpha",
    )
    val contentRise by animateFloatAsState(
        targetValue = if (entered) 0f else 18f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "contentRise",
    )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val pulse = glowPulse.value
                    val glowCenter =
                        Offset(
                            x = w * (0.5f + 0.025f * sin(glowPhase.value * 2f * PI).toFloat()),
                            y = h * 0.42f,
                        )

                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        AccentColor.copy(alpha = 0.16f * pulse),
                                        AccentColor.copy(alpha = 0.045f * pulse),
                                        Color.Transparent,
                                    ),
                                center = glowCenter,
                                radius = w * 0.58f,
                            ),
                        radius = w * 0.58f,
                        center = glowCenter,
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        TiltedIconWall(
            icons = icons,
            modifier =
                Modifier
                    .fillMaxSize()
                    .alpha(0.32f),
        )

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to BgTop.copy(alpha = 0.7f)))
                    .drawBehind {
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            BgTop.copy(alpha = 0.45f),
                                            BgTop.copy(alpha = 0.16f),
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width / 2f, size.height * 0.46f),
                                    radius = maxOf(size.width, size.height) * 0.6f,
                                )
                        )
                    },
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp)
                    .offset { IntOffset(0, contentRise.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 520.dp)
                        .height(76.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = InterFont,
                    color = TextPrimary.copy(alpha = contentAlpha),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier =
                    Modifier
                        .widthIn(max = 440.dp)
                        .height(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = subtitle,
                    fontSize = 15.sp,
                    fontFamily = InterFont,
                    color = TextDim.copy(alpha = contentAlpha),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            SegmentedProgressBar(
                alpha = contentAlpha,
                progress = if (isIndeterminate) null else progress,
            )

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(
                targetState = text,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (
                        fadeIn(tween(260, delayMillis = 60)) +
                            slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 6 }
                        ) togetherWith (
                        fadeOut(tween(200)) +
                            slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { -it / 6 }
                        )
                },
                label = "statusText",
            ) { value ->
                Text(
                    text = value,
                    fontSize = 15.sp,
                    fontFamily = InterFont,
                    color = TextSecondary.copy(alpha = contentAlpha),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
            }

            // Real installer progress (parsed from the msiexec log) replaces the elapsed-time
            // counter; fall back to the timer when the installer reports no percentage.
            val progressLabel =
                when {
                    showElapsed -> formatElapsed(elapsedSeconds)
                    !isIndeterminate -> {
                        val pct = "${progress.coerceIn(0, 100)}%"
                        if (installAction.isNotBlank()) "$installAction · $pct" else pct
                    }
                    else -> null
                }
            if (progressLabel != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = progressLabel,
                    fontSize = 14.sp,
                    fontFamily = InterFont,
                    color = TextDim.copy(alpha = contentAlpha),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
            }
        }
    }
}

private fun formatElapsed(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val minutes = s / 60
    val secs = s % 60
    return if (minutes > 0) "$minutes:${secs.toString().padStart(2, '0')}" else "${secs}s"
}

@Composable
private fun SegmentedProgressBar(alpha: Float, progress: Int? = null) {
    val sweep =
        rememberInfiniteTransition(label = "segmentSweep").animateFloat(
            initialValue = -0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "sweep",
        )

    val segmentCount = 5
    val gap = 6.dp
    val segmentWidth = 40.dp
    Canvas(
        modifier =
            Modifier.size(
                width = segmentWidth * segmentCount + gap * (segmentCount - 1),
                height = 3.dp,
            ),
    ) {
        val gapPx = gap.toPx()
        val segW = (size.width - gapPx * (segmentCount - 1)) / segmentCount
        val corner = CornerRadius(size.height / 2f)

        // Indeterminate: a bright window sweeps across the segments. Determinate: the bar fills
        // left-to-right up to the reported percentage.
        val fillRight = if (progress == null) -1f else size.width * (progress.coerceIn(0, 100) / 100f)
        val barW = size.width * 0.34f
        val barLeft = size.width * sweep.value - barW / 2f
        val barRight = barLeft + barW

        for (i in 0 until segmentCount) {
            val segLeft = i * (segW + gapPx)
            val segRight = segLeft + segW
            drawRoundRect(
                color = TrackColor.copy(alpha = 0.85f * alpha),
                topLeft = Offset(segLeft, 0f),
                size = Size(segW, size.height),
                cornerRadius = corner,
            )

            val interLeft: Float
            val interRight: Float
            val highlightAlpha: Float
            if (progress == null) {
                interLeft = maxOf(segLeft, barLeft)
                interRight = minOf(segRight, barRight)
                val center = (barLeft + barRight) / 2f
                val mid = (interLeft + interRight) / 2f
                highlightAlpha = (1f - (abs(mid - center) / (barW / 2f))).coerceIn(0f, 1f)
            } else {
                interLeft = segLeft
                interRight = minOf(segRight, fillRight)
                highlightAlpha = 1f
            }

            if (interRight > interLeft) {
                drawRoundRect(
                    color = AccentColor.copy(alpha = highlightAlpha * alpha),
                    topLeft = Offset(interLeft, 0f),
                    size = Size(interRight - interLeft, size.height),
                    cornerRadius = corner,
                )
            }
        }
    }
}

@Composable
private fun TiltedIconWall(icons: List<ImageBitmap>, modifier: Modifier = Modifier) {
    val drift =
        rememberInfiniteTransition(label = "wallDrift").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(WALL_DRIFT_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "drift",
        )

    val count = if (icons.isEmpty()) WALL_FALLBACK_COUNT else icons.size
    Canvas(modifier = modifier) {
        val capW = 92.dp.toPx()
        val capH = 138.dp.toPx()
        val gap = 12.dp.toPx()
        val radius = 10.dp.toPx()
        val run = capH + gap
        val cover = sqrt(size.width * size.width + size.height * size.height) / 2f + run
        val stepX = capW + gap
        val columns = (cover * 2f / stepX).toInt() + 1
        val rows = (cover * 2f / run).toInt() + 1

        rotate(degrees = -13f, pivot = center) {
            val halfW = columns / 2f * stepX
            val halfH = rows / 2f * run
            for (col in 0 until columns) {
                val shift = if (col % 2 == 0) -drift.value * run else drift.value * run - run
                val x = center.x - halfW + col * stepX
                for (row in 0 until rows) {
                    val y = center.y - halfH + row * run + shift
                    val idx = (col * 5 + row * 3) % count
                    drawWallCard(icons.getOrNull(idx), Offset(x, y), Size(capW, capH), radius)
                }
            }
        }
    }
}

private fun DrawScope.drawWallCard(icon: ImageBitmap?, topLeft: Offset, size: Size, radius: Float) {
    drawRoundRect(
        brush =
            Brush.linearGradient(
                colors = listOf(Color(0x1EFFFFFF), Color(0x08FFFFFF)),
                start = topLeft,
                end = Offset(topLeft.x + size.width, topLeft.y + size.height),
            ),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(radius),
    )
    drawRoundRect(
        color = Color(0x12FFFFFF),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(radius),
        style = Stroke(1.dp.toPx()),
    )
    if (icon != null) {
        val side = minOf(size.width, size.height) * 0.54f
        val scale = side / maxOf(icon.width, icon.height)
        val dw = (icon.width * scale).roundToInt()
        val dh = (icon.height * scale).roundToInt()
        drawImage(
            image = icon,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(icon.width, icon.height),
            dstOffset =
                IntOffset(
                    (topLeft.x + (size.width - dw) / 2f).roundToInt(),
                    (topLeft.y + (size.height - dh) / 2f).roundToInt(),
                ),
            dstSize = IntSize(dw, dh),
            alpha = 0.9f,
        )
    }
}

private fun loadLaunchIcons(context: Context, container: Container?, shortcut: Shortcut?): List<ImageBitmap> {
    val bitmaps = ArrayList<Bitmap>()
    val seen = HashSet<String>()
    if (shortcut != null) {
        shortcut.icon?.let {
            bitmaps.add(it)
            seen.add(shortcut.file.name)
        }
    }
    if (shortcut != null && container != null) {
        runCatching {
            val desktopDir = File(container.getUserDir(), "Desktop")
            for (file in desktopDir.listFiles().orEmpty()) {
                if (bitmaps.size >= MAX_LAUNCH_ICONS) break
                if (!file.name.endsWith(".desktop") || !seen.add(file.name)) continue
                val icon = Shortcut(container, file).icon ?: continue
                bitmaps.add(icon)
            }
        }
    }
    if (bitmaps.isEmpty()) {
        loadAppIconBitmap(context)?.let { bitmaps.add(it) }
    }
    return bitmaps.map { it.asImageBitmap() }
}

private fun loadAppIconBitmap(context: Context): Bitmap? {
    return runCatching {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        if (drawable is BitmapDrawable) {
            drawable.bitmap
        } else {
            val width = drawable.intrinsicWidth.let { if (it > 0) it else 192 }
            val height = drawable.intrinsicHeight.let { if (it > 0) it else 192 }
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            bitmap
        }
    }.getOrNull()
}

private fun setupContainerLaunchComposeView(
    composeView: ComposeView,
    state: ContainerLaunchDialogState,
    activity: Activity,
    container: Container?,
    shortcut: Shortcut?,
) {
    if (activity is LifecycleOwner) {
        composeView.setViewTreeLifecycleOwner(activity)
    }
    if (activity is SavedStateRegistryOwner) {
        composeView.setViewTreeSavedStateRegistryOwner(activity)
    }
    composeView.setContent {
        WinlatorTheme(darkTheme = true) {
            ContainerLaunchDialogContent(state, activity, container, shortcut)
        }
    }
}