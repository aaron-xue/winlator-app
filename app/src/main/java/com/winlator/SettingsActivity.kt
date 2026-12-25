package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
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
import com.winlator.ui.GamepadKeyHint
import com.winlator.ui.MainScreen
import com.winlator.ui.ProvideGamepadState
import com.winlator.ui.SettingsPaneFocusBridge
import com.winlator.ui.WinlatorFilledButton
import com.winlator.ui.theme.WinlatorTheme

class SettingsActivity : BaseActivity() {
    private var editInputControls = false
    private var selectedProfileId = 0
    private var selectedMenuItemId by mutableStateOf(R.id.menu_item_containers)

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
                            SettingsPaneFocusBridge.focusRightRequest.value++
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
                            when (selectedMenuItemId) {
                                R.id.menu_item_components -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(end = 8.dp),
                                    ) {
                                        GamepadKeyHint("X")
                                        Spacer(Modifier.width(6.dp))
                                        RefreshButton(onClick = {
                                            (currentFragment as? ComponentsFragment)?.refresh()
                                        })
                                        Spacer(Modifier.width(8.dp))
                                        GamepadKeyHint("Y")
                                        Spacer(Modifier.width(6.dp))
                                        InstallFromFileButton(onClick = {
                                            (currentFragment as? ComponentsFragment)?.installFromFile()
                                        })
                                    }
                                }
                                R.id.menu_item_settings -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(end = 8.dp),
                                    ) {
                                        GamepadKeyHint("Y")
                                        Spacer(Modifier.width(6.dp))
                                        WinlatorFilledButton(
                                            text = getString(R.string.ok),
                                            onClick = { (currentFragment as? SettingsFragment)?.onConfirm() },
                                        )
                                    }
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
        // 已在目标页面时无需重建 Fragment（例如左右分栏跳转时重选当前项），
        // 此时依赖 SettingsPaneFocusBridge 让右侧内容重新聚焦第一个元素即可。
        if (itemId != R.id.menu_item_about && itemId == selectedMenuItemId && currentFragment != null) {
            return
        }

        val fragmentManager = supportFragmentManager
        if (fragmentManager.backStackEntryCount > 0) {
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        selectedMenuItemId = itemId
        when (itemId) {
            R.id.menu_item_containers -> showFragment(ContainersFragment())
            R.id.menu_item_input_controls -> showFragment(InputControlsFragment(selectedProfileId))
            R.id.menu_item_components -> showFragment(ComponentsFragment())
            R.id.menu_item_settings -> showFragment(SettingsFragment())
            R.id.menu_item_about -> AboutDialog(this).show()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 左右分栏：焦点在右侧内容区时，按左方向键（十字键/摇杆）或 B 键/返回键返回左侧菜单。
        val isLeftKey = event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
        val isBackKey = event.keyCode == KeyEvent.KEYCODE_BUTTON_B || event.keyCode == KeyEvent.KEYCODE_BACK
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && (isLeftKey || isBackKey)) {
            val container = findViewById<View>(R.id.FLFragmentContainer)
            if (container != null && container.hasFocus()) {
                // 先交给 Compose 处理：左方向键在内容区内部继续向左移动焦点（仅在左侧边缘才跨回菜单），
                // B 键则先让输入框等子控件消费（如退出编辑态），未消费时才跨回菜单。
                if (!super.dispatchKeyEvent(event)) {
                    SettingsPaneFocusBridge.focusLeftRequest.value++
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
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