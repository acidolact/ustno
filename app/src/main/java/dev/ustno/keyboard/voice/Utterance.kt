// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog

/**
 * The audio of one phrase, kept in memory only, up to the length limit.
 * Filled on the recording thread, taken or cleared on the main thread.
 */
class Utterance(
    maxSamples: Int = ModelCatalog.SAMPLE_RATE * ModelCatalog.MAX_SECONDS,
    private val minSamples: Int = ModelCatalog.SAMPLE_RATE / 5,
) {
    private val buffer = FloatArray(maxSamples)
    private var size = 0
    private var ended = false

    /** Appends [frame]. Returns true once, when there is no room left. */
    @Synchronized
    fun add(frame: FloatArray): Boolean {
        if (ended) return false
        val count = minOf(frame.size, buffer.size - size)
        frame.copyInto(buffer, size, 0, count)
        size += count
        ended = size >= buffer.size
        return ended
    }

    /** Hands out the recorded audio and forgets it. Null if it is too short to be worth recognizing. */
    @Synchronized
    fun take(): FloatArray? {
        val samples = if (size < minSamples) null else buffer.copyOf(size)
        clear()
        return samples
    }

    /** Throws the audio away. */
    @Synchronized
    fun clear() {
        buffer.fill(0f)
        size = 0
        ended = true
    }
}
