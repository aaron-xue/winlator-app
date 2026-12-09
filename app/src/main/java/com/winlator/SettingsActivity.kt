package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceManager
import com.winlator.container.ContainerManager
import com.winlator.contentdialog.AboutDialog
import com.winlator.core.AppUtils
import com.winlator.ui.MainScreen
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

        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        setContent {
            WinlatorTheme(darkTheme = darkTheme) {
                MainScreen(
                    selectedItemId = selectedMenuItemId,
                    showSettings = true,
                    onNavigate = ::navigate,
                    onToolbarReady = { toolbar ->
                        setSupportActionBar(toolbar)
                        updateHomeIndicator()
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
                )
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
            R.id.menu_item_containers -> showFragment(ContainersFragment())
            R.id.menu_item_input_controls -> showFragment(InputControlsFragment(selectedProfileId))
            R.id.menu_item_settings -> showFragment(SettingsFragment())
            R.id.menu_item_about -> AboutDialog(this).show()
        }
        updateHomeIndicator()
    }

    private fun updateHomeIndicator() {
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.icon_action_bar_back)
    }

    private fun onHomeClicked() {
        if (editInputControls) {
            setResult(RESULT_OK)
            finish()
            return
        }

        val fragment = currentFragment
        if (fragment is BaseFileManagerFragment<*>) {
            if (fragment.onOptionsMenuClicked()) return
            if (fragment is ContainerFileManagerFragment) {
                navigate(R.id.menu_item_containers)
                return
            }
        }

        if (fragment is ContainerDetailFragment) {
            navigate(R.id.menu_item_containers)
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

        val fragment = currentFragment
        if (fragment != null && fragment.isVisible) {
            if (fragment is BaseFileManagerFragment<*>) {
                if (fragment.onBackPressed()) return
                if (fragment is ContainerFileManagerFragment) {
                    navigate(R.id.menu_item_containers)
                    return
                }
            }
        }

        if (fragment is ContainerDetailFragment) {
            navigate(R.id.menu_item_containers)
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

        if (itemId == R.id.menu_item_add ||
            itemId == R.id.menu_item_home ||
            itemId == R.id.menu_item_view_style ||
            itemId == R.id.menu_item_new_folder) {
            return super.onOptionsItemSelected(item)
        }

        if (editInputControls) {
            setResult(RESULT_OK)
            finish()
        }
        else {
            val fragment = currentFragment
            if (fragment is BaseFileManagerFragment<*> && fragment.onOptionsMenuClicked()) {
                return true
            }
        }
        return true
    }
}