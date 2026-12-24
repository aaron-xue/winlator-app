package com.winlator.contentdialog

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.winlator.R
import com.winlator.SettingsFragment
import com.winlator.core.MmkvPreferences
import com.winlator.ui.WinlatorConfirmDialogContent
import com.winlator.ui.theme.WinlatorTheme

/**
 * Compose 版通用确认对话框（对应 Java 版 [ContentDialog.confirm]）。
 *
 * 由于多数调用点位于 Java 代码或非 Compose 上下文（如 Activity、Java 对话框）中，
 * 这里以 Android Dialog 承载 ComposeView，复用 [WinlatorConfirmDialogContent]，
 * 保持与 Compose 版一致的样式与手柄键位（B 取消 / A 确定）。
 */
object ComposeConfirmDialog {
    @JvmStatic
    fun show(context: Context, messageResId: Int, onConfirm: Runnable) {
        val activity = context.unwrapActivity() ?: return
        if (activity.isFinishing || activity.isDestroyed) return

        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        val d = Dialog(activity, R.style.ContentDialog)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setCancelable(true)
        d.setCanceledOnTouchOutside(true)

        val composeView = ComposeView(activity)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        composeView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )

        if (activity is LifecycleOwner) composeView.setViewTreeLifecycleOwner(activity)
        if (activity is SavedStateRegistryOwner) composeView.setViewTreeSavedStateRegistryOwner(activity)

        composeView.setContent {
            WinlatorTheme(darkTheme = darkTheme) {
                WinlatorConfirmDialogContent(
                    message = activity.getString(messageResId),
                    onConfirm = {
                        onConfirm.run()
                        d.dismiss()
                    },
                    onDismiss = { d.dismiss() },
                )
            }
        }

        d.setContentView(composeView)
        d.window?.let { window ->
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setLayout(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
        d.show()
    }
}

private tailrec fun Context.unwrapActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.unwrapActivity()
    else -> null
}