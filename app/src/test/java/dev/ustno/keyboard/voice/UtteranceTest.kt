// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtteranceTest {
    private fun utterance(maxSamples: Int = 100) = Utterance(maxSamples, pauseSamples = 6, minSamples = 4)

    private fun frame(value: Float = 0.5f) = floatArrayOf(value, value)

    @Test
    fun pauseAfterSpeechEndsThePhraseOnce() {
        val phrase = utterance()
        assertFalse(phrase.add(frame(), true))
        assertFalse(phrase.add(frame(), false))
        assertFalse(phrase.add(frame(), false))
        assertTrue(phrase.add(frame(), false))
        assertFalse(phrase.add(frame(), false))
        assertEquals(8, phrase.take(byUser = false)?.size)
    }

    @Test
    fun silenceBeforeSpeechDoesNotEndThePhrase() {
        val phrase = utterance()
        repeat(20) { assertFalse(phrase.add(frame(), false)) }
    }

    @Test
    fun speechStartsThePauseAnew() {
        val phrase = utterance()
        phrase.add(frame(), true)
        phrase.add(frame(), false)
        phrase.add(frame(), false)
        phrase.add(frame(), true)
        assertFalse(phrase.add(frame(), false))
        assertFalse(phrase.add(frame(), false))
        assertTrue(phrase.add(frame(), false))
    }

    @Test
    fun lengthLimitEndsThePhrase() {
        val phrase = utterance(maxSamples = 5)
        assertFalse(phrase.add(frame(), null))
        assertFalse(phrase.add(frame(), null))
        assertTrue(phrase.add(frame(), null))
        assertEquals(5, phrase.take(byUser = false)?.size)
    }

    @Test
    fun takeKeepsTheOrderAndForgetsTheAudio() {
        val phrase = utterance()
        phrase.add(frame(0.1f), true)
        phrase.add(frame(0.2f), true)
        assertArrayEquals(floatArrayOf(0.1f, 0.1f, 0.2f, 0.2f), phrase.take(byUser = true), 0f)
        assertNull(phrase.take(byUser = true))
        assertFalse(phrase.add(frame(), true))
    }

    @Test
    fun tooShortIsDropped() {
        val phrase = utterance()
        phrase.add(frame(), true)
        assertNull(phrase.take(byUser = true))
    }

    @Test
    fun noSpeechIsDroppedUnlessTheUserFinished() {
        val automatic = utterance()
        repeat(4) { automatic.add(frame(), false) }
        assertNull(automatic.take(byUser = false))

        val byUser = utterance()
        repeat(4) { byUser.add(frame(), false) }
        assertEquals(8, byUser.take(byUser = true)?.size)
    }

    @Test
    fun withoutDetectorEverythingIsKept() {
        val phrase = utterance()
        repeat(4) { phrase.add(frame(), null) }
        assertEquals(8, phrase.take(byUser = false)?.size)
    }

    @Test
    fun clearedPhraseTakesNothing() {
        val phrase = utterance()
        repeat(4) { phrase.add(frame(), true) }
        phrase.clear()
        assertNull(phrase.take(byUser = true))
    }
}
