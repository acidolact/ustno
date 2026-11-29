// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtteranceTest {
    private fun utterance(maxSamples: Int = 100) = Utterance(maxSamples, minSamples = 4)

    private fun frame(value: Float = 0.5f) = floatArrayOf(value, value)

    @Test
    fun lengthLimitIsReportedOnce() {
        val phrase = utterance(maxSamples = 5)
        assertFalse(phrase.add(frame()))
        assertFalse(phrase.add(frame()))
        assertTrue(phrase.add(frame()))
        assertFalse(phrase.add(frame()))
        assertEquals(5, phrase.take()?.size)
    }

    @Test
    fun takeHandsOutTheAudioInOrder() {
        val phrase = utterance()
        phrase.add(frame(0.1f))
        phrase.add(frame(0.2f))
        assertArrayEquals(floatArrayOf(0.1f, 0.1f, 0.2f, 0.2f), phrase.take(), 0f)
    }

    @Test
    fun tooShortAudioIsNotWorthRecognizing() {
        val phrase = utterance()
        phrase.add(frame())
        assertNull(phrase.take())
    }

    @Test
    fun takenAudioIsForgotten() {
        val phrase = utterance()
        repeat(3) { phrase.add(frame()) }
        phrase.take()
        assertNull(phrase.take())
    }

    @Test
    fun clearedAudioIsGoneAndNothingIsAddedLater() {
        val phrase = utterance()
        repeat(3) { phrase.add(frame()) }
        phrase.clear()
        repeat(3) { assertFalse(phrase.add(frame())) }
        assertNull(phrase.take())
    }
}
