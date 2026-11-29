// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.k2fsa.sherpa.onnx.Vad
import dev.ustno.keyboard.asr.AudioCapture
import dev.ustno.keyboard.asr.TextInsert
import dev.ustno.keyboard.mic.MicPermission
import helium314.keyboard.compat.isUserLocked
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings

/**
 * Dictation inside the keyboard: connects [Dictation] to the input method service.
 * The service opens it with the voice key and closes it whenever the keyboard or the text field goes away.
 * Main thread only.
 */
class VoiceInput(private val ime: LatinIME, private val inputLogic: InputLogic) {
    private val main = Handler(Looper.getMainLooper())
    private var host: FrameLayout? = null
    private var panel: VoicePanel? = null
    private var detector: Vad? = null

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

        override fun prepare(onResult: (modelReady: Boolean) -> Unit) {
            VoiceEngine.prepare(ime) { ready, vad ->
                detector = vad
                onResult(ready)
            }
        }

        override fun record(onFrame: (FloatArray, Boolean?) -> Unit, onError: () -> Unit): () -> Unit {
            val vad = detector
            vad?.reset()
            val capture = AudioCapture(onError) { frame ->
                val speech = vad?.let {
                    it.acceptWaveform(frame)
                    it.isSpeechDetected()
                }
                onFrame(frame, speech)
            }
            capture.start()
            return {
                capture.stop()
                vad?.reset() // the detector keeps audio, drop it
            }
        }

        override fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) =
            VoiceEngine.recognize(samples, isWanted, onResult)

        override fun insert(text: String) {
            // finishes a half typed word first, so that autocorrect leaves it alone and adds no space
            inputLogic.finishInput()
            val before = inputLogic.mConnection.getTextBeforeCursor(64, 0)
            ime.onTextInput(TextInsert.prepare(before, text))
        }

        override fun post(action: () -> Unit) {
            main.post(action)
        }

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            val task = Runnable { action() }
            main.postDelayed(task, delayMs)
            return { main.removeCallbacks(task) }
        }

        override fun show(state: DictationState) {
            val view = panel ?: attachPanel() ?: return
            view.render(state, settingsAllowed = !Settings.getValues().mIsLocked)
        }

        override fun showLevel(level: Float) {
            panel?.setLevel(level)
        }

        override fun hide(backToLetters: Boolean) {
            panel?.let { view ->
                panel = null
                view.listener = null
                view.visibility = View.GONE
                // not right away: this may run while the view tree is dispatching to its children
                main.post { (view.parent as? ViewGroup)?.removeView(view) }
            }
            host = null
            if (backToLetters) KeyboardSwitcher.getInstance().resetKeyboardStateToAlphabet()
        }
    }

    private val dictation = Dictation(environment)

    private val panelListener: VoicePanel.Listener = object : VoicePanel.Listener {
        override fun onMic() = dictation.micPressed()
        override fun onLetters() = dictation.close(true)
        override fun onSpace() = press(Constants.CODE_SPACE)
        override fun onDelete() = press(KeyCode.DELETE)

        override fun onEnter() {
            // enter may send the message or leave the field: the phrase must not end up elsewhere
            dictation.discard()
            press(Constants.CODE_ENTER)
        }

        override fun onSettings() {
            dictation.close(false)
            ime.displaySettingsDialog()
        }

        override fun onGone() = dictation.close(false)
    }

    /** Shows the panel over the keyboard in [inputView] and starts listening. */
    fun open(inputView: View?) {
        if (dictation.state != DictationState.Closed || !ime.isInputViewShown) return
        host = inputView as? FrameLayout ?: return
        dictation.open()
    }

    /** Stops recording at once, throws the audio away and removes the panel. */
    fun close() = dictation.close(false)

    private fun attachPanel(): VoicePanel? {
        val parent = host ?: return null
        val keyboardHeight = parent.findViewById<View>(R.id.main_keyboard_frame)?.height ?: 0
        val view = VoicePanel(parent.context, Settings.getValues().mColors)
        val height = if (keyboardHeight > 0) keyboardHeight else ViewGroup.LayoutParams.WRAP_CONTENT
        parent.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height, Gravity.BOTTOM))
        // only now: what the view reports while being attached is not about it going away
        view.listener = panelListener
        panel = view
        return view
    }

    private fun press(code: Int) {
        ime.hapticAndAudioFeedback(code, 0, HapticEvent.KEY_PRESS)
        ime.mKeyboardActionListener.onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
    }
}
