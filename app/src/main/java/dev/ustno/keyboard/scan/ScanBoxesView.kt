// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import dev.ustno.keyboard.scan.ocr.OcrBlock
import kotlin.math.abs

/** Draws a frame around every found block over the picture; a tap on a frame reports its index. */
class ScanBoxesView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
    }
    private val tickFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PICK }
    private val tickMark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        strokeCap = Paint.Cap.ROUND
        color = TICK_INK
    }
    private val rect = RectF()

    private var blocks: List<OcrBlock> = emptyList()
    private var picked: (Int) -> Boolean = { false }
    private var frameWidth = 0
    private var frameHeight = 0
    private var boxes: List<FloatBox> = emptyList()
    private var downX = 0f
    private var downY = 0f

    /** Called with the index of the tapped block. */
    var onBoxTap: (Int) -> Unit = {}

    /** Shows [found], whose frames are in pixels of a picture of [width] by [height]; [isPicked] tells the picked ones. */
    fun show(found: List<OcrBlock>, width: Int, height: Int, isPicked: (Int) -> Boolean) {
        blocks = found
        picked = isPicked
        frameWidth = width
        frameHeight = height
        remap()
        invalidate()
    }

    fun clear() = show(emptyList(), 0, 0) { false }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        remap()
    }

    private fun remap() {
        val fillCenter = ScanGeometry.fillCenter(frameWidth, frameHeight, width, height)
        boxes = blocks.map { ScanGeometry.map(it, fillCenter) }
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 6 * density
        boxes.forEachIndexed { index, box ->
            val on = picked(index)
            rect.set(box.left, box.top, box.right, box.bottom)
            fill.color = if (on) PICK_FILL else BOX_FILL
            stroke.color = if (on) PICK else BOX_STROKE
            canvas.drawRoundRect(rect, radius, radius, fill)
            canvas.drawRoundRect(rect, radius, radius, stroke)
            if (on) {
                val r = 10 * density
                val cx = box.right
                val cy = box.top
                canvas.drawCircle(cx, cy, r, tickFill)
                canvas.drawLines(
                    floatArrayOf(
                        cx - 4 * density, cy, cx - 1 * density, cy + 3 * density,
                        cx - 1 * density, cy + 3 * density, cx + 4 * density, cy - 3 * density,
                    ),
                    tickMark,
                )
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called below
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return ScanGeometry.hit(boxes, event.x, event.y, TOUCH_SLOP_DP * density) >= 0
            }
            MotionEvent.ACTION_UP -> {
                if (abs(event.x - downX) <= slop && abs(event.y - downY) <= slop) {
                    val index = ScanGeometry.hit(boxes, event.x, event.y, TOUCH_SLOP_DP * density)
                    if (index >= 0) {
                        performClick()
                        onBoxTap(index)
                    }
                }
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private companion object {
        const val TOUCH_SLOP_DP = 6f
        const val PICK = 0xFF7FB2FF.toInt()
        const val PICK_FILL = 0x6B7FB2FF
        const val BOX_FILL = 0x2E7FB2FF
        const val BOX_STROKE = 0xE6FFFFFF.toInt()
        const val TICK_INK = 0xFF06192F.toInt()
    }
}
