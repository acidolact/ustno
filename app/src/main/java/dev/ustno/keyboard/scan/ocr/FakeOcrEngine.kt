// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap
import kotlinx.coroutines.delay

/**
 * Stand-in for the real engine until it is connected: returns ready-made blocks.
 * Without [fixedBlocks] four blocks are laid out over any picture by fractions of its size.
 */
class FakeOcrEngine(
    private val fixedBlocks: List<OcrBlock>? = null,
    private val delayMs: Long = 120,
) : OcrEngine {
    var closed = false
        private set

    override suspend fun recognize(bitmap: Bitmap): List<OcrBlock> {
        delay(delayMs)
        return fixedBlocks ?: demoBlocks(bitmap.width, bitmap.height)
    }

    override fun close() {
        closed = true
    }

    companion object {
        private val DEMO = listOf(
            "Заказ № 48213" to floatArrayOf(0.08f, 0.11f, 0.54f, 0.23f),
            "ул. Лесная, 14, кв. 52" to floatArrayOf(0.08f, 0.33f, 0.70f, 0.45f),
            "+7 912 345-67-89" to floatArrayOf(0.08f, 0.55f, 0.56f, 0.67f),
            "ivan.petrov@example.com" to floatArrayOf(0.08f, 0.77f, 0.76f, 0.89f),
        )

        /** The demo blocks for a picture of [width] by [height] pixels. */
        fun demoBlocks(width: Int, height: Int): List<OcrBlock> = DEMO.map { (text, f) ->
            OcrBlock(text, (f[0] * width).toInt(), (f[1] * height).toInt(), (f[2] * width).toInt(), (f[3] * height).toInt())
        }
    }
}
