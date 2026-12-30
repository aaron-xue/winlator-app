package com.winlator.ui

import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.winlator.R
import com.winlator.core.GeneralComponents
import com.winlator.math.Mathf
import com.winlator.ui.theme.LocalDarkTheme
import com.winlator.widget.SeekBar
import kotlinx.coroutines.launch

/**
 * WinNative 风格统一设计尺寸。所有通用组件都应基于这些值，保证界面精致且一致。
 */
object WinlatorDimens {
    /** 下拉框 / 输入框等常规控件高度 */
    val ControlHeight = 40.dp

    /** 紧凑按钮高度（操作按钮） */
    val CompactControlHeight = 36.dp

    /** 图标按钮边长 */
    val IconButtonSize = 34.dp

    /** 图标按钮内图标尺寸 */
    val IconSize = 18.dp

    /** 小控件圆角 */
    val CornerSmall = 8.dp

    /** 卡片圆角 */
    val CornerMedium = 12.dp

    /** 镂空（描边）按钮圆角 */
    val CornerButton = 10.dp

    /** 镂空（描边）按钮最小宽度 */
    val OutlinedButtonMinWidth = 74.dp

    /** 控件横向内边距 */
    val ControlPaddingHorizontal = 12.dp

    /** 内联控件（图标按钮等）之间的间距 */
    val InlineSpacing = 6.dp

    /** 卡片 / 分组之间的间距 */
    val SectionSpacing = 12.dp

    /** 分隔线粗细 */
    val DividerThickness = 1.dp
}

/**
 * WinNative 风格的分组卡片：圆角 + 表面色 + 细边框。
 */
@Composable
fun WinlatorCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerMedium)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(12.dp),
    ) {
        content()
    }
}

/**
 * WinNative 风格的组标题：小号大写 + 次要色 + 字距加宽，用于卡片内部。
 */
@Composable
fun WinlatorGroupTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(bottom = 8.dp),
    )
}

/**
 * WinNative 风格的分区标题：用于页面顶部分区，带左侧缩进。
 */
@Composable
fun WinlatorSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(start = 4.dp),
    )
}

/**
 * 字段标签：次要色小号文本，位于控件上方。
 */
@Composable
fun WinlatorFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

/**
 * 字段标签：接受字符串资源 ID。
 */
@Composable
fun WinlatorFieldLabel(
    @StringRes textRes: Int,
    modifier: Modifier = Modifier,
) {
    WinlatorFieldLabel(stringResource(textRes), modifier)
}

/**
 * 标准下拉选择框：40dp 高、8dp 圆角，与 WinNative 的 Spinner 尺寸一致。
 */
@Composable
fun WinlatorDropdown(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape, enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = rememberRipple(color = MaterialTheme.colorScheme.primary),
                    enabled = enabled,
                ) { expanded = true }
                .controllerConfirm(enabled = enabled) { expanded = true }
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = items.getOrElse(selectedIndex) { "" },
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "\u25BE",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            items.forEachIndexed { index, item ->
                key(index) {
                    val isSelected = index == selectedIndex
                    val itemShape = RoundedCornerShape(4.dp)
                    val itemInteraction = remember { MutableInteractionSource() }
                    val itemFocused = itemInteraction.collectIsFocusedAsState().value
                    val itemBackground = when {
                        itemFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(itemBackground)
                            .winlatorFocusRing(itemInteraction, itemShape)
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                            ) {
                                expanded = false
                                onSelect(index)
                            }
                            .controllerConfirm {
                                expanded = false
                                onSelect(index)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 标准单行输入框：40dp 高、8dp 圆角、表面色 + 边框，与 WinlatorDropdown 尺寸一致。
 *
 * 手柄交互：方向键导航使其高亮时仅显示焦点描边，不获取输入焦点、不弹出输入法；
 * 按 A 键进入编辑态并弹出输入法，按 B 键退出编辑态（隐藏输入法）但仍保持高亮。
 */
@Composable
fun WinlatorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldFocusRequester = remember { FocusRequester() }
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )

    var editing by remember { mutableStateOf(false) }

    if (editing && enabled) {
        val interactionSource = remember { MutableInteractionSource() }
        val inputFocusRequester = remember { FocusRequester() }
        var focusedOnce by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            inputFocusRequester.requestFocusWhenReady()
            keyboard?.show()
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = modifier
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape, enabled)
                .focusRequester(inputFocusRequester)
                .onFocusChanged { focusState ->
                    // 编辑态首次组合时字段尚未聚焦，onFocusChanged 会立即回调一次
                    // isFocused=false；这里仅在“曾经聚焦过之后丢失焦点”时才退出编辑态，
                    // 避免进入编辑态的瞬间又被立即打回非编辑态。
                    if (focusState.isFocused) focusedOnce = true
                    else if (focusedOnce) editing = false
                }
                .controllerBack {
                    keyboard?.hide()
                    editing = false
                    scope.launch { fieldFocusRequester.requestFocusWhenReady() }
                }
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            singleLine = singleLine,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = keyboardOptions,
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = modifier
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape, enabled)
                .then(if (enabled) Modifier.focusRequester(fieldFocusRequester) else Modifier)
                .then(
                    if (enabled) Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { editing = true },
                    ) else Modifier,
                )
                .then(if (enabled) Modifier.controllerConfirm { editing = true } else Modifier)
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty() && placeholder != null) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = value,
                    style = textStyle,
                    maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 标准图标按钮：镂空样式，与 WinlatorOutlinedButton 保持一致（透明背景 + 主题色描边 + 主题色图标）。
 */
@Composable
fun WinlatorActionIconButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerButton)
    val interactionSource = remember { MutableInteractionSource() }
    val tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    Box(
        modifier = modifier
            .size(WinlatorDimens.IconButtonSize)
            .clip(shape)
            .border(1.dp, tint.copy(alpha = 0.4f), shape)
            .winlatorFocusRing(interactionSource, shape, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = rememberRipple(color = tint),
                enabled = enabled,
                onClick = onClick,
            )
            .controllerConfirm(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(WinlatorDimens.IconSize),
        )
    }
}

/**
 * 标准图标按钮（ImageVector 版）：与上面的 drawable 版共用同一镂空样式。
 */
@Composable
fun WinlatorActionIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerButton)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(WinlatorDimens.IconButtonSize)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), shape)
            .winlatorFocusRing(interactionSource, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = rememberRipple(color = MaterialTheme.colorScheme.primary),
                onClick = onClick,
            )
            .controllerConfirm { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(WinlatorDimens.IconSize),
        )
    }
}

/**
 * 标准实底图标按钮：背景色 + 边框 + 自定义图标色。
 * 用于卡片上的操作图标按钮（如容器卡片的运行/编辑/菜单）。
 */
@Composable
fun WinlatorSurfaceIconButton(
    iconRes: Int,
    contentDescription: String?,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(WinlatorDimens.IconButtonSize)
            .widthIn(min = WinlatorDimens.IconButtonSize)
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .winlatorFocusRing(interactionSource, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(WinlatorDimens.IconSize),
        )
    }
}

/**
 * 标准操作按钮：36dp 高、8dp 圆角、表面色 + 边框。
 */
@Composable
fun WinlatorActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(WinlatorDimens.CompactControlHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .winlatorFocusRing(interactionSource, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * 标准镂空（描边）按钮：透明背景 + 主题色描边 + 主题色文字。
 * 统一用于对话框底栏、重置等操作按钮。
 */
@Composable
fun WinlatorOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Color = MaterialTheme.colorScheme.primary,
    minWidth: Dp = WinlatorDimens.OutlinedButtonMinWidth,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerButton)
    val interactionSource = remember { MutableInteractionSource() }
    val effectiveTone = if (enabled) tone else tone.copy(alpha = 0.4f)
    Box(
        modifier = modifier
            .widthIn(min = minWidth)
            .height(WinlatorDimens.CompactControlHeight)
            .clip(shape)
            .border(1.dp, effectiveTone.copy(alpha = 0.4f), shape)
            .winlatorFocusRing(interactionSource, shape, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = rememberRipple(color = effectiveTone),
                enabled = enabled,
                onClick = onClick,
            )
            .controllerConfirm(enabled = enabled) { onClick() }
            .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = effectiveTone,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 标准实底填充按钮：主题色背景 + 主题色上文字。
 * 统一用于对话框主操作（如确定按钮）。
 */
@Composable
fun WinlatorFilledButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerButton)
    val background = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    val contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .widthIn(min = WinlatorDimens.OutlinedButtonMinWidth)
            .height(WinlatorDimens.CompactControlHeight)
            .clip(shape)
            .background(background)
            .winlatorFocusRing(interactionSource, shape, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = rememberRipple(color = contentColor),
                enabled = enabled,
                onClick = onClick,
            )
            .controllerConfirm(enabled = enabled) { onClick() }
            .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * 手柄按键快捷键提示徽标：在可交互控件旁显示对应的手柄按键（A / B / X / Y / ◀ / ▶ 等）。
 */
@Composable
fun GamepadKeyHint(
    key: String,
    modifier: Modifier = Modifier,
) {
    if (!GamepadState.connected.value) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
    ) {
        Text(
            text = key,
            fontSize = 12.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            style = LocalTextStyle.current.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/**
 * 通用确认对话框（对应 Java 版 ContentDialog.confirm）：
 * 样式参考「添加快捷方式」弹窗，取消按钮绑定手柄 B 键、确定按钮绑定手柄 A 键，并显示按键提示徽标。
 */
@Composable
fun WinlatorConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    confirmText: String = stringResource(R.string.ok),
    cancelText: String = stringResource(R.string.cancel),
) {
    Dialog(onDismissRequest = onDismiss) {
        WinlatorConfirmDialogContent(
            message = message,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            modifier = modifier,
            title = title,
            confirmText = confirmText,
            cancelText = cancelText,
        )
    }
}

/**
 * 通用确认对话框内容（不含 Dialog 外壳），供 Compose Dialog 与 Android Dialog 宿主复用。
 */
@Composable
fun WinlatorConfirmDialogContent(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    confirmText: String = stringResource(R.string.ok),
    cancelText: String = stringResource(R.string.cancel),
) {
    Box(
        modifier
            .controllerBack { onDismiss() }
            .controllerConfirm { onConfirm() },
    ) {
        WinlatorCard {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GamepadKeyHint("B")
                Spacer(Modifier.width(6.dp))
                WinlatorOutlinedButton(
                    text = cancelText,
                    onClick = onDismiss,
                    tone = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                GamepadKeyHint("A")
                Spacer(Modifier.width(6.dp))
                WinlatorFilledButton(
                    text = confirmText,
                    onClick = onConfirm,
                )
            }
        }
    }
}

/**
 * 垂直分隔线：1dp 宽，用于内联控件之间。
 */
@Composable
fun WinlatorVerticalDivider(
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
) {
    Box(
        modifier = modifier
            .size(width = WinlatorDimens.DividerThickness, height = height)
            .background(MaterialTheme.colorScheme.outline),
    )
}

/**
 * 水平分隔线：1dp 高，占满宽度。
 */
@Composable
fun WinlatorHorizontalDivider(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WinlatorDimens.DividerThickness)
            .background(MaterialTheme.colorScheme.outline),
    )
}

/**
 * 标准复选框行：复选框 + 文本。
 */
@Composable
fun WinlatorCheckBoxRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    startPadding: Dp = 0.dp,
    enabled: Boolean = true,
    rowClickable: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val clickModifier = if (rowClickable) {
        Modifier
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape, enabled)
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled) { onCheckedChange(!checked) }
            .controllerConfirm(enabled = enabled) { onCheckedChange(!checked) }
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = startPadding)
            .then(clickModifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rowClickable) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        } else {
            val checkboxInteraction = remember { MutableInteractionSource() }
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                interactionSource = checkboxInteraction,
                modifier = Modifier
                    .clip(shape)
                    .winlatorFocusRing(checkboxInteraction, shape, enabled)
                    .controllerConfirm(enabled = enabled) { onCheckedChange(!checked) },
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 标准单选行：单选按钮 + 文本，与 WinlatorCheckBoxRow 对应，用于「主题」「模式」等单选场景。
 */
@Composable
fun WinlatorRadioRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 标准开关：统一使用 Material3 Switch 样式（与「启用HUD」一致），选中态使用主题 primary 色。
 */
@Composable
fun WinlatorSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape, enabled)
            .controllerConfirm(enabled = enabled) { onCheckedChange(!checked) },
        enabled = enabled,
        interactionSource = interactionSource,
    )
}

/**
 * 标准标签胶囊：用于展示可删除的标签项。
 */
@Composable
fun WinlatorChannelChip(
    text: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val removeInteraction = remember { MutableInteractionSource() }
    val removeShape = RoundedCornerShape(4.dp)
    val isDark = LocalDarkTheme.current
    val background = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
    val border = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
    Row(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
        )
        Icon(
            painter = painterResource(R.drawable.icon_remove),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(WinlatorDimens.IconSize)
                .clip(removeShape)
                .winlatorFocusRing(removeInteraction, removeShape)
                .clickable(
                    interactionSource = removeInteraction,
                    indication = rememberRipple(color = MaterialTheme.colorScheme.primary),
                    onClick = onRemove,
                )
                .controllerConfirm { onRemove() },
        )
    }
}

/**
 * 标准滑杆：封装原生 com.winlator.widget.SeekBar，自带数值/后缀显示，与 WinNative 风格一致。
 */
@Composable
fun WinlatorSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    step: Float = 1f,
    suffix: String = "",
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    val currentValue = rememberUpdatedState(value)
    val currentStep = rememberUpdatedState(step)
    val currentRange = rememberUpdatedState(valueRange)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape)
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                val keyEvent = event.nativeKeyEvent
                if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (keyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            onValueChange(Mathf.roundTo(value - step, step).coerceIn(valueRange.start, valueRange.endInclusive))
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onValueChange(Mathf.roundTo(value + step, step).coerceIn(valueRange.start, valueRange.endInclusive))
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        AndroidView(
            factory = { context ->
                SeekBar(context).apply {
                    setMinValue(valueRange.start)
                    setMaxValue(valueRange.endInclusive)
                    setStep(step)
                    setSuffix(suffix)
                    setValue(value)
                    setOnValueChangeListener { _, newValue -> onValueChange(newValue) }

                    fun stepBy(direction: Float) {
                        currentOnValueChange.value(
                            Mathf.roundTo(currentValue.value + direction * currentStep.value, currentStep.value)
                                .coerceIn(currentRange.value.start, currentRange.value.endInclusive)
                        )
                    }

                    setOnKeyListener { _, _, event ->
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            when (event.keyCode) {
                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    stepBy(-1f)
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    stepBy(1f)
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }

                    var joystickDirection = 0
                    var lastJoystickStepTime = 0L
                    val joystickRepeatIntervalMs = 200L

                    setOnGenericMotionListener { _, event ->
                        if (!(event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK))) {
                            false
                        } else {
                            var direction = 0
                            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
                            if (hatX <= -0.5f) direction = -1 else if (hatX >= 0.5f) direction = 1
                            if (direction == 0) {
                                val leftX = event.getAxisValue(MotionEvent.AXIS_X)
                                val rightX = event.getAxisValue(MotionEvent.AXIS_Z)
                                val stickX = if (Math.abs(leftX) >= Math.abs(rightX)) leftX else rightX
                                if (stickX <= -0.5f) direction = -1 else if (stickX >= 0.5f) direction = 1
                            }
                            val now = event.eventTime
                            if (direction == 0) {
                                joystickDirection = 0
                                lastJoystickStepTime = 0L
                            } else if (direction != joystickDirection || now - lastJoystickStepTime >= joystickRepeatIntervalMs) {
                                joystickDirection = direction
                                lastJoystickStepTime = now
                                stepBy(direction.toFloat())
                            }
                            true
                        }
                    }
                }
            },
            update = { seekBar ->
                if (!seekBar.isPressed && seekBar.getValue() != value) seekBar.setValue(value)
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        )
    }
}

/**
 * 标准连续滑杆：封装 Material3 Slider，统一主题色（primary 滑块/活动轨道）。
 * 用于鼠标加速度、光标速度、覆盖透明度等需要连续取值、无数值标签的场景。
 */
@Composable
fun WinlatorSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    val activeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        enabled = enabled,
        modifier = modifier
            .clip(shape)
            .winlatorFocusRing(interactionSource, shape, enabled),
        colors = SliderDefaults.colors(
            thumbColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            activeTrackColor = activeColor,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            activeTickColor = activeColor,
            inactiveTickColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    )
}


@Composable
fun WinlatorMultiSelectDropdown(
    items: List<String>,
    selectedItems: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape, enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = rememberRipple(color = MaterialTheme.colorScheme.primary),
                    enabled = enabled,
                ) { expanded = true }
                .controllerConfirm(enabled = enabled) { expanded = true }
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = items.filter { it in selectedItems }.joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "\u25BE",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            items.forEach { item ->
                key(item) {
                    val selected = item in selectedItems
                    val itemShape = RoundedCornerShape(4.dp)
                    val itemInteraction = remember { MutableInteractionSource() }
                    val itemFocused = itemInteraction.collectIsFocusedAsState().value
                    val itemBackground = when {
                        itemFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(itemBackground)
                            .winlatorFocusRing(itemInteraction, itemShape)
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                            ) { onToggle(item) }
                            .controllerConfirm { onToggle(item) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = null,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val DEFAULT_COLOR_PALETTE = listOf(0xff8f00, 0xd32f2f, 0x9575cd, 0x2e7d32, 0x00838f, 0x0277bd, 0x607d8b, 0x000000)

private fun composeColor(rgb: Int): Color = Color((rgb and 0xFFFFFF) or 0xFF000000.toInt())

/**
 * 标准颜色选择器：40dp 高、8dp 圆角，点击弹出横向调色板。
 *
 * 手柄交互：方向键导航高亮时显示焦点描边，按 A 键展开 / 确认选择，
 * 完全复用 winlatorFocusRing / controllerConfirm 手柄导航体系。
 */
@Composable
fun WinlatorColorPicker(
    color: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    palette: List<Int> = DEFAULT_COLOR_PALETTE,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(WinlatorDimens.CornerSmall)
    val interactionSource = remember { MutableInteractionSource() }
    val rgbColor = color and 0xFFFFFF
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(WinlatorDimens.ControlHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .winlatorFocusRing(interactionSource, shape, enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = rememberRipple(color = MaterialTheme.colorScheme.primary),
                    enabled = enabled,
                ) { expanded = true }
                .controllerConfirm(enabled = enabled) { expanded = true }
                .padding(horizontal = WinlatorDimens.ControlPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                    .background(composeColor(rgbColor)),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "\u25BE",
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline,
                fontSize = 12.sp,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                palette.forEach { paletteColor ->
                    key(paletteColor) {
                        val swatchRgb = paletteColor and 0xFFFFFF
                        val selected = swatchRgb == rgbColor
                        val swatch = composeColor(swatchRgb)
                        val swatchShape = RoundedCornerShape(6.dp)
                        val swatchInteraction = remember { MutableInteractionSource() }
                        val swatchFocused = swatchInteraction.collectIsFocusedAsState().value
                        val highlighted = swatchFocused || selected
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(swatchShape)
                                .background(swatch)
                                .border(
                                    if (highlighted) 2.dp else 1.dp,
                                    if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    swatchShape,
                                )
                                .winlatorFocusRing(swatchInteraction, swatchShape)
                                .clickable(
                                    interactionSource = swatchInteraction,
                                    indication = null,
                                ) {
                                    expanded = false
                                    onColorChange(swatchRgb)
                                }
                                .controllerConfirm {
                                    expanded = false
                                    onColorChange(swatchRgb)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = if (swatch.luminance() > 0.5f) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 带标签的下拉框：WinlatorFieldLabel + WinlatorDropdown 组合。
 *
 * 手柄交互完全复用 WinlatorDropdown 内部的 winlatorFocusRing / controllerConfirm 体系：
 * 方向键导航高亮时显示焦点描边，按 A 键展开选项。
 */
@Composable
fun WinlatorDropdownField(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    WinlatorFieldLabel(label)
    WinlatorDropdown(
        items = options,
        selectedIndex = selectedIndex,
        onSelect = onSelected,
        modifier = modifier,
        enabled = enabled,
    )
}

/**
 * 组件版本选择器：标签 + 异步加载版本列表的下拉框。
 *
 * 通过 GeneralComponents.loadVersions 异步加载内置 / 已安装的组件版本，
 * 复用 WinlatorDropdown 的 winlatorFocusRing / controllerConfirm 手柄导航体系。
 */
@Composable
fun WinlatorComponentVersionSelector(
    type: GeneralComponents.Type,
    label: String,
    initialVersion: String,
    defaultVersion: String,
    onSelectedVersion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val versionOptions = remember { mutableStateListOf<String>() }
    var selectedVersion by remember { mutableStateOf(initialVersion) }

    val controller = remember {
        object : GeneralComponents.ComponentVersionController {
            override fun getContext(): Context = context

            override fun getSelectedItem(): String = selectedVersion

            override fun onVersionsChanged(items: ArrayList<String>, selectedItem: String) {
                versionOptions.clear()
                versionOptions.addAll(items)
                selectedVersion = selectedItem
                onSelectedVersion(selectedItem)
            }
        }
    }

    LaunchedEffect(Unit) {
        GeneralComponents.loadVersions(type, controller, initialVersion, defaultVersion)
    }

    WinlatorDropdownField(
        label = label,
        options = versionOptions.toList(),
        selectedIndex = versionOptions.indexOf(selectedVersion).coerceAtLeast(0),
        onSelected = { index ->
            if (index in versionOptions.indices) {
                selectedVersion = versionOptions[index]
                onSelectedVersion(versionOptions[index])
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}