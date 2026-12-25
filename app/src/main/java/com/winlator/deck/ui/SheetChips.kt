package com.winlator.deck.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

private val ChipGap = 6.dp

@Composable
internal fun Modifier.shownBar(on: Boolean, color: Color, vertical: Boolean = false): Modifier {
    val shown = animateFloatAsState(if (on) 1f else 0f, Motion.tw(if (on) 140 else 100), label = "shownBar").value
    return drawWithContent {
        drawContent()
        if (shown <= 0.01f) return@drawWithContent
        val t = 3.dp.toPx()
        if (vertical) {
            val l = size.height * 0.5f
            drawRect(color, Offset(0f, (size.height - l) / 2f), Size(t, l), alpha = shown)
        } else {
            val w = size.width * 0.36f
            drawRect(color, Offset((size.width - w) / 2f, size.height - t), Size(w, t), alpha = shown)
        }
    }
}

@Composable
internal fun SheetChips(
    labels: List<String>,
    selected: Int,
    width: Dp = Dp.Unspecified,
    onPick: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        val equal = !width.isSpecified && maxWidth / labels.size.coerceAtLeast(1) >= 96.dp
        val least = if (width.isSpecified) maxOf(width, 64.dp) else 64.dp
        val scroll = rememberScrollState()
        Box(if (equal) Modifier.fillMaxWidth() else Modifier.horizontalScroll(scroll).padding(3.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ChipGap),
                modifier = if (equal) Modifier.fillMaxWidth() else Modifier,
            ) {
                labels.forEachIndexed { i, label ->
                    val m = (if (equal) Modifier.weight(1f) else Modifier.widthIn(min = least))
                    SheetChip(label, i == selected, m) { onPick(i) }
                }
            }
        }
    }
}

@Composable
private fun SheetChip(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val pal = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val hot = src.collectIsFocusedAsState().value || src.collectIsHoveredAsState().value
    val shape = RoundedCornerShape(99.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.heightIn(min = 44.dp).clip(shape)
            .background(colors.surfaceVariant.copy(alpha = 0.5f))
            .shownBar(on, pal.signal)
            .glideBorder(hot, shape, pal.signal, pal.line)
            .hoverable(src).selectable(selected = on, interactionSource = src, indication = LocalIndication.current, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on || hot) colors.onBackground else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}