// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceFeedbackTest {
    private val timers = FakeTimers()
    private var pulses = 0
    private val pulse = RecordingPulse(timers.schedule) { pulses++ }
    private var buzzes = 0
    private val end = EndSignal(timers.schedule) { buzzes++ }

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
    fun thePulseEndsBeforeTheLengthLimit() {
        pulse.update(true)
        repeat(RecordingPulse.MAX_PULSES) { timers.runNext() }
        assertTrue(timers.pending.isEmpty())
        assertTrue(RecordingPulse.MAX_PULSES * RecordingPulse.INTERVAL_MS < ModelCatalog.MAX_SECONDS * 1000L)
        pulse.update(true) // still the same recording
        assertTrue(timers.pending.isEmpty())
        assertEquals(RecordingPulse.MAX_PULSES, pulses)
    }

    @Test
    fun theEndIsADoubleVibration() {
        end.start()
        assertEquals(1, buzzes)
        assertEquals(listOf(EndSignal.GAP_MS), timers.delays())
        timers.runNext()
        assertEquals(2, buzzes)
        assertTrue(timers.pending.isEmpty())
    }

    @Test
    fun theSecondVibrationCanBeDropped() {
        end.start()
        end.cancel()
        end.cancel()
        assertTrue(timers.pending.isEmpty())
        assertEquals(1, buzzes)
    }

    @Test
    fun aNewSignalReplacesTheRestOfTheLast() {
        end.start()
        end.start()
        assertEquals(1, timers.pending.size)
        timers.runNext()
        assertEquals(3, buzzes)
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
