// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View

/**
 * Turns the touches of a button into press, release and cancel, for the voice button and for keys which
 * repeat while held. It consumes them all, so the click and long click actions of the view do not run.
 * The finger may leave the button while it is held.
 */
class HoldToTalkListener(
    private val onPress: () -> Unit,
    private val onRelease: () -> Unit,
    private val onCancel: () -> Unit,
    private val feedback: (View) -> Unit,
) : View.OnTouchListener {
    // accessibility clicks do not come this way, they still reach the click listener
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // no parent may take the touch over: the strip for its swipes, the toolbar for scrolling
                view.parent?.requestDisallowInterceptTouchEvent(true)
                view.isPressed = true
                feedback(view)
                onPress()
            }
            MotionEvent.ACTION_UP -> {
                view.isPressed = false
                onRelease()
            }
            MotionEvent.ACTION_CANCEL -> {
                view.isPressed = false
                onCancel()
            }
        }
        return true
    }
}
