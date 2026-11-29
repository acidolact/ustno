// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors

/**
 * The round microphone button at the end of the suggestion strip. Filled with the accent color of the
 * theme; red while recording, with a ring that follows the voice.
 */
class PushToTalkButton(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /**
     * Called when the keyboard window or the screen goes away. Not when only the strip is replaced, for
     * example by the emoji keyboard: text still being recognized is not thrown away for that.
     */
    var onGone: (() -> Unit)? = null

    var recording = false
        set(value) {
            if (field == value) return
            field = value
            level = 0f
            invalidate()
        }

    var level = 0f
        set(value) {
            field = value
            invalidate()
        }

    private var accent = Color.GRAY
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = ContextCompat.getDrawable(context, R.drawable.sym_keyboard_voice_rounded)?.mutate()

    fun setColors(colors: Colors) {
        accent = ColorUtils.setAlphaComponent(colors.get(ColorType.ACTION_KEY_BACKGROUND), 255)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val outer = minOf(width, height) / 2f
        // some room is left around the circle: for the ring, and to keep it off the edge of the strip
        val radius = outer * (if (recording) 0.78f else 0.9f)
        val fill = if (recording) RECORDING_COLOR else accent
        if (recording) {
            paint.color = ColorUtils.setAlphaComponent(fill, 90)
            val loudness = (level * 3f).coerceIn(0f, 1f)
            canvas.drawCircle(x, y, radius + (outer - radius) * (0.3f + 0.7f * loudness), paint)
        }
        paint.color = fill
        canvas.drawCircle(x, y, radius, paint)
        icon?.let {
            val half = (outer * 0.5f).toInt()
            // the theme's white would vanish on a light accent
            it.setTint(if (ColorUtils.calculateLuminance(fill) > 0.5) Color.DKGRAY else Color.WHITE)
            it.setBounds(x.toInt() - half, y.toInt() - half, x.toInt() + half, y.toInt() + half)
            it.draw(canvas)
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) onGone?.invoke()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        if (screenState == SCREEN_STATE_OFF) onGone?.invoke()
    }

    override fun onDetachedFromWindow() {
        onGone?.invoke()
        super.onDetachedFromWindow()
    }

    private companion object {
        val RECORDING_COLOR = 0xFFE53935.toInt()
    }
}
