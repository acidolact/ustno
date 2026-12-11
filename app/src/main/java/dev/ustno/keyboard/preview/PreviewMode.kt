// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import helium314.keyboard.latin.R

/** Which state of the device the settings preview shows. A null flag means "as the device is now". */
enum class PreviewMode(val landscape: Boolean?, val folded: Boolean?, val labelRes: Int) {
    CURRENT(null, null, R.string.ustno_preview_mode_current),
    LANDSCAPE(true, null, R.string.ustno_preview_mode_landscape),
    FOLDED(null, true, R.string.ustno_preview_mode_folded),
}
