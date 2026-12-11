// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.FoldableUtils

/**
 * A short window in which Settings.getValues() (main thread only) and FoldableUtils.isFolded give the values of the
 * preview. Use only around synchronous work: enter(), work in try, leave(saved) in finally.
 */
class PreviewScope(private val values: SettingsValues, private val folded: Boolean?) {
    class Saved(val values: SettingsValues?, val folded: Boolean?)

    fun enter(): Saved {
        val saved = Saved(Settings.setPreviewValues(values), FoldableUtils.previewFolded)
        FoldableUtils.previewFolded = folded
        return saved
    }

    fun leave(saved: Saved) {
        Settings.setPreviewValues(saved.values)
        FoldableUtils.previewFolded = saved.folded
    }
}
