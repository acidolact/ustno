// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationTest {
    private class Recognition(val samples: FloatArray, val isWanted: () -> Boolean, val result: (String?) -> Unit)

    private class Recording(val frame: (FloatArray, Boolean?) -> Unit, val error: () -> Unit) {
        var stopped = false
    }

    private class FakeEnvironment : DictationEnvironment {
        var field: FieldId? = FieldId("app", 1, 1, 0)
        var blocked: Notice? = null
        var permissionRequests = 0
        val preparations = mutableListOf<(Boolean) -> Unit>()
        val recordings = mutableListOf<Recording>()
        val recognitions = mutableListOf<Recognition>()
        val posted = mutableListOf<() -> Unit>()
        var timeout: (() -> Unit)? = null
        val events = mutableListOf<String>()

        override fun currentField() = field
        override fun blocker() = blocked
        override fun requestMicPermission() {
            permissionRequests++
        }

        override fun prepare(onResult: (modelReady: Boolean) -> Unit) {
            preparations.add(onResult)
        }

        override fun record(onFrame: (FloatArray, Boolean?) -> Unit, onError: () -> Unit): () -> Unit {
            val recording = Recording(onFrame, onError)
            recordings.add(recording)
            return { recording.stopped = true }
        }

        override fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) {
            recognitions.add(Recognition(samples, isWanted, onResult))
        }

        override fun insert(text: String) {
            events.add("insert $text")
        }

        override fun post(action: () -> Unit) {
            posted.add(action)
        }

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            timeout = action
            return { timeout = null }
        }

        override fun show(state: DictationState) = Unit
        override fun showLevel(level: Float) = Unit

        override fun hide(backToLetters: Boolean) {
            events.add("hide $backToLetters")
        }

        fun runPosted() {
            while (posted.isNotEmpty()) posted.removeAt(0).invoke()
        }

        fun speak(frames: Int = 10, speech: Boolean = true) {
            val recording = recordings.last()
            repeat(frames) { recording.frame(FloatArray(512) { 0.1f }, speech) }
            runPosted()
        }
    }

    private val env = FakeEnvironment()
    private val dictation = Dictation(env)

    private fun listen() {
        dictation.open()
        env.preparations.last().invoke(true)
        assertEquals(DictationState.Listening, dictation.state)
    }

    private fun assertWaiting(notice: Notice?) = assertEquals(DictationState.Waiting(notice), dictation.state)

    @Test
    fun openPreparesAndThenListens() {
        dictation.open()
        assertEquals(DictationState.Preparing, dictation.state)
        assertTrue(env.recordings.isEmpty())
        env.preparations.single().invoke(true)
        assertEquals(DictationState.Listening, dictation.state)
        assertEquals(1, env.recordings.size)
    }

    @Test
    fun doesNotOpenInAFieldWithoutVoiceInput() {
        env.field = null
        dictation.open()
        assertEquals(DictationState.Closed, dictation.state)
        assertTrue(env.preparations.isEmpty())
    }

    @Test
    fun secondOpenIsIgnored() {
        listen()
        dictation.open()
        assertEquals(1, env.preparations.size)
        assertEquals(1, env.recordings.size)
    }

    @Test
    fun missingPermissionIsRequested() {
        env.blocked = Notice.NEED_MIC
        dictation.open()
        assertWaiting(Notice.NEED_MIC)
        assertEquals(1, env.permissionRequests)
        assertTrue(env.preparations.isEmpty())

        env.blocked = null
        dictation.micPressed()
        assertEquals(DictationState.Preparing, dictation.state)
    }

    @Test
    fun lockedPhoneDoesNotTouchTheModel() {
        env.blocked = Notice.LOCKED
        dictation.open()
        assertWaiting(Notice.LOCKED)
        assertEquals(0, env.permissionRequests)
        assertTrue(env.preparations.isEmpty())
    }

    @Test
    fun missingModelIsReported() {
        dictation.open()
        env.preparations.single().invoke(false)
        assertWaiting(Notice.NEED_MODEL)
        assertTrue(env.recordings.isEmpty())
    }

    @Test
    fun pauseEndsThePhraseAndInsertsTheText() {
        listen()
        env.speak()
        env.speak(frames = 40, speech = false)
        assertEquals(DictationState.Recognizing, dictation.state)
        assertTrue(env.recordings.single().stopped)

        env.recognitions.single().result("Привет")
        assertEquals(DictationState.Closed, dictation.state)
        assertEquals(listOf("hide true", "insert Привет"), env.events)
    }

    @Test
    fun tapOnTheMicrophoneEndsThePhrase() {
        listen()
        env.speak()
        dictation.micPressed()
        assertEquals(DictationState.Recognizing, dictation.state)
        assertTrue(env.recordings.single().stopped)
        assertEquals(10 * 512, env.recognitions.single().samples.size)
    }

    @Test
    fun silenceUntilTheTimeLimitIsNotRecognized() {
        listen()
        env.speak(speech = false)
        env.timeout!!.invoke()
        assertWaiting(Notice.NOTHING_HEARD)
        assertTrue(env.recordings.single().stopped)
        assertTrue(env.recognitions.isEmpty())
    }

    @Test
    fun timeLimitEndsARecordingWithSpeech() {
        listen()
        env.speak()
        env.timeout!!.invoke()
        assertEquals(DictationState.Recognizing, dictation.state)
    }

    @Test
    fun closingStopsRecordingAndDropsTheAudio() {
        listen()
        env.speak()
        dictation.close(false)
        assertTrue(env.recordings.single().stopped)
        env.speak(frames = 40, speech = false)
        assertEquals(DictationState.Closed, dictation.state)
        assertTrue(env.recognitions.isEmpty())
        assertEquals(listOf("hide false"), env.events)
    }

    @Test
    fun closingTwiceHidesOnce() {
        listen()
        dictation.close(false)
        dictation.close(false)
        assertEquals(listOf("hide false"), env.events)
    }

    @Test
    fun resultAfterClosingIsNotInserted() {
        listen()
        env.speak()
        dictation.micPressed()
        dictation.close(false)
        val recognition = env.recognitions.single()
        assertFalse(recognition.isWanted())
        recognition.result("Привет")
        assertEquals(listOf("hide false"), env.events)
    }

    @Test
    fun resultOfAnEarlierDictationIsNotInserted() {
        listen()
        env.speak()
        dictation.micPressed()
        dictation.close(false)
        listen()
        env.recognitions.single().result("Привет")
        assertEquals(DictationState.Listening, dictation.state)
        assertEquals(listOf("hide false"), env.events)
    }

    @Test
    fun textIsNotInsertedIntoAnotherField() {
        listen()
        env.speak()
        dictation.micPressed()
        env.field = FieldId("other", 2, 1, 0)
        env.recognitions.single().result("Привет")
        assertEquals(DictationState.Closed, dictation.state)
        assertEquals(listOf("hide false"), env.events)
    }

    @Test
    fun recordingDoesNotStartInAnotherField() {
        dictation.open()
        env.field = FieldId("app", 2, 1, 0)
        env.preparations.single().invoke(true)
        assertEquals(DictationState.Closed, dictation.state)
        assertTrue(env.recordings.isEmpty())
    }

    @Test
    fun lateModelCheckAfterClosingDoesNotRecord() {
        dictation.open()
        dictation.close(false)
        env.preparations.single().invoke(true)
        assertEquals(DictationState.Closed, dictation.state)
        assertTrue(env.recordings.isEmpty())
    }

    @Test
    fun microphoneFailureStopsTheRecording() {
        listen()
        env.recordings.single().error()
        env.runPosted()
        assertWaiting(Notice.MIC_ERROR)
        assertTrue(env.recordings.single().stopped)
    }

    @Test
    fun emptyAndFailedRecognitionKeepThePanel() {
        listen()
        env.speak()
        dictation.micPressed()
        env.recognitions.last().result("")
        assertWaiting(Notice.NOTHING_HEARD)

        dictation.micPressed()
        env.preparations.last().invoke(true)
        env.speak()
        dictation.micPressed()
        env.recognitions.last().result(null)
        assertWaiting(Notice.RECOGNITION_ERROR)
        assertTrue(env.events.isEmpty())
    }

    @Test
    fun discardDropsThePhraseAndKeepsThePanel() {
        listen()
        env.speak()
        dictation.micPressed()
        dictation.discard()
        assertWaiting(null)
        env.recognitions.single().result("Привет")
        assertWaiting(null)
        assertTrue(env.events.isEmpty())
    }
}
