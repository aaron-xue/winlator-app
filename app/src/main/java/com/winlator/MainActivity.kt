package com.winlator

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.MenuItem
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.winlator.core.MmkvPreferences
import com.winlator.core.AppUtils
import com.winlator.ui.MainScreen
import com.winlator.ui.ProvideGamepadState
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.xenvironment.RootFSInstaller

class MainActivity : BaseActivity() {
    companion object {
        const val DEBUG_MODE = false
        const val CONTAINER_PATTERN_COMPRESSION_LEVEL: Byte = 9
        const val PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE: Byte = 1
        const val OPEN_FILE_REQUEST_CODE: Byte = 2
        const val EDIT_INPUT_CONTROLS_REQUEST_CODE: Byte = 3
        const val OPEN_DIRECTORY_REQUEST_CODE: Byte = 4
    }

    private lateinit var preferences: SharedPreferences
    private var forwardToSettings = false
    private var storagePermissionRequested = false
    private var appTheme = SettingsFragment.APP_THEME_DARK.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        AppUtils.setActivityTheme(this)
        super.onCreate(savedInstanceState)

        preferences = MmkvPreferences.getDefault()

        val intent = intent
        forwardToSettings = savedInstanceState == null && shouldOpenSettings(intent)
        if (forwardToSettings) {
            openSettings(intent)
        }

        appTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt())
        val darkTheme = appTheme != SettingsFragment.APP_THEME_LIGHT.toInt()

        setContent {
            ProvideGamepadState {
                WinlatorTheme(darkTheme = darkTheme) {
                    MainScreen(
                        selectedItemId = R.id.menu_item_shortcuts,
                        showSettings = false,
                        onNavigate = { itemId ->
                            if (itemId == R.id.menu_item_settings) {
                                startActivity(Intent(this, SettingsActivity::class.java))
                            }
                        },
                        onToolbarReady = { toolbar ->
                            setSupportActionBar(toolbar)
                        },
                        onReady = ::onContentReady,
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
    }

    private fun shouldOpenSettings(intent: Intent): Boolean {
        val selected = intent.getIntExtra("selected_menu_item_id", 0)
        return selected == R.id.menu_item_containers ||
            selected == R.id.menu_item_input_controls ||
            selected == R.id.menu_item_settings ||
            selected == R.id.menu_item_about ||
            intent.getIntExtra("container_id", 0) > 0
    }

    private fun openSettings(intent: Intent) {
        val settingsIntent = Intent(this, SettingsActivity::class.java)
        settingsIntent.putExtra("selected_menu_item_id", intent.getIntExtra("selected_menu_item_id", 0))
        settingsIntent.putExtra("container_id", intent.getIntExtra("container_id", 0))
        settingsIntent.putExtra("start_path", intent.getStringExtra("start_path"))
        startActivity(settingsIntent)
    }

    private fun onContentReady() {
        showFragment(ShortcutsFragment())
        if (!forwardToSettings && !requestAppPermissions()) RootFSInstaller.installIfNeeded(this)
    }

    override fun onResume() {
        super.onResume()
        val savedTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt())
        if (savedTheme != appTheme) {
            recreate()
            return
        }
        if (!forwardToSettings && storagePermissionRequested &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            storagePermissionRequested = false
            RootFSInstaller.installIfNeeded(this)
        }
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
        handleOpenFileResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            val fragment = currentFragment
            if (fragment is ShortcutsFragment && fragment.onOptionsMenuClicked()) return true
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun requestAppPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) return false
            storagePermissionRequested = true
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
            catch (e: Exception) {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
            return true
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) return false

        val permissions = arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE)
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE.toInt())
        return true
    }
}