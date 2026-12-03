// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import kotlin.math.abs

/** A recognized text line with its box. */
data class TextLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Joins recognized lines into paragraphs: pieces on one row become one line, and a line goes under the previous
 * one when it is close, of a similar height and not far to the side. Lines of other columns stay apart.
 */
object Paragraphs {
    private const val SAME_ROW_OVERLAP = 0.5f
    private const val SAME_ROW_GAP = 1.5f
    private const val MAX_LINE_GAP = 0.75f
    private const val MAX_HEIGHT_RATIO = 1.7f
    private const val MAX_SHIFT = 2.5f

    fun group(lines: List<TextLine>): List<OcrBlock> {
        val rows = joinRows(lines.filter { it.text.isNotBlank() && it.width > 0 && it.height > 0 })
            .sortedWith(compareBy({ it.top }, { it.left }))
        val blocks = ArrayList<MutableList<TextLine>>()
        for (line in rows) {
            val target = blocks.filter { follows(it.last(), line) }.minByOrNull { line.top - it.last().bottom }
            if (target != null) target.add(line) else blocks.add(mutableListOf(line))
        }
        return blocks.map { block ->
            OcrBlock(
                text = block.joinToString(" ") { it.text.trim() },
                left = block.minOf { it.left },
                top = block.minOf { it.top },
                right = block.maxOf { it.right },
                bottom = block.maxOf { it.bottom },
            )
        }.sortedWith(compareBy({ it.top }, { it.left }))
    }

    private fun joinRows(lines: List<TextLine>): List<TextLine> {
        val rows = ArrayList<TextLine>()
        for (piece in lines.sortedBy { it.left }) {
            val index = rows.indices.filter { sameRow(rows[it], piece) }.minByOrNull { piece.left - rows[it].right }
            if (index == null) {
                rows.add(piece)
            } else {
                val row = rows[index]
                rows[index] = TextLine(
                    text = row.text.trim() + " " + piece.text.trim(),
                    left = minOf(row.left, piece.left),
                    top = minOf(row.top, piece.top),
                    right = maxOf(row.right, piece.right),
                    bottom = maxOf(row.bottom, piece.bottom),
                )
            }
        }
        return rows
    }

    private fun sameRow(row: TextLine, piece: TextLine): Boolean {
        val overlap = minOf(row.bottom, piece.bottom) - maxOf(row.top, piece.top)
        if (overlap < SAME_ROW_OVERLAP * minOf(row.height, piece.height)) return false
        val gap = piece.left - row.right
        return gap in -row.height..(SAME_ROW_GAP * maxOf(row.height, piece.height)).toInt()
    }

    private fun follows(previous: TextLine, line: TextLine): Boolean {
        val height = maxOf(previous.height, line.height)
        val gap = line.top - previous.bottom
        if (line.top < previous.top || gap > MAX_LINE_GAP * height) return false
        if (line.height.toFloat() / previous.height !in (1f / MAX_HEIGHT_RATIO)..MAX_HEIGHT_RATIO) return false
        val overlap = minOf(previous.right, line.right) - maxOf(previous.left, line.left)
        if (overlap <= 0) return false
        return abs(line.left - previous.left) <= MAX_SHIFT * height
    }
}
