// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import dev.ustno.keyboard.asr.AudioCapture
import dev.ustno.keyboard.asr.ModelCatalog
import dev.ustno.keyboard.asr.TextInsert
import dev.ustno.keyboard.mic.MicPermission
import helium314.keyboard.compat.isUserLocked
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey

/**
 * Dictation inside the keyboard: connects [Dictation] to the input method service and to the
 * push-to-talk buttons on the suggestion strip and on the voice keyboard. The service closes it whenever
 * the keyboard or the text field goes away. Main thread only.
 */
class VoiceInput(private val ime: LatinIME, private val inputLogic: InputLogic) {
    private val main = Handler(Looper.getMainLooper())
    private var stripButton: PushToTalkButton? = null
    private var stripStatus: TextView? = null
    private var voiceKeyboard: VoiceKeyboardView? = null
    private var keyboardButton: PushToTalkButton? = null
    private var keyboardStatus: TextView? = null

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
            keyboard.onDetour() // the request takes the focus away, the field is the same afterwards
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
            stripButton?.level = level
            keyboardButton?.level = level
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

    private val keyboard = VoiceKeyboardController(
        ime, inputLogic, environment::schedule, cancelRecording = { dictation.cancelPress() },
    )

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

    /** Connects to the voice views of a newly created [inputView]. */
    fun attach(inputView: View) {
        close()
        stripButton = null
        stripStatus = null
        heldButton = null
        keyboard.attach(inputView)
        val colors = Settings.getValues().mColors
        voiceKeyboard = inputView.findViewById(R.id.ustno_voice_keyboard)
        keyboardStatus = inputView.findViewById(R.id.ustno_voice_keyboard_status)
        keyboardButton = inputView.findViewById<PushToTalkButton>(R.id.ustno_voice_keyboard_button)?.also {
            setUp(it, colors)
            // larger than on the strip; the rest of the view is touch area and room for the glow
            it.circleSize = PushToTalkButton.squareFor(
                VoiceKeyboardGeometry.CIRCLE_DP * it.resources.displayMetrics.density
            )
        }
        val strip = inputView.findViewById<View>(R.id.suggestion_strip_view) ?: return
        stripButton = strip.findViewById<PushToTalkButton>(R.id.ustno_voice_button)?.also { setUp(it, colors) }
        stripStatus = strip.findViewById<TextView>(R.id.ustno_voice_status)?.also {
            // opaque: the suggestions behind it must not show through
            it.setBackgroundColor(ColorUtils.setAlphaComponent(colors.get(ColorType.STRIP_BACKGROUND), 255))
            it.setTextColor(colors.get(ColorType.SUGGESTION_TYPED_WORD))
        }
        // the voice key of the expanded toolbar is held the same way
        strip.findViewById<View>(R.id.toolbar)?.findViewWithTag<View>(ToolbarKey.VOICE)
            ?.setOnTouchListener(holdListener)
    }

    private fun setUp(button: PushToTalkButton, colors: Colors) {
        button.setColors(colors)
        button.setOnTouchListener(holdListener)
        // only reached through accessibility services, touches are taken by the listener above
        button.setOnClickListener { onVoiceKey() }
        button.onGone = { close() }
    }

    /** Input starts in a field, possibly the one it was in before. */
    fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        dictation.close() // dictated text must not end up in another field
        if (info != null) keyboard.onStartInput(info, restarting)
    }

    /** The keyboard has been opened for a field. */
    fun onStartInputView() = keyboard.onStartInputView()

    /**
     * Whether the voice keyboard takes the place of the keys and the strip. [keysShown] is false where the
     * keys are not visible anyway.
     */
    fun showsVoiceKeyboard(keysShown: Boolean): Boolean = keyboard.update(keysShown)

    /** A voice key which only reports taps, like the one in a keyboard layout. */
    fun onVoiceKey() = dictation.tap()

    /** The letters have been given a keyboard, possibly for another language or kind of field. */
    fun onKeyboardChanged(shown: Keyboard) = keyboard.onKeyboardChanged(shown)

    /** Stops recording at once and throws away everything not inserted yet. Ends keys being held. */
    fun close() {
        keyboard.releaseKeys()
        dictation.close()
    }

    private fun render(state: DictationState) {
        pulse.update(state == DictationState.Recording)
        val buttons = listOfNotNull(stripButton, keyboardButton)
        val context = buttons.firstOrNull()?.context ?: return
        for (button in buttons) {
            button.recording = state == DictationState.Recording
            // the screen turning off would end a long phrase
            button.keepScreenOn = state == DictationState.Recording || state is DictationState.Recognizing
        }
        fun text(onVoiceKeyboard: Boolean) =
            textFor(state, onVoiceKeyboard)?.let { context.getString(it, ModelCatalog.MAX_SECONDS) }
        val stripText = text(onVoiceKeyboard = false)
        val keyboardText = text(onVoiceKeyboard = true)
        stripStatus?.let {
            if (stripText != null) it.text = stripText
            it.isVisible = stripText != null
        }
        keyboardStatus?.let {
            if (keyboardText != null) it.text = keyboardText
            it.isInvisible = keyboardText == null
        }
        if (state !is DictationState.Message) return
        // nowhere to read it: both are hidden (emoji keyboard), or the voice keyboard is too narrow
        val onVoiceKeyboard = keyboardButton?.isShown == true
        val unreadable = if (onVoiceKeyboard) voiceKeyboard?.showsStatus == false
            else buttons.none { it.isShown }
        val message = if (onVoiceKeyboard) keyboardText else stripText
        if (unreadable && message != null) KeyboardSwitcher.getInstance().showToast(message, false)
    }

    private fun textFor(state: DictationState, onVoiceKeyboard: Boolean): Int? = when (state) {
        DictationState.Idle -> null
        DictationState.Recording -> R.string.ustno_ptt_recording
        is DictationState.Recognizing ->
            if (state.limitReached) R.string.ustno_ptt_recognizing_limit else R.string.ustno_ptt_recognizing
        is DictationState.Message -> when (state.notice) {
            Notice.HOLD_TO_TALK -> R.string.ustno_ptt_hold
            Notice.USE_BUTTON ->
                if (onVoiceKeyboard) R.string.ustno_ptt_use_button_voice_keyboard
                else R.string.ustno_ptt_use_button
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
