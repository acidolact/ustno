// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import android.view.HapticFeedbackConstants
import android.view.View

/**
 * The vibration which tells that holding the space bar now moves the cursor. Like the one of the voice
 * button it does not depend on the key vibration setting of the keyboard, which is off by default, but
 * obeys the system setting for touch feedback.
 */
object SpaceHaptics {
    @JvmStatic
    fun cursorMode(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }
}
