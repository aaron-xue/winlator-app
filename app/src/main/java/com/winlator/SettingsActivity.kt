package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentManager
import com.winlator.core.MmkvPreferences
import com.winlator.container.ContainerManager
import com.winlator.contentdialog.AboutDialog
import com.winlator.core.AppUtils
import com.winlator.ui.MainScreen
import com.winlator.ui.ProvideGamepadState
import com.winlator.ui.theme.WinlatorTheme

class SettingsActivity : BaseActivity() {
    private var editInputControls = false
    private var selectedProfileId = 0
    private var selectedMenuItemId by mutableStateOf(R.id.menu_item_containers)
    // 用户在左侧导航栏按 A 键确认「容器」菜单项时为 true，用于让右侧内容聚焦第一个元素；
    // 初始进入（onContentReady）直接调用 navigate，不走 onNavigate 包装，该标志保持 false。
    private var focusFirstItemOnNavigate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        AppUtils.setActivityTheme(this)
        super.onCreate(savedInstanceState)

        val intent = intent
        editInputControls = intent.getBooleanExtra("edit_input_controls", false)
        if (editInputControls) {
            selectedProfileId = intent.getIntExtra("selected_profile_id", 0)
        }

        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        setContent {
            ProvideGamepadState {
                WinlatorTheme(darkTheme = darkTheme) {
                    MainScreen(
                        selectedItemId = selectedMenuItemId,
                        showSettings = true,
                        onNavigate = { itemId ->
                            focusFirstItemOnNavigate = (itemId == R.id.menu_item_containers)
                            navigate(itemId)
                        },
                        onToolbarReady = { toolbar ->
                            setSupportActionBar(toolbar)
                        },
                        onReady = { onContentReady(intent) },
                        onBack = ::onHomeClicked,
                        fragmentContainer = {
                            AndroidView(
                                factory = { context ->
                                    FrameLayout(context).apply {
                                        id = R.id.FLFragmentContainer
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        },
                        toolbarAction = {
                            if (selectedMenuItemId == R.id.menu_item_components) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(end = 8.dp),
                                ) {
                                    RefreshButton(onClick = {
                                        (currentFragment as? ComponentsFragment)?.refresh()
                                    })
                                    Spacer(Modifier.width(8.dp))
                                    InstallFromFileButton(onClick = {
                                        (currentFragment as? ComponentsFragment)?.installFromFile()
                                    })
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    private fun onContentReady(intent: Intent) {
        val containerId = intent.getIntExtra("container_id", 0)
        val startPath = intent.getStringExtra("start_path")
        if (containerId > 0 && startPath != null) {
            val container = ContainerManager(this).getContainerById(containerId)
            if (container != null) {
                openFileManager(container, startPath)
                return
            }
        }

        val itemId = if (editInputControls) R.id.menu_item_input_controls
        else intent.getIntExtra("selected_menu_item_id", R.id.menu_item_containers)
        navigate(itemId)
    }

    fun navigate(itemId: Int) {
        val fragmentManager = supportFragmentManager
        if (fragmentManager.backStackEntryCount > 0) {
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        selectedMenuItemId = itemId
        when (itemId) {
            R.id.menu_item_containers -> {
                val fragment = ContainersFragment()
                fragment.focusFirstItem = focusFirstItemOnNavigate
                showFragment(fragment)
            }
            R.id.menu_item_input_controls -> showFragment(InputControlsFragment(selectedProfileId))
            R.id.menu_item_components -> showFragment(ComponentsFragment())
            R.id.menu_item_settings -> showFragment(SettingsFragment())
            R.id.menu_item_about -> AboutDialog(this).show()
        }
        focusFirstItemOnNavigate = false
    }

    private fun onHomeClicked() {
        if (editInputControls) {
            setResult(RESULT_OK)
            finish()
            return
        }

        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        handleOpenFileResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (editInputControls) {
            setResult(RESULT_OK)
            finish()
            return
        }

        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == android.R.id.home) {
            onHomeClicked()
            return true
        }

        if (itemId == R.id.menu_item_add) {
            return super.onOptionsItemSelected(item)
        }

        if (editInputControls) {
            setResult(RESULT_OK)
            finish()
        }
        return true
    }
}