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
 * the keyboard would be (one-handed and floating mode included) and places its children as
 * [VoiceKeyboardGeometry] says. Room for the navigation bar is added the way the emoji and clipboard views
 * do it.
 */
class VoiceKeyboardView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    /** Called when the view can no longer be touched because the window or the view itself goes away. */
    var onGone: (() -> Unit)? = null

    /** False where the keyboard is too narrow for the status text. */
    var showsStatus = true
        private set

    private var geometry: VoiceKeyboardGeometry? = null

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
        setMeasuredDimension(width + paddingLeft + paddingRight, height + paddingTop + paddingBottom)
        val new = VoiceKeyboardGeometry.of(width, height, resources.displayMetrics.density)
        geometry = new
        showsStatus = new.status.width > 0
        forEachPart(new) { view, box ->
            view.measure(
                MeasureSpec.makeMeasureSpec(box.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(box.height, MeasureSpec.EXACTLY),
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val current = geometry ?: return
        // the same places for right-to-left languages, the thumb stays where it is
        forEachPart(current) { view, box ->
            view.layout(
                paddingLeft + box.left,
                paddingTop + box.top,
                paddingLeft + box.right,
                paddingTop + box.bottom,
            )
        }
    }

    private fun forEachPart(places: VoiceKeyboardGeometry, action: (View, Box) -> Unit) {
        listOf(
            R.id.ustno_voice_keyboard_status to places.status,
            R.id.ustno_voice_keyboard_delete_forward to places.deleteForward,
            R.id.ustno_voice_keyboard_delete to places.delete,
            R.id.ustno_voice_keyboard_button to places.voice,
            R.id.ustno_voice_keyboard_letters to places.letters,
            R.id.ustno_voice_keyboard_space to places.space,
            R.id.ustno_voice_keyboard_enter to places.enter,
        ).forEach { (id, box) -> findViewById<View>(id)?.let { action(it, box) } }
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
