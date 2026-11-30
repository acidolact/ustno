// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import kotlin.math.roundToInt

/** The place of one part of the voice keyboard, in pixels. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * Where the parts of the voice keyboard are. The upper row holds the status text, the two delete keys and
 * the voice button; the lower one the letters key, the space bar and the enter key, which sits right below
 * the voice button. On a wide screen the block is not stretched, it stays at the right edge.
 *
 * When there is less and less width, first the status text shrinks, then the delete keys, then the status
 * text goes away, and then the gaps and the room around the voice button shrink. Down to [MIN_FULL_DP]
 * every key stays at least 48 dp wide; below that everything shrinks together.
 */
data class VoiceKeyboardGeometry(
    /** Of no width where the status text does not fit. */
    val status: Box,
    val deleteForward: Box,
    val delete: Box,
    /** The touch area of the voice button, the circle is drawn in its middle. */
    val voice: Box,
    val letters: Box,
    val space: Box,
    val enter: Box,
) {
    companion object {
        /** Height of the content, a higher view keeps it in the middle. */
        const val HEIGHT_DP = 142
        const val MAX_WIDTH_DP = 420

        /** Diameter of the circle of the voice button while nothing is recorded. */
        const val CIRCLE_DP = 64

        /** From this width on the status text is shown. */
        const val MIN_STATUS_WIDTH_DP = 262
        /** From this width on every key is at least [MIN_KEY] wide. */
        const val MIN_FULL_DP = 158

        private const val UPPER_HEIGHT = 82f
        private const val KEY_HEIGHT = 52f
        private const val LOWER_TOP = 86f
        private const val MIN_KEY = 48f

        // upper row, from the left
        private const val LEFT = 8f
        private const val MIN_LEFT = 2f
        private const val STATUS_GAP = 6f
        private const val COMFORTABLE_STATUS = 72f
        private const val MIN_STATUS = 48f
        private const val DELETE = 64f
        private const val DELETE_GAP = 6f
        private const val MIN_DELETE_GAP = 2f
        /** Room between delete and the voice button, the thumb must not hit the former. */
        private const val SAFE_GAP = 12f
        private const val MIN_SAFE_GAP = 8f
        private const val VOICE = 84f
        private const val RIGHT = 2f

        // lower row
        private const val LETTERS = MIN_KEY
        private const val ENTER = 72f
        private const val GAP = 10f
        private const val MIN_GAP = 4f
        private const val MIN_SPACE = MIN_KEY

        /** [width] and [height] are those of the view without system insets. */
        fun of(width: Int, height: Int, density: Float): VoiceKeyboardGeometry {
            val block = minOf(width, (MAX_WIDTH_DP * density).roundToInt())
            val blockDp = block / density
            // computed for at least the narrowest width with full keys and squeezed afterwards
            val w = maxOf(blockDp, MIN_FULL_DP.toFloat())
            val scaleX = blockDp / w
            val heightDp = height / density
            val scaleY = minOf(1f, heightDp / HEIGHT_DP)
            val offsetY = maxOf(0f, (heightDp - HEIGHT_DP) / 2)

            fun x(dp: Float) = width - block + (dp * scaleX * density).roundToInt()
            fun y(dp: Float) = ((offsetY + dp * scaleY) * density).roundToInt()
            fun box(left: Float, right: Float, top: Float, boxHeight: Float) =
                Box(x(left), y(top), x(right), y(top + boxHeight))

            // upper row
            val fixed = LEFT + STATUS_GAP + DELETE_GAP + SAFE_GAP + VOICE + RIGHT
            val deleteWidth = ((w - fixed - COMFORTABLE_STATUS) / 2).coerceIn(MIN_KEY, DELETE)
            val room = w - fixed - 2 * deleteWidth
            val statusWidth = if (room >= MIN_STATUS) room else 0f
            // without the status text: how much of the nominal row does not fit
            val missing = maxOf(0f, fixed - STATUS_GAP + 2 * MIN_KEY - w)
            val gapSlack = (LEFT - MIN_LEFT) + (DELETE_GAP - MIN_DELETE_GAP) + (SAFE_GAP - MIN_SAFE_GAP)
            val squeeze = minOf(1f, missing / gapSlack)
            val deleteGap = DELETE_GAP - (DELETE_GAP - MIN_DELETE_GAP) * squeeze
            val safeGap = SAFE_GAP - (SAFE_GAP - MIN_SAFE_GAP) * squeeze
            val voiceWidth = VOICE - (missing - gapSlack).coerceIn(0f, VOICE - MIN_KEY)
            val voiceLeft = w - RIGHT - voiceWidth
            val deleteRight = voiceLeft - safeGap
            val forwardRight = deleteRight - deleteWidth - deleteGap
            val forwardLeft = forwardRight - deleteWidth
            val statusRight = if (statusWidth > 0f) forwardLeft - STATUS_GAP else forwardLeft
            val deleteTop = (UPPER_HEIGHT - KEY_HEIGHT) / 2

            // lower row: the enter key has the same middle as the voice button
            val enterWidth = minOf(ENTER, voiceWidth)
            val enterRight = w - RIGHT - (voiceWidth - enterWidth) / 2
            val spaceAtFullGaps = enterRight - enterWidth - LEFT - LETTERS - 2 * GAP
            val lowerSqueeze = ((MIN_SPACE - spaceAtFullGaps) / ((LEFT - MIN_LEFT) + 2 * (GAP - MIN_GAP)))
                .coerceIn(0f, 1f)
            val lettersLeft = LEFT - (LEFT - MIN_LEFT) * lowerSqueeze
            val gap = GAP - (GAP - MIN_GAP) * lowerSqueeze
            val spaceLeft = lettersLeft + LETTERS + gap
            val enterLeft = enterRight - enterWidth

            return VoiceKeyboardGeometry(
                status = box(statusRight - statusWidth, statusRight, 0f, UPPER_HEIGHT),
                deleteForward = box(forwardLeft, forwardRight, deleteTop, KEY_HEIGHT),
                delete = box(deleteRight - deleteWidth, deleteRight, deleteTop, KEY_HEIGHT),
                voice = box(voiceLeft, voiceLeft + voiceWidth, 0f, UPPER_HEIGHT),
                letters = box(lettersLeft, lettersLeft + LETTERS, LOWER_TOP, KEY_HEIGHT),
                space = box(spaceLeft, enterLeft - gap, LOWER_TOP, KEY_HEIGHT),
                enter = box(enterLeft, enterRight, LOWER_TOP, KEY_HEIGHT),
            )
        }
    }
}
