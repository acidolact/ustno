// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.graphics.Bitmap
import dev.ustno.keyboard.scan.ocr.OcrBlock
import dev.ustno.keyboard.scan.ocr.OcrEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

class SerialOcrTest {
    private val block = OcrBlock("text", 1, 2, 3, 4)

    private class GatedEngine(private val release: CompletableDeferred<Unit>?) : OcrEngine {
        var calls = 0
        var running = 0
        var maxRunning = 0
        var closed = false

        override suspend fun recognize(bitmap: Bitmap): List<OcrBlock> {
            calls++
            running++
            maxRunning = maxOf(maxRunning, running)
            try {
                release?.await()
            } finally {
                running--
            }
            return listOf(OcrBlock("text", 1, 2, 3, 4))
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun aLiveFrameIsSkippedWhileAnotherIsRead() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val engine = GatedEngine(release)
        val serial = SerialOcr(engine)
        val bitmap = mock(Bitmap::class.java)
        val first = async { serial.recognizeLive(bitmap) }
        yield()
        assertNull(serial.recognizeLive(bitmap))
        release.complete(Unit)
        assertEquals(listOf(block), first.await())
        assertNotNull(serial.recognizeLive(bitmap))
        assertEquals(2, engine.calls)
    }

    @Test
    fun aStillWaitsForTheLiveFrameAndNeverRunsAtTheSameTime() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val engine = GatedEngine(release)
        val serial = SerialOcr(engine)
        val bitmap = mock(Bitmap::class.java)
        val live = async { serial.recognizeLive(bitmap) }
        yield()
        val still = async { serial.recognizeStill(bitmap) }
        yield()
        // the still is queued behind the live frame, not running next to it
        assertEquals(1, engine.calls)
        release.complete(Unit)
        live.await()
        assertEquals(listOf(block), still.await())
        assertEquals(2, engine.calls)
        assertEquals(1, engine.maxRunning)
    }

    @Test
    fun liveFramesGiveWayWhileAStillIsWaiting() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val engine = GatedEngine(release)
        val serial = SerialOcr(engine)
        val bitmap = mock(Bitmap::class.java)
        val live = async { serial.recognizeLive(bitmap) }
        yield()
        val still = async { serial.recognizeStill(bitmap) }
        yield()
        release.complete(Unit)
        live.await()
        still.await()
        // after the still is done live frames are accepted again
        assertNotNull(serial.recognizeLive(bitmap))
    }

    @Test
    fun closeGoesToTheEngine() {
        val engine = GatedEngine(null)
        SerialOcr(engine).close()
        assertTrue(engine.closed)
    }
}
