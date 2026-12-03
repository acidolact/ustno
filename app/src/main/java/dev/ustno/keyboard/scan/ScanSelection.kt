// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock

/**
 * The blocks found in the picture and which of them the user has picked.
 * New results of the live view keep the picks whose text is still there.
 */
class ScanSelection {
    var blocks: List<OcrBlock> = emptyList()
        private set

    private val picked = LinkedHashSet<Int>()

    val count: Int get() = picked.size

    fun isPicked(index: Int) = index in picked

    /** Replaces the blocks (in reading order, blank ones dropped), keeping the picks that still match by text. */
    fun update(found: List<OcrBlock>) {
        val keep = picked.mapNotNull { blocks.getOrNull(it)?.text }.toMutableList()
        blocks = found.filter { it.text.isNotBlank() }.sortedWith(compareBy({ it.top }, { it.left }))
        picked.clear()
        blocks.forEachIndexed { index, block ->
            if (keep.remove(block.text)) picked.add(index)
        }
    }

    fun toggle(index: Int) {
        if (index !in blocks.indices) return
        if (!picked.remove(index)) picked.add(index)
    }

    fun pickAll() {
        picked.clear()
        blocks.indices.forEach { picked.add(it) }
    }

    fun clearPicks() = picked.clear()

    fun clear() {
        blocks = emptyList()
        picked.clear()
    }

    /** The picked blocks in reading order separated by spaces, or an empty string. */
    fun pickedText(): String = blocks.filterIndexed { index, _ -> index in picked }
        .joinToString(" ") { it.text.trim() }
}
