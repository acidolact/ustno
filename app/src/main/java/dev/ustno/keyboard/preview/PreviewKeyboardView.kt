// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.SettingsValues

/**
 * Draws a keyboard like the real one, for the settings. It is only a picture: a touch highlights the key under the
 * finger (and shows its magnified label when key popups are on), nothing is typed, nothing vibrates or sounds.
 * It does not use MainKeyboardView, PointerTracker, KeyboardSwitcher or LatinIME, so the real keyboard is not affected.
 * Create it only with [create].
 */
@SuppressLint("ViewConstructor")
class PreviewKeyboardView private constructor(
    context: Context,
    private val scope: PreviewScope,
    private val values: SettingsValues,
) : KeyboardView(context, null, R.attr.keyboardViewStyle) {
    private var pressedKey: Key? = null
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupRect = RectF()

    init {
        // KeyboardView asks for the system window insets, which would add padding inside the settings window
        setFitsSystemWindows(false)
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    override fun onDraw(canvas: Canvas) {
        val saved = scope.enter()
        try {
            super.onDraw(canvas)
            drawKeyPopup(canvas)
        } finally {
            scope.leave(saved)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val kb = keyboard ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> press(findKey(kb, event.x.toInt(), event.y.toInt()))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> press(null)
        }
        return true
    }

    private fun findKey(kb: Keyboard, x: Int, y: Int): Key? {
        val keyX = x - paddingLeft
        val keyY = y - paddingTop
        return kb.sortedKeys.firstOrNull { !it.isSpacer && it.isOnKey(keyX, keyY) }
    }

    private fun press(key: Key?) {
        if (key === pressedKey) return
        pressedKey?.let {
            it.onReleased()
            invalidateKey(it)
        }
        pressedKey = key
        key?.let {
            it.onPressed()
            invalidateKey(it)
        }
        invalidate() // the magnified label is drawn outside of the key
    }

    // a magnified label above the pressed key, like the key preview popup of the real keyboard
    private fun drawKeyPopup(canvas: Canvas) {
        val key = pressedKey ?: return
        val label = key.label ?: return
        if (!values.mKeyPreviewPopupOn || !key.hasPreview() || key.isSpacer) return
        val popupWidth = key.width * 1.3f
        val popupHeight = key.height * 1.2f
        val left = (key.x + paddingLeft + (key.width - popupWidth) / 2f).coerceIn(0f, (width - popupWidth).coerceAtLeast(0f))
        val top = (key.y + paddingTop - popupHeight).coerceAtLeast(0f)
        popupRect.set(left, top, left + popupWidth, top + popupHeight)
        val colors = values.mColors
        popupPaint.color = colors.get(ColorType.KEY_PREVIEW_BACKGROUND)
        canvas.drawRoundRect(popupRect, popupHeight * 0.2f, popupHeight * 0.2f, popupPaint)
        popupPaint.color = colors.get(ColorType.KEY_PREVIEW_TEXT)
        popupPaint.textAlign = Paint.Align.CENTER
        popupPaint.textSize = popupHeight * 0.5f
        val baseline = popupRect.centerY() - (popupPaint.descent() + popupPaint.ascent()) / 2f
        canvas.drawText(label, popupRect.centerX(), baseline, popupPaint)
    }

    companion object {
        /** Creates the view with the values of [result] and shows its keyboard. Main thread only. */
        fun create(result: PreviewResult): PreviewKeyboardView {
            val saved = result.scope.enter() // KeyboardView reads colors and scales from Settings.getValues() while it is created
            try {
                val view = PreviewKeyboardView(result.themeContext, result.scope, result.values)
                view.setKeyboard(result.keyboard)
                return view
            } finally {
                result.scope.leave(saved)
            }
        }
    }
}
