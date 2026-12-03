// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanOrderTest {
    private fun box(text: String, left: Int, top: Int, right: Int = left + 100, bottom: Int = top + 20) =
        OcrBlock(text, left, top, right, bottom)

    private fun order(vararg blocks: OcrBlock) = ScanOrder.readingOrder(blocks.toList()).map { it.text }

    @Test
    fun topToBottom() {
        assertEquals(listOf("a", "b", "c"), order(box("c", 0, 200), box("a", 0, 0), box("b", 0, 100)))
    }

    @Test
    fun sameRowGoesLeftToRightEvenWhenTheRightOneIsSlightlyHigher() {
        assertEquals(listOf("left", "right"), order(box("right", 300, 8), box("left", 0, 12)))
    }

    @Test
    fun rowsDoNotMixWhenOnlyTouching() {
        // the second box starts where the first one ends: not the same row
        assertEquals(listOf("upper-right", "lower-left"), order(box("lower-left", 0, 20), box("upper-right", 300, 0)))
    }

    @Test
    fun threeRowsOfTwo() {
        val result = order(
            box("4", 200, 100), box("1", 0, 0), box("6", 200, 200), box("3", 0, 100), box("2", 200, 2), box("5", 0, 202),
        )
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), result)
    }

    @Test
    fun emptyAndSingle() {
        assertEquals(emptyList<String>(), order())
        assertEquals(listOf("x"), order(box("x", 5, 5)))
    }

    @Test
    fun sameBlockWhenTextEqualAndBoxMovedLittle() {
        val old = box("text", 100, 100, 300, 140) // 200 x 40: tolerance 30 px across, 6 px down
        assertTrue(ScanOrder.isSame(old, box("text", 110, 103, 310, 143)))
        assertTrue(ScanOrder.isSame(old, old))
    }

    @Test
    fun notTheSameWhenMovedTooFarOrTextDiffers() {
        val old = box("text", 100, 100, 300, 140)
        assertFalse(ScanOrder.isSame(old, box("text", 131, 100, 331, 140)))
        assertFalse(ScanOrder.isSame(old, box("text", 100, 106, 300, 146)))
        assertFalse(ScanOrder.isSame(old, box("other", 100, 100, 300, 140)))
        assertFalse(ScanOrder.isSame(old, box("text", 100, 100, 360, 140)))
    }
}
