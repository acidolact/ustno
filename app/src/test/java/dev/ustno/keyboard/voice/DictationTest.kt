// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import dev.ustno.keyboard.asr.ModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationTest {
    private class Recognition(val samples: FloatArray, val isWanted: () -> Boolean, val result: (String?) -> Unit)

    private class Recording(val frame: (FloatArray) -> Unit, val error: () -> Unit) {
        var stopped = false
    }

    private class Timer(val delayMs: Long, val action: () -> Unit)

    private class FakeEnvironment : DictationEnvironment {
        var field: FieldId? = FieldId("app", 1, 1, 0)
        var blocked: Notice? = null
        var permissionRequests = 0
        var time = 1000L
        var level = 0f
        val preparations = mutableListOf<(Boolean) -> Unit>()
        val recordings = mutableListOf<Recording>()
        val recognitions = mutableListOf<Recognition>()
        val posted = mutableListOf<() -> Unit>()
        val timers = mutableListOf<Timer>()
        val inserted = mutableListOf<String>()

        /** One entry per end signal: whether the recording had stopped by then. */
        val signals = mutableListOf<Boolean>()
        var signalCancels = 0

        override fun currentField() = field
        override fun blocker() = blocked
        override fun requestMicPermission() {
            permissionRequests++
        }

        override fun prepare(onResult: (modelReady: Boolean) -> Unit) {
            preparations.add(onResult)
        }

        override fun record(onFrame: (FloatArray) -> Unit, onError: () -> Unit): () -> Unit {
            val recording = Recording(onFrame, onError)
            recordings.add(recording)
            return { recording.stopped = true }
        }

        override fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) {
            recognitions.add(Recognition(samples, isWanted, onResult))
        }

        override fun insert(text: String) {
            inserted.add(text)
        }

        override fun now() = time

        override fun post(action: () -> Unit) {
            posted.add(action)
        }

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            val timer = Timer(delayMs, action)
            timers.add(timer)
            return { timers.remove(timer) }
        }

        override fun show(state: DictationState) = Unit

        override fun showLevel(level: Float) {
            this.level = level
        }

        override fun signalEnd() {
            signals.add(recordings.last().stopped)
        }

        override fun cancelEndSignal() {
            signalCancels++
        }

        fun runPosted() {
            while (posted.isNotEmpty()) posted.removeAt(0).invoke()
        }

        /** Lets the timers of this length run out. */
        fun fire(delayMs: Long) {
            val due = timers.filter { it.delayMs == delayMs }
            timers.removeAll(due)
            due.forEach { it.action() }
        }

        fun speak(frames: Int = 10) {
            val recording = recordings.last()
            repeat(frames) { recording.frame(FloatArray(FRAME) { 0.1f }) }
            runPosted()
        }
    }

    private val env = FakeEnvironment()
    private val dictation = Dictation(env)

    private fun hold(frames: Int = 10, millis: Long = 1000) {
        dictation.press()
        env.speak(frames)
        env.time += millis
    }

    private fun say() {
        hold()
        dictation.release()
        env.fire(Dictation.TAIL_MS)
    }

    private fun assertState(state: DictationState) = assertEquals(state, dictation.state)

    private fun assertMessage(notice: Notice) = assertState(DictationState.Message(notice))

    @Test
    fun recordingStartsAtOnceWhileTheModelLoads() {
        dictation.press()
        assertState(DictationState.Recording)
        assertEquals(1, env.recordings.size)
        assertEquals(1, env.preparations.size)
        env.speak()
        env.preparations.single().invoke(true)
        assertState(DictationState.Recording)
        assertFalse(env.recordings.single().stopped)
    }

    @Test
    fun releaseRecognizesAndInserts() {
        hold()
        dictation.release()
        assertState(DictationState.Recognizing())
        env.fire(Dictation.TAIL_MS)
        assertTrue(env.recordings.single().stopped)
        val recognition = env.recognitions.single()
        assertTrue(recognition.isWanted())
        recognition.result("привет")
        assertEquals(listOf("привет"), env.inserted)
        assertState(DictationState.Idle)
        assertTrue(env.timers.isEmpty())
    }

    @Test
    fun theTailAfterTheReleaseIsRecorded() {
        hold(frames = 10)
        dictation.release()
        assertFalse(env.recordings.single().stopped)
        env.speak(frames = 2)
        env.fire(Dictation.TAIL_MS)
        assertEquals(12 * FRAME, env.recognitions.single().samples.size)
    }

    @Test
    fun shortPressInsertsNothing() {
        hold(millis = Dictation.MIN_HOLD_MS - 1)
        dictation.release()
        assertMessage(Notice.HOLD_TO_TALK)
        assertTrue(env.recordings.single().stopped)
        assertTrue(env.recognitions.isEmpty())
        env.fire(Dictation.NOTICE_MS)
        assertState(DictationState.Idle)
    }

    @Test
    fun pressOfTheMinimumLengthCounts() {
        hold(millis = Dictation.MIN_HOLD_MS)
        dictation.release()
        env.fire(Dictation.TAIL_MS)
        assertEquals(1, env.recognitions.size)
    }

    @Test
    fun cancelledTouchThrowsTheRecordingAway() {
        hold()
        dictation.cancelPress()
        assertState(DictationState.Idle)
        assertTrue(env.recordings.single().stopped)
        dictation.release()
        assertTrue(env.recognitions.isEmpty())
        assertTrue(env.timers.isEmpty())
    }

    @Test
    fun secondPressWhileHeldIsIgnored() {
        dictation.press()
        dictation.press()
        assertEquals(1, env.recordings.size)
    }

    @Test
    fun releaseWithoutPressDoesNothing() {
        dictation.release()
        dictation.cancelPress()
        assertState(DictationState.Idle)
        assertTrue(env.timers.isEmpty())
    }

    @Test
    fun missingPermissionIsRequested() {
        env.blocked = Notice.NEED_MIC
        dictation.press()
        assertMessage(Notice.NEED_MIC)
        assertEquals(1, env.permissionRequests)
        dictation.release()
        assertMessage(Notice.NEED_MIC)
        assertTrue(env.recordings.isEmpty())
        assertTrue(env.preparations.isEmpty())
    }

    @Test
    fun theModelIsNotTouchedBeforeTheFirstUnlock() {
        env.blocked = Notice.LOCKED
        dictation.press()
        assertMessage(Notice.LOCKED)
        assertEquals(0, env.permissionRequests)
        assertTrue(env.recordings.isEmpty())
        assertTrue(env.preparations.isEmpty())
    }

    @Test
    fun nothingHappensInAFieldWithoutVoiceInput() {
        env.field = null
        dictation.press()
        dictation.tap()
        assertState(DictationState.Idle)
        assertTrue(env.recordings.isEmpty())
        assertTrue(env.preparations.isEmpty())
    }

    @Test
    fun missingModelStopsTheRecording() {
        hold()
        env.preparations.single().invoke(false)
        assertMessage(Notice.NEED_MODEL)
        assertTrue(env.recordings.single().stopped)
        dictation.release()
        assertTrue(env.recognitions.isEmpty())
    }

    @Test
    fun missingModelFoundOutAfterTheReleaseIsNamed() {
        say()
        env.preparations.single().invoke(false)
        env.recognitions.single().result(null)
        assertMessage(Notice.NEED_MODEL)
    }

    @Test
    fun lengthLimitInsertsWhatWasRecordedAndSaysSo() {
        val frames = ModelCatalog.SAMPLE_RATE * ModelCatalog.MAX_SECONDS / FRAME + 1
        hold(frames = frames)
        assertTrue(env.recordings.single().stopped)
        assertState(DictationState.Recognizing(limitReached = true))
        assertEquals(ModelCatalog.SAMPLE_RATE * ModelCatalog.MAX_SECONDS, env.recognitions.single().samples.size)
        dictation.release() // the finger goes up later
        env.recognitions.single().result("долго")
        assertEquals(listOf("долго"), env.inserted)
        assertMessage(Notice.LIMIT_REACHED)
        assertEquals(1, env.recognitions.size)
    }

    @Test
    fun timeoutEndsARecordingWithoutAudio() {
        dictation.press()
        env.fire(Dictation.TIMEOUT_MS)
        assertTrue(env.recordings.single().stopped)
        assertMessage(Notice.NOTHING_HEARD)
    }

    @Test
    fun microphoneErrorIsShown() {
        hold()
        env.recordings.single().error()
        env.runPosted()
        assertMessage(Notice.MIC_ERROR)
        assertTrue(env.recordings.single().stopped)
        dictation.release()
        assertTrue(env.recognitions.isEmpty())
    }

    @Test
    fun emptyResultInsertsNothing() {
        say()
        env.recognitions.single().result(" ")
        assertMessage(Notice.NOTHING_HEARD)
        assertTrue(env.inserted.isEmpty())
    }

    @Test
    fun failedRecognitionIsShown() {
        say()
        env.recognitions.single().result(null)
        assertMessage(Notice.RECOGNITION_ERROR)
    }

    @Test
    fun closeThrowsTheRecordingAway() {
        hold()
        dictation.close()
        assertState(DictationState.Idle)
        assertTrue(env.recordings.single().stopped)
        env.speak()
        dictation.release()
        assertTrue(env.recognitions.isEmpty())
        assertTrue(env.timers.isEmpty())
    }

    @Test
    fun closeDropsTextStillBeingRecognized() {
        say()
        val recognition = env.recognitions.single()
        dictation.close()
        assertFalse(recognition.isWanted())
        recognition.result("поздно")
        assertTrue(env.inserted.isEmpty())
        assertState(DictationState.Idle)
    }

    @Test
    fun closeDropsALateAnswerAboutTheModel() {
        dictation.press()
        dictation.close()
        env.preparations.single().invoke(false)
        assertState(DictationState.Idle)
    }

    @Test
    fun textIsNotInsertedIntoAnotherField() {
        say()
        env.field = FieldId("app", 2, 1, 0)
        env.recognitions.single().result("чужое")
        assertTrue(env.inserted.isEmpty())
        assertState(DictationState.Idle)
    }

    @Test
    fun theNextPhraseCanStartWhileTheLastIsRecognized() {
        say()
        hold()
        env.recognitions[0].result("раз")
        assertState(DictationState.Recording)
        dictation.release()
        env.fire(Dictation.TAIL_MS)
        assertState(DictationState.Recognizing())
        env.recognitions[1].result("два")
        assertEquals(listOf("раз", "два"), env.inserted)
        assertState(DictationState.Idle)
    }

    @Test
    fun pressDuringTheTailEndsThePreviousPhrase() {
        hold()
        dictation.release()
        dictation.press()
        assertTrue(env.recordings[0].stopped)
        assertFalse(env.recordings[1].stopped)
        assertEquals(1, env.recognitions.size)
        env.fire(Dictation.TAIL_MS) // the old tail timer is gone
        assertFalse(env.recordings[1].stopped)
        assertState(DictationState.Recording)
    }

    @Test
    fun tapOnAnotherVoiceKeyTellsToHoldTheButton() {
        dictation.tap()
        assertMessage(Notice.USE_BUTTON)
        assertTrue(env.recordings.isEmpty())
    }

    @Test
    fun tapOnAnotherVoiceKeyAsksForThePermission() {
        env.blocked = Notice.NEED_MIC
        dictation.tap()
        assertMessage(Notice.NEED_MIC)
        assertEquals(1, env.permissionRequests)
    }

    @Test
    fun tapWhileRecordingIsIgnored() {
        dictation.press()
        dictation.tap()
        assertState(DictationState.Recording)
    }

    @Test
    fun pressReplacesAMessage() {
        dictation.tap()
        dictation.press()
        assertState(DictationState.Recording)
        env.fire(Dictation.NOTICE_MS)
        assertState(DictationState.Recording)
    }

    @Test
    fun theEndIsSignalledOnceTheMicrophoneHasStopped() {
        hold()
        dictation.release()
        assertTrue(env.signals.isEmpty()) // the tail is still being recorded
        env.fire(Dictation.TAIL_MS)
        assertEquals(listOf(true), env.signals)
        env.recognitions.single().result("раз")
        assertEquals(1, env.signals.size)
    }

    @Test
    fun theLengthLimitIsSignalledOnce() {
        hold(frames = ModelCatalog.SAMPLE_RATE * ModelCatalog.MAX_SECONDS / FRAME + 1)
        assertEquals(listOf(true), env.signals)
        dictation.release()
        assertEquals(1, env.signals.size)
    }

    @Test
    fun noSignalForAShortPressOrACancelledOne() {
        hold(millis = Dictation.MIN_HOLD_MS - 1)
        dictation.release()
        hold()
        dictation.cancelPress()
        assertTrue(env.signals.isEmpty())
    }

    @Test
    fun noSignalWhenNothingGoesToRecognition() {
        dictation.press()
        env.fire(Dictation.TIMEOUT_MS) // no audio at all
        hold()
        env.recordings.last().error()
        env.runPosted()
        hold()
        env.preparations.last().invoke(false)
        assertTrue(env.signals.isEmpty())
    }

    @Test
    fun closingGivesNoSignalAndDropsTheRestOfAnEarlierOne() {
        hold()
        dictation.release()
        val before = env.signalCancels
        dictation.close()
        env.fire(Dictation.TAIL_MS)
        assertTrue(env.signals.isEmpty())
        assertEquals(before + 1, env.signalCancels)
    }

    @Test
    fun theNextRecordingStartsWithoutTheSignalOfTheLast() {
        say()
        val before = env.signalCancels
        hold()
        assertEquals(before + 1, env.signalCancels)
        dictation.release()
        dictation.press() // during the tail
        assertEquals(1, env.signals.size)
        assertEquals(2, env.recognitions.size)
    }

    @Test
    fun levelFollowsTheVoice() {
        dictation.press()
        env.speak()
        assertTrue(env.level > 0f)
    }

    private companion object {
        const val FRAME = 512
    }
}
