// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Reading order of blocks and the check that a block of a new frame is the one already shown. */
internal object ScanOrder {
    /** How far a box may move between frames, as a share of its own size, and still count as the same block. */
    const val SAME_SHIFT = 0.15f

    /** Top to bottom, left to right: blocks on one row (their heights overlap by half) go by their left edge. */
    fun readingOrder(blocks: List<OcrBlock>): List<OcrBlock> {
        val byTop = blocks.sortedWith(compareBy({ it.top }, { it.left }))
        val result = ArrayList<OcrBlock>(blocks.size)
        var row = ArrayList<OcrBlock>()
        for (block in byTop) {
            if (row.isNotEmpty() && !sameRow(row[0], block)) {
                result.addAll(row.sortedBy { it.left })
                row = ArrayList()
            }
            row.add(block)
        }
        result.addAll(row.sortedBy { it.left })
        return result
    }

    private fun sameRow(anchor: OcrBlock, other: OcrBlock): Boolean {
        val overlap = min(anchor.bottom, other.bottom) - max(anchor.top, other.top)
        val smaller = min(anchor.bottom - anchor.top, other.bottom - other.top)
        return smaller > 0 && overlap * 2 >= smaller
    }

    /** The same text, and no edge moved by [SAME_SHIFT] of the box width (left, right) or height (top, bottom) or more. */
    fun isSame(old: OcrBlock, new: OcrBlock): Boolean {
        if (old.text != new.text) return false
        val maxX = max(old.right - old.left, 1) * SAME_SHIFT
        val maxY = max(old.bottom - old.top, 1) * SAME_SHIFT
        return abs(old.left - new.left) < maxX && abs(old.right - new.right) < maxX &&
            abs(old.top - new.top) < maxY && abs(old.bottom - new.bottom) < maxY
    }
}
