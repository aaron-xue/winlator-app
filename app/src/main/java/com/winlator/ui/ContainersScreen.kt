package com.winlator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.R
import com.winlator.container.Container

// 卡片宽高比（宽:高），与 WinNative 容器卡片一致
private const val ContainerCardAspect = 1.2f

@Composable
fun ContainersScreen(
    containers: List<Container>,
    onAddContainer: () -> Unit,
    onRun: (Container) -> Unit,
    onOpenFileManager: (Container) -> Unit,
    onOpenRegistryEditor: (Container) -> Unit,
    onEdit: (Container) -> Unit,
    onDuplicate: (Container) -> Unit,
    onRemove: (Container) -> Unit,
    onInfo: (Container) -> Unit,
) {
    val firstCardFocus = remember { FocusRequester() }
    val focusRightRequest = SettingsPaneFocusBridge.focusRightRequest.value
    LaunchedEffect(focusRightRequest) {
        if (focusRightRequest > 0) {
            firstCardFocus.requestFocusWhenReady()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp),
    ) {
        SectionLabel(text = stringResource(R.string.containers))
        Spacer(Modifier.height(6.dp))

        val cardSpacing = 8.dp
        val minCardWidth = 140.dp
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = maxOf(1, ((maxWidth + cardSpacing) / (minCardWidth + cardSpacing)).toInt())
            val totalCells = containers.size + 1
            val rowCount = (totalCells + columns - 1) / columns

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(cardSpacing),
            ) {
                for (rowIndex in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(cardSpacing),
                    ) {
                        for (colIndex in 0 until columns) {
                            val cellIndex = rowIndex * columns + colIndex
                            Box(modifier = Modifier.weight(1f)) {
                                when {
                                    cellIndex == 0 -> AddContainerCard(onClick = onAddContainer, focusRequester = firstCardFocus)
                                    cellIndex <= containers.size -> {
                                        val container = containers[cellIndex - 1]
                                        key(container.id) {
                                            ContainerCard(
                                                container = container,
                                                onRun = { onRun(container) },
                                                onEdit = { onEdit(container) },
                                                onOpenFileManager = { onOpenFileManager(container) },
                                                onOpenRegistryEditor = { onOpenRegistryEditor(container) },
                                                onDuplicate = { onDuplicate(container) },
                                                onRemove = { onRemove(container) },
                                                onInfo = { onInfo(container) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    WinlatorSectionLabel(text)
}

@Composable
private fun AddContainerCard(onClick: () -> Unit, focusRequester: FocusRequester? = null) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ContainerCardAspect)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .winlatorFocusRing(interactionSource, shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .controllerConfirm { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.icon_add),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.new_container),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ContainerCard(
    container: Container,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onOpenFileManager: () -> Unit,
    onOpenRegistryEditor: () -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
    onInfo: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val nameFontSize = when {
        container.name.length > 44 -> 9.sp
        container.name.length > 34 -> 10.sp
        container.name.length > 26 -> 11.sp
        else -> 13.sp
    }
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ContainerCardAspect)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardIconBox(
                iconRes = R.drawable.icon_container,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            WinlatorSurfaceIconButton(
                iconRes = R.drawable.icon_list_item_menu,
                contentDescription = stringResource(R.string.edit),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { menuExpanded = true },
            )
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.file_manager)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_file_manager), null, modifier = Modifier.size(24.dp)) },
                    onClick = { menuExpanded = false; onOpenFileManager() },
                    modifier = Modifier.controllerConfirm { menuExpanded = false; onOpenFileManager() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.registry_editor)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_registry), null, modifier = Modifier.size(24.dp)) },
                    onClick = { menuExpanded = false; onOpenRegistryEditor() },
                    modifier = Modifier.controllerConfirm { menuExpanded = false; onOpenRegistryEditor() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.duplicate)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_duplicate), null, modifier = Modifier.size(24.dp)) },
                    onClick = { menuExpanded = false; onDuplicate() },
                    modifier = Modifier.controllerConfirm { menuExpanded = false; onDuplicate() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.storage_info)) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_info), null, modifier = Modifier.size(24.dp)) },
                    onClick = { menuExpanded = false; onInfo() },
                    modifier = Modifier.controllerConfirm { menuExpanded = false; onInfo() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(painterResource(R.drawable.icon_popup_menu_remove), null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; onRemove() },
                    modifier = Modifier.controllerConfirm { menuExpanded = false; onRemove() },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = container.name,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = nameFontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WinlatorSurfaceIconButton(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.icon_run,
                contentDescription = stringResource(R.string.run),
                tint = MaterialTheme.colorScheme.primary,
                onClick = onRun,
            )
            WinlatorSurfaceIconButton(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.icon_edit,
                contentDescription = stringResource(R.string.edit),
                tint = MaterialTheme.colorScheme.primary,
                onClick = onEdit,
            )
        }
    }
}

@Composable
private fun CardIconBox(
    iconRes: Int,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}