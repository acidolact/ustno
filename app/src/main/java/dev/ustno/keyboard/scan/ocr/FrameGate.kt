// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * For the live camera mode: a frame is handed to the engine only when the previous one is done, other frames are
 * skipped, so the work never piles up.
 */
class FrameGate(private val engine: OcrEngine) {
    private val busy = AtomicBoolean(false)

    /** The blocks of the frame, or null when the frame was skipped because the engine is still busy. */
    suspend fun recognizeIfIdle(bitmap: Bitmap): List<OcrBlock>? {
        if (!busy.compareAndSet(false, true)) return null
        try {
            return engine.recognize(bitmap)
        } finally {
            busy.set(false)
        }
    }
}
