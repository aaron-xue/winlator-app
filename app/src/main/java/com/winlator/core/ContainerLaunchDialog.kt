package com.winlator.core

import android.app.Activity
import android.app.Dialog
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.winlator.ui.theme.WinlatorTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// 打开容器时的全屏启动画面，风格对齐 WinNative 的 PreloaderDialog。
class ContainerLaunchDialog(private val activity: Activity) {
    private var dialog: Dialog? = null
    private val state = ContainerLaunchDialogState()
    private val uiHandler = Handler(Looper.getMainLooper())

    private fun create() {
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
            setupContainerLaunchComposeView(composeView, state, activity)
            setContentView(composeView)
        }
    }

    fun show(text: String, title: String, subtitle: String) {
        if (dialog == null) create()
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

private data class Particle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
    val phaseOffset: Float,
)

private val BgTop = Color(0xFF07090F)
private val BgBottom = Color(0xFF0C1018)
private val TextPrimary = Color(0xFFF5F8FF)
private val TextSecondary = Color(0xFFA1B1C8)
private val TextDim = Color(0xFF65748B)
private val TrackColor = Color(0xFF202A3A)
private val AccentColor = Color(0xFF1A9FFF)

private val InterFont = FontFamily(Font(R.font.inter_medium))

@Composable
private fun ContainerLaunchDialogContent(state: ContainerLaunchDialogState) {
    val text by state.text
    val title by state.title
    val subtitle by state.subtitle

    val particles =
        remember {
            List(8) { i ->
                val hash = ((i * 7919 + 104729) % 10000) / 10000f
                Particle(
                    x = ((i * 3571 + 7321) % 10000) / 10000f,
                    y = ((i * 5323 + 1931) % 10000) / 10000f,
                    speed = (1 + (i % 2)).toFloat(),
                    size = 1.1f + hash * 1.6f,
                    alpha = 0.08f + hash * 0.1f,
                    phaseOffset = hash * 6.2832f,
                )
            }
        }

    val infiniteTransition = rememberInfiniteTransition(label = "launchMotion")
    val glowPulse =
        infiniteTransition.animateFloat(
            initialValue = 0.74f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(5200, easing = EaseInOut), RepeatMode.Reverse),
            label = "glowPulse",
        )
    val particlePhase =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
            label = "particlePhase",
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
                            x = w * (0.5f + 0.025f * sin(particlePhase.value * 2f * PI).toFloat()),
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

                    particles.forEach { particle ->
                        val raw = (particle.y - particlePhase.value * particle.speed) % 1f
                        val t = if (raw < 0f) raw + 1f else raw
                        val drift =
                            sin((particlePhase.value * 2f * PI).toFloat() + particle.phaseOffset) * w * 0.018f
                        val fade =
                            when {
                                t < 0.12f -> t / 0.12f
                                t > 0.9f -> (1f - t) / 0.1f
                                else -> 1f
                            }
                        drawCircle(
                            color = AccentColor.copy(alpha = particle.alpha * fade),
                            radius = particle.size.dp.toPx(),
                            center = Offset(w * particle.x + drift, h * t),
                        )
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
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

            NeonCometRing(accentColor = AccentColor, alpha = contentAlpha)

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
        }
    }
}

@Composable
private fun NeonCometRing(accentColor: Color, alpha: Float) {
    val infiniteTransition = rememberInfiniteTransition(label = "ringMotion")
    val rotation =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "ringRotation",
        )

    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 4.dp.toPx()
            val inset = strokeWidth / 2f + 2.dp.toPx()
            val arcSize =
                Size(
                    width = size.width - inset * 2f,
                    height = size.height - inset * 2f,
                )
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f
            val sweep = 280f
            val startAngle = rotation.value
            val endAngle = startAngle + sweep
            val endRadians = Math.toRadians(endAngle.toDouble())
            val leadDot =
                Offset(
                    x = center.x + radius * cos(endRadians).toFloat(),
                    y = center.y + radius * sin(endRadians).toFloat(),
                )

            drawArc(
                color = TrackColor.copy(alpha = 0.7f * alpha),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            val head = sweep / 360f
            val cometStops =
                arrayOf(
                    0f to Color.Transparent,
                    head * 0.55f to accentColor.copy(alpha = 0.35f * alpha),
                    head * 0.85f to accentColor.copy(alpha = 0.85f * alpha),
                    head to accentColor.copy(alpha = 0.95f * alpha),
                    1f to Color.Transparent,
                )
            rotate(degrees = startAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(colorStops = cometStops, center = center),
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }

            drawCircle(
                color = accentColor.copy(alpha = 0.2f * alpha),
                radius = 3.5.dp.toPx(),
                center = leadDot,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f * alpha),
                radius = 1.5.dp.toPx(),
                center = leadDot,
            )
        }
    }
}

private fun setupContainerLaunchComposeView(
    composeView: ComposeView,
    state: ContainerLaunchDialogState,
    activity: Activity,
) {
    if (activity is LifecycleOwner) {
        composeView.setViewTreeLifecycleOwner(activity)
    }
    if (activity is SavedStateRegistryOwner) {
        composeView.setViewTreeSavedStateRegistryOwner(activity)
    }
    composeView.setContent {
        WinlatorTheme(darkTheme = true) {
            ContainerLaunchDialogContent(state)
        }
    }
}