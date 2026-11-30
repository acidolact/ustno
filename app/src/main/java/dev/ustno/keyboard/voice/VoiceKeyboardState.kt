// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.text.InputType

/** The setting "voice keyboard by default". */
const val PREF_VOICE_KEYBOARD = "ustno_voice_keyboard"
const val PREF_VOICE_KEYBOARD_DEFAULT = true

/** Where the compact voice keyboard may replace the letters. */
object VoiceKeyboardRules {
    fun isOffered(
        enabled: Boolean,
        inputType: Int,
        dictationAllowed: Boolean,
        locked: Boolean,
        emojiSearch: Boolean,
    ): Boolean = enabled && dictationAllowed && !locked && !emojiSearch && isOrdinaryText(inputType)

    /** Not a password, e-mail or web address, and not a number, phone number, date or no text at all. */
    fun isOrdinaryText(inputType: Int): Boolean {
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        return when (inputType and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI -> false
            else -> true
        }
    }
}

/** What tells one text field from another. */
data class FieldKey(val packageName: String?, val fieldId: Int, val inputType: Int)

/** The screen a field was started on. Apps build their fields anew when it changes. */
data class ScreenKey(val orientation: Int, val widthDp: Int, val heightDp: Int, val nightMode: Int)

/**
 * Remembers that the user has switched to the letters. That holds while the same field stays open, also
 * when the keyboard is hidden and shown again; another field starts with the voice keyboard.
 */
class LettersChoice {
    private var field: FieldKey? = null
    private var screen: ScreenKey? = null
    private var detour = false

    var letters = false
        private set

    /**
     * Input started in a field. [restarting] is what Android says when it is the field it was before.
     * Otherwise it is only taken for the same one if it looks the same and there is a reason for it to
     * start again: the screen has changed (rotation, folding, dark mode) or the user is back from a detour.
     */
    fun onInput(field: FieldKey, restarting: Boolean, screen: ScreenKey) {
        // no text field at all, for example while a window is being rebuilt: nothing is forgotten
        if (field.inputType == InputType.TYPE_NULL) return
        val same = restarting || (field == this.field && (detour || screen != this.screen))
        if (!same) letters = false
        this.field = field
        // a restart may come before the app has rebuilt its field for a new screen
        if (!restarting) this.screen = screen
        detour = false
    }

    /** The focus goes elsewhere (emoji search, microphone permission request) and comes back afterwards. */
    fun onDetour() {
        detour = true
    }

    fun chooseLetters(screen: ScreenKey) {
        letters = true
        this.screen = screen
    }

    fun chooseVoice() {
        letters = false
    }
}

/** Height of the voice keyboard in pixels, without system insets. */
object VoiceKeyboardSize {
    private const val MIN_DP = 112
    private const val MAX_DP = 160

    /** The three buttons of one-handed mode are stacked beside the keyboard and need this much. */
    private const val MIN_ONE_HANDED_DP = 160

    /**
     * About half of the normal keyboard ([keyboardHeight] plus [stripHeight]) within bounds which keep
     * the buttons usable, and never more than the normal keyboard.
     */
    fun height(keyboardHeight: Int, stripHeight: Int, density: Float, oneHanded: Boolean): Int {
        val normal = keyboardHeight + stripHeight
        val min = ((if (oneHanded) MIN_ONE_HANDED_DP else MIN_DP) * density).toInt()
        val max = (MAX_DP * density).toInt()
        return (normal / 2).coerceIn(min, max).coerceAtMost(normal)
    }
}
