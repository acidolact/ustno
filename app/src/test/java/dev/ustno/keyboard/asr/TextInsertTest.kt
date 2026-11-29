// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextInsertTest {
    @Test
    fun emptyFieldKeepsText() {
        assertEquals("Привет", TextInsert.prepare("", "Привет"))
        assertEquals("Привет", TextInsert.prepare(null, "  Привет  "))
    }

    @Test
    fun addsSpaceBetweenWords() {
        assertEquals(" мир", TextInsert.prepare("Привет", "мир"))
    }

    @Test
    fun keepsExistingWhitespace() {
        assertEquals("мир", TextInsert.prepare("Привет ", "мир"))
        assertEquals("мир", TextInsert.prepare("Привет\n", "мир"))
    }

    @Test
    fun blankIncomingIsEmpty() {
        assertEquals("", TextInsert.prepare("x", "   "))
    }

    @Test
    fun passwordFieldsAreSensitive() {
        listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        ).forEach { assertTrue(TextInsert.isSensitiveInputType(it)) }
    }

    @Test
    fun addressAndPlainFieldsAreNotSensitive() {
        listOf(
            InputType.TYPE_CLASS_TEXT,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_CLASS_NUMBER,
        ).forEach { assertFalse(TextInsert.isSensitiveInputType(it)) }
    }
}
