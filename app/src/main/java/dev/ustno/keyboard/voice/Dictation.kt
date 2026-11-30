// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog
import kotlin.math.abs

/** What tells the text field a dictation was started in from other fields. */
data class FieldId(val packageName: String?, val fieldId: Int, val inputType: Int, val imeOptions: Int)

/** A short message about the dictation, shown for a moment. */
enum class Notice {
    HOLD_TO_TALK, USE_BUTTON, LOCKED, NEED_MIC, NEED_MODEL, NOTHING_HEARD, MIC_ERROR, RECOGNITION_ERROR, LIMIT_REACHED
}

sealed interface DictationState {
    data object Idle : DictationState

    /** The button is held, audio is being recorded. */
    data object Recording : DictationState

    data class Recognizing(val limitReached: Boolean = false) : DictationState

    data class Message(val notice: Notice) : DictationState
}

/** Everything [Dictation] needs from Android. All callbacks arrive on the main thread unless noted. */
interface DictationEnvironment {
    /** The field being edited, null if there is none or dictation is not allowed in it. */
    fun currentField(): FieldId?

    /** A reason not to start that is known without waiting. */
    fun blocker(): Notice?

    fun requestMicPermission()

    /** Checks and loads the model off the main thread. */
    fun prepare(onResult: (modelReady: Boolean) -> Unit)

    /**
     * Starts recording and returns the function that stops it. Both callbacks arrive on the recording thread.
     */
    fun record(onFrame: (frame: FloatArray) -> Unit, onError: () -> Unit): () -> Unit

    /** [isWanted] is asked on the recognition thread before the work starts. The result is null on failure. */
    fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit)

    fun insert(text: String)

    /** Milliseconds from a clock which only goes forward. */
    fun now(): Long

    /** Runs [action] on the main thread. */
    fun post(action: () -> Unit)

    /** Runs [action] on the main thread after [delayMs] and returns the function that cancels it. */
    fun schedule(delayMs: Long, action: () -> Unit): () -> Unit

    fun show(state: DictationState)

    fun showLevel(level: Float)

    /** A recorded phrase goes to recognition. The microphone has stopped recording. */
    fun signalEnd()

    /** Drops what is left of [signalEnd]: nothing must disturb the next recording or outlive the keyboard. */
    fun cancelEndSignal()
}

/**
 * Push to talk: audio is recorded while the button is held and the text is inserted after it is let go.
 * Methods are called on the main thread.
 *
 * A new phrase may be started while earlier ones are still being recognized, they are inserted in order.
 * [close] begins a new generation; whatever arrives late for an older one is ignored, so audio and text
 * never outlive the text field they belong to.
 */
class Dictation(private val env: DictationEnvironment) {
    /** The audio of one press of the button. */
    private class Phrase(val field: FieldId, val startedAt: Long) {
        val audio = Utterance()

        /** The button was let go, only the tail is still being recorded. */
        var released = false
        var stopRecording: () -> Unit = {}
        var cancelTimeout: () -> Unit = {}
        var cancelTail: () -> Unit = {}
    }

    var state: DictationState = DictationState.Idle
        private set

    @Volatile
    private var generation = 0

    /** The phrase being recorded. */
    private var phrase: Phrase? = null
    private var recognizing = 0
    private var limitRecognizing = false
    private var modelMissing = false
    private var notice: Notice? = null
    private var cancelNotice: () -> Unit = {}

    /** The button went down: starts recording at once. */
    fun press() {
        phrase?.let {
            if (!it.released) return
            // pressed again while the tail of the last phrase was recorded: no signal, the next one records
            finish(it, limitReached = false, signal = false)
        }
        val field = env.currentField() ?: return
        val blocker = env.blocker()
        if (blocker != null) return refuse(blocker)
        clearNotice()
        env.cancelEndSignal()
        val started = Phrase(field, env.now())
        phrase = started
        record(started)
        // the model loads while the recording already runs, so the beginning of the phrase is not lost
        val id = generation
        env.prepare { ready -> if (id == generation) onModel(ready) }
        update()
    }

    /** The button was let go: recognizes and inserts what was said. */
    fun release() {
        val current = phrase?.takeUnless { it.released } ?: return
        if (env.now() - current.startedAt < MIN_HOLD_MS) {
            discard()
            showNotice(Notice.HOLD_TO_TALK)
            return
        }
        current.released = true
        // the end of the last word may still be on its way from the microphone
        current.cancelTail = env.schedule(TAIL_MS) { if (phrase === current) finish(current, limitReached = false) }
        update()
    }

    /** The touch was taken away from the button: throws the recording away. */
    fun cancelPress() {
        if (phrase?.released != false) return
        discard()
        update()
    }

    /** A voice key which cannot be held was tapped: asks for the permission or tells what to do. */
    fun tap() {
        if (phrase != null || env.currentField() == null) return
        val blocker = env.blocker()
        if (blocker != null) refuse(blocker) else showNotice(Notice.USE_BUTTON)
    }

    /** Stops recording and drops everything not inserted yet. Safe to call at any time. */
    fun close() {
        generation++
        env.cancelEndSignal()
        discard()
        recognizing = 0
        limitRecognizing = false
        modelMissing = false
        clearNotice()
        if (state != DictationState.Idle) update()
    }

    private fun record(current: Phrase) {
        var level = 0f // recording thread only
        current.stopRecording = env.record(
            onFrame = { frame ->
                if (current.audio.add(frame)) {
                    env.post { if (phrase === current) finish(current, limitReached = !current.released) }
                }
                var peak = 0f
                for (sample in frame) peak = maxOf(peak, abs(sample))
                level = level * 0.7f + peak * 0.3f
                val shown = level
                env.post { if (phrase === current && !current.released) env.showLevel(shown) }
            },
            onError = {
                env.post {
                    if (phrase === current) {
                        discard()
                        showNotice(Notice.MIC_ERROR)
                    }
                }
            },
        )
        // the length limit counts samples; this ends a recording which delivers none
        current.cancelTimeout = env.schedule(TIMEOUT_MS) {
            if (phrase === current) finish(current, limitReached = !current.released)
        }
    }

    private fun onModel(ready: Boolean) {
        modelMissing = !ready
        if (ready) return
        discard()
        showNotice(Notice.NEED_MODEL)
    }

    private fun finish(current: Phrase, limitReached: Boolean, signal: Boolean = true) {
        stop(current)
        phrase = null
        val samples = current.audio.take() ?: return showNotice(Notice.NOTHING_HEARD)
        if (signal) env.signalEnd()
        recognizing++
        if (limitReached) limitRecognizing = true
        val id = generation
        update()
        env.recognize(samples, { id == generation }) { text ->
            if (id != generation) return@recognize
            recognizing--
            if (limitReached) limitRecognizing = false
            deliver(current.field, text, limitReached)
        }
    }

    private fun deliver(field: FieldId, text: String?, limitReached: Boolean) {
        when {
            env.currentField() != field -> update() // the text belongs to another field, drop it
            text == null -> showNotice(if (modelMissing) Notice.NEED_MODEL else Notice.RECOGNITION_ERROR)
            text.isBlank() -> showNotice(Notice.NOTHING_HEARD)
            else -> {
                env.insert(text)
                if (limitReached) showNotice(Notice.LIMIT_REACHED) else update()
            }
        }
    }

    /** Stops the current recording and erases its audio. */
    private fun discard() {
        val current = phrase ?: return
        phrase = null
        stop(current)
        current.audio.clear()
    }

    private fun stop(current: Phrase) {
        current.cancelTimeout()
        current.cancelTail()
        current.stopRecording()
    }

    private fun refuse(blocker: Notice) {
        showNotice(blocker)
        if (blocker == Notice.NEED_MIC) env.requestMicPermission()
    }

    private fun showNotice(newNotice: Notice) {
        clearNotice()
        notice = newNotice
        cancelNotice = env.schedule(NOTICE_MS) {
            notice = null
            update()
        }
        update()
    }

    private fun clearNotice() {
        cancelNotice()
        cancelNotice = {}
        notice = null
    }

    private fun update() {
        val current = phrase
        val message = notice
        state = when {
            current != null && !current.released -> DictationState.Recording
            message != null -> DictationState.Message(message)
            current != null || recognizing > 0 -> DictationState.Recognizing(limitRecognizing)
            else -> DictationState.Idle
        }
        env.show(state)
    }

    companion object {
        /** A shorter press is taken for a tap: nothing gets inserted. */
        const val MIN_HOLD_MS = 300L

        /** How long recording goes on after the button is let go. */
        const val TAIL_MS = 200L

        /** How long a message stays. */
        const val NOTICE_MS = 3000L

        const val TIMEOUT_MS = (ModelCatalog.MAX_SECONDS + 2) * 1000L
    }
}
