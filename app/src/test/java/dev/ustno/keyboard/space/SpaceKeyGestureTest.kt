// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import dev.ustno.keyboard.voice.FakeTimers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceKeyGestureTest {
    private val timers = FakeTimers()
    private val calls = mutableListOf<String>()

    /** The default settings. */
    private var settings = SpaceKeySettings(
        holdMovesCursor = true,
        holdPicksInputMethod = false,
        horizontalMovesCursor = false,
        horizontalSwitchesLanguage = true,
        verticalMovesCursor = false,
        swipes = true,
        longPressMs = 300,
    )
    private var languages = 2
    private var inputMethodList = true

    private val gesture = SpaceKeyGesture(10, timers.schedule, object : SpaceKeyActions {
        override fun settings() = settings

        override fun tap() {
            calls.add("tap")
        }

        override fun cursorMode(active: Boolean) {
            calls.add(if (active) "cursor on" else "cursor off")
        }

        override fun moveCursor(steps: Int): Boolean {
            calls.add("move $steps")
            return true
        }

        // as HeliBoard does: nothing below the swipe distance or with a single language
        override fun slideLanguage(steps: Int): Boolean {
            if (kotlin.math.abs(steps) < 5 || languages < 2) return false
            calls.add(if (steps > 0) "next language" else "previous language")
            return true
        }

        override fun endSwipe() {
            calls.add("swipe over")
        }

        override fun pickInputMethod(): Boolean {
            calls.add("pick")
            return inputMethodList
        }
    })

    @Test
    fun aTapTypesASpace() {
        gesture.press(100, 20)
        gesture.move(112, 25)
        gesture.release()
        assertEquals(listOf("tap"), calls)
        assertTrue(timers.pending.isEmpty())
    }

    @Test
    fun aHoldWaitsForTheLongPressTime() {
        gesture.press(100, 20)
        assertEquals(listOf(300L), timers.delays())
    }

    @Test
    fun lettingGoOfAHoldWithoutMovingTypesNothing() {
        gesture.press(100, 20)
        timers.runNext()
        gesture.release()
        assertEquals(listOf("cursor on", "cursor off"), calls)
    }

    @Test
    fun holdingAndMovingMovesTheCursor() {
        gesture.press(100, 20)
        timers.runNext()
        gesture.move(132, 20)
        gesture.move(135, 80)
        gesture.move(108, 80)
        gesture.release()
        assertEquals(listOf("cursor on", "move 3", "move -2", "cursor off"), calls)
    }

    @Test
    fun aQuickSwipeSwitchesTheLanguage() {
        gesture.press(100, 20)
        gesture.move(125, 20)
        assertTrue(timers.pending.isEmpty()) // no cursor mode any more
        gesture.move(155, 20)
        gesture.release()
        assertEquals(listOf("next language", "swipe over"), calls)
    }

    @Test
    fun aLongSwipeGoesOnToFurtherLanguages() {
        gesture.press(200, 20)
        gesture.move(150, 20)
        gesture.move(120, 20)
        gesture.move(100, 20)
        gesture.release()
        assertEquals(listOf("previous language", "previous language", "swipe over"), calls)
    }

    @Test
    fun nothingHappensWithASingleLanguageOrAShortSwipe() {
        languages = 1
        gesture.press(100, 20)
        gesture.move(190, 20)
        gesture.release()
        languages = 2
        gesture.press(100, 20)
        gesture.move(135, 20)
        gesture.release()
        assertEquals(listOf("swipe over", "swipe over"), calls)
    }

    @Test
    fun aSwipeUpOrDownDoesNothingHere() {
        gesture.press(100, 20)
        gesture.move(105, 50)
        gesture.move(190, 50)
        gesture.release()
        assertEquals(listOf("swipe over"), calls)
    }

    @Test
    fun aSwipeSetToMoveTheCursorDoesSoAtOnce() {
        settings = settings.copy(horizontalMovesCursor = true, horizontalSwitchesLanguage = false)
        gesture.press(100, 20)
        gesture.move(111, 20)
        gesture.move(121, 20)
        gesture.release()
        assertEquals(listOf("move 1", "move 1", "swipe over"), calls)
    }

    @Test
    fun cancellingTypesNothing() {
        gesture.press(100, 20)
        gesture.cancel()
        gesture.release()
        assertTrue(calls.isEmpty())
        assertTrue(timers.pending.isEmpty())
        gesture.press(100, 20)
        timers.runNext()
        gesture.cancel()
        gesture.cancel()
        assertEquals(listOf("cursor on", "cursor off"), calls)
    }

    @Test
    fun withTheCursorSettingOffALongPressOpensTheInputMethodList() {
        settings = settings.copy(holdMovesCursor = false, holdPicksInputMethod = true)
        gesture.press(100, 20)
        assertEquals(listOf(450L), timers.delays())
        timers.runNext()
        gesture.release()
        assertEquals(listOf("pick"), calls)
    }

    @Test
    fun withoutAListToPickFromTheSpaceIsStillTyped() {
        settings = settings.copy(holdMovesCursor = false, holdPicksInputMethod = true)
        inputMethodList = false
        gesture.press(100, 20)
        timers.runNext()
        gesture.release()
        assertEquals(listOf("pick", "tap"), calls)
    }

    @Test
    fun withoutAnyGestureEveryPressIsATap() {
        settings = settings.copy(holdMovesCursor = false, horizontalSwitchesLanguage = false, swipes = false)
        gesture.press(100, 20)
        assertTrue(timers.pending.isEmpty())
        gesture.move(190, 20)
        gesture.release()
        assertEquals(listOf("tap"), calls)
    }
}
