// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog

/**
 * Calls [pulse] regularly while a recording runs. The first call comes one interval after the start, the
 * press of the button has its own feedback. The last one comes before the length limit is reached, so that
 * it does not run into the vibration which ends the recording there.
 */
class RecordingPulse(private val schedule: Schedule, private val pulse: () -> Unit) {
    private var recording = false
    private var cancel: (() -> Unit)? = null

    /** May be told the same again and again, the rhythm is kept then. */
    fun update(recording: Boolean) {
        if (recording == this.recording) return
        this.recording = recording
        if (recording) {
            plan(1)
        } else {
            cancel?.invoke()
            cancel = null
        }
    }

    private fun plan(number: Int) {
        cancel = schedule(INTERVAL_MS) {
            if (number < MAX_PULSES) plan(number + 1) else cancel = null
            pulse()
        }
    }

    companion object {
        const val INTERVAL_MS = 1000L

        /** One interval short of the longest recording. */
        const val MAX_PULSES = ModelCatalog.MAX_SECONDS - 1
    }
}
