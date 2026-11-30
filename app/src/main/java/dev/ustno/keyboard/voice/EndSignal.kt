// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/**
 * The double vibration after a recording: [buzz] now and once more after [GAP_MS]. Only to be started when
 * the microphone no longer records, or the vibration would be heard in the phrase.
 */
class EndSignal(private val schedule: Schedule, private val buzz: () -> Unit) {
    private var cancelSecond: (() -> Unit)? = null

    fun start() {
        cancel()
        // planned first, so that the action itself can cancel the rest
        cancelSecond = schedule(GAP_MS) {
            cancelSecond = null
            buzz()
        }
        buzz()
    }

    /** Drops the second vibration, if it is still to come. Safe to call at any time. */
    fun cancel() {
        cancelSecond?.invoke()
        cancelSecond = null
    }

    companion object {
        /** From one vibration to the next: about 100 ms of pause between two short ones. */
        const val GAP_MS = 130L
    }
}
