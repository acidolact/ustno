// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Touch feedback of the voice button. It does not depend on the key vibration setting of the keyboard,
 * but obeys the system setting for touch feedback.
 *
 * Start and end of a recording use the strongest effect there is for views (a heavy click), the pulse in
 * between the weakest one (a texture tick), so that the former stand out. Phone makers tune both.
 */
internal object VoiceHaptics {
    fun press(view: View) = perform(view, HapticFeedbackConstants.LONG_PRESS)

    /** A weak tick, felt now and then while the recording runs. */
    fun pulse(view: View) = perform(view, HapticFeedbackConstants.CLOCK_TICK)

    /** One of the two vibrations which tell that the recording has ended, see [EndSignal]. */
    fun end(view: View) = perform(view, HapticFeedbackConstants.LONG_PRESS)

    private fun perform(view: View, constant: Int) {
        // no FLAG_IGNORE_GLOBAL_SETTING: the user may have turned touch feedback off
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }
}
