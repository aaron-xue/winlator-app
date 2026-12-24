package com.winlator

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.core.AppUtils
import com.winlator.core.Callback
import com.winlator.core.FileUtils
import com.winlator.core.ImageUtils
import com.winlator.core.LocaleHelper
import com.winlator.core.PreloaderDialog
import com.winlator.core.WineUtils
import com.winlator.ui.DirectoryPickerDialog
import com.winlator.ui.GamepadDispatcher
import com.winlator.win32.MSLink
import com.winlator.win32.PEParser
import java.io.File

abstract class BaseActivity : AppCompatActivity() {
    @JvmField
    val preloaderDialog = PreloaderDialog(this)

    var currentFragment: Fragment? = null
        protected set

    private var openFileCallback: Callback<Uri>? = null

    fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.FLFragmentContainer, fragment)
            .commit()
        currentFragment = fragment
    }

    fun setOpenFileCallback(openFileCallback: Callback<Uri>?) {
        this.openFileCallback = openFileCallback
    }

    fun openFileManager(container: Container, startPath: String? = null) {
        val manager = ContainerManager(this)

        val managedRoots = mutableListOf<DirectoryPickerDialog.ManagedRoot>()
        managedRoots += DirectoryPickerDialog.ManagedRoot("C:", File(container.rootDir, ".wine/drive_c").path)
        for (drive in container.drivesIterator()) {
            managedRoots += DirectoryPickerDialog.ManagedRoot(drive.letter + ":", drive.path)
        }

        val containers = manager.containers.map { DirectoryPickerDialog.ManagedContainer(it.id, it.name) }

        DirectoryPickerDialog.showManager(
            activity = this,
            initialPath = startPath,
            managedRoots = managedRoots,
            containers = containers,
            onRunFile = { exePath, targetContainerId ->
                val targetContainer = manager.getContainerById(targetContainerId)
                if (targetContainer != null) {
                    val intent = Intent(this, XServerDisplayActivity::class.java)
                    intent.putExtra("container_id", targetContainer.id)
                    intent.putExtra("exec_path", exePath)
                    startActivity(intent)
                }
            },
            onCreateShortcut = { exePath -> createShortcut(container, exePath) },
        )
    }

    fun createShortcut(container: Container, exePath: String, name: String? = null) {
        val shortcutName = name ?: FileUtils.getBasename(exePath)
        val dosPath = WineUtils.unixToDOSPath(exePath, container)
        val desktopDir = File(container.userDir, "Desktop")
        if (!desktopDir.isDirectory) desktopDir.mkdirs()

        val linkInfo = MSLink.LinkInfo()
        linkInfo.targetPath = dosPath
        linkInfo.iconLocation = dosPath
        MSLink.createFile(linkInfo, File(desktopDir, shortcutName + ".lnk"))

        try {
            val bitmap = PEParser.extractIcon(File(exePath))
            if (bitmap != null) {
                val iconsDir = container.getIconsDir(48)
                if (!iconsDir.isDirectory) iconsDir.mkdirs()
                ImageUtils.save(bitmap, File(iconsDir, shortcutName + ".png"), Bitmap.CompressFormat.PNG, 100)
            }
        }
        catch (e: Exception) {}

        val forwardPath = dosPath.replace("\\", "/")
        val content = "[Desktop Entry]\nName=$shortcutName\nExec=wine $forwardPath\nIcon=$shortcutName\nType=Application\n"
        FileUtils.writeString(File(desktopDir, shortcutName + ".desktop"), content)

        AppUtils.showToast(this, R.string.file_manager_shortcut_created)
    }

    protected fun handleOpenFileResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode == MainActivity.OPEN_FILE_REQUEST_CODE.toInt() && resultCode == Activity.RESULT_OK) {
            openFileCallback?.call(data?.data)
            openFileCallback = null
            return true
        }
        return false
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.setSystemLocale(newBase))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val fragment = currentFragment
        if ((newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE ||
                newConfig.orientation == Configuration.ORIENTATION_PORTRAIT) && fragment is ShortcutsFragment) {
            fragment.onOrientationChanged()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (GamepadDispatcher.dispatch(event)) return true
        return super.dispatchKeyEvent(event)
    }
}