// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import dev.ustno.keyboard.scan.ocr.OcrBlock
import kotlin.math.max

/** A rectangle in view pixels; plain numbers so that it can be tested without Android. */
data class FloatBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val area: Float get() = (right - left) * (bottom - top)

    fun contains(x: Float, y: Float, slop: Float) =
        x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
}

/** Maps pixels of the recognized picture to pixels of a view which shows it scaled to fill and centered. */
object ScanGeometry {
    data class Fill(val scale: Float, val dx: Float, val dy: Float)

    fun fillCenter(srcWidth: Int, srcHeight: Int, viewWidth: Int, viewHeight: Int): Fill {
        if (srcWidth <= 0 || srcHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return Fill(1f, 0f, 0f)
        val scale = max(viewWidth.toFloat() / srcWidth, viewHeight.toFloat() / srcHeight)
        return Fill(scale, (viewWidth - srcWidth * scale) / 2f, (viewHeight - srcHeight * scale) / 2f)
    }

    fun map(block: OcrBlock, fill: Fill) = FloatBox(
        block.left * fill.scale + fill.dx,
        block.top * fill.scale + fill.dy,
        block.right * fill.scale + fill.dx,
        block.bottom * fill.scale + fill.dy,
    )

    /** The smallest box which contains the point (so that a box inside another one can be hit), or -1. */
    fun hit(boxes: List<FloatBox>, x: Float, y: Float, slop: Float): Int {
        var best = -1
        boxes.forEachIndexed { index, box ->
            if (box.contains(x, y, slop) && (best < 0 || box.area < boxes[best].area)) best = index
        }
        return best
    }
}
