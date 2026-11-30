// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.layout

/**
 * The enter key of the functional layouts is [FACTOR] times as wide as in HeliBoard. The widths are
 * written in the layout files, this is for the code which narrows keys of a split keyboard.
 * All widths are fractions of the keyboard width.
 */
object WideEnter {
    const val FACTOR = 1.35f

    /** The widest an enter key may stay where HeliBoard would have allowed [width]. */
    fun widened(width: Float) = width * FACTOR

    /**
     * Whether a space bar of [spaceWidth] had half of its row or more before the enter key of that row,
     * now [enterWidth] wide (0 if there is none), got wider at its expense.
     */
    fun spaceHadHalfTheRow(spaceWidth: Float, enterWidth: Float) =
        spaceWidth + enterWidth - enterWidth / FACTOR >= HALF

    private const val HALF = 0.4999f // widths are sums of fractions, not exact
}
