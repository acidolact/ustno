// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.graphics.Bitmap
import dev.ustno.keyboard.scan.ocr.OcrBlock
import dev.ustno.keyboard.scan.ocr.OcrEngine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

/**
 * One recognition at a time on the engine. A still picture (the shutter) always gets its turn and makes live
 * frames wait outside; a live frame is skipped when the engine is busy or a still is waiting.
 * It is the same idea as FrameGate with the priority of the still added.
 */
internal class SerialOcr(private val engine: OcrEngine) {
    private val mutex = Mutex()
    private val stillsWaiting = AtomicInteger(0)

    /** Recognizes a still picture; waits for the frame being read, if any. */
    suspend fun recognizeStill(bitmap: Bitmap): List<OcrBlock> {
        stillsWaiting.incrementAndGet()
        try {
            return mutex.withLock { engine.recognize(bitmap) }
        } finally {
            stillsWaiting.decrementAndGet()
        }
    }

    /** Recognizes a live frame, or returns null when it was skipped. */
    suspend fun recognizeLive(bitmap: Bitmap): List<OcrBlock>? {
        if (stillsWaiting.get() > 0 || !mutex.tryLock()) return null
        try {
            return engine.recognize(bitmap)
        } finally {
            mutex.unlock()
        }
    }

    /** Safe while a recognition runs (the engine frees its models after it). */
    fun close() = engine.close()
}
