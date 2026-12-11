package com.winlator.contentdialog

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.winlator.R
import com.winlator.SettingsFragment
import com.winlator.core.DropdownSelector
import com.winlator.core.FieldLabel
import com.winlator.core.GeneralComponents
import com.winlator.core.MmkvPreferences
import com.winlator.ui.theme.WinlatorTheme

abstract class ComposeConfigDialog(
    protected val anchor: View,
    private val title: String,
) {
    private var dialog: Dialog? = null

    protected val context: Context get() = anchor.context

    protected abstract fun onConfirm()

    @Composable
    protected abstract fun DialogContent()

    fun show() {
        val activity = anchor.context as? Activity ?: return
        if (dialog != null || activity.isFinishing || activity.isDestroyed) return

        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        val d = Dialog(activity, R.style.ContentDialog)
        dialog = d
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setCancelable(true)
        d.setCanceledOnTouchOutside(true)
        d.setOnDismissListener { dialog = null }

        val composeView = ComposeView(activity)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        composeView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )

        if (activity is LifecycleOwner) composeView.setViewTreeLifecycleOwner(activity)
        if (activity is SavedStateRegistryOwner) composeView.setViewTreeSavedStateRegistryOwner(activity)

        composeView.setContent {
            WinlatorTheme(darkTheme = darkTheme) {
                ConfigDialogScaffold(
                    title = title,
                    onClose = { d.dismiss() },
                    onConfirm = {
                        onConfirm()
                        d.dismiss()
                    },
                ) {
                    DialogContent()
                }
            }
        }

        d.setContentView(composeView)
        d.window?.let { window ->
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
        d.show()
    }
}

@Composable
private fun ConfigDialogScaffold(
    title: String,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 8.dp, end = 8.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = context.getString(R.string.cancel), tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    title,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(onClick = onConfirm) {
                    Text(context.getString(R.string.ok))
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun ComponentVersionSelector(
    type: GeneralComponents.Type,
    installMode: GeneralComponents.InstallMode,
    label: String,
    initialVersion: String,
    defaultVersion: String,
    onSelectedVersion: (String) -> Unit,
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

    FieldLabel(label)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DropdownSelector(
            options = versionOptions.toList(),
            selectedIndex = versionOptions.indexOf(selectedVersion).coerceAtLeast(0),
            onSelected = { index ->
                if (index in versionOptions.indices) {
                    selectedVersion = versionOptions[index]
                    onSelectedVersion(versionOptions[index])
                }
            },
            modifier = Modifier.weight(1f),
        )

        var installMenuExpanded by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = {
                when (installMode) {
                    GeneralComponents.InstallMode.DOWNLOAD -> GeneralComponents.installComponentFromDownload(type, controller, defaultVersion)
                    GeneralComponents.InstallMode.FILE -> GeneralComponents.installComponentFromFile(type, controller, defaultVersion)
                    GeneralComponents.InstallMode.BOTH -> installMenuExpanded = true
                }
            }) {
                Icon(painterResource(R.drawable.icon_install), contentDescription = context.getString(R.string.install_component), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = installMenuExpanded, onDismissRequest = { installMenuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(context.getString(R.string.open_file)) },
                    onClick = {
                        GeneralComponents.installComponentFromFile(type, controller, defaultVersion)
                        installMenuExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text(context.getString(R.string.download_file)) },
                    onClick = {
                        GeneralComponents.installComponentFromDownload(type, controller, defaultVersion)
                        installMenuExpanded = false
                    },
                )
            }
        }

        IconButton(onClick = {
            GeneralComponents.removeComponent(type, controller, initialVersion, defaultVersion)
        }) {
            Icon(painterResource(R.drawable.icon_remove), contentDescription = context.getString(R.string.remove), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}