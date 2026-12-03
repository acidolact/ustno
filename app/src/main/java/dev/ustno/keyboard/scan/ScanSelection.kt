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

    /**
     * Replaces the blocks (reading order, blank ones dropped). A block that is the same as a shown one (same text,
     * box moved little, see [ScanOrder.isSame]) keeps the old box and the pick, so that the live view does not
     * jump. Other picks are kept when their text is still there. Returns whether anything changed at all.
     */
    fun update(found: List<OcrBlock>): Boolean {
        val old = blocks
        val taken = BooleanArray(old.size)
        // each new block with the index of the old block it stands for, or -1
        val merged = found.filter { it.text.isNotBlank() }.map { block ->
            val at = old.indices.firstOrNull { !taken[it] && ScanOrder.isSame(old[it], block) }
            if (at == null) block to -1 else {
                taken[at] = true
                old[at] to at
            }
        }
        val ordered = ScanOrder.readingOrder(merged.map { it.first }).let { sorted ->
            // the order of equal boxes is kept as found: pair the sorted blocks back with their old indices
            val left = merged.toMutableList()
            sorted.map { block -> left.removeAt(left.indexOfFirst { it.first === block }) }
        }
        val keep = picked.filter { !taken.getOrElse(it) { true } }.mapNotNull { old.getOrNull(it)?.text }.toMutableList()
        val newPicked = LinkedHashSet<Int>()
        ordered.forEachIndexed { index, (block, from) ->
            if (from >= 0) {
                if (from in picked) newPicked.add(index)
            } else if (keep.remove(block.text)) {
                newPicked.add(index)
            }
        }
        val newBlocks = ordered.map { it.first }
        val changed = newBlocks != old || newPicked != picked
        blocks = newBlocks
        picked.clear()
        picked.addAll(newPicked)
        return changed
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
        .joinToString(" ") { it.text.trim().replace(WHITESPACE, " ") }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
