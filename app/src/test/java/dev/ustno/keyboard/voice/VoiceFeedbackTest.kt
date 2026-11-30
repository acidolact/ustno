// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceFeedbackTest {
    private val timers = FakeTimers()
    private var pulses = 0
    private val pulse = RecordingPulse(timers.schedule) { pulses++ }

    @Test
    fun thePulseComesOncePerIntervalWhileRecording() {
        pulse.update(true)
        assertEquals(0, pulses) // the press has its own feedback
        assertEquals(listOf(RecordingPulse.INTERVAL_MS), timers.delays())
        timers.runNext()
        timers.runNext()
        assertEquals(2, pulses)
        assertEquals(1, timers.pending.size)
    }

    @Test
    fun repeatedUpdatesKeepOneRhythm() {
        pulse.update(true)
        val first = timers.pending.single()
        pulse.update(true)
        assertEquals(listOf(first), timers.pending)
    }

    @Test
    fun theEndOfTheRecordingStopsThePulse() {
        pulse.update(true)
        timers.runNext()
        pulse.update(false)
        pulse.update(false)
        assertTrue(timers.pending.isEmpty())
        assertEquals(1, pulses)
    }

    @Test
    fun theNextRecordingPulsesAgain() {
        pulse.update(true)
        pulse.update(false)
        pulse.update(true)
        timers.runNext()
        assertEquals(1, pulses)
    }

    @Test
    fun theGlowPulsesOnlyWhileARecordingIsSeen() {
        assertEquals(GlowMode.PULSING, GlowMode.of(recording = true, onScreen = true, animationsEnabled = true))
        assertEquals(GlowMode.OFF, GlowMode.of(recording = false, onScreen = true, animationsEnabled = true))
        assertEquals(GlowMode.OFF, GlowMode.of(recording = true, onScreen = false, animationsEnabled = true))
    }

    @Test
    fun theGlowIsEvenWithoutSystemAnimations() {
        assertEquals(GlowMode.STEADY, GlowMode.of(recording = true, onScreen = true, animationsEnabled = false))
        assertEquals(GlowMode.OFF, GlowMode.of(recording = false, onScreen = true, animationsEnabled = false))
    }
}
