// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.content.res.Configuration
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.doOnNextLayout
import androidx.core.view.isVisible
import dev.ustno.keyboard.asr.TextInsert
import helium314.keyboard.compat.isDeviceLocked
import helium314.keyboard.compat.isUserLocked
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.emoji.EmojiSearchActivity
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/**
 * Decides whether the voice keyboard or the letters are shown, and runs the keys of the voice keyboard
 * apart from the voice button itself, which belongs to [VoiceInput]. Main thread only.
 */
internal class VoiceKeyboardController(
    private val ime: LatinIME,
    private val inputLogic: InputLogic,
    private val schedule: Schedule,
    private val cancelRecording: () -> Unit,
) {
    private val choice = LettersChoice()

    // both are read when the keyboard opens
    private var enabled = false
    private var locked = false

    /** The key on the suggestion strip which leads back to the voice keyboard. */
    private var returnKey: View? = null
    private var toolbarContainer: View? = null
    private var toolbar: View? = null
    private var deleteKeys = emptyList<KeyRepeater>()
    private var keys: VoiceKeys? = null
    private var shown = false

    /** Connects to the views of a newly created [inputView]. */
    fun attach(inputView: View) {
        releaseKeys()
        deleteKeys = emptyList()
        keys = null
        val colors = Settings.getValues().mColors
        inputView.findViewById<VoiceKeyboardView>(R.id.ustno_voice_keyboard)?.let { bindKeyboard(it, colors) }
        returnKey = inputView.findViewById<ImageButton>(R.id.ustno_voice_keyboard_key)?.also {
            colors.setColor(it, ColorType.TOOL_BAR_KEY)
            colors.setBackground(it, ColorType.STRIP_BACKGROUND)
            it.setOnClickListener { key ->
                feedback(key)
                showVoice()
            }
        }
        toolbarContainer = inputView.findViewById(R.id.toolbar_container)
        toolbar = inputView.findViewById(R.id.toolbar)
    }

    /** See [android.inputmethodservice.InputMethodService.onStartInput]. */
    fun onStartInput(info: EditorInfo, restarting: Boolean) {
        if (!restarting) releaseKeys()
        if (EmojiSearchActivity.decodePrivateImeOptions(info).height > 0) choice.onDetour()
        else choice.onInput(FieldKey(info.packageName, info.fieldId, info.inputType), restarting, screen())
    }

    /** The keyboard is about to leave the field for a window of its own, see [LettersChoice.onDetour]. */
    fun onDetour() = choice.onDetour()

    /** The keyboard opens: a changed setting takes effect now. */
    fun onStartInputView() {
        enabled = ime.prefs().getBoolean(PREF_VOICE_KEYBOARD, PREF_VOICE_KEYBOARD_DEFAULT)
        locked = Settings.getValues().mIsLocked || isUserLocked(ime) || isDeviceLocked(ime)
        KeyboardSwitcher.getInstance().updateVoiceKeyboard()
    }

    /**
     * Asked by [KeyboardSwitcher] whenever it changes what is shown. [keysShown] is false where the keys
     * are not visible anyway, for example on the emoji keyboard.
     */
    fun update(keysShown: Boolean): Boolean {
        val offered = keysShown && isOffered()
        val voice = offered && !choice.letters
        shown = voice
        if (voice) KeyboardSwitcher.getInstance().keyboard?.let(::onKeyboardChanged)
        else releaseKeys()
        setReturnKeyVisible(offered && !voice)
        return voice
    }

    /** The keyboard of the letters is a new one, see [VoiceKeys.show]. */
    fun onKeyboardChanged(keyboard: Keyboard) {
        if (shown) keys?.show(keyboard)
    }

    /** Ends repeated deleting and a gesture on the space bar. */
    fun releaseKeys() {
        deleteKeys.forEach { it.release() }
        keys?.release()
    }

    private fun isOffered(): Boolean {
        val info = ime.currentInputEditorInfo ?: return false
        return VoiceKeyboardRules.isOffered(
            enabled = enabled,
            inputType = info.inputType,
            dictationAllowed = Settings.getValues().mShowsVoiceInputKey && !TextInsert.isSensitiveField(info),
            locked = locked,
            emojiSearch = ime.isEmojiSearch(),
        )
    }

    private fun showLetters() {
        cancelRecording()
        releaseKeys()
        choice.chooseLetters(screen())
        val switcher = KeyboardSwitcher.getInstance()
        switcher.resetKeyboardStateToAlphabet()
        switcher.updateVoiceKeyboard()
    }

    private fun showVoice() {
        cancelRecording()
        choice.chooseVoice()
        val switcher = KeyboardSwitcher.getInstance()
        // a key held at this moment must not go on repeating behind the voice keyboard
        switcher.mainKeyboardView?.cancelAllOngoingEvents()
        switcher.updateVoiceKeyboard()
    }

    private fun screen(): ScreenKey {
        val config = ime.resources.configuration
        return ScreenKey(
            config.orientation,
            config.screenWidthDp,
            config.screenHeightDp,
            config.uiMode and Configuration.UI_MODE_NIGHT_MASK,
        )
    }

    private fun bindKeyboard(keyboard: VoiceKeyboardView, colors: Colors) {
        keyboard.onGone = { releaseKeys() }
        keyboard.findViewById<TextView>(R.id.ustno_voice_keyboard_status).setTextColor(colors.get(ColorType.KEY_TEXT))
        keyboard.findViewById<TextView>(R.id.ustno_voice_keyboard_letters).also {
            it.background = keyBackground(it, colors, ColorType.FUNCTIONAL_KEY_BACKGROUND)
            it.setTextColor(colors.get(ColorType.KEY_TEXT))
            it.setOnClickListener { key ->
                feedback(key)
                showLetters()
            }
        }
        keys = VoiceKeys(ime, keyboard, colors, schedule)
        deleteKeys = listOf(
            bindDeleteKey(keyboard.findViewById(R.id.ustno_voice_keyboard_delete), colors, ::deleteBackward),
            bindDeleteKey(keyboard.findViewById(R.id.ustno_voice_keyboard_delete_forward), colors, ::deleteForward),
        )
    }

    private fun bindDeleteKey(key: ImageButton, colors: Colors, delete: (repeatCount: Int) -> Unit): KeyRepeater {
        key.background = keyBackground(key, colors, ColorType.FUNCTIONAL_KEY_BACKGROUND)
        colors.setColor(key, ColorType.KEY_ICON)
        val repeater = KeyRepeater(
            ime.resources.getInteger(R.integer.config_key_repeat_start_timeout).toLong(),
            ime.resources.getInteger(R.integer.config_key_repeat_interval).toLong(),
            schedule,
            delete,
        )
        // feedback is given by the delete action, for the press and for the repeats
        key.setOnTouchListener(HoldToTalkListener(repeater::press, repeater::release, repeater::release) {})
        // only reached through accessibility services, touches are taken by the listener above
        key.setOnClickListener { delete(0) }
        return repeater
    }

    /** The delete key of the letters does the same: selection, composing word and emoji are taken care of. */
    private fun deleteBackward(repeatCount: Int) {
        ime.hapticAndAudioFeedback(KeyCode.DELETE, repeatCount, hapticEvent(repeatCount))
        ime.mKeyboardActionListener.onCodeInput(
            KeyCode.DELETE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, repeatCount > 0
        )
    }

    private fun deleteForward(repeatCount: Int) {
        // while repeating, the code only matters for the check whether there is anything left after the cursor
        val feedbackCode = if (repeatCount == 0) KeyCode.DELETE else KeyCode.ARROW_RIGHT
        ime.hapticAndAudioFeedback(feedbackCode, repeatCount, hapticEvent(repeatCount))
        // keeps a half typed word as it is
        inputLogic.finishInput()
        // the app knows where characters end and what is selected
        inputLogic.sendDownUpKeyEvent(KeyEvent.KEYCODE_FORWARD_DEL)
    }

    private fun hapticEvent(repeatCount: Int) = if (repeatCount == 0) HapticEvent.KEY_PRESS else HapticEvent.KEY_REPEAT

    private fun feedback(view: View) = AudioAndHapticFeedbackManager.getInstance()
        .performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, view, HapticEvent.KEY_PRESS)

    private fun setReturnKeyVisible(visible: Boolean) {
        val key = returnKey ?: return
        if (key.isVisible == visible) return
        key.isVisible = visible
        // the room for the toolbar has changed, see the init block of SuggestionStripView
        val bar = toolbar ?: return
        bar.minimumWidth = 0
        toolbarContainer?.doOnNextLayout { bar.minimumWidth = it.width }
    }
}
