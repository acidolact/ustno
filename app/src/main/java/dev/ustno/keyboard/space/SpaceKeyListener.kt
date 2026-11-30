// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View

/**
 * Hands the touches of a space bar view to its [gesture]. It consumes them all, so the click action of the
 * view only runs for accessibility services. Only the finger which went down first counts.
 */
class SpaceKeyListener(
    private val gesture: SpaceKeyGesture,
    private val feedback: (View) -> Unit,
) : View.OnTouchListener {
    private var pointerId = MotionEvent.INVALID_POINTER_ID

    // accessibility clicks do not come this way, they still reach the click listener
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // no parent may take the touch over while the finger travels
                view.parent?.requestDisallowInterceptTouchEvent(true)
                view.isPressed = true
                pointerId = event.getPointerId(0)
                feedback(view)
                gesture.press(event.x.toInt(), event.y.toInt())
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointerId)
                if (index >= 0) gesture.move(event.getX(index).toInt(), event.getY(index).toInt())
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == pointerId) {
                    pointerId = MotionEvent.INVALID_POINTER_ID
                    view.isPressed = false
                    gesture.release()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                pointerId = MotionEvent.INVALID_POINTER_ID
                view.isPressed = false
                gesture.cancel()
            }
        }
        return true
    }
}
