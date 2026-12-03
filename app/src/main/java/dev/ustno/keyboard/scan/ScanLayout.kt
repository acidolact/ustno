// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

/** Decisions about the look of the scan screen. */
object ScanLayout {
    /** From this width of the panel (dp) the found text is listed on the side instead of under the picture. */
    const val WIDE_MIN_DP = 520f

    /** The least height (dp) of the scan screen in portrait. */
    const val MIN_HEIGHT_DP = 240f

    fun isWide(widthPx: Int, density: Float): Boolean = density > 0f && widthPx / density >= WIDE_MIN_DP

    /** Screens at least this wide (dp) on the short side are tablet-like, an unfolded Fold is one. */
    const val TABLET_MIN_DP = 600

    /**
     * In landscape on a phone the camera takes the whole screen, otherwise only the place of the keyboard
     * (a keyboard on an unfolded Fold is high enough as it is).
     */
    fun coversWholeScreen(landscape: Boolean, smallestWidthDp: Int) = landscape && smallestWidthDp < TABLET_MIN_DP

    /** Height of the scan screen in portrait: the keyboard with its strip, but not less than the minimum. */
    fun portraitHeight(keyboardHeightPx: Int, handleHeightPx: Int, density: Float): Int =
        maxOf(keyboardHeightPx - handleHeightPx, (MIN_HEIGHT_DP * density).toInt())
}

/** What the hint line at the top of the picture says. */
enum class ScanHint {
    AIM, PICKED, FROZEN_PICK, FROZEN_PICKED, RECOGNIZING, NOTHING_FOUND, ERROR;

    companion object {
        fun of(frozen: Boolean, recognizing: Boolean, failed: Boolean, blocks: Int, picked: Int): ScanHint = when {
            failed -> ERROR
            frozen && recognizing -> RECOGNIZING
            frozen && blocks == 0 -> NOTHING_FOUND
            frozen && picked > 0 -> FROZEN_PICKED
            frozen -> FROZEN_PICK
            picked > 0 -> PICKED
            else -> AIM
        }
    }
}
