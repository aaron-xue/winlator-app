package com.winlator.ui

import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.winlator.R

private data class NavItem(val id: Int, val icon: Int, val label: Int)

private val navItems = listOf(
    NavItem(R.id.menu_item_shortcuts, R.drawable.icon_shortcut, R.string.shortcuts),
    NavItem(R.id.menu_item_containers, R.drawable.icon_container, R.string.containers),
    NavItem(R.id.menu_item_input_controls, R.drawable.icon_input_controls, R.string.input_controls),
    NavItem(R.id.menu_item_settings, R.drawable.icon_settings, R.string.settings),
    NavItem(R.id.menu_item_about, R.drawable.icon_about, R.string.about),
)

private val NavPanelBackground = Color(0xFF161622)
private val NavToolbarBackground = Color(0xFF14141E)

@Composable
fun MainScreen(
    selectedItemId: Int,
    onNavigate: (Int) -> Unit,
    onToolbarReady: (Toolbar) -> Unit,
    onReady: () -> Unit,
    fragmentContainer: @Composable () -> Unit,
) {
    LaunchedEffect(Unit) {
        onReady()
    }

    Row(Modifier.fillMaxSize()) {
        NavigationPanel(selectedItemId, onNavigate)
        Column(Modifier.weight(1f).fillMaxHeight()) {
            AndroidView(
                factory = { context ->
                    Toolbar(context).apply {
                        id = R.id.Toolbar
                        title = context.getString(R.string.app_name)
                        setBackgroundColor(NavToolbarBackground.toArgb())
                        setTitleTextColor(android.graphics.Color.WHITE)
                        onToolbarReady(this)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                fragmentContainer()
            }
        }
    }
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt(),
)

@Composable
private fun NavigationPanel(
    selectedItemId: Int,
    onNavigate: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(NavPanelBackground)
            .border(width = 1.dp, color = MaterialTheme.colorScheme.outline),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(start = 20.dp, bottom = 24.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = null,
                modifier = Modifier
                    .width(153.dp)
                    .height(52.dp),
            )
        }

        Spacer(Modifier.height(4.dp))

        navItems.forEach { item ->
            val selected = item.id == selectedItemId
            NavigationItem(item, selected) { onNavigate(item.id) }
        }
    }
}

@Composable
private fun NavigationItem(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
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
            .clickable(onClick = onClick)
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