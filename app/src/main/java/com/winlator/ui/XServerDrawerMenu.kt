package com.winlator.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Monitor
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.R
import kotlin.math.roundToInt
import com.winlator.ui.theme.WinlatorTheme

data class XServerDrawerItem(
    val itemId: Int,
    val title: String,
    val icon: ImageVector,
    val active: Boolean = false,
)

fun interface XServerDrawerActionListener {
    fun onActionSelected(itemId: Int)
}

abstract class XServerDrawerInputControlsHandler {
    open fun getProfiles(): List<String> = emptyList()
    open fun getSelectedProfileIndex(): Int = 0
    open fun isRelativeMouseMovement(): Boolean = false
    open fun isMoveCursorToTouchpoint(): Boolean = false
    open fun isShowTouchscreenControls(): Boolean = false
    open fun isSimTouchScreen(): Boolean = false
    open fun onProfileSelected(index: Int) {}
    open fun onRelativeMouseMovementChanged(enabled: Boolean) {}
    open fun onMoveCursorToTouchpointChanged(enabled: Boolean) {}
    open fun onShowTouchscreenControlsChanged(enabled: Boolean) {}
    open fun onSimTouchScreenChanged(enabled: Boolean) {}
    open fun onSettingsClick() {}
}

abstract class XServerDrawerScreenEffectHandler {
    open fun getProfiles(): List<String> = emptyList()
    open fun getSelectedProfileIndex(): Int = 0
    open fun getBrightness(): Float = 0f
    open fun getContrast(): Float = 0f
    open fun getGamma(): Float = 1f
    open fun isFXAAEnabled(): Boolean = false
    open fun isCRTShaderEnabled(): Boolean = false
    open fun onProfileSelected(index: Int) {}
    open fun onBrightnessChanged(value: Float) {}
    open fun onContrastChanged(value: Float) {}
    open fun onGammaChanged(value: Float) {}
    open fun onFXAAChanged(enabled: Boolean) {}
    open fun onCRTShaderChanged(enabled: Boolean) {}
    open fun onAddProfileClick() {}
    open fun onRemoveProfileClick() {}
    open fun onResetClick() {}
}

abstract class XServerDrawerFrameGenHandler {
    open fun isAvailable(): Boolean = false
    open fun isEnabled(): Boolean = false
    open fun getTargetRate(): Int = 0
    open fun getMultiplier(): Int = 2
    open fun getFlowScale(): Int = 70
    open fun onEnabledChanged(enabled: Boolean) {}
    open fun onTargetRateChanged(value: Int) {}
    open fun onMultiplierChanged(value: Int) {}
    open fun onFlowScaleChanged(value: Int) {}
}

abstract class XServerDrawerHudHandler {
    open fun isEnabled(): Boolean = false
    open fun getScale(): Float = 1f
    open fun getAlpha(): Float = 1f
    open fun isElementEnabled(index: Int): Boolean = false
    open fun onEnabledChanged(enabled: Boolean) {}
    open fun onScaleChanged(value: Float) {}
    open fun onAlphaChanged(value: Float) {}
    open fun onElementChanged(index: Int, enabled: Boolean) {}
}

class XServerDrawerRevealController {
    internal val inputControlsRefreshToken = mutableStateOf(0)
    internal val screenEffectRefreshToken = mutableStateOf(0)
    internal val frameGenRefreshToken = mutableStateOf(0)
    internal val hudRefreshToken = mutableStateOf(0)

    fun notifyInputControlsChanged() {
        inputControlsRefreshToken.value++
    }

    fun notifyScreenEffectChanged() {
        screenEffectRefreshToken.value++
    }

    fun notifyFrameGenChanged() {
        frameGenRefreshToken.value++
    }

    fun notifyHudChanged() {
        hudRefreshToken.value++
    }
}

fun setupXServerDrawerComposeView(
    composeView: ComposeView,
    showLogs: Boolean,
    listener: XServerDrawerActionListener,
    inputControlsHandler: XServerDrawerInputControlsHandler,
    screenEffectHandler: XServerDrawerScreenEffectHandler,
    frameGenHandler: XServerDrawerFrameGenHandler,
    hudHandler: XServerDrawerHudHandler,
    onClose: () -> Unit,
): XServerDrawerRevealController {
    val controller = XServerDrawerRevealController()
    val context: Context = composeView.context

    val mainMenuTitle = context.getString(R.string.session_drawer_main_menu_title)

    val railItems =
        buildList {
            add(XServerDrawerItem(R.id.menu_item_input_controls, context.getString(R.string.input_controls), Icons.Outlined.SportsEsports))
            add(XServerDrawerItem(R.id.menu_item_screen_effect, context.getString(R.string.screen_effect), Icons.Outlined.Tune))
            add(XServerDrawerItem(R.id.menu_item_frame_generation, context.getString(R.string.frame_generation), Icons.Outlined.Bolt))
            add(XServerDrawerItem(R.id.menu_item_hud, context.getString(R.string.session_drawer_hud), Icons.Outlined.Speed))
        }

    val cardItems =
        buildList {
            add(XServerDrawerItem(R.id.menu_item_keyboard, context.getString(R.string.keyboard), Icons.Outlined.Keyboard))
            add(XServerDrawerItem(R.id.menu_item_toggle_fullscreen, context.getString(R.string.toggle_fullscreen), Icons.Outlined.Fullscreen))
            add(XServerDrawerItem(R.id.menu_item_active_windows, context.getString(R.string.active_windows), Icons.AutoMirrored.Outlined.ViewList))
            add(XServerDrawerItem(R.id.menu_item_task_manager, context.getString(R.string.task_manager), Icons.Outlined.Monitor))
            add(XServerDrawerItem(R.id.menu_item_magnifier, context.getString(R.string.magnifier), Icons.Outlined.ZoomIn))
            add(XServerDrawerItem(R.id.menu_item_pip_mode, context.getString(R.string.pip_mode), Icons.Outlined.PictureInPictureAlt))
            add(XServerDrawerItem(R.id.menu_item_touchpad_help, context.getString(R.string.touchpad_help), Icons.Outlined.TouchApp))
            if (showLogs) {
                add(XServerDrawerItem(R.id.menu_item_logs, context.getString(R.string.logs), Icons.Outlined.Terminal))
            }
        }

    val pauseItem = XServerDrawerItem(R.id.menu_item_pause, context.getString(R.string.session_drawer_pause), Icons.Outlined.Pause)
    val exitItem = XServerDrawerItem(R.id.menu_item_exit, context.getString(R.string.exit), Icons.AutoMirrored.Outlined.ExitToApp)

    composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    composeView.setContent {
        WinlatorTheme {
            XServerDrawerContent(
                mainMenuTitle = mainMenuTitle,
                railItems = railItems,
                cardItems = cardItems,
                pauseItem = pauseItem,
                exitItem = exitItem,
                listener = listener,
                inputControlsHandler = inputControlsHandler,
                inputControlsRefreshToken = controller.inputControlsRefreshToken.value,
                screenEffectHandler = screenEffectHandler,
                screenEffectRefreshToken = controller.screenEffectRefreshToken.value,
                frameGenHandler = frameGenHandler,
                frameGenRefreshToken = controller.frameGenRefreshToken.value,
                hudHandler = hudHandler,
                hudRefreshToken = controller.hudRefreshToken.value,
                onClose = onClose,
            )
        }
    }
    return controller
}

private val DrawerAccent = SessionDrawerStyle.Accent
private val DrawerActiveAccent = SessionDrawerStyle.ActiveAccent
private val DrawerFocusFill = SessionDrawerStyle.FocusFill
private val DrawerTextPrimary = SessionDrawerStyle.TextPrimary
private val DrawerTextSecondary = SessionDrawerStyle.TextSecondary
private val TopRailSurfaceColor = SessionDrawerStyle.TopRailSurface
private val TileExitResting = SessionDrawerStyle.TileExitResting
private val TileExitPressed = SessionDrawerStyle.TileExitPressed
private val PaneInnerResting = SessionDrawerStyle.PaneInnerResting
private val PaneInnerPressed = SessionDrawerStyle.PaneInnerPressed
private val RestingCardBorder = SessionDrawerStyle.RestingCardBorder
private val DisabledCardBorder = SessionDrawerStyle.DisabledCardBorder
private val ActiveCardBorder = SessionDrawerStyle.ActiveCardBorder
private val GlassExitTint = SessionDrawerStyle.GlassExitTint
private val BottomDividerColor = SessionDrawerStyle.Divider
private const val DrawerGradientLift = SessionDrawerStyle.GradientLift

private val LocalPaneScale = staticCompositionLocalOf { 1f }

private val TopRailTileMinWidth = 60.dp
private val TopRailTileHorizontalPadding = 10.dp
private val TopRailTileTopPadding = 10.dp
private val TopRailTileBottomPadding = 7.dp
private val TopRailTileSpacing = 10.dp

private const val ActionCardColumns = 3
private val ActionCardSpacing = 8.dp

private fun computePaneScale(availableHeight: Dp): Float =
    (availableHeight.value / SessionDrawerStyle.PaneScaleReferenceHeightDp)
        .coerceIn(SessionDrawerStyle.PaneScaleMin, 1f)

@Composable
private fun XServerDrawerContent(
    mainMenuTitle: String,
    railItems: List<XServerDrawerItem>,
    cardItems: List<XServerDrawerItem>,
    pauseItem: XServerDrawerItem,
    exitItem: XServerDrawerItem,
    listener: XServerDrawerActionListener,
    inputControlsHandler: XServerDrawerInputControlsHandler,
    inputControlsRefreshToken: Int,
    screenEffectHandler: XServerDrawerScreenEffectHandler,
    screenEffectRefreshToken: Int,
    frameGenHandler: XServerDrawerFrameGenHandler,
    frameGenRefreshToken: Int,
    hudHandler: XServerDrawerHudHandler,
    hudRefreshToken: Int,
    onClose: () -> Unit,
) {
    val inputControlsKey = remember { R.id.menu_item_input_controls.toString() }
    val screenEffectKey = remember { R.id.menu_item_screen_effect.toString() }
    val frameGenKey = remember { R.id.menu_item_frame_generation.toString() }
    val hudKey = remember { R.id.menu_item_hud.toString() }
    var openPane by remember { mutableStateOf("menu") }

    var inputProfiles by remember { mutableStateOf(listOf<String>()) }
    var inputSelectedIndex by remember { mutableStateOf(0) }
    var inputRelativeMouse by remember { mutableStateOf(false) }
    var inputMoveCursorToTouchpoint by remember { mutableStateOf(false) }
    var inputShowTouch by remember { mutableStateOf(false) }
    var inputSimTouch by remember { mutableStateOf(false) }

    var screenProfiles by remember { mutableStateOf(listOf<String>()) }
    var screenSelectedIndex by remember { mutableStateOf(0) }
    var screenBrightness by remember { mutableStateOf(0f) }
    var screenContrast by remember { mutableStateOf(0f) }
    var screenGamma by remember { mutableStateOf(1f) }
    var screenFXAA by remember { mutableStateOf(false) }
    var screenCRT by remember { mutableStateOf(false) }

    var frameGenAvailable by remember { mutableStateOf(false) }
    var frameGenEnabled by remember { mutableStateOf(false) }
    var frameGenTargetRate by remember { mutableStateOf(0) }
    var frameGenMultiplier by remember { mutableStateOf(2) }
    var frameGenFlowScale by remember { mutableStateOf(70) }

    var hudEnabled by remember { mutableStateOf(false) }
    var hudScale by remember { mutableStateOf(1f) }
    var hudAlpha by remember { mutableStateOf(1f) }
    var hudElements by remember { mutableStateOf(List(10) { false }) }

    LaunchedEffect(openPane, inputControlsRefreshToken) {
        if (openPane == inputControlsKey) {
            inputProfiles = inputControlsHandler.getProfiles()
            inputSelectedIndex = inputControlsHandler.getSelectedProfileIndex()
            inputRelativeMouse = inputControlsHandler.isRelativeMouseMovement()
            inputMoveCursorToTouchpoint = inputControlsHandler.isMoveCursorToTouchpoint()
            inputShowTouch = inputControlsHandler.isShowTouchscreenControls()
            inputSimTouch = inputControlsHandler.isSimTouchScreen()
        }
    }

    LaunchedEffect(openPane, screenEffectRefreshToken) {
        if (openPane == screenEffectKey) {
            screenProfiles = screenEffectHandler.getProfiles()
            screenSelectedIndex = screenEffectHandler.getSelectedProfileIndex()
            screenBrightness = screenEffectHandler.getBrightness()
            screenContrast = screenEffectHandler.getContrast()
            screenGamma = screenEffectHandler.getGamma()
            screenFXAA = screenEffectHandler.isFXAAEnabled()
            screenCRT = screenEffectHandler.isCRTShaderEnabled()
        }
    }

    LaunchedEffect(openPane, frameGenRefreshToken) {
        if (openPane == frameGenKey) {
            frameGenAvailable = frameGenHandler.isAvailable()
            frameGenEnabled = frameGenHandler.isEnabled()
            frameGenTargetRate = frameGenHandler.getTargetRate()
            frameGenMultiplier = frameGenHandler.getMultiplier()
            frameGenFlowScale = frameGenHandler.getFlowScale()
        }
    }

    LaunchedEffect(openPane, hudRefreshToken) {
        if (openPane == hudKey) {
            hudEnabled = hudHandler.isEnabled()
            hudScale = hudHandler.getScale()
            hudAlpha = hudHandler.getAlpha()
            hudElements = List(10) { hudHandler.isElementEnabled(it) }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = SessionDrawerStyle.StartPadding,
                        top = SessionDrawerStyle.VerticalPadding,
                        bottom = SessionDrawerStyle.VerticalPadding,
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(SessionDrawerStyle.PaneSurface)
                    .controllerBack(onBack = {
                        if (openPane != "menu") openPane = "menu" else onClose()
                    }),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val paneScale = computePaneScale(maxHeight)
                CompositionLocalProvider(LocalPaneScale provides paneScale) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TopRail(
                            mainMenuTitle = mainMenuTitle,
                            railItems = railItems,
                            selectedKey = openPane,
                            onMenuClick = { openPane = "menu" },
                            onTabClick = { item ->
                                when (item.itemId) {
                                    R.id.menu_item_input_controls -> openPane = inputControlsKey
                                    R.id.menu_item_screen_effect -> openPane = screenEffectKey
                                    R.id.menu_item_frame_generation -> openPane = frameGenKey
                                    R.id.menu_item_hud -> openPane = hudKey
                                    else -> listener.onActionSelected(item.itemId)
                                }
                            },
                        )

                        ThinDivider()

                        when (openPane) {
                            inputControlsKey -> {
                                InputControlsPaneContent(
                                    profiles = inputProfiles,
                                    selectedProfileIndex = inputSelectedIndex,
                                    relativeMouseMovement = inputRelativeMouse,
                                    moveCursorToTouchpoint = inputMoveCursorToTouchpoint,
                                    showTouchscreenControls = inputShowTouch,
                                    simTouchScreen = inputSimTouch,
                                    onProfileSelected = { index ->
                                        inputSelectedIndex = index
                                        inputControlsHandler.onProfileSelected(index)
                                    },
                                    onRelativeMouseMovementChanged = { enabled ->
                                        inputRelativeMouse = enabled
                                        inputControlsHandler.onRelativeMouseMovementChanged(enabled)
                                    },
                                    onMoveCursorToTouchpointChanged = { enabled ->
                                        inputMoveCursorToTouchpoint = enabled
                                        inputControlsHandler.onMoveCursorToTouchpointChanged(enabled)
                                    },
                                    onShowTouchscreenControlsChanged = { enabled ->
                                        inputShowTouch = enabled
                                        inputControlsHandler.onShowTouchscreenControlsChanged(enabled)
                                    },
                                    onSimTouchScreenChanged = { enabled ->
                                        inputSimTouch = enabled
                                        inputControlsHandler.onSimTouchScreenChanged(enabled)
                                    },
                                    onSettingsClick = { inputControlsHandler.onSettingsClick() },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                )
                            }

                            screenEffectKey -> {
                                ScreenEffectPaneContent(
                                    profiles = screenProfiles,
                                    selectedProfileIndex = screenSelectedIndex,
                                    brightness = screenBrightness,
                                    contrast = screenContrast,
                                    gamma = screenGamma,
                                    fxaaEnabled = screenFXAA,
                                    crtEnabled = screenCRT,
                                    onProfileSelected = { index ->
                                        screenSelectedIndex = index
                                        screenEffectHandler.onProfileSelected(index)
                                    },
                                    onBrightnessChanged = { value ->
                                        screenBrightness = value
                                        screenEffectHandler.onBrightnessChanged(value)
                                    },
                                    onContrastChanged = { value ->
                                        screenContrast = value
                                        screenEffectHandler.onContrastChanged(value)
                                    },
                                    onGammaChanged = { value ->
                                        screenGamma = value
                                        screenEffectHandler.onGammaChanged(value)
                                    },
                                    onFXAAChanged = { enabled ->
                                        screenFXAA = enabled
                                        screenEffectHandler.onFXAAChanged(enabled)
                                    },
                                    onCRTChanged = { enabled ->
                                        screenCRT = enabled
                                        screenEffectHandler.onCRTShaderChanged(enabled)
                                    },
                                    onAddProfileClick = { screenEffectHandler.onAddProfileClick() },
                                    onRemoveProfileClick = { screenEffectHandler.onRemoveProfileClick() },
                                    onResetClick = { screenEffectHandler.onResetClick() },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                )
                            }

                            frameGenKey -> {
                                FrameGenPaneContent(
                                    available = frameGenAvailable,
                                    enabled = frameGenEnabled,
                                    targetRate = frameGenTargetRate,
                                    multiplier = frameGenMultiplier,
                                    flowScale = frameGenFlowScale,
                                    onEnabledChanged = { enabled ->
                                        frameGenEnabled = enabled
                                        frameGenHandler.onEnabledChanged(enabled)
                                    },
                                    onTargetRateChanged = { value ->
                                        frameGenTargetRate = value
                                        frameGenHandler.onTargetRateChanged(value)
                                    },
                                    onMultiplierChanged = { value ->
                                        frameGenMultiplier = value
                                        frameGenHandler.onMultiplierChanged(value)
                                    },
                                    onFlowScaleChanged = { value ->
                                        frameGenFlowScale = value
                                        frameGenHandler.onFlowScaleChanged(value)
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                )
                            }

                            hudKey -> {
                                HUDPaneContent(
                                    enabled = hudEnabled,
                                    scale = hudScale,
                                    alpha = hudAlpha,
                                    elements = hudElements,
                                    onEnabledChanged = { enabled ->
                                        hudEnabled = enabled
                                        hudHandler.onEnabledChanged(enabled)
                                    },
                                    onScaleChanged = { value ->
                                        hudScale = value
                                        hudHandler.onScaleChanged(value)
                                    },
                                    onAlphaChanged = { value ->
                                        hudAlpha = value
                                        hudHandler.onAlphaChanged(value)
                                    },
                                    onElementChanged = { index, enabled ->
                                        hudElements = hudElements.toMutableList().also { it[index] = enabled }
                                        hudHandler.onElementChanged(index, enabled)
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                )
                            }

                            else -> {
                                ActionCardGrid(
                                    cardItems = cardItems,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    onClick = { item ->
                                        listener.onActionSelected(item.itemId)
                                    },
                                )
                            }
                        }

                        ThinDivider()

                        BottomActions(
                            pauseItem = pauseItem,
                            exitItem = exitItem,
                            onClick = { item ->
                                listener.onActionSelected(item.itemId)
                            },
                        )
                    }
                }
            }
        }
    }
}

private data class RailTileBounds(val offsetX: Float, val width: Float, val height: Float)

@Composable
private fun TopRail(
    mainMenuTitle: String,
    railItems: List<XServerDrawerItem>,
    selectedKey: String,
    onMenuClick: () -> Unit,
    onTabClick: (XServerDrawerItem) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val density = LocalDensity.current

    val tileBounds = remember { mutableStateMapOf<String, RailTileBounds>() }
    val railScroll = rememberScrollState()

    val selectedBounds = tileBounds[selectedKey]

    val indicatorAnimSpec = tween<Dp>(durationMillis = 240, easing = FastOutSlowInEasing)
    val indicatorX by animateDpAsState(
        targetValue = selectedBounds?.let { with(density) { it.offsetX.toDp() } } ?: 0.dp,
        animationSpec = indicatorAnimSpec,
        label = "topRailIndicatorX",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = selectedBounds?.let { with(density) { it.width.toDp() } } ?: 0.dp,
        animationSpec = indicatorAnimSpec,
        label = "topRailIndicatorW",
    )
    val indicatorTileHeight by animateDpAsState(
        targetValue = selectedBounds?.let { with(density) { it.height.toDp() } } ?: 0.dp,
        animationSpec = indicatorAnimSpec,
        label = "topRailIndicatorTileHeight",
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selectedBounds != null) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "topRailIndicatorAlpha",
    )

    val underlineThickness = (2f * paneScale).dp
    val underlineHorizontalInset = (6f * paneScale).dp

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(TopRailSurfaceColor)
                .padding(
                    start = (10f * paneScale).dp,
                    end = (10f * paneScale).dp,
                    top = (5f * paneScale).dp,
                    bottom = (2f * paneScale).dp,
                ),
    ) {
        if (selectedBounds != null) {
            Box(
                modifier =
                    Modifier
                        .offset(
                            x = indicatorX - with(density) { railScroll.value.toDp() } + underlineHorizontalInset,
                            y = indicatorTileHeight - underlineThickness,
                        )
                        .width((indicatorWidth - underlineHorizontalInset * 2).coerceAtLeast(0.dp))
                        .height(underlineThickness)
                        .graphicsLayer { alpha = indicatorAlpha }
                        .clip(RoundedCornerShape(underlineThickness / 2))
                        .background(DrawerAccent),
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(railScroll),
            horizontalArrangement = Arrangement.spacedBy(TopRailTileSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopRailTile(
                icon = Icons.Outlined.Apps,
                label = mainMenuTitle,
                active = false,
                selected = selectedKey == "menu",
                onClick = onMenuClick,
                tileKey = "menu",
                onBoundsChanged = { tileBounds["menu"] = it },
            )
            railItems.forEach { item ->
                TopRailTile(
                    icon = item.icon,
                    label = item.title,
                    active = item.active,
                    selected = selectedKey == item.itemId.toString(),
                    onClick = { onTabClick(item) },
                    tileKey = item.itemId.toString(),
                    onBoundsChanged = { tileBounds[item.itemId.toString()] = it },
                )
            }
        }
    }
}

@Composable
private fun TopRailTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    tileKey: String,
    onBoundsChanged: (RailTileBounds) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value

    val minWidth = TopRailTileMinWidth * paneScale
    val horizontalPadding = TopRailTileHorizontalPadding * paneScale
    val topPadding = TopRailTileTopPadding * paneScale
    val bottomPadding = TopRailTileBottomPadding * paneScale
    val cornerRadius = (12f * paneScale).dp

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        label = "topRailScale_$tileKey",
    )
    val bgColor by animateColorAsState(
        targetValue =
            when {
                pressed && !selected -> SessionDrawerStyle.PaneSurfacePressed
                else -> Color.Transparent
            },
        animationSpec = tween(120),
        label = "topRailBg_$tileKey",
    )
    val tint by animateColorAsState(
        targetValue =
            when {
                selected -> DrawerAccent
                active -> DrawerActiveAccent
                else -> DrawerTextPrimary
            },
        animationSpec = tween(120),
        label = "topRailTint_$tileKey",
    )

    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier =
            Modifier
                .defaultMinSize(minWidth = minWidth)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInParent()
                    onBoundsChanged(
                        RailTileBounds(
                            offsetX = bounds.left,
                            width = bounds.width,
                            height = bounds.height,
                        ),
                    )
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(bgColor)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .controllerConfirm { onClick() }
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = topPadding,
                    bottom = bottomPadding,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size((22f * paneScale).dp),
        )
        Spacer(Modifier.height((2f * paneScale).dp))
        Text(
            text = label,
            color = DrawerTextPrimary,
            fontSize = (12f * paneScale).sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionCardGrid(
    cardItems: List<XServerDrawerItem>,
    modifier: Modifier = Modifier,
    onClick: (XServerDrawerItem) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val verticalPadding = (10f * paneScale).dp
    val horizontalPadding = (10f * paneScale).dp
    BoxWithConstraints(modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ActionCardSpacing),
                verticalArrangement = Arrangement.spacedBy(ActionCardSpacing),
                maxItemsInEachRow = ActionCardColumns,
            ) {
                cardItems.forEach { item ->
                    ActionCard(
                        item = item,
                        label = item.title,
                        modifier =
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                        onClick = { onClick(item) },
                    )
                }
                val trailing = (ActionCardColumns - cardItems.size % ActionCardColumns) % ActionCardColumns
                repeat(trailing) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActionCard(
    item: XServerDrawerItem,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val enabled = true

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        label = "actionCardScale_${item.itemId}",
    )
    val bgColor by animateColorAsState(
        targetValue =
            when {
                pressed -> PaneInnerPressed
                else -> PaneInnerResting
            },
        animationSpec = tween(120),
        label = "actionCardBg_${item.itemId}",
    )
    val borderColor by animateColorAsState(
        targetValue =
            when {
                item.active -> ActiveCardBorder
                else -> RestingCardBorder
            },
        animationSpec = tween(120),
        label = "actionCardBorder_${item.itemId}",
    )
    val tint by animateColorAsState(
        targetValue =
            when {
                item.active -> DrawerActiveAccent
                else -> DrawerTextPrimary
            },
        animationSpec = tween(120),
        label = "actionCardTint_${item.itemId}",
    )

    val cornerRadius = (12f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val topColor =
        Color(
            red = (bgColor.red + (1f - bgColor.red) * DrawerGradientLift).coerceIn(0f, 1f),
            green = (bgColor.green + (1f - bgColor.green) * DrawerGradientLift).coerceIn(0f, 1f),
            blue = (bgColor.blue + (1f - bgColor.blue) * DrawerGradientLift).coerceIn(0f, 1f),
            alpha = bgColor.alpha,
        )
    val cardBrush = Brush.verticalGradient(listOf(topColor, bgColor))
    Column(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(cardBrush)
                .border(1.dp, borderColor, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .controllerConfirm { onClick() }
                .padding(vertical = (8f * paneScale).dp, horizontal = (4f * paneScale).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.title,
            tint = tint,
            modifier = Modifier.size((24f * paneScale).dp),
        )
        Spacer(Modifier.height((4f * paneScale).dp))
        Text(
            text = label,
            color = if (enabled) DrawerTextPrimary else DrawerTextSecondary.copy(alpha = 0.45f),
            fontSize = (13f * paneScale).sp,
            fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.2.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomActions(
    pauseItem: XServerDrawerItem,
    exitItem: XServerDrawerItem,
    onClick: (XServerDrawerItem) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = (10f * paneScale).dp, vertical = (8f * paneScale).dp),
        horizontalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomActionButton(
            item = pauseItem,
            label = pauseItem.title,
            isExit = false,
            modifier = Modifier.weight(1f),
            onClick = { onClick(pauseItem) },
        )
        BottomActionButton(
            item = exitItem,
            label = exitItem.title,
            isExit = true,
            modifier = Modifier.weight(1f),
            onClick = { onClick(exitItem) },
        )
    }
}

@Composable
private fun BottomActionButton(
    item: XServerDrawerItem,
    label: String,
    isExit: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value

    val bgColor by animateColorAsState(
        targetValue =
            when {
                isExit && pressed -> TileExitPressed
                isExit -> TileExitResting
                pressed -> DrawerAccent.copy(alpha = 0.12f)
                else -> Color.Transparent
            },
        animationSpec = tween(120),
        label = "bottomActionBg_${item.itemId}",
    )
    val borderColor =
        when {
            isExit -> GlassExitTint.copy(alpha = 0.34f)
            else -> DrawerAccent.copy(alpha = 0.4f)
        }
    val tint =
        when {
            isExit -> GlassExitTint
            item.active -> DrawerActiveAccent
            else -> DrawerAccent
        }

    val cornerRadius = ((if (isExit) 14f else 10f) * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    Row(
        modifier =
            modifier
                .clip(shape)
                .background(bgColor)
                .border(1.dp, borderColor, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = rememberRipple(color = tint),
                    onClick = onClick,
                )
                .controllerConfirm { onClick() }
                .padding(horizontal = (12f * paneScale).dp, vertical = (10f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.title,
            tint = tint,
            modifier = Modifier.size((18f * paneScale).dp),
        )
        Spacer(Modifier.width((8f * paneScale).dp))
        Text(
            text = label,
            color = tint,
            fontSize = (13f * paneScale).sp,
            fontWeight = if (isExit) FontWeight.SemiBold else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ThinDivider() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BottomDividerColor),
    )
}

@Composable
private fun InputControlsPaneContent(
    profiles: List<String>,
    selectedProfileIndex: Int,
    relativeMouseMovement: Boolean,
    moveCursorToTouchpoint: Boolean,
    showTouchscreenControls: Boolean,
    simTouchScreen: Boolean,
    onProfileSelected: (Int) -> Unit,
    onRelativeMouseMovementChanged: (Boolean) -> Unit,
    onMoveCursorToTouchpointChanged: (Boolean) -> Unit,
    onShowTouchscreenControlsChanged: (Boolean) -> Unit,
    onSimTouchScreenChanged: (Boolean) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = (10f * paneScale).dp, vertical = (10f * paneScale).dp),
        verticalArrangement = Arrangement.spacedBy((10f * paneScale).dp),
    ) {
        InputControlsProfileRow(
            profiles = profiles,
            selectedIndex = selectedProfileIndex,
            onProfileSelected = onProfileSelected,
            onSettingsClick = onSettingsClick,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.show_touchscreen_controls),
            checked = showTouchscreenControls,
            onCheckedChange = onShowTouchscreenControlsChanged,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.relative_mouse_movement),
            checked = relativeMouseMovement,
            onCheckedChange = onRelativeMouseMovementChanged,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.move_cursor_to_touchpoint),
            checked = moveCursorToTouchpoint,
            onCheckedChange = onMoveCursorToTouchpointChanged,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.simulate_touch_screen),
            checked = simTouchScreen,
            onCheckedChange = onSimTouchScreenChanged,
        )
    }
}

@Composable
private fun InputControlsProfileRow(
    profiles: List<String>,
    selectedIndex: Int,
    onProfileSelected: (Int) -> Unit,
    onSettingsClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    var expanded by remember { mutableStateOf(false) }
    val selectedText = profiles.getOrElse(selectedIndex) { "" }

    val cornerRadius = (14f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val bgColor by animateColorAsState(
        targetValue = if (pressed) PaneInnerPressed else PaneInnerResting,
        animationSpec = tween(140),
        label = "inputControlsProfileBg",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(bgColor)
                        .border(1.dp, RestingCardBorder, shape)
                        .winlatorFocusRing(interactionSource, shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) { expanded = true }
                        .controllerConfirm { expanded = true }
                        .padding(horizontal = (12f * paneScale).dp, vertical = (5f * paneScale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedText,
                    color = DrawerTextPrimary,
                    fontSize = (14f * paneScale).sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = DrawerTextSecondary,
                    modifier = Modifier.size((22f * paneScale).dp),
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                profiles.forEachIndexed { index, name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onProfileSelected(index)
                            expanded = false
                        },
                        modifier = Modifier.controllerConfirm {
                            onProfileSelected(index)
                            expanded = false
                        },
                    )
                }
            }
        }

        val settingsInteraction = remember { MutableInteractionSource() }
        Box(
            modifier =
                Modifier
                    .size((44f * paneScale).dp)
                    .clip(shape)
                    .background(PaneInnerResting)
                    .border(1.dp, RestingCardBorder, shape)
                    .winlatorFocusRing(settingsInteraction, shape)
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        onClick = onSettingsClick,
                    )
                    .controllerConfirm { onSettingsClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = null,
                tint = DrawerTextPrimary,
                modifier = Modifier.size((20f * paneScale).dp),
            )
        }
    }
}

@Composable
private fun InputControlsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val cornerRadius = (12f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) { onCheckedChange(!checked) }
                .controllerConfirm { onCheckedChange(!checked) }
                .padding(horizontal = (12f * paneScale).dp, vertical = (3f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = DrawerTextPrimary,
            fontSize = (13f * paneScale).sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = DrawerAccent,
                    uncheckedColor = DrawerTextSecondary,
                ),
        )
    }
}

@Composable
private fun ScreenEffectPaneContent(
    profiles: List<String>,
    selectedProfileIndex: Int,
    brightness: Float,
    contrast: Float,
    gamma: Float,
    fxaaEnabled: Boolean,
    crtEnabled: Boolean,
    onProfileSelected: (Int) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onContrastChanged: (Float) -> Unit,
    onGammaChanged: (Float) -> Unit,
    onFXAAChanged: (Boolean) -> Unit,
    onCRTChanged: (Boolean) -> Unit,
    onAddProfileClick: () -> Unit,
    onRemoveProfileClick: () -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = (10f * paneScale).dp, vertical = (10f * paneScale).dp),
        verticalArrangement = Arrangement.spacedBy((10f * paneScale).dp),
    ) {
        ScreenEffectProfileRow(
            profiles = profiles,
            selectedIndex = selectedProfileIndex,
            onProfileSelected = onProfileSelected,
            onAddProfileClick = onAddProfileClick,
            onRemoveProfileClick = onRemoveProfileClick,
        )
        ScreenEffectSliderGroup(
            brightness = brightness,
            contrast = contrast,
            gamma = gamma,
            onBrightnessChanged = onBrightnessChanged,
            onContrastChanged = onContrastChanged,
            onGammaChanged = onGammaChanged,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.enable_fxaa),
            checked = fxaaEnabled,
            onCheckedChange = onFXAAChanged,
        )
        InputControlsToggleRow(
            label = context.getString(R.string.enable_crt_shader),
            checked = crtEnabled,
            onCheckedChange = onCRTChanged,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            ScreenEffectResetButton(onClick = onResetClick)
        }
    }
}

@Composable
private fun ScreenEffectProfileRow(
    profiles: List<String>,
    selectedIndex: Int,
    onProfileSelected: (Int) -> Unit,
    onAddProfileClick: () -> Unit,
    onRemoveProfileClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    var expanded by remember { mutableStateOf(false) }
    val selectedText = profiles.getOrElse(selectedIndex) { "" }

    val cornerRadius = (14f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val bgColor by animateColorAsState(
        targetValue = if (pressed) PaneInnerPressed else PaneInnerResting,
        animationSpec = tween(140),
        label = "screenEffectProfileBg",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(bgColor)
                        .border(1.dp, RestingCardBorder, shape)
                        .winlatorFocusRing(interactionSource, shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) { expanded = true }
                        .controllerConfirm { expanded = true }
                        .padding(horizontal = (12f * paneScale).dp, vertical = (5f * paneScale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedText,
                    color = DrawerTextPrimary,
                    fontSize = (14f * paneScale).sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = DrawerTextSecondary,
                    modifier = Modifier.size((22f * paneScale).dp),
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                profiles.forEachIndexed { index, name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onProfileSelected(index)
                            expanded = false
                        },
                        modifier = Modifier.controllerConfirm {
                            onProfileSelected(index)
                            expanded = false
                        },
                    )
                }
            }
        }

        ScreenEffectIconButton(
            icon = Icons.Outlined.Add,
            onClick = onAddProfileClick,
        )
        ScreenEffectIconButton(
            icon = Icons.Outlined.Delete,
            onClick = onRemoveProfileClick,
        )
    }
}

@Composable
private fun ScreenEffectIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val shape = RoundedCornerShape((14f * paneScale).dp)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size((44f * paneScale).dp)
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape)
                .winlatorFocusRing(interactionSource, shape)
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
            contentDescription = null,
            tint = DrawerTextPrimary,
            modifier = Modifier.size((20f * paneScale).dp),
        )
    }
}

@Composable
private fun ScreenEffectSliderGroup(
    brightness: Float,
    contrast: Float,
    gamma: Float,
    onBrightnessChanged: (Float) -> Unit,
    onContrastChanged: (Float) -> Unit,
    onGammaChanged: (Float) -> Unit,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current
    val shape = RoundedCornerShape((12f * paneScale).dp)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape)
                .padding(horizontal = (12f * paneScale).dp, vertical = (2f * paneScale).dp),
    ) {
        ScreenEffectSliderRow(
            label = context.getString(R.string.brightness),
            value = brightness,
            valueRange = -50f..50f,
            valueText = brightness.roundToInt().toString(),
            minText = "-50",
            maxText = "50",
            onValueChange = onBrightnessChanged,
        )
        ScreenEffectSliderRow(
            label = context.getString(R.string.contrast),
            value = contrast,
            valueRange = -100f..100f,
            valueText = contrast.roundToInt().toString(),
            minText = "-100",
            maxText = "100",
            onValueChange = onContrastChanged,
        )
        ScreenEffectSliderRow(
            label = context.getString(R.string.gamma),
            value = gamma,
            valueRange = 0.5f..3.0f,
            valueText = String.format(java.util.Locale.US, "%.2f", gamma),
            minText = "0.5",
            maxText = "3.0",
            onValueChange = onGammaChanged,
        )
    }
}

@Composable
private fun ScreenEffectSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    minText: String,
    maxText: String,
    onValueChange: (Float) -> Unit,
) {
    val paneScale = LocalPaneScale.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = DrawerTextPrimary,
                fontSize = (13f * paneScale).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = DrawerAccent,
                fontSize = (12f * paneScale).sp,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = minText,
                color = DrawerTextSecondary,
                fontSize = (10f * paneScale).sp,
            )
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
                colors =
                    SliderDefaults.colors(
                        thumbColor = DrawerAccent,
                        activeTrackColor = DrawerAccent,
                        inactiveTrackColor = PaneInnerPressed,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
            )
            Text(
                text = maxText,
                color = DrawerTextSecondary,
                fontSize = (10f * paneScale).sp,
            )
        }
    }
}

@Composable
private fun ScreenEffectResetButton(onClick: () -> Unit) {
    val paneScale = LocalPaneScale.current
    val shape = RoundedCornerShape((10f * paneScale).dp)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .widthIn(min = (74f * paneScale).dp)
                .height((36f * paneScale).dp)
                .clip(shape)
                .border(1.dp, DrawerAccent.copy(alpha = 0.4f), shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = rememberRipple(color = DrawerAccent),
                    onClick = onClick,
                )
                .controllerConfirm { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = LocalContext.current.getString(R.string.reset),
            color = DrawerAccent,
            fontSize = (11f * paneScale).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun flowScaleText(context: Context, value: Int): String =
    when {
        value <= 25 -> context.getString(R.string.frame_generation_flow_low)
        value <= 50 -> context.getString(R.string.frame_generation_flow_medium)
        value <= 75 -> context.getString(R.string.frame_generation_flow_high)
        else -> context.getString(R.string.frame_generation_flow_ultra)
    }

@Composable
private fun FrameGenPaneContent(
    available: Boolean,
    enabled: Boolean,
    targetRate: Int,
    multiplier: Int,
    flowScale: Int,
    onEnabledChanged: (Boolean) -> Unit,
    onTargetRateChanged: (Int) -> Unit,
    onMultiplierChanged: (Int) -> Unit,
    onFlowScaleChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current

    val targetRateOptions = listOf(0, 60, 90, 120, 144)
    val multiplierOptions = listOf(2, 3, 4)
    val flowScaleOptions = listOf(25, 50, 75, 100)

    val targetRateLabels = targetRateOptions.map { it to if (it > 0) "$it Hz" else context.getString(R.string.frame_generation_target_off) }
    val multiplierLabels = multiplierOptions.map { it to "${it}x" }
    val flowScaleLabels = flowScaleOptions.map { it to flowScaleText(context, it) }

    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = (10f * paneScale).dp, vertical = (10f * paneScale).dp),
        verticalArrangement = Arrangement.spacedBy((10f * paneScale).dp),
    ) {
        HudSwitchRow(
            label = context.getString(R.string.frame_generation_enable),
            checked = enabled,
            onCheckedChange = onEnabledChanged,
        )

        if (enabled) {
            FrameGenOptionRow(
                label = context.getString(R.string.frame_generation_target_rate),
                selectedText = if (targetRate > 0) "$targetRate Hz" else context.getString(R.string.frame_generation_target_off),
                options = targetRateLabels,
                onSelected = onTargetRateChanged,
            )
            FrameGenOptionRow(
                label = context.getString(R.string.frame_generation_multiplier),
                selectedText = "${multiplier}x",
                options = multiplierLabels,
                onSelected = onMultiplierChanged,
            )
            FrameGenOptionRow(
                label = context.getString(R.string.frame_generation_flow_scale),
                selectedText = flowScaleText(context, flowScale),
                options = flowScaleLabels,
                onSelected = onFlowScaleChanged,
            )
        }

        if (!available) {
            Text(
                text = context.getString(R.string.frame_generation_unavailable),
                color = DrawerTextSecondary,
                fontSize = (12f * paneScale).sp,
                lineHeight = (16f * paneScale).sp,
            )
        }
    }
}

@Composable
private fun FrameGenOptionRow(
    label: String,
    selectedText: String,
    options: List<Pair<Int, String>>,
    onSelected: (Int) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    var expanded by remember { mutableStateOf(false) }

    val cornerRadius = (12f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val bgColor by animateColorAsState(
        targetValue = if (pressed) PaneInnerPressed else PaneInnerResting,
        animationSpec = tween(140),
        label = "frameGenOptionBg",
    )

    Box {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(bgColor)
                    .border(1.dp, RestingCardBorder, shape)
                    .winlatorFocusRing(interactionSource, shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { expanded = true }
                    .controllerConfirm { expanded = true }
                    .padding(horizontal = (12f * paneScale).dp, vertical = (5f * paneScale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = DrawerTextPrimary,
                fontSize = (13f * paneScale).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = selectedText,
                color = DrawerAccent,
                fontSize = (13f * paneScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = null,
                tint = DrawerTextSecondary,
                modifier = Modifier.size((22f * paneScale).dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    },
                    modifier = Modifier.controllerConfirm {
                        onSelected(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

private val HudElementOrder = listOf(1, 2, 3, 8, 4, 5, 6, 0, 7, 9)

private fun hudElementLabel(context: Context, index: Int): String =
    when (index) {
        0 -> context.getString(R.string.hud_element_fps)
        1 -> context.getString(R.string.hud_element_renderer)
        2 -> context.getString(R.string.hud_element_gpu)
        3 -> context.getString(R.string.hud_element_cpu)
        4 -> context.getString(R.string.hud_element_ram)
        5 -> context.getString(R.string.hud_element_battery)
        6 -> context.getString(R.string.hud_element_temp)
        7 -> context.getString(R.string.hud_element_graph)
        8 -> context.getString(R.string.hud_element_cpu_temp)
        9 -> context.getString(R.string.hud_element_time)
        else -> ""
    }

@Composable
private fun HudSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val cornerRadius = (12f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) { onCheckedChange(!checked) }
                .controllerConfirm { onCheckedChange(!checked) }
                .padding(horizontal = (12f * paneScale).dp, vertical = (3f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = DrawerTextPrimary,
            fontSize = (13f * paneScale).sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = DrawerAccent,
                    uncheckedTrackColor = PaneInnerPressed,
                ),
        )
    }
}

@Composable
private fun HudToggleChip(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val paneScale = LocalPaneScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val bgColor by animateColorAsState(
        targetValue = if (pressed) PaneInnerPressed else PaneInnerResting,
        animationSpec = tween(140),
        label = "hudChipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) DrawerAccent else RestingCardBorder,
        animationSpec = tween(140),
        label = "hudChipBorder",
    )
    val cornerRadius = (12f * paneScale).dp
    val shape = RoundedCornerShape(cornerRadius)
    val indicatorSize = (10f * paneScale).dp

    Row(
        modifier =
            Modifier
                .clip(shape)
                .background(bgColor)
                .border(1.dp, borderColor, shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .controllerConfirm { onClick() }
                .padding(horizontal = (10f * paneScale).dp, vertical = (9f * paneScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(indicatorSize)
                    .clip(CircleShape)
                    .background(if (checked) DrawerAccent else Color(0x14FFFFFF)),
        )
        Spacer(Modifier.width((8f * paneScale).dp))
        Text(
            text = label,
            color = DrawerTextPrimary,
            fontSize = (13f * paneScale).sp,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HUDPaneContent(
    enabled: Boolean,
    scale: Float,
    alpha: Float,
    elements: List<Boolean>,
    onEnabledChanged: (Boolean) -> Unit,
    onScaleChanged: (Float) -> Unit,
    onAlphaChanged: (Float) -> Unit,
    onElementChanged: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current

    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = (10f * paneScale).dp, vertical = (10f * paneScale).dp),
        verticalArrangement = Arrangement.spacedBy((10f * paneScale).dp),
    ) {
        HudSwitchRow(
            label = context.getString(R.string.hud_enable),
            checked = enabled,
            onCheckedChange = onEnabledChanged,
        )

        if (enabled) {
            HudSliderGroup(
                scale = scale,
                alpha = alpha,
                onScaleChanged = onScaleChanged,
                onAlphaChanged = onAlphaChanged,
            )

            Text(
                text = context.getString(R.string.hud_elements),
                color = DrawerTextPrimary,
                fontSize = (14f * paneScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
                verticalArrangement = Arrangement.spacedBy((8f * paneScale).dp),
            ) {
                HudElementOrder.forEach { index ->
                    HudToggleChip(
                        label = hudElementLabel(context, index),
                        checked = elements.getOrElse(index) { false },
                        onClick = { onElementChanged(index, !elements.getOrElse(index) { false }) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HudSliderGroup(
    scale: Float,
    alpha: Float,
    onScaleChanged: (Float) -> Unit,
    onAlphaChanged: (Float) -> Unit,
) {
    val context = LocalContext.current
    val paneScale = LocalPaneScale.current
    val shape = RoundedCornerShape((12f * paneScale).dp)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PaneInnerResting)
                .border(1.dp, RestingCardBorder, shape)
                .padding(horizontal = (12f * paneScale).dp, vertical = (2f * paneScale).dp),
    ) {
        ScreenEffectSliderRow(
            label = context.getString(R.string.hud_scale),
            value = scale,
            valueRange = 0.5f..2.0f,
            valueText = "${(scale * 100f).roundToInt()}%",
            minText = "50%",
            maxText = "200%",
            onValueChange = onScaleChanged,
        )
        ScreenEffectSliderRow(
            label = context.getString(R.string.hud_opacity),
            value = alpha,
            valueRange = 0.2f..1.0f,
            valueText = "${(alpha * 100f).roundToInt()}%",
            minText = "20%",
            maxText = "100%",
            onValueChange = onAlphaChanged,
        )
    }
}