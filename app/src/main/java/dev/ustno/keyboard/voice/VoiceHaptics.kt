// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Touch feedback of the voice button. It does not depend on the key vibration setting of the keyboard,
 * but obeys the system setting for touch feedback.
 */
internal object VoiceHaptics {
    fun press(view: View) = perform(view, HapticFeedbackConstants.VIRTUAL_KEY)

    /** A weak tick, felt now and then while the recording runs. */
    fun pulse(view: View) = perform(
        view,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) HapticFeedbackConstants.CONTEXT_CLICK
        else HapticFeedbackConstants.CLOCK_TICK,
    )

    private fun perform(view: View, constant: Int) {
        // no FLAG_IGNORE_GLOBAL_SETTING: the user may have turned touch feedback off
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }
}
