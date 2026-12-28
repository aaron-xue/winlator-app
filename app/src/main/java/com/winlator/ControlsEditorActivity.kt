package com.winlator

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.winlator.core.AppUtils
import com.winlator.core.FileUtils
import com.winlator.core.MmkvPreferences
import com.winlator.deck.InputLayoutFile
import com.winlator.deck.InputLayoutScreen
import com.winlator.deck.SavedInputBindings
import com.winlator.deck.SavedInputLayout
import com.winlator.deck.SessionPrefs
import com.winlator.deck.WinlatorLayouts
import com.winlator.deck.newInputId
import com.winlator.deck.ui.DeckPalette
import com.winlator.deck.ui.InputSurfaceDialog
import com.winlator.deck.ui.LocalPalette
import com.winlator.deck.ui.appPalette
import com.winlator.inputcontrols.ControlsProfile
import com.winlator.inputcontrols.InputControlsManager
import com.winlator.ui.theme.WinlatorTheme
import org.json.JSONObject
import java.io.File

/**
 * Compose host for the DroidDeck layout editor, replacing the legacy View-based editor. Loading goes through
 * [WinlatorLayouts.import] and saving back through [WinlatorLayouts.export], so `.icp` files stay byte-compatible
 * with the legacy editor and every other reader.
 */
class ControlsEditorActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        AppUtils.setActivityTheme(this)
        super.onCreate(savedInstanceState)
        AppUtils.hideSystemUI(this)

        val profileId = intent.getIntExtra("profile_id", 0)
        val file = ControlsProfile.getProfileFile(this, profileId)
        val raw = if (file.isFile) FileUtils.readString(file) else null
        val name = InputControlsManager.loadProfile(this, file)?.name.orEmpty()
        val metrics = resources.displayMetrics
        val imported = raw?.let {
            WinlatorLayouts.import(it, name, InputLayoutScreen.BOTH, metrics.widthPixels, metrics.heightPixels)
        } ?: emptyLayout(name, metrics.widthPixels, metrics.heightPixels)

        setContent {
            var themeId by remember { mutableStateOf(imported.first.theme ?: SessionPrefs.theme(this)) }
            val darkTheme = MmkvPreferences.getDefault().getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()
            val editorPalette = remember(darkTheme) { appPalette(darkTheme) }
            WinlatorTheme(darkTheme = darkTheme) {
                DeckPalette(theme = themeId) {
                    CompositionLocalProvider(LocalPalette provides editorPalette) {
                        val (layout, bindings) = imported
                        InputSurfaceDialog(
                            layout = layout,
                            bindings = bindings,
                            onDismiss = { finish() },
                            onSave = { saved, savedBindings -> persist(file, raw, saved, savedBindings, saved.theme) },
                            onThemeSelected = { themeId = it },
                        )
                    }
                }
            }
        }
    }

    /** A profile with no convertible elements still opens, so its first control can be added. */
    private fun emptyLayout(name: String, width: Int, height: Int): Pair<SavedInputLayout, SavedInputBindings> {
        val (w, h) = InputLayoutFile.landscape(width, height)
        val aspect = w.coerceAtLeast(1).toFloat() / h.coerceAtLeast(1)
        val layout = SavedInputLayout(newInputId(), name, screen = InputLayoutScreen.BOTH, aspect = aspect)
        return layout to SavedInputBindings(newInputId(), name, false, layout.id)
    }

    /** Writes the edited elements back, keeping the profile header fields the layout exporter does not own. */
    private fun persist(file: File, originalRaw: String?, layout: SavedInputLayout, bindings: SavedInputBindings, themeId: String?) {
        val exported = JSONObject(WinlatorLayouts.export(layout, bindings))
        val merged = originalRaw?.let { runCatching { JSONObject(it) }.getOrNull() } ?: exported
        merged.put("elements", exported.getJSONArray("elements"))
        merged.put("name", exported.optString("name").ifBlank { layout.name })
        if (themeId.isNullOrBlank()) merged.remove("deckTheme") else merged.put("deckTheme", themeId)
        FileUtils.writeString(file, merged.toString(2))
    }
}