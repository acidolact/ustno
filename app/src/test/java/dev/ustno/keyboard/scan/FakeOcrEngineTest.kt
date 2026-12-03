// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.graphics.Bitmap
import dev.ustno.keyboard.scan.ocr.FakeOcrEngine
import dev.ustno.keyboard.scan.ocr.OcrBlock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class FakeOcrEngineTest {
    private fun bitmap(width: Int, height: Int): Bitmap {
        val bitmap = Mockito.mock(Bitmap::class.java)
        Mockito.`when`(bitmap.width).thenReturn(width)
        Mockito.`when`(bitmap.height).thenReturn(height)
        return bitmap
    }

    @Test
    fun demoBlocksFollowThePictureSize() {
        val small = FakeOcrEngine.demoBlocks(100, 100)
        val big = FakeOcrEngine.demoBlocks(1000, 2000)
        assertEquals(4, small.size)
        small.zip(big).forEach { (s, b) ->
            assertEquals(s.text, b.text)
            assertTrue(b.right > b.left && b.bottom > b.top)
            assertTrue(b.right <= 1000 && b.bottom <= 2000)
            // the same place in relative terms, give or take the rounding of small pictures
            assertEquals(s.left * 10.0, b.left.toDouble(), 10.0)
            assertEquals(s.top * 20.0, b.top.toDouble(), 20.0)
        }
    }

    @Test
    fun recognizeGivesTheDemoBlocks() = runBlocking {
        val engine = FakeOcrEngine(delayMs = 0)
        assertEquals(FakeOcrEngine.demoBlocks(400, 300), engine.recognize(bitmap(400, 300)))
    }

    @Test
    fun recognizeGivesFixedBlocksWhenAsked() = runBlocking {
        val fixed = listOf(OcrBlock("hello", 1, 2, 3, 4))
        assertEquals(fixed, FakeOcrEngine(fixed, delayMs = 0).recognize(bitmap(10, 10)))
    }

    @Test
    fun closeIsRemembered() {
        val engine = FakeOcrEngine()
        assertFalse(engine.closed)
        engine.close()
        assertTrue(engine.closed)
    }
}
