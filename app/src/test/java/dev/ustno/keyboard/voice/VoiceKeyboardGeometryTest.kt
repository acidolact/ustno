// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VoiceKeyboardGeometryTest {
    private fun at(width: Int, height: Int = 142, density: Float = 1f) =
        VoiceKeyboardGeometry.of(width, height, density)

    private fun VoiceKeyboardGeometry.upper() = listOf(status, deleteForward, delete, voice)

    private fun VoiceKeyboardGeometry.lower() = listOf(letters, space, enter)

    private fun VoiceKeyboardGeometry.keys() = listOf(deleteForward, delete, voice, letters, space, enter)

    @Test
    fun theNormalArrangement() {
        val places = at(360)
        assertEquals(Box(8, 0, 122, 82), places.status)
        assertEquals(Box(128, 15, 192, 67), places.deleteForward)
        assertEquals(Box(198, 15, 262, 67), places.delete)
        assertEquals(Box(274, 0, 358, 82), places.voice)
        assertEquals(Box(8, 86, 56, 138), places.letters)
        assertEquals(Box(66, 86, 270, 138), places.space)
        assertEquals(Box(280, 86, 352, 138), places.enter)
    }

    @Test
    fun aWideScreenKeepsTheBlockAtTheRightEdge() {
        val wide = at(800)
        assertEquals(380 + 8, wide.letters.left)
        assertEquals(380 + 8, wide.status.left)
        assertEquals(798, wide.voice.right)
        assertEquals(792, wide.enter.right)
        assertEquals(64, wide.delete.width)
    }

    @Test
    fun theStatusTextShrinksFirstThenTheDeleteKeys() {
        at(318).let {
            assertEquals(72, it.status.width)
            assertEquals(64, it.delete.width)
        }
        at(300).let {
            assertEquals(72, it.status.width)
            assertEquals(55, it.delete.width)
            assertEquals(84, it.voice.width)
        }
        at(270).let {
            assertEquals(56, it.status.width)
            assertEquals(48, it.delete.width)
        }
        assertEquals(48, at(VoiceKeyboardGeometry.MIN_STATUS_WIDTH_DP).status.width)
        assertEquals(0, at(VoiceKeyboardGeometry.MIN_STATUS_WIDTH_DP - 1).status.width)
    }

    @Test
    fun theVoiceButtonShrinksLast() {
        assertEquals(84, at(194).voice.width)
        at(170).let {
            assertEquals(60, it.voice.width)
            assertEquals(48, it.delete.width)
            assertEquals(60, it.enter.width)
        }
        at(VoiceKeyboardGeometry.MIN_FULL_DP).let {
            assertEquals(48, it.voice.width)
            assertEquals(48, it.enter.width)
        }
    }

    @Test
    fun nothingOverlapsOrLeavesTheViewAtAnyWidth() {
        for (density in listOf(1f, 2.625f, 3f)) for (dp in 60..900) {
            val width = (dp * density).toInt()
            val places = at(width, (142 * density).toInt(), density)
            for (row in listOf(places.upper(), places.lower())) {
                row.forEach { assertTrue("$dp $density $it", it.left >= 0 && it.right <= width && it.width >= 0) }
                row.zipWithNext().forEach { (a, b) -> assertTrue("$dp $density $a $b", a.right <= b.left) }
            }
            places.keys().forEach { assertTrue("$dp $density $it", it.width > 0) }
        }
    }

    @Test
    fun keysAreAtLeast48WideWhereThereIsRoom() {
        for (density in listOf(1f, 2.625f, 3f)) for (dp in VoiceKeyboardGeometry.MIN_FULL_DP..900) {
            val places = at((dp * density).toInt(), (142 * density).toInt(), density)
            // a pixel may get lost in rounding
            val smallest = (48 * density).toInt() - 1
            places.keys().forEach { assertTrue("$dp $density $it", it.width >= smallest) }
        }
    }

    @Test
    fun theEnterKeySitsBelowTheMiddleOfTheVoiceButton() {
        for (density in listOf(1f, 2.625f)) for (dp in 60..900) {
            val places = at((dp * density).toInt(), (142 * density).toInt(), density)
            val voice = places.voice.left + places.voice.right
            val enter = places.enter.left + places.enter.right
            assertTrue("$dp $density", abs(voice - enter) <= 2) // twice the middles
        }
    }

    @Test
    fun aHigherViewKeepsTheContentInTheMiddle() {
        val places = at(360, height = 160)
        assertEquals(9, places.voice.top)
        assertEquals(147, places.enter.bottom)
    }

    @Test
    fun aLowerViewShrinksTheRows() {
        val places = at(360, height = 71)
        assertEquals(41, places.voice.bottom)
        assertEquals(69, places.enter.bottom)
    }
}
