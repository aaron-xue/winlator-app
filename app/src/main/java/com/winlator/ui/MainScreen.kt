package com.winlator.ui

import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.winlator.R

private data class NavItem(val id: Int, val icon: Int, val label: Int)

private val settingsNavItems = listOf(
    NavItem(R.id.menu_item_containers, R.drawable.icon_container, R.string.containers),
    NavItem(R.id.menu_item_input_controls, R.drawable.icon_input_controls, R.string.input_controls),
    NavItem(R.id.menu_item_components, R.drawable.icon_cpu, R.string.components),
    NavItem(R.id.menu_item_settings, R.drawable.icon_settings, R.string.settings),
    NavItem(R.id.menu_item_about, R.drawable.icon_about, R.string.system_info),
)

object HomeScreenState {
    val hasShortcuts = mutableStateOf(false)
}

@Composable
fun MainScreen(
    selectedItemId: Int,
    showSettings: Boolean,
    onNavigate: (Int) -> Unit,
    onToolbarReady: (Toolbar) -> Unit,
    onReady: () -> Unit,
    fragmentContainer: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    toolbarAction: (@Composable () -> Unit)? = null,
) {
    LaunchedEffect(Unit) {
        onReady()
    }

    val toolbarBackground = MaterialTheme.colorScheme.surface
    val toolbarContentColor = MaterialTheme.colorScheme.onSurface
    val homeContentColor = if (HomeScreenState.hasShortcuts.value) Color.White else toolbarContentColor

    Row(Modifier.fillMaxSize()) {
        if (showSettings) {
            NavigationPanel(selectedItemId, onNavigate, onBack)
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (showSettings) {
                Box(Modifier.fillMaxWidth()) {
                    MainToolbar(showSettings = true, background = toolbarBackground, contentColor = toolbarContentColor, onToolbarReady = onToolbarReady)
                    toolbarAction?.let { action ->
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                            Box(Modifier.padding(end = 16.dp)) {
                                action()
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
                    fragmentContainer()
                }
            }
            else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                        fragmentContainer()
                    }
                    Box(Modifier.fillMaxWidth()) {
                        MainToolbar(showSettings = false, background = toolbarBackground, contentColor = homeContentColor, onToolbarReady = onToolbarReady)
                        TopIcon(
                            painter = R.drawable.icon_settings,
                            description = stringResource(R.string.settings),
                            onClick = { onNavigate(R.id.menu_item_settings) },
                            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp),
                            tint = homeContentColor,
                            keyHint = "☰",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainToolbar(
    showSettings: Boolean,
    background: Color,
    contentColor: Color,
    onToolbarReady: (Toolbar) -> Unit,
) {
    AndroidView(
        factory = { context ->
            Toolbar(context).apply {
                id = R.id.Toolbar
                if (showSettings) {
                    title = context.getString(R.string.app_name)
                    setBackgroundColor(background.toArgb())
                }
                setTitleTextColor(contentColor.toArgb())
                val density = context.resources.displayMetrics.density
                val contentInset = (16f * density).toInt()
                val startInset = ((if (showSettings) 16f else 20f) * density).toInt()
                setContentInsetsAbsolute(startInset, contentInset)
                if (!showSettings) {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val logoSize = (22f * density).toInt()
                    val logo = ContextCompat.getDrawable(context, R.drawable.icon_app_logo)?.mutate()?.apply {
                        setBounds(0, 0, logoSize, logoSize)
                    }
                    val titleText = context.getString(R.string.app_name)
                    val spannable = SpannableStringBuilder("   $titleText")
                    if (logo != null) {
                        spannable.setSpan(CenterImageSpan(logo), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    title = spannable
                }
                onToolbarReady(this)
            }
        },
        update = { toolbar ->
            toolbar.setTitleTextColor(contentColor.toArgb())
            if (showSettings) {
                toolbar.setBackgroundColor(background.toArgb())
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

private class CenterImageSpan(drawable: android.graphics.drawable.Drawable) :
    ImageSpan(drawable, ImageSpan.ALIGN_BASELINE) {

    override fun draw(
        canvas: android.graphics.Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: android.graphics.Paint,
    ) {
        val d = drawable
        val fm = paint.fontMetricsInt
        val transY = y + (fm.ascent + fm.descent) / 2 - d.bounds.height() / 2
        canvas.save()
        canvas.translate(x, transY.toFloat())
        d.draw(canvas)
        canvas.restore()
    }
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt(),
)

@Composable
private fun TopIcon(
    painter: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    keyHint: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .winlatorFocusRing(interactionSource, shape)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .controllerMenu { onClick() }
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(painter),
                contentDescription = description,
                modifier = Modifier.size(22.dp),
                tint = tint,
            )
        }
        if (keyHint != null) {
            Spacer(Modifier.width(6.dp))
            GamepadKeyHint(keyHint)
        }
    }
}

@Composable
private fun NavigationPanel(
    selectedItemId: Int,
    onNavigate: (Int) -> Unit,
    onBack: (() -> Unit)?,
) {
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .border(width = 1.dp, color = MaterialTheme.colorScheme.outline)
            .controllerBack(onBack = { onBack?.invoke() }),
    ) {
        SidebarHeader(onBack)

        Spacer(Modifier.height(4.dp))

        val inputModeManager = LocalInputModeManager.current
        val itemFocusRequesters = remember { settingsNavItems.map { FocusRequester() } }
        settingsNavItems.forEachIndexed { index, item ->
            val selected = item.id == selectedItemId
            NavigationItem(
                item = item,
                selected = selected,
                focusRequester = itemFocusRequesters[index],
                focusOnUp = itemFocusRequesters[(index - 1 + settingsNavItems.size) % settingsNavItems.size],
                focusOnDown = itemFocusRequesters[(index + 1) % settingsNavItems.size],
            ) { onNavigate(item.id) }
        }

        LaunchedEffect(Unit) {
            itemFocusRequesters.first().requestFocusWhenReady(inputModeManager = inputModeManager)
        }

        val focusLeftRequest = SettingsPaneFocusBridge.focusLeftRequest.value
        LaunchedEffect(focusLeftRequest) {
            if (focusLeftRequest > 0) {
                val index = settingsNavItems.indexOfFirst { it.id == selectedItemId }
                if (index >= 0) {
                    itemFocusRequesters[index].requestFocusWhenReady(inputModeManager = inputModeManager)
                }
            }
        }

        Spacer(Modifier.height(navBottomInset))
    }
}

@Composable
private fun SidebarHeader(onBack: (() -> Unit)?) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape, enabled = onBack != null)
            .focusProperties { canFocus = false }
            .clickable(interactionSource = interactionSource, indication = null, enabled = onBack != null) { onBack?.invoke() }
            .controllerConfirm(enabled = onBack != null) { onBack?.invoke() }
            .padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 14.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_action_bar_back),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.settings).uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
    }
}

@Composable
private fun NavigationItem(
    item: NavItem,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    focusOnUp: FocusRequester? = null,
    focusOnDown: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .winlatorFocusRing(interactionSource, shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties {
                if (focusOnUp != null) up = focusOnUp
                if (focusOnDown != null) down = focusOnDown
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() }
            .controllerRight { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(item.icon),
            contentDescription = stringResource(item.label),
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = stringResource(item.label),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}