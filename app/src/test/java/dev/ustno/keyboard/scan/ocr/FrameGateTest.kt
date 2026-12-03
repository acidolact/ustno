// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.mockito.Mockito.mock
import org.junit.Test

class FrameGateTest {
    private val block = OcrBlock("текст", 1, 2, 3, 4)

    private class SlowEngine(private val release: CompletableDeferred<Unit>, private val answer: List<OcrBlock>) : OcrEngine {
        var calls = 0
        override suspend fun recognize(bitmap: Bitmap): List<OcrBlock> {
            calls++
            release.await()
            return answer
        }

        override fun close() = Unit
    }

    @Test
    fun framesAreSkippedWhileTheEngineIsBusy() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val engine = SlowEngine(release, listOf(block))
        val gate = FrameGate(engine)
        val bitmap = mock(Bitmap::class.java)

        val first = async { gate.recognizeIfIdle(bitmap) }
        yield() // lets the first frame reach the engine
        assertNull(gate.recognizeIfIdle(bitmap))
        assertEquals(1, engine.calls)

        release.complete(Unit)
        assertEquals(listOf(block), first.await())
        assertNotNull(gate.recognizeIfIdle(bitmap))
        assertEquals(2, engine.calls)
    }
}
