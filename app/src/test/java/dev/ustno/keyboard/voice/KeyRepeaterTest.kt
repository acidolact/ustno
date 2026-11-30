// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyRepeaterTest {
    private val timers = FakeTimers()
    private val keys = mutableListOf<Int>()
    private var onKey: () -> Unit = {}
    private val repeater = KeyRepeater(400, 50, timers.schedule) {
        keys.add(it)
        onKey()
    }

    @Test
    fun aPressActsAtOnceAndOnlyOnceWhenLetGo() {
        repeater.press()
        repeater.release()
        assertEquals(listOf(0), keys)
        assertTrue(timers.pending.isEmpty())
    }

    @Test
    fun aHeldKeyRepeatsAfterADelayAndThenFaster() {
        repeater.press()
        assertEquals(listOf(400L), timers.delays())
        timers.runNext()
        assertEquals(listOf(50L), timers.delays())
        timers.runNext()
        timers.runNext()
        assertEquals(listOf(0, 1, 2, 3), keys)
    }

    @Test
    fun lettingGoEndsTheRepeating() {
        repeater.press()
        timers.runNext()
        repeater.release()
        repeater.release()
        assertEquals(listOf(0, 1), keys)
        assertTrue(timers.pending.isEmpty())
    }

    @Test
    fun aSecondPressStartsOver() {
        repeater.press()
        timers.runNext()
        repeater.press()
        assertEquals(listOf(400L), timers.delays())
        assertEquals(listOf(0, 1, 0), keys)
    }

    @Test
    fun theActionItselfMayEndTheRepeating() {
        onKey = { repeater.release() }
        repeater.press()
        assertTrue(timers.pending.isEmpty())
        onKey = {}
        repeater.press()
        onKey = { repeater.release() }
        timers.runNext()
        assertTrue(timers.pending.isEmpty())
    }
}
