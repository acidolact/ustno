// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrImageTest {
    @Test
    fun detectorSizeIsLimitedAndAlignedTo32() {
        assertEquals(960 to 544, OcrImage.detectorSize(1280, 720, 960))
        assertEquals(544 to 960, OcrImage.detectorSize(720, 1280, 960))
        // small images are not enlarged, only aligned
        assertEquals(320 to 192, OcrImage.detectorSize(320, 200, 960))
        assertEquals(32 to 32, OcrImage.detectorSize(5, 5, 960))
    }

    @Test
    fun recognizerWidthKeepsTheProportionWithinLimits() {
        assertEquals(480, OcrImage.recognizerWidth(500, 50))
        assertEquals(16, OcrImage.recognizerWidth(2, 100))
        assertEquals(2048, OcrImage.recognizerWidth(100_000, 50))
    }

    @Test
    fun detectorInputIsPlanarAndNormalized() {
        // one pixel: R=255, G=0, B=51
        val out = OcrImage.detectorInput(intArrayOf(0xFFFF0033.toInt(), 0xFFFF0033.toInt()), 2, 1)
        assertEquals(6, out.size)
        assertEquals((1f - 0.485f) / 0.229f, out[0], 1e-4f)
        assertEquals((0f - 0.456f) / 0.224f, out[2], 1e-4f)
        assertEquals((0.2f - 0.406f) / 0.225f, out[4], 1e-4f)
    }

    @Test
    fun recognizerInputSpansMinusOneToOne() {
        val out = OcrImage.recognizerInput(intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 2, 1)
        assertEquals(1f, out[0], 1e-4f)
        assertEquals(-1f, out[1], 1e-4f)
        assertEquals(1f, out[2], 1e-4f)
    }
}
