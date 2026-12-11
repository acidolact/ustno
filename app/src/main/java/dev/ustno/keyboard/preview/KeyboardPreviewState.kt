// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** State of the settings keyboard preview, kept in memory only (nothing is written to the preferences). */
object KeyboardPreviewState {
    /** Number of open dialogs which show their own preview; the pinned panel hides while it is above zero. */
    var dialogs by mutableIntStateOf(0)

    /** Shown state of the device, shared by all previews of the settings. */
    var mode by mutableStateOf(PreviewMode.CURRENT)

    private val expanded = mutableStateMapOf<String, Boolean>()

    fun isExpanded(screen: String, default: Boolean): Boolean = expanded[screen] ?: default

    fun setExpanded(screen: String, value: Boolean) {
        expanded[screen] = value
    }
}
