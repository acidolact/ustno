// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap

/** A piece of recognized text with its box in pixels of the bitmap given to [OcrEngine.recognize]. */
data class OcrBlock(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** Text recognition on the device. Lines of one paragraph come back as one block. */
interface OcrEngine {
    /** Blocks in reading order, empty when no text is found. The bitmap is only read, never kept. */
    suspend fun recognize(bitmap: Bitmap): List<OcrBlock>

    /** Frees the models. The engine must not be used afterwards. */
    fun close()
}
