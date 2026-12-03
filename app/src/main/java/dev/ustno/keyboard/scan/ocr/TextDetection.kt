// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

/** A box in pixels, [right] and [bottom] exclusive. */
data class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Turns the probability map of the text detector (DB, values 0..1, one per pixel) into boxes around text lines.
 * Like the reference post-processing, but with upright boxes only: pixels above [threshold] are joined into
 * regions, weak and tiny regions are dropped, and the rest are grown, because the detector predicts shrunk text.
 */
object TextDetection {
    const val THRESHOLD = 0.3f
    const val MIN_SCORE = 0.6f
    const val UNCLIP_RATIO = 1.5f
    const val MIN_SIDE = 3
    const val MAX_BOXES = 200

    fun boxes(
        map: FloatArray,
        width: Int,
        height: Int,
        threshold: Float = THRESHOLD,
        minScore: Float = MIN_SCORE,
        unclipRatio: Float = UNCLIP_RATIO,
    ): List<PixelBox> {
        require(map.size >= width * height)
        val seen = BooleanArray(width * height)
        val stack = IntArray(width * height)
        val result = ArrayList<PixelBox>()
        for (start in 0 until width * height) {
            if (seen[start] || map[start] <= threshold) continue
            var top = 0
            seen[start] = true
            stack[top++] = start
            var minX = width
            var minY = height
            var maxX = -1
            var maxY = -1
            var sum = 0.0
            var count = 0
            while (top > 0) {
                val index = stack[--top]
                val x = index % width
                val y = index / width
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                sum += map[index]
                count++
                if (x > 0) top = push(index - 1, map, threshold, seen, stack, top)
                if (x < width - 1) top = push(index + 1, map, threshold, seen, stack, top)
                if (y > 0) top = push(index - width, map, threshold, seen, stack, top)
                if (y < height - 1) top = push(index + width, map, threshold, seen, stack, top)
            }
            val w = maxX - minX + 1
            val h = maxY - minY + 1
            if (minOf(w, h) < MIN_SIDE || sum / count < minScore) continue
            // the offset of the reference unclip: area * ratio / perimeter
            val grow = (w.toFloat() * h * unclipRatio / (2f * (w + h))).toInt()
            result.add(
                PixelBox(
                    left = (minX - grow).coerceAtLeast(0),
                    top = (minY - grow).coerceAtLeast(0),
                    right = (maxX + 1 + grow).coerceAtMost(width),
                    bottom = (maxY + 1 + grow).coerceAtMost(height),
                )
            )
        }
        // the biggest regions first when there are too many
        return if (result.size <= MAX_BOXES) result else result.sortedByDescending { it.width * it.height }.take(MAX_BOXES)
    }

    private fun push(index: Int, map: FloatArray, threshold: Float, seen: BooleanArray, stack: IntArray, top: Int): Int {
        if (seen[index] || map[index] <= threshold) return top
        seen[index] = true
        stack[top] = index
        return top + 1
    }
}
