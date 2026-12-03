// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CtcDecoderTest {
    private val dictionary = listOf("а", "б", "в")

    // classes: 0 blank, 1 а, 2 б, 3 в, 4 space
    private fun rows(vararg best: Int, classes: Int = 5, value: Float = 0.9f): FloatArray {
        val out = FloatArray(best.size * classes)
        best.forEachIndexed { step, c -> out[step * classes + c] = value }
        return out
    }

    @Test
    fun repeatsAreCollapsedAndBlanksSeparate() {
        val decoded = CtcDecoder(dictionary, 5).decode(rows(1, 1, 0, 1, 2, 2, 4, 3, 0), 9)
        assertEquals("ааб в", decoded.text)
        assertEquals(0.9f, decoded.confidence, 0.001f)
    }

    @Test
    fun emptyOutputHasNoTextAndNoConfidence() {
        val decoded = CtcDecoder(dictionary, 5).decode(rows(0, 0, 0), 3)
        assertEquals("", decoded.text)
        assertEquals(0f, decoded.confidence, 0f)
    }

    @Test
    fun modelWithoutSpaceClassIsAccepted() {
        val decoded = CtcDecoder(dictionary, 4).decode(rows(3, 0, 1, classes = 4), 3)
        assertEquals("ва", decoded.text)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mismatchedClassCountIsRejected() {
        CtcDecoder(dictionary, 9)
    }

    @Test
    fun dictionaryParsingKeepsSymbolsAndDropsLineEnds() {
        assertEquals(listOf("а", "\"", "б"), CtcDecoder.parseDictionary("а\r\n\"\nб\n"))
        assertTrue(CtcDecoder.parseDictionary("").isEmpty())
    }
}
