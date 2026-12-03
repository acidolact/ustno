// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextDetectionTest {
    private val width = 200
    private val height = 100

    private fun map(vararg rects: Triple<IntRange, IntRange, Float>): FloatArray {
        val out = FloatArray(width * height)
        for ((xs, ys, value) in rects) for (y in ys) for (x in xs) out[y * width + x] = value
        return out
    }

    @Test
    fun separateRegionsGiveSeparateGrownBoxes() {
        val boxes = TextDetection.boxes(
            map(Triple(20..119, 20..29, 0.9f), Triple(20..79, 60..69, 0.8f)),
            width, height,
        )
        assertEquals(2, boxes.size)
        val first = boxes.single { it.top < 40 }
        // 100 x 10 region: the offset is 100 * 10 * 1.5 / 220 = 6
        assertEquals(PixelBox(14, 14, 126, 36), first)
        assertTrue(boxes.single { it.top > 40 }.width > 60)
    }

    @Test
    fun weakAndTinyRegionsAreDropped() {
        val boxes = TextDetection.boxes(
            map(Triple(10..80, 10..20, 0.45f), Triple(100..101, 50..80, 0.95f)),
            width, height,
        )
        assertTrue(boxes.isEmpty())
    }

    @Test
    fun boxesStayInsideTheMap() {
        val boxes = TextDetection.boxes(map(Triple(0..199, 0..9, 0.9f)), width, height)
        assertEquals(1, boxes.size)
        assertEquals(0, boxes[0].left)
        assertEquals(0, boxes[0].top)
        assertEquals(width, boxes[0].right)
    }

    @Test
    fun emptyMapHasNoBoxes() {
        assertTrue(TextDetection.boxes(FloatArray(width * height), width, height).isEmpty())
    }
}
