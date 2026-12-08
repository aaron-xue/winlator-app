package com.winlator

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceManager
import com.winlator.contentdialog.AboutDialog
import com.winlator.core.AppUtils
import com.winlator.core.Callback
import com.winlator.core.LocaleHelper
import com.winlator.core.PreloaderDialog
import com.winlator.ui.MainScreen
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.xenvironment.RootFSInstaller

class MainActivity : AppCompatActivity() {
    companion object {
        const val DEBUG_MODE = false
        const val CONTAINER_PATTERN_COMPRESSION_LEVEL: Byte = 9
        const val PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE: Byte = 1
        const val OPEN_FILE_REQUEST_CODE: Byte = 2
        const val EDIT_INPUT_CONTROLS_REQUEST_CODE: Byte = 3
        const val OPEN_DIRECTORY_REQUEST_CODE: Byte = 4
    }

    @JvmField
    val preloaderDialog = PreloaderDialog(this)

    private var editInputControls = false
    private var selectedProfileId = 0
    private var openFileCallback: Callback<Uri>? = null
    private lateinit var preferences: SharedPreferences
    private var currentFragment: Fragment? = null
    private var selectedMenuItemId by mutableStateOf(R.id.menu_item_containers)

    override fun onCreate(savedInstanceState: Bundle?) {
        AppUtils.setActivityTheme(this)
        super.onCreate(savedInstanceState)

        preferences = PreferenceManager.getDefaultSharedPreferences(this)

        val intent = intent
        editInputControls = intent.getBooleanExtra("edit_input_controls", false)
        if (editInputControls) {
            selectedProfileId = intent.getIntExtra("selected_profile_id", 0)
        }

        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        setContent {
            WinlatorTheme(darkTheme = darkTheme) {
                MainScreen(
                    selectedItemId = selectedMenuItemId,
                    onNavigate = ::navigate,
                    onToolbarReady = { toolbar ->
                        setSupportActionBar(toolbar)
                        supportActionBar?.setDisplayHomeAsUpEnabled(true)
                        supportActionBar?.setHomeAsUpIndicator(
                            if (editInputControls) R.drawable.icon_action_bar_back
                            else R.drawable.icon_action_bar_menu
                        )
                    },
                    onReady = { onContentReady(intent) },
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
        if (editInputControls) {
            navigate(R.id.menu_item_input_controls)
        }
        else {
            val showShortcutsFirst = preferences.getBoolean("show_shortcuts_first", false)
            val selected = intent.getIntExtra("selected_menu_item_id", 0)
            val menuItemId = if (selected > 0) selected
            else if (showShortcutsFirst) R.id.menu_item_shortcuts
            else R.id.menu_item_containers
            navigate(menuItemId)

            if (!requestAppPermissions()) RootFSInstaller.installIfNeeded(this)

            val containerId = intent.getIntExtra("container_id", 0)
            val startPath = intent.getStringExtra("start_path")
            if (containerId > 0 && startPath != null) {
                showFragment(ContainerFileManagerFragment(containerId, startPath))
            }
        }
    }

    fun navigate(itemId: Int) {
        val fragmentManager = supportFragmentManager
        if (fragmentManager.backStackEntryCount > 0) {
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        selectedMenuItemId = itemId
        when (itemId) {
            R.id.menu_item_shortcuts -> {
                preferences.edit().putBoolean("show_shortcuts_first", true).apply()
                showFragment(ShortcutsFragment())
            }
            R.id.menu_item_containers -> {
                preferences.edit().putBoolean("show_shortcuts_first", false).apply()
                showFragment(ContainersFragment())
            }
            R.id.menu_item_input_controls -> showFragment(InputControlsFragment(selectedProfileId))
            R.id.menu_item_settings -> showFragment(SettingsFragment())
            R.id.menu_item_about -> AboutDialog(this).show()
        }
    }

    fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.FLFragmentContainer, fragment)
            .commit()
        currentFragment = fragment
    }

    fun setOpenFileCallback(openFileCallback: Callback<Uri>?) {
        this.openFileCallback = openFileCallback
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.setSystemLocale(newBase))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE.toInt()) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                RootFSInstaller.installIfNeeded(this)
            }
            else finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == OPEN_FILE_REQUEST_CODE.toInt() && resultCode == Activity.RESULT_OK) {
            openFileCallback?.call(data?.data)
            openFileCallback = null
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val fragment = currentFragment
        if ((newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE ||
                newConfig.orientation == Configuration.ORIENTATION_PORTRAIT) && fragment is BaseFileManagerFragment<*>) {
            fragment.onOrientationChanged()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val fragment = currentFragment
        if (fragment != null && fragment.isVisible) {
            if (fragment is BaseFileManagerFragment<*>) {
                if (fragment.onBackPressed()) return
            }
            else if (fragment is ContainersFragment) {
                finish()
            }
        }
        showFragment(ContainersFragment())
    }

    private fun requestAppPermissions(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) return false

        val permissions = arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE)
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE.toInt())
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val itemId = item.itemId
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