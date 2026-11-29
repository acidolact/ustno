// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog
import kotlin.math.abs

/** What tells the text field a dictation was started in from other fields. */
data class FieldId(val packageName: String?, val fieldId: Int, val inputType: Int, val imeOptions: Int)

/** Why the panel is waiting instead of listening. */
enum class Notice { LOCKED, NEED_MIC, NEED_MODEL, NOTHING_HEARD, MIC_ERROR, RECOGNITION_ERROR }

sealed interface DictationState {
    data object Closed : DictationState
    data object Preparing : DictationState
    data object Listening : DictationState
    data object Recognizing : DictationState

    /** The panel is open, nothing is recorded. */
    data class Waiting(val notice: Notice?) : DictationState
}

/** Everything [Dictation] needs from Android. All callbacks arrive on the main thread unless noted. */
interface DictationEnvironment {
    /** The field being edited, null if there is none or dictation is not allowed in it. */
    fun currentField(): FieldId?

    /** A reason not to start that is known without waiting. */
    fun blocker(): Notice?

    fun requestMicPermission()

    /** Gets recording and recognition ready off the main thread. */
    fun prepare(onResult: (modelReady: Boolean) -> Unit)

    /**
     * Starts recording and returns the function that stops it. Both callbacks arrive on the recording thread.
     */
    fun record(onFrame: (frame: FloatArray, speech: Boolean?) -> Unit, onError: () -> Unit): () -> Unit

    /** [isWanted] is asked on the recognition thread before the work starts. The result is null on failure. */
    fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit)

    fun insert(text: String)

    /** Runs [action] on the main thread. */
    fun post(action: () -> Unit)

    /** Runs [action] on the main thread after [delayMs] and returns the function that cancels it. */
    fun schedule(delayMs: Long, action: () -> Unit): () -> Unit

    fun show(state: DictationState)

    fun showLevel(level: Float)

    fun hide(backToLetters: Boolean)
}

/**
 * The course of a dictation. Methods are called on the main thread.
 *
 * Every start and every cancellation begins a new generation; whatever arrives late for an older one
 * is ignored, so audio and text never outlive the dictation they belong to.
 */
class Dictation(private val env: DictationEnvironment) {
    var state: DictationState = DictationState.Closed
        private set

    @Volatile
    private var generation = 0
    private var field: FieldId? = null
    private var utterance: Utterance? = null
    private var stopRecording: (() -> Unit)? = null
    private var cancelTimeout: (() -> Unit)? = null

    /** Opens the panel and starts listening. Does nothing in a field without voice input. */
    fun open() {
        if (state != DictationState.Closed) return
        field = env.currentField() ?: return
        start()
    }

    fun micPressed() {
        when (state) {
            DictationState.Listening -> finish(byUser = true)
            is DictationState.Waiting -> start()
            else -> Unit
        }
    }

    /** Drops what is being recorded or recognized, the panel stays. */
    fun discard() {
        if (state == DictationState.Closed) return
        abandon()
        show(DictationState.Waiting(null))
    }

    /** Drops everything and closes the panel. Safe to call at any time. */
    fun close(backToLetters: Boolean) {
        if (state == DictationState.Closed) return
        abandon()
        field = null
        // set before hide(), which may lead back here
        state = DictationState.Closed
        env.hide(backToLetters)
    }

    private fun start() {
        if (env.currentField() != field) return close(false)
        val blocker = env.blocker()
        if (blocker != null) {
            show(DictationState.Waiting(blocker))
            if (blocker == Notice.NEED_MIC) env.requestMicPermission()
            return
        }
        val id = ++generation
        show(DictationState.Preparing)
        env.prepare { modelReady ->
            if (id != generation) return@prepare
            when {
                env.currentField() != field -> close(false)
                !modelReady -> show(DictationState.Waiting(Notice.NEED_MODEL))
                else -> listen(id)
            }
        }
    }

    private fun listen(id: Int) {
        val phrase = Utterance()
        utterance = phrase
        show(DictationState.Listening)
        var level = 0f // recording thread only
        stopRecording = env.record(
            onFrame = frame@{ frame, speech ->
                if (id != generation) return@frame
                val over = phrase.add(frame, speech)
                var peak = 0f
                for (sample in frame) peak = maxOf(peak, abs(sample))
                level = level * 0.7f + peak * 0.3f
                val shown = level
                env.post { if (id == generation && state == DictationState.Listening) env.showLevel(shown) }
                if (over) env.post { if (id == generation) finish(byUser = false) }
            },
            onError = {
                env.post { if (id == generation) fail(Notice.MIC_ERROR) }
            },
        )
        // the length limit counts samples; this ends a recording which delivers none
        cancelTimeout = env.schedule(TIMEOUT_MS) { if (id == generation) finish(byUser = false) }
    }

    private fun finish(byUser: Boolean) {
        if (state != DictationState.Listening) return
        stop()
        val samples = utterance?.take(byUser)
        utterance = null
        if (samples == null) {
            show(DictationState.Waiting(Notice.NOTHING_HEARD))
            return
        }
        val id = generation
        show(DictationState.Recognizing)
        env.recognize(samples, { id == generation }) { text ->
            if (id != generation) return@recognize
            when {
                env.currentField() != field -> close(false)
                text == null -> show(DictationState.Waiting(Notice.RECOGNITION_ERROR))
                text.isBlank() -> show(DictationState.Waiting(Notice.NOTHING_HEARD))
                else -> {
                    close(true)
                    env.insert(text)
                }
            }
        }
    }

    private fun fail(notice: Notice) {
        if (state != DictationState.Listening) return
        abandon()
        show(DictationState.Waiting(notice))
    }

    private fun abandon() {
        generation++
        stop()
        utterance?.clear()
        utterance = null
    }

    private fun stop() {
        cancelTimeout?.invoke()
        cancelTimeout = null
        stopRecording?.invoke()
        stopRecording = null
    }

    private fun show(newState: DictationState) {
        state = newState
        env.show(newState)
    }

    companion object {
        const val TIMEOUT_MS = (ModelCatalog.MAX_SECONDS + 2) * 1000L
    }
}
