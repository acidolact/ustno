// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParagraphsTest {
    private fun line(text: String, left: Int, top: Int, right: Int, height: Int = 20) =
        TextLine(text, left, top, right, top + height)

    @Test
    fun closeLinesBecomeOneParagraph() {
        val blocks = Paragraphs.group(
            listOf(
                line("вторая строка", 10, 34, 200),
                line("первая строка", 10, 10, 210),
                line("третья", 10, 58, 100),
            )
        )
        assertEquals(1, blocks.size)
        assertEquals("первая строка вторая строка третья", blocks[0].text)
        assertEquals(OcrBlock(blocks[0].text, 10, 10, 210, 78), blocks[0])
    }

    @Test
    fun farLinesAreSeparateParagraphsInReadingOrder() {
        val blocks = Paragraphs.group(
            listOf(
                line("нижний", 10, 200, 100),
                line("верхний", 10, 10, 100),
            )
        )
        assertEquals(listOf("верхний", "нижний"), blocks.map { it.text })
    }

    @Test
    fun linesOfTwoColumnsDoNotMix() {
        val blocks = Paragraphs.group(
            listOf(
                line("левая 1", 10, 10, 200), line("правая 1", 400, 10, 600),
                line("левая 2", 10, 34, 200), line("правая 2", 400, 34, 600),
            )
        )
        assertEquals(listOf("левая 1 левая 2", "правая 1 правая 2"), blocks.map { it.text })
    }

    @Test
    fun piecesOnOneRowAreJoined() {
        val blocks = Paragraphs.group(listOf(line("мир", 120, 10, 180), line("привет", 10, 11, 100)))
        assertEquals(listOf("привет мир"), blocks.map { it.text })
    }

    @Test
    fun bigHeadingStaysApartFromBody() {
        val blocks = Paragraphs.group(listOf(line("Заголовок", 10, 10, 300, height = 50), line("текст", 10, 66, 100)))
        assertEquals(2, blocks.size)
    }

    @Test
    fun blankLinesAreIgnoredAndEmptyInputIsEmpty() {
        assertTrue(Paragraphs.group(emptyList()).isEmpty())
        assertTrue(Paragraphs.group(listOf(line("  ", 0, 0, 10))).isEmpty())
    }
}
