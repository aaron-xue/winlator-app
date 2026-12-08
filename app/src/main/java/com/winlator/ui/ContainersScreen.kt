package com.winlator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.R
import com.winlator.container.Container

@Composable
fun ContainersScreen(
    containers: List<Container>,
    onRun: (Container) -> Unit,
    onOpenFileManager: (Container) -> Unit,
    onEdit: (Container) -> Unit,
    onDuplicate: (Container) -> Unit,
    onRemove: (Container) -> Unit,
    onInfo: (Container) -> Unit,
) {
    if (containers.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.no_items_to_display),
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
    else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(containers, key = { it.id }) { container ->
                ContainerListItem(
                    container = container,
                    onRun = { onRun(container) },
                    onOpenFileManager = { onOpenFileManager(container) },
                    onEdit = { onEdit(container) },
                    onDuplicate = { onDuplicate(container) },
                    onRemove = { onRemove(container) },
                    onInfo = { onInfo(container) },
                )
            }
        }
    }
}

@Composable
private fun ContainerListItem(
    container: Container,
    onRun: () -> Unit,
    onOpenFileManager: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
    onInfo: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    WinlatorCard(
        modifier = Modifier.clickable(onClick = onRun),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.icon_container),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = container.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${container.wineVersion} · ${container.screenSize}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = painterResource(R.drawable.icon_run),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(40.dp, 36.dp)
                    .clickable(onClick = onRun),
            )
            Spacer(Modifier.width(2.dp))
            Box {
                Icon(
                    painter = painterResource(R.drawable.icon_list_item_menu),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(40.dp, 36.dp)
                        .clickable { menuExpanded = true },
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.file_manager)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_file_manager), null) },
                        onClick = { menuExpanded = false; onOpenFileManager() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_edit), null) },
                        onClick = { menuExpanded = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.duplicate)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_duplicate), null) },
                        onClick = { menuExpanded = false; onDuplicate() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_remove), null) },
                        onClick = { menuExpanded = false; onRemove() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.storage_info)) },
                        leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_info), null) },
                        onClick = { menuExpanded = false; onInfo() },
                    )
                }
            }
        }
    }
}