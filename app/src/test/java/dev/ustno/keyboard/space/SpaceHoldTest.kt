// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceHoldTest {
    private val hold = SpaceHold(stepPx = 10)

    private fun down(horizontalMoves: Boolean = false, verticalMoves: Boolean = false) =
        hold.down(100, 100, horizontalMoves, verticalMoves)

    @Test
    fun nothingHappensWithoutAPress() {
        assertEquals(SpaceHold.Phase.IDLE, hold.move(200, 100))
        assertFalse(hold.hold())
        assertEquals(0, hold.cursorSteps())
        assertFalse(hold.end())
    }

    @Test
    fun aFingerWhichRollsALittleIsStill() {
        down()
        assertEquals(SpaceHold.Phase.PENDING, hold.move(119, 81))
        assertTrue(hold.hold())
        assertEquals(SpaceHold.Phase.CURSOR, hold.phase)
    }

    @Test
    fun movingAwayEarlyIsASwipeAndNeverTheCursorMode() {
        listOf(120 to 100, 80 to 100, 100 to 120, 100 to 80).forEach { (x, y) ->
            down()
            assertEquals(SpaceHold.Phase.SWIPE, hold.move(x, y))
            assertFalse(hold.hold())
            // coming back does not make it a hold again
            assertEquals(SpaceHold.Phase.SWIPE, hold.move(100, 100))
            assertFalse(hold.end())
        }
    }

    @Test
    fun aSwipeWhichMovesTheCursorStartsAfterOneStep() {
        down(horizontalMoves = true)
        assertEquals(SpaceHold.Phase.SWIPE, hold.move(110, 100))
        down(horizontalMoves = true)
        assertEquals(SpaceHold.Phase.PENDING, hold.move(100, 110))
        down(verticalMoves = true)
        assertEquals(SpaceHold.Phase.SWIPE, hold.move(100, 110))
    }

    @Test
    fun theCursorFollowsTheFingerFromWhereItWasWhenTheModeBegan() {
        down()
        hold.move(115, 100)
        assertTrue(hold.hold())
        assertEquals(0, hold.cursorSteps())
        hold.move(124, 100)
        assertEquals(0, hold.cursorSteps())
        hold.move(147, 100)
        assertEquals(3, hold.cursorSteps())
        hold.consume(3)
        assertEquals(0, hold.cursorSteps())
        hold.move(125, 40) // up and down does not matter
        assertEquals(-2, hold.cursorSteps())
        assertEquals(SpaceHold.Phase.CURSOR, hold.phase)
    }

    @Test
    fun stepsWhichWereNotTakenStay() {
        down()
        hold.hold()
        hold.move(130, 100)
        assertEquals(3, hold.cursorSteps())
        assertEquals(3, hold.cursorSteps())
    }

    @Test
    fun theEndTellsWhetherTheCursorModeWasOn() {
        down()
        hold.hold()
        assertTrue(hold.end())
        assertEquals(SpaceHold.Phase.IDLE, hold.phase)
        assertFalse(hold.end())
        down()
        assertFalse(hold.end())
    }

    @Test
    fun onlyALongSidewaysSwipeCountsAsSuch() {
        down()
        assertFalse(hold.isLongSidewaysSwipe(60, 0, 5)) // not moved yet
        hold.move(160, 100)
        assertTrue(hold.isLongSidewaysSwipe(60, 10, 5))
        assertTrue(hold.isLongSidewaysSwipe(-50, 0, 5))
        assertFalse(hold.isLongSidewaysSwipe(49, 0, 5))
        assertFalse(hold.isLongSidewaysSwipe(60, 70, 5))
    }
}
