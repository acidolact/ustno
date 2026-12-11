// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences

/**
 * The real preferences with some float values replaced (the sliders of a settings dialog before the user confirms).
 * Everything else, including writing, goes to the real preferences; the preview never writes.
 */
class OverridePrefs(
    private val base: SharedPreferences,
    private val floats: Map<String, Float>,
) : SharedPreferences by base {
    override fun getFloat(key: String?, defValue: Float): Float {
        val override = if (key == null) null else floats[key]
        return override ?: base.getFloat(key, defValue)
    }

    override fun contains(key: String?): Boolean =
        (key != null && floats.containsKey(key)) || base.contains(key)
}
