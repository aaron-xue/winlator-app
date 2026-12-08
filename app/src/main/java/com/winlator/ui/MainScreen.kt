package com.winlator.ui

import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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

@Composable
private fun NavigationPanel(
    selectedItemId: Int,
    onNavigate: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 16.dp, bottom = 24.dp),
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

        navItems.forEach { item ->
            val selected = item.id == selectedItemId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    )
                    .clickable { onNavigate(item.id) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(item.icon),
                    contentDescription = stringResource(item.label),
                    tint = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(item.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}