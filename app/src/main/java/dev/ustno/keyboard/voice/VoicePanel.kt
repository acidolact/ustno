// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import kotlin.math.hypot

/**
 * The dictation panel, shown in place of the keys: status, a big microphone and a row with
 * "back to letters", space, delete and enter. Colors come from the keyboard theme.
 */
@SuppressLint("ViewConstructor") // only created in code
class VoicePanel(context: Context, private val colors: Colors) : LinearLayout(context) {
    interface Listener {
        fun onMic()
        fun onLetters()
        fun onSpace()
        fun onDelete()
        fun onEnter()
        fun onSettings()

        /** The panel can no longer be seen. */
        fun onGone()
    }

    var listener: Listener? = null

    private val status = label(16f, ColorType.KEY_TEXT)
    private val hint = label(13f, ColorType.KEY_HINT_TEXT)
    private val mic = MicButton(context)
    private val settingsButton: TextView

    init {
        orientation = VERTICAL
        // opaque and clickable: the keys behind it must neither show through nor get touches
        setBackgroundColor(ColorUtils.setAlphaComponent(colors.get(ColorType.MAIN_BACKGROUND), 255))
        isClickable = true
        setPadding(dp(4), dp(6), dp(4), dp(6))

        mic.setOnClickListener { listener?.onMic() }
        settingsButton = textKey(
            R.string.ustno_dictation_open_settings,
            ColorType.ACTION_KEY_BACKGROUND,
            onAccent(),
        ) { listener?.onSettings() }
        settingsButton.setPadding(dp(16), 0, dp(16), 0)

        val center = LinearLayout(context)
        center.orientation = VERTICAL
        center.gravity = Gravity.CENTER_HORIZONTAL
        center.addView(status, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        center.addView(mic, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        center.addView(hint, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        center.addView(settingsButton, LayoutParams(LayoutParams.WRAP_CONTENT, dp(36)))
        addView(center, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        // limited in width, so that the keys stay reachable and in proportion on a wide screen
        val row = object : LinearLayout(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val limit = dp(MAX_ROW_WIDTH_DP)
                val spec = if (MeasureSpec.getSize(widthMeasureSpec) > limit)
                    MeasureSpec.makeMeasureSpec(limit, MeasureSpec.EXACTLY)
                else widthMeasureSpec
                super.onMeasure(spec, heightMeasureSpec)
            }
        }
        row.orientation = HORIZONTAL
        val letters = textKey(
            R.string.ustno_dictation_letters,
            ColorType.FUNCTIONAL_KEY_BACKGROUND,
            colors.get(ColorType.FUNCTIONAL_KEY_TEXT),
        ) { listener?.onLetters() }
        val space = textKey(
            R.string.ustno_dictation_space,
            ColorType.SPACE_BAR_BACKGROUND,
            colors.get(ColorType.KEY_TEXT),
        ) { listener?.onSpace() }
        val delete = iconKey(
            R.drawable.sym_keyboard_delete_rounded,
            R.string.ustno_dictation_delete,
            ColorType.FUNCTIONAL_KEY_BACKGROUND,
            colors.get(ColorType.FUNCTIONAL_KEY_TEXT),
        ) { listener?.onDelete() }
        val enter = iconKey(
            R.drawable.sym_keyboard_return_rounded,
            R.string.ustno_dictation_enter,
            ColorType.ACTION_KEY_BACKGROUND,
            onAccent(),
        ) { listener?.onEnter() }
        row.addView(letters, keyParams(1.4f))
        row.addView(space, keyParams(4f))
        row.addView(delete, keyParams(1.2f))
        row.addView(enter, keyParams(1.4f))
        val rowParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(46))
        rowParams.gravity = Gravity.CENTER_HORIZONTAL
        addView(row, rowParams)
    }

    fun render(state: DictationState, settingsAllowed: Boolean) {
        val notice = (state as? DictationState.Waiting)?.notice
        status.setText(statusText(state))
        val needsSettings = notice == Notice.NEED_MODEL && settingsAllowed
        settingsButton.visibility = if (needsSettings) VISIBLE else GONE
        hint.visibility = if (state == DictationState.Listening) VISIBLE else GONE
        hint.setText(R.string.ustno_dictation_pause_hint)
        val listening = state == DictationState.Listening
        mic.listening = listening
        mic.level = 0f
        mic.isEnabled = listening || state is DictationState.Waiting
        mic.contentDescription = context.getString(
            if (listening) R.string.ustno_dictation_stop else R.string.ustno_dictation_start
        )
        // the screen turning off would end a long phrase, nobody touches it meanwhile
        keepScreenOn = listening || state == DictationState.Recognizing
    }

    fun setLevel(level: Float) {
        mic.level = level
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) listener?.onGone()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        if (screenState == SCREEN_STATE_OFF) listener?.onGone()
    }

    override fun onDetachedFromWindow() {
        listener?.onGone()
        super.onDetachedFromWindow()
    }

    private fun statusText(state: DictationState): Int = when (state) {
        DictationState.Closed, DictationState.Preparing -> R.string.ustno_dictation_preparing
        DictationState.Listening -> R.string.ustno_dictation_listening
        DictationState.Recognizing -> R.string.ustno_dictation_recognizing
        is DictationState.Waiting -> when (state.notice) {
            null -> R.string.ustno_dictation_tap_to_speak
            Notice.LOCKED -> R.string.ustno_dictation_locked
            Notice.NEED_MIC -> R.string.ustno_dictation_need_mic
            Notice.NEED_MODEL -> R.string.ustno_dictation_need_model
            Notice.NOTHING_HEARD -> R.string.ustno_dictation_nothing_heard
            Notice.MIC_ERROR -> R.string.ustno_dictation_mic_error
            Notice.RECOGNITION_ERROR -> R.string.ustno_dictation_recognition_error
        }
    }

    private fun label(sizeSp: Float, color: ColorType) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(colors.get(color))
        gravity = Gravity.CENTER
        maxLines = 3
        setPadding(dp(16), 0, dp(16), 0)
    }

    private fun textKey(text: Int, background: ColorType, textColor: Int, click: () -> Unit) =
        TextView(context).apply {
            setText(text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(textColor)
            gravity = Gravity.CENTER
            maxLines = 1
            this.background = keyBackground(background)
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
        }

    private fun iconKey(icon: Int, description: Int, background: ColorType, iconColor: Int, click: () -> Unit) =
        ImageButton(context).apply {
            setImageResource(icon)
            setColorFilter(iconColor)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            this.background = keyBackground(background)
            contentDescription = context.getString(description)
            setPadding(dp(4), dp(10), dp(4), dp(10))
            setOnClickListener { click() }
        }

    private fun keyBackground(color: ColorType): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.cornerRadius = dp(6).toFloat()
        drawable.setColor(colors.get(color))
        return drawable
    }

    private fun keyParams(weight: Float) = LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
        setMargins(dp(2), 0, dp(2), 0)
    }

    // text and icons on the accent color; the theme's white would vanish on a light accent
    private fun onAccent(): Int =
        if (ColorUtils.calculateLuminance(colors.get(ColorType.ACTION_KEY_BACKGROUND) or Color.BLACK) > 0.5)
            Color.DKGRAY
        else Color.WHITE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** A round microphone button taking the space it gets, with a ring that follows the voice. */
    private inner class MicButton(context: Context) : View(context) {
        var listening = false
            set(value) {
                field = value
                invalidate()
            }
        var level = 0f
            set(value) {
                field = value
                invalidate()
            }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val icon = ContextCompat.getDrawable(context, R.drawable.sym_keyboard_voice_rounded)?.mutate()

        init {
            isClickable = true
            isFocusable = true
        }

        private fun radius() = minOf(dp(46).toFloat(), minOf(width, height) / 2f - dp(8)).coerceAtLeast(0f)

        // only the circle is the button, not the empty space beside it
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN
                && hypot(event.x - width / 2f, event.y - height / 2f) > radius() + dp(8)
            ) return false
            return super.onTouchEvent(event)
        }

        override fun setEnabled(enabled: Boolean) {
            super.setEnabled(enabled)
            alpha = if (enabled) 1f else 0.5f
        }

        override fun onDraw(canvas: Canvas) {
            val radius = radius()
            val x = width / 2f
            val y = height / 2f
            val accent = colors.get(ColorType.ACTION_KEY_BACKGROUND)
            if (listening) {
                paint.color = ColorUtils.setAlphaComponent(accent, 70)
                val ring = dp(8) * (0.4f + 0.6f * (level * 3f).coerceIn(0f, 1f))
                canvas.drawCircle(x, y, radius + ring, paint)
            }
            paint.color = if (listening) accent else colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND)
            canvas.drawCircle(x, y, radius, paint)
            val half = (radius / 2f).toInt()
            icon?.let {
                it.setTint(if (listening) onAccent() else colors.get(ColorType.FUNCTIONAL_KEY_TEXT))
                it.setBounds(x.toInt() - half, y.toInt() - half, x.toInt() + half, y.toInt() + half)
                it.draw(canvas)
            }
        }
    }

    companion object {
        private const val MAX_ROW_WIDTH_DP = 640

        /** Whether a visible panel lies on top of [host]. */
        @JvmStatic
        fun isCovering(host: ViewGroup): Boolean {
            val top = host.getChildAt(host.childCount - 1)
            return top is VoicePanel && top.visibility == View.VISIBLE
        }
    }
}
