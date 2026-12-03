// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import dev.ustno.keyboard.asr.AudioCapture
import dev.ustno.keyboard.asr.ModelCatalog
import dev.ustno.keyboard.asr.TextInsert
import dev.ustno.keyboard.mic.MicPermission
import helium314.keyboard.compat.isUserLocked
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey

/**
 * Dictation inside the keyboard: connects [Dictation] to the input method service and to the
 * push-to-talk button on the suggestion strip. The service closes it whenever the keyboard or the
 * text field goes away. Main thread only.
 */
class VoiceInput(private val ime: LatinIME, private val inputLogic: InputLogic) {
    private val main = Handler(Looper.getMainLooper())
    private var button: PushToTalkButton? = null
    private var status: TextView? = null

    /** The button held last, it gives the touch feedback while recording. */
    private var heldButton: View? = null

    private val environment: DictationEnvironment = object : DictationEnvironment {
        override fun currentField(): FieldId? {
            val info = ime.currentInputEditorInfo ?: return null
            if (ime.currentInputConnection == null) return null
            if (!Settings.getValues().mShowsVoiceInputKey || TextInsert.isSensitiveField(info)) return null
            return FieldId(info.packageName, info.fieldId, info.inputType, info.imeOptions)
        }

        override fun blocker(): Notice? = when {
            isUserLocked(ime) -> Notice.LOCKED
            !MicPermission.isGranted(ime) -> Notice.NEED_MIC
            else -> null
        }

        override fun requestMicPermission() {
            ime.startActivity(MicPermission.requestIntent(ime))
        }

        override fun prepare(onResult: (modelReady: Boolean) -> Unit) = VoiceEngine.prepare(ime, onResult)

        override fun record(onFrame: (FloatArray) -> Unit, onError: () -> Unit): () -> Unit {
            val capture = AudioCapture(onError, onFrame)
            capture.start()
            return { capture.stop() }
        }

        override fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) =
            VoiceEngine.recognize(samples, isWanted, onResult)

        override fun insert(text: String) {
            // finishes a half typed word first, so that autocorrect leaves it alone and adds no space
            inputLogic.finishInput()
            val before = inputLogic.mConnection.getTextBeforeCursor(64, 0)
            ime.onTextInput(TextInsert.prepare(before, text))
        }

        override fun now() = SystemClock.uptimeMillis()

        override fun post(action: () -> Unit) {
            main.post(action)
        }

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            val task = Runnable { action() }
            main.postDelayed(task, delayMs)
            return { main.removeCallbacks(task) }
        }

        override fun show(state: DictationState) = render(state)

        override fun showLevel(level: Float) {
            button?.level = level
        }

        override fun signalEnd() {
            endSignal.start()
        }

        override fun cancelEndSignal() {
            endSignal.cancel()
        }
    }

    private val dictation = Dictation(environment)

    private val pulse = RecordingPulse(environment::schedule) { heldButton?.let { VoiceHaptics.pulse(it) } }

    private val endSignal = EndSignal(environment::schedule) { heldButton?.let { VoiceHaptics.end(it) } }

    private val holdListener = HoldToTalkListener(
        onPress = dictation::press,
        onRelease = dictation::release,
        onCancel = dictation::cancelPress,
        feedback = {
            heldButton = it
            VoiceHaptics.press(it)
            AudioAndHapticFeedbackManager.getInstance()
                .performAudioFeedback(KeyCode.NOT_SPECIFIED, HapticEvent.KEY_PRESS)
        },
    )

    /** Connects to the push-to-talk views of a newly created [inputView]. */
    fun attach(inputView: View) {
        close()
        button = null
        status = null
        heldButton = null
        val strip = inputView.findViewById<View>(R.id.suggestion_strip_view) ?: return
        val colors = Settings.getValues().mColors
        button = strip.findViewById<PushToTalkButton>(R.id.ustno_voice_button)?.also {
            it.setColors(colors)
            it.setOnTouchListener(holdListener)
            // only reached through accessibility services, touches are taken by the listener above
            it.setOnClickListener { onVoiceKey() }
            it.onGone = { close() }
        }
        status = strip.findViewById<TextView>(R.id.ustno_voice_status)?.also {
            // opaque: the suggestions behind it must not show through
            it.setBackgroundColor(ColorUtils.setAlphaComponent(colors.get(ColorType.STRIP_BACKGROUND), 255))
            it.setTextColor(colors.get(ColorType.SUGGESTION_TYPED_WORD))
        }
        // the voice key of the expanded toolbar is held the same way
        strip.findViewById<View>(R.id.toolbar)?.findViewWithTag<View>(ToolbarKey.VOICE)
            ?.setOnTouchListener(holdListener)
    }

    /** A voice key which only reports taps, like the one in a keyboard layout. */
    fun onVoiceKey() = dictation.tap()

    /** Stops recording at once and throws away everything not inserted yet. */
    fun close() = dictation.close()

    private fun render(state: DictationState) {
        pulse.update(state == DictationState.Recording)
        val mic = button ?: return
        mic.recording = state == DictationState.Recording
        // the screen turning off would end a long phrase
        mic.keepScreenOn = state == DictationState.Recording || state is DictationState.Recognizing
        val text = textFor(state)?.let { mic.context.getString(it, ModelCatalog.MAX_SECONDS) }
        status?.let {
            if (text != null) it.text = text
            it.isVisible = text != null
        }
        // the strip is hidden or replaced by another one, for example on the emoji keyboard
        if (!mic.isShown && state is DictationState.Message && text != null)
            KeyboardSwitcher.getInstance().showToast(text, false)
    }

    private fun textFor(state: DictationState): Int? = when (state) {
        DictationState.Idle -> null
        DictationState.Recording -> R.string.ustno_ptt_recording
        is DictationState.Recognizing ->
            if (state.limitReached) R.string.ustno_ptt_recognizing_limit else R.string.ustno_ptt_recognizing
        is DictationState.Message -> when (state.notice) {
            Notice.HOLD_TO_TALK -> R.string.ustno_ptt_hold
            Notice.USE_BUTTON -> R.string.ustno_ptt_use_button
            Notice.LOCKED -> R.string.ustno_ptt_locked
            Notice.NEED_MIC -> R.string.ustno_ptt_need_mic
            Notice.NEED_MODEL -> R.string.ustno_ptt_need_model
            Notice.NOTHING_HEARD -> R.string.ustno_ptt_nothing_heard
            Notice.MIC_ERROR -> R.string.ustno_ptt_mic_error
            Notice.RECOGNITION_ERROR -> R.string.ustno_ptt_recognition_error
            Notice.LIMIT_REACHED -> R.string.ustno_ptt_limit
        }
    }
}
