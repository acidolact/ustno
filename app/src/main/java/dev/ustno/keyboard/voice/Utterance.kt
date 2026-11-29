// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog

/**
 * The audio of one phrase, kept in memory only, and the decision when the phrase is over.
 * Filled on the recording thread, taken or cleared on the main thread.
 */
class Utterance(
    maxSamples: Int = ModelCatalog.SAMPLE_RATE * ModelCatalog.MAX_SECONDS,
    private val pauseSamples: Int = ModelCatalog.SAMPLE_RATE / 1000 * PAUSE_MS,
    private val minSamples: Int = ModelCatalog.SAMPLE_RATE / 5,
) {
    private val buffer = FloatArray(maxSamples)
    private var size = 0
    private var hasDetector = false
    private var heardSpeech = false
    private var silence = 0
    private var ended = false

    /**
     * Appends [frame]. [speech] is what the voice detector says, null if there is no detector.
     * Returns true once, when the phrase is over: a pause after speech, or no room left.
     */
    @Synchronized
    fun add(frame: FloatArray, speech: Boolean?): Boolean {
        if (ended) return false
        val count = minOf(frame.size, buffer.size - size)
        frame.copyInto(buffer, size, 0, count)
        size += count
        if (speech != null) {
            hasDetector = true
            if (speech) {
                heardSpeech = true
                silence = 0
            } else if (heardSpeech) {
                silence += frame.size
            }
        }
        ended = size >= buffer.size || (heardSpeech && silence >= pauseSamples)
        return ended
    }

    /**
     * Hands out the recorded audio and forgets it. Null if there is nothing worth recognizing:
     * too short, or the phrase was not finished [byUser] and the detector never heard speech.
     */
    @Synchronized
    fun take(byUser: Boolean): FloatArray? {
        val worthless = size < minSamples || (!byUser && hasDetector && !heardSpeech)
        val samples = if (worthless) null else buffer.copyOf(size)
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

    private companion object {
        const val PAUSE_MS = 1100
    }
}
