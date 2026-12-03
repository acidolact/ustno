// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSelectionTest {
    private fun block(text: String, top: Int, left: Int = 0) = OcrBlock(text, left, top, left + 50, top + 10)

    @Test
    fun blocksComeInReadingOrderWithoutBlankOnes() {
        val selection = ScanSelection()
        selection.update(listOf(block("second", 40), block("  ", 20), block("right", 10, left = 80), block("left", 10)))
        assertEquals(listOf("left", "right", "second"), selection.blocks.map { it.text })
    }

    @Test
    fun toggleAndPickAll() {
        val selection = ScanSelection()
        selection.update(listOf(block("a", 0), block("b", 20), block("c", 40)))
        selection.toggle(1)
        assertTrue(selection.isPicked(1))
        assertEquals(1, selection.count)
        selection.toggle(1)
        assertFalse(selection.isPicked(1))
        selection.pickAll()
        assertEquals(3, selection.count)
        selection.clearPicks()
        assertEquals(0, selection.count)
    }

    @Test
    fun toggleOutsideTheListIsIgnored() {
        val selection = ScanSelection()
        selection.update(listOf(block("a", 0)))
        selection.toggle(5)
        selection.toggle(-1)
        assertEquals(0, selection.count)
    }

    @Test
    fun pickedTextKeepsReadingOrder() {
        val selection = ScanSelection()
        selection.update(listOf(block("one", 0), block("two", 20), block("three", 40)))
        selection.toggle(2)
        selection.toggle(0)
        assertEquals("one three", selection.pickedText())
    }

    @Test
    fun nothingPickedGivesEmptyText() {
        val selection = ScanSelection()
        selection.update(listOf(block("one", 0)))
        assertEquals("", selection.pickedText())
    }

    @Test
    fun newResultsKeepPicksWhoseTextIsStillThere() {
        val selection = ScanSelection()
        selection.update(listOf(block("one", 0), block("two", 20)))
        selection.toggle(1)
        // the frame moved a little and a new block showed up above
        selection.update(listOf(block("new", 0), block("one", 12), block("two", 31)))
        assertEquals(listOf("new", "one", "two"), selection.blocks.map { it.text })
        assertEquals("two", selection.pickedText())
        assertEquals(1, selection.count)
    }

    @Test
    fun aPickedTextWhichVanishedIsDropped() {
        val selection = ScanSelection()
        selection.update(listOf(block("gone", 0)))
        selection.toggle(0)
        selection.update(listOf(block("other", 0)))
        assertEquals(0, selection.count)
    }

    @Test
    fun equalTextsAreKeptOnePerPick() {
        val selection = ScanSelection()
        selection.update(listOf(block("yes", 0), block("yes", 20)))
        selection.toggle(0)
        selection.update(listOf(block("yes", 0), block("yes", 20)))
        assertEquals(1, selection.count)
    }

    @Test
    fun clearForgetsEverything() {
        val selection = ScanSelection()
        selection.update(listOf(block("one", 0)))
        selection.pickAll()
        selection.clear()
        assertEquals(emptyList<OcrBlock>(), selection.blocks)
        assertEquals(0, selection.count)
    }
}
