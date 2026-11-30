// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ResourceUtils

/**
 * The compact voice keyboard, which takes the place of the keys and the suggestion strip. It is as wide as
 * the keyboard would be (one-handed and floating mode included); its content stays in the middle of a wide
 * screen. Room for the navigation bar is added the way the emoji and clipboard views do it.
 */
class VoiceKeyboardView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    /** Called when the view can no longer be touched because the window or the view itself goes away. */
    var onGone: (() -> Unit)? = null

    init {
        fitsSystemWindows = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val settings = Settings.getValues()
        val width = ResourceUtils.getKeyboardWidth(context, settings)
        val height = VoiceKeyboardSize.height(
            ResourceUtils.getKeyboardHeight(resources, settings),
            resources.getDimensionPixelSize(R.dimen.config_suggestions_strip_height),
            resources.displayMetrics.density,
            settings.mOneHandedModeEnabled,
        )
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width + paddingLeft + paddingRight, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height + paddingTop + paddingBottom, MeasureSpec.EXACTLY),
        )
        val content = getChildAt(0) ?: return
        val maxWidth = resources.getDimensionPixelSize(R.dimen.ustno_voice_keyboard_max_width)
        if (content.measuredWidth > maxWidth) {
            content.measure(
                MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(content.measuredHeight, MeasureSpec.EXACTLY),
            )
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != View.VISIBLE) onGone?.invoke()
    }

    override fun onDetachedFromWindow() {
        onGone?.invoke()
        super.onDetachedFromWindow()
    }
}
