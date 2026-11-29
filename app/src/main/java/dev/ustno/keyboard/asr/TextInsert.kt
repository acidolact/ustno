// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.text.InputType
import android.view.inputmethod.EditorInfo

object TextInsert {
    fun prepare(existing: CharSequence?, incoming: String): String {
        val text = incoming.trim()
        if (text.isEmpty()) return ""
        if (existing.isNullOrEmpty()) return text
        val last = existing.last()
        return if (last.isWhitespace()) text else " $text"
    }

    fun isSensitiveField(info: EditorInfo?): Boolean =
        info != null && isSensitiveInputType(info.inputType)

    // A variation value only means something together with the field class:
    // TYPE_NUMBER_VARIATION_PASSWORD and TYPE_TEXT_VARIATION_URI are both 0x10.
    fun isSensitiveInputType(inputType: Int): Boolean {
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER ->
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }
}
