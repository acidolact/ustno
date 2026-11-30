// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceKeyboardStateTest {
    private val text = InputType.TYPE_CLASS_TEXT
    private val portrait = ScreenKey(1, 400, 800, 0)
    private val landscape = ScreenKey(2, 800, 400, 0)
    private val message = FieldKey("chat", 1, text)
    private val search = FieldKey("chat", 2, text)
    private val choice = LettersChoice()

    private fun offered(
        enabled: Boolean = true,
        inputType: Int = text,
        dictationAllowed: Boolean = true,
        locked: Boolean = false,
        emojiSearch: Boolean = false,
    ) = VoiceKeyboardRules.isOffered(enabled, inputType, dictationAllowed, locked, emojiSearch)

    private fun start(field: FieldKey, restarting: Boolean = false, screen: ScreenKey = portrait) =
        choice.onInput(field, restarting, screen)

    private fun startWithLetters() {
        start(message)
        choice.chooseLetters(portrait)
    }

    @Test
    fun ordinaryTextFieldsGetTheVoiceKeyboard() {
        assertTrue(offered())
        assertTrue(offered(inputType = text or InputType.TYPE_TEXT_FLAG_MULTI_LINE))
        assertTrue(offered(inputType = text or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE))
        assertTrue(offered(inputType = text or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT))
    }

    @Test
    fun specialTextFieldsKeepTheLetters() {
        listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
        ).forEach { assertFalse(offered(inputType = text or it)) }
    }

    @Test
    fun fieldsWhichAreNotTextKeepTheNormalKeyboard() {
        listOf(
            InputType.TYPE_NULL,
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_PHONE,
            InputType.TYPE_CLASS_DATETIME,
        ).forEach { assertFalse(offered(inputType = it)) }
    }

    @Test
    fun settingLockAndDictationRulesAreObeyed() {
        assertFalse(offered(enabled = false))
        assertFalse(offered(dictationAllowed = false))
        assertFalse(offered(locked = true))
        assertFalse(offered(emojiSearch = true))
    }

    @Test
    fun aFieldStartsWithTheVoiceKeyboard() {
        start(message)
        assertFalse(choice.letters)
    }

    @Test
    fun lettersStayWhileTheFieldIsRestarted() {
        startWithLetters()
        start(message, restarting = true)
        assertTrue(choice.letters)
        // an app may change the type of the field it restarts
        start(message.copy(inputType = text or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES), restarting = true)
        assertTrue(choice.letters)
    }

    @Test
    fun anotherFieldStartsWithTheVoiceKeyboardAgain() {
        startWithLetters()
        start(search)
        assertFalse(choice.letters)
        start(message)
        assertFalse(choice.letters)
    }

    @Test
    fun aNewFieldWhichLooksTheSameStartsWithTheVoiceKeyboard() {
        startWithLetters()
        start(message)
        assertFalse(choice.letters)
    }

    @Test
    fun lettersSurviveRotationThereAndBack() {
        startWithLetters()
        // the keyboard restarts first, then the app builds its field anew
        start(message, restarting = true, screen = landscape)
        start(message, screen = landscape)
        assertTrue(choice.letters)
        start(message, restarting = true)
        start(message)
        assertTrue(choice.letters)
    }

    @Test
    fun lettersSurviveAThemeChange() {
        startWithLetters()
        start(message, screen = portrait.copy(nightMode = 32))
        assertTrue(choice.letters)
    }

    @Test
    fun aMomentWithoutTextFieldIsIgnored() {
        startWithLetters()
        start(FieldKey("chat", 0, InputType.TYPE_NULL), screen = landscape)
        start(message, screen = landscape)
        assertTrue(choice.letters)
    }

    @Test
    fun lettersSurviveTheEmojiSearch() {
        startWithLetters()
        choice.onDetour()
        start(message)
        assertTrue(choice.letters)
        // only that one return
        start(message)
        assertFalse(choice.letters)
    }

    @Test
    fun anotherFieldAfterTheEmojiSearchStartsWithTheVoiceKeyboard() {
        startWithLetters()
        choice.onDetour()
        start(search)
        assertFalse(choice.letters)
    }

    @Test
    fun theUserCanGoBackToTheVoiceKeyboard() {
        startWithLetters()
        choice.chooseVoice()
        start(message, restarting = true)
        assertFalse(choice.letters)
    }

    @Test
    fun theVoiceKeyboardIsAboutHalfAsHigh() {
        assertEquals(128, VoiceKeyboardSize.height(206, 50, 1f, oneHanded = false))
        assertEquals(256, VoiceKeyboardSize.height(412, 100, 2f, oneHanded = false))
    }

    @Test
    fun theHeightStaysWithinBounds() {
        assertEquals(112, VoiceKeyboardSize.height(150, 45, 1f, oneHanded = false))
        assertEquals(160, VoiceKeyboardSize.height(400, 55, 1f, oneHanded = false))
        assertEquals(160, VoiceKeyboardSize.height(206, 50, 1f, oneHanded = true))
        // a tiny floating keyboard
        assertEquals(100, VoiceKeyboardSize.height(60, 40, 1f, oneHanded = false))
    }
}
