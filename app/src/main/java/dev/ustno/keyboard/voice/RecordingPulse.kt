// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/**
 * Calls [pulse] regularly while a recording runs. The first call comes one interval after the start, the
 * press of the button has its own feedback.
 */
class RecordingPulse(private val schedule: Schedule, private val pulse: () -> Unit) {
    private var cancel: (() -> Unit)? = null

    /** May be told the same again and again, the rhythm is kept then. */
    fun update(recording: Boolean) {
        if (!recording) {
            cancel?.invoke()
            cancel = null
        } else if (cancel == null) {
            plan()
        }
    }

    private fun plan() {
        cancel = schedule(INTERVAL_MS) {
            plan()
            pulse()
        }
    }

    companion object {
        const val INTERVAL_MS = 1000L
    }
}
