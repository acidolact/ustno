// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap

/** Finds text in a picture. The picture and the text never leave the phone. */
interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): List<OcrBlock>

    fun close()
}
