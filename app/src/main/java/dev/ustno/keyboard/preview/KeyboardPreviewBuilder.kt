// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.Context
import android.content.res.Configuration
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs

/** What the preview needs to show one keyboard: the values it was built with, the layout, the themed context. */
class PreviewResult(
    val values: SettingsValues,
    val keyboard: Keyboard,
    val themeContext: Context,
    val scope: PreviewScope,
)

object KeyboardPreviewBuilder {
    private const val TAG = "KeyboardPreviewBuilder"

    /**
     * Builds the letters layout like the real keyboard would with the preferences of the user, except that the
     * float preferences in [overrides] have the given values. Must be called on the main thread.
     * Returns null if the keyboard cannot be built. Never writes preferences and leaves the real keyboard untouched.
     */
    fun build(activityContext: Context, availableWidthPx: Int, overrides: Map<String, Float>, mode: PreviewMode): PreviewResult? {
        if (availableWidthPx <= 0) return null
        val savedFolded = FoldableUtils.previewFolded
        FoldableUtils.previewFolded = mode.folded
        try {
            val landscape = mode.landscape
            val baseContext = if (landscape == null) activityContext else {
                val config = Configuration(activityContext.resources.configuration)
                config.orientation = if (landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
                activityContext.createConfigurationContext(config)
            }
            val prefs = OverridePrefs(activityContext.prefs(), overrides)
            val editorInfo = EditorInfo()
            editorInfo.inputType = InputType.TYPE_CLASS_TEXT
            val values = SettingsValues(baseContext, prefs, baseContext.resources, InputAttributes(editorInfo, false, baseContext.packageName))
            val themeContext = ContextThemeWrapper(baseContext, KeyboardTheme.getKeyboardTheme(baseContext).mStyleId)
            val scope = PreviewScope(values, mode.folded)
            val saved = scope.enter()
            try {
                // the layout cache does not know about the scale settings: start clean, and leave it clean for the real keyboard
                KeyboardLayoutSet.onKeyboardThemeChanged()
                val height = ResourceUtils.getKeyboardHeight(baseContext.resources, values)
                val subtype = RichInputMethodSubtype.get(SubtypeSettings.getSelectedSubtype(prefs))
                val layoutSet = KeyboardLayoutSet.Builder(themeContext, editorInfo, values)
                    .setKeyboardGeometry(widthFor(values, availableWidthPx), height)
                    .setSubtype(subtype)
                    .build()
                return PreviewResult(values, layoutSet.getKeyboard(KeyboardElement.ALPHABET), themeContext, scope)
            } finally {
                KeyboardLayoutSet.onKeyboardThemeChanged()
                scope.leave(saved)
            }
        } catch (e: Exception) {
            Log.e(TAG, "cannot build the keyboard preview", e)
            return null
        } finally {
            FoldableUtils.previewFolded = savedFolded
        }
    }

    private fun widthFor(values: SettingsValues, available: Int): Int = when {
        values.mIsFloatingKeyboard -> minOf(values.mFloatingWidth, available)
        values.mOneHandedModeEnabled -> (values.mOneHandedModeScale * available).toInt()
        else -> available
    }.coerceAtLeast(1)
}
