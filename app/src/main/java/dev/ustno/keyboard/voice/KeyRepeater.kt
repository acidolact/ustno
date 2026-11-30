// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/** Runs an action after a delay and returns the function that cancels it. */
typealias Schedule = (delayMs: Long, action: () -> Unit) -> (() -> Unit)

/**
 * A key which acts once when it is pressed and then again and again while it is held. [onKey] gets 0 for
 * the press and counts the repeats from 1.
 */
class KeyRepeater(
    private val startDelayMs: Long,
    private val intervalMs: Long,
    private val schedule: Schedule,
    private val onKey: (repeatCount: Int) -> Unit,
) {
    private var cancel: (() -> Unit)? = null

    fun press() {
        release()
        // planned first, so that the action itself can end the repeating
        plan(1, startDelayMs)
        onKey(0)
    }

    /** Safe to call at any time. */
    fun release() {
        cancel?.invoke()
        cancel = null
    }

    private fun plan(repeatCount: Int, delayMs: Long) {
        cancel = schedule(delayMs) {
            plan(repeatCount + 1, intervalMs)
            onKey(repeatCount)
        }
    }
}
