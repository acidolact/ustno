// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.hide

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.ColorUtils
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import kotlin.math.abs

/** The thin bar above the keyboard: a tap or a drag downwards hides the keyboard. */
class HideHandleView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    override fun onDraw(canvas: Canvas) {
        val halfWidth = resources.getDimension(R.dimen.ustno_hide_handle_pill_width) / 2
        val halfHeight = resources.getDimension(R.dimen.ustno_hide_handle_pill_height) / 2
        val x = width / 2f
        val y = height / 2f
        canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, halfHeight, halfHeight, paint)
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called below
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP ->
                if (hides(event.x - downX, event.y - downY, slop)) performClick()
        }
        return true
    }

    companion object {
        /** Whether a touch which moved by [dx] and [dy] is a tap or a drag downwards. */
        fun hides(dx: Float, dy: Float, slop: Int): Boolean {
            val tap = abs(dx) <= slop && abs(dy) <= slop
            val down = dy > slop && dy >= abs(dx)
            return tap || down
        }

        /** Connects the handle of a newly created [inputView]. */
        @JvmStatic
        fun attach(inputView: View, hide: Runnable) {
            val handle = inputView.findViewById<HideHandleView>(R.id.ustno_hide_handle) ?: return
            val colors = Settings.getValues().mColors
            colors.setBackground(handle, ColorType.STRIP_BACKGROUND)
            handle.paint.color = ColorUtils.setAlphaComponent(colors.get(ColorType.SUGGESTION_TYPED_WORD), 110)
            handle.setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance()
                    .performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, handle, HapticEvent.KEY_PRESS)
                hide.run()
            }
            handle.invalidate()
        }

        /** Height the handle takes above the keyboard right now. */
        @JvmStatic
        fun shownHeight(inputView: View): Int {
            val handle = inputView.findViewById<View>(R.id.ustno_hide_handle) ?: return 0
            return if (handle.isShown) handle.height else 0
        }
    }
}
