// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanGeometryTest {
    private val delta = 0.001f

    @Test
    fun sameAspectScalesWithoutShift() {
        val fill = ScanGeometry.fillCenter(400, 300, 800, 600)
        assertEquals(2f, fill.scale, delta)
        assertEquals(0f, fill.dx, delta)
        assertEquals(0f, fill.dy, delta)
    }

    @Test
    fun wideViewCropsTopAndBottom() {
        // the picture 400x300 fills a view 800x400: scale 2, the picture is 600 high, 100 cut on each side
        val fill = ScanGeometry.fillCenter(400, 300, 800, 400)
        assertEquals(2f, fill.scale, delta)
        assertEquals(0f, fill.dx, delta)
        assertEquals(-100f, fill.dy, delta)
    }

    @Test
    fun tallViewCropsLeftAndRight() {
        val fill = ScanGeometry.fillCenter(400, 300, 300, 300)
        assertEquals(1f, fill.scale, delta)
        assertEquals(-50f, fill.dx, delta)
        assertEquals(0f, fill.dy, delta)
    }

    @Test
    fun emptySizesGiveIdentity() {
        assertEquals(ScanGeometry.Fill(1f, 0f, 0f), ScanGeometry.fillCenter(0, 300, 800, 400))
        assertEquals(ScanGeometry.Fill(1f, 0f, 0f), ScanGeometry.fillCenter(400, 300, 0, 0))
    }

    @Test
    fun blockIsMappedWithScaleAndShift() {
        val fill = ScanGeometry.Fill(2f, 0f, -100f)
        val box = ScanGeometry.map(OcrBlock("x", 10, 60, 110, 90), fill)
        assertEquals(FloatBox(20f, 20f, 220f, 80f), box)
    }

    @Test
    fun hitFindsTheBoxUnderTheFinger() {
        val boxes = listOf(FloatBox(0f, 0f, 100f, 50f), FloatBox(0f, 100f, 100f, 150f))
        assertEquals(0, ScanGeometry.hit(boxes, 50f, 25f, 0f))
        assertEquals(1, ScanGeometry.hit(boxes, 50f, 125f, 0f))
        assertEquals(-1, ScanGeometry.hit(boxes, 50f, 75f, 0f))
    }

    @Test
    fun hitHasSomeSlopAroundTheBox() {
        val boxes = listOf(FloatBox(10f, 10f, 20f, 20f))
        assertEquals(-1, ScanGeometry.hit(boxes, 5f, 15f, 0f))
        assertEquals(0, ScanGeometry.hit(boxes, 5f, 15f, 6f))
    }

    @Test
    fun hitPrefersTheSmallerOfTwoNestedBoxes() {
        val boxes = listOf(FloatBox(0f, 0f, 200f, 200f), FloatBox(50f, 50f, 100f, 100f))
        assertEquals(1, ScanGeometry.hit(boxes, 70f, 70f, 0f))
        assertEquals(0, ScanGeometry.hit(boxes, 10f, 10f, 0f))
    }
}
