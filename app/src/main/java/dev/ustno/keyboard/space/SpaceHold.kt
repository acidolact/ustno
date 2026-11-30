// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import kotlin.math.abs

/**
 * One press of the space key while "hold the space bar to move the cursor" is on. Tells a press which is
 * still (a tap or a hold) from a swipe, and follows the finger once the cursor mode has begun. Used by the
 * space bar of the letters and by the one of the voice keyboard. Coordinates are pixels.
 *
 * [stepPx] is the way of the finger which counts as one step, for the cursor and for swipes.
 */
class SpaceHold(private val stepPx: Int) {
    enum class Phase {
        /** Not pressed, or the setting is off. */
        IDLE,

        /** The finger has hardly moved: letting go types a space, staying starts the cursor mode. */
        PENDING,

        /** The finger has moved away before the hold time was over. */
        SWIPE,

        /** Held long enough: moving left and right moves the cursor, letting go types nothing. */
        CURSOR,
    }

    var phase = Phase.IDLE
        private set

    private var downX = 0
    private var downY = 0
    private var lastX = 0

    /** Where the finger was when the cursor last followed it. */
    private var anchorX = 0
    private var slopX = 0
    private var slopY = 0

    /**
     * The key goes down. A swipe which moves the cursor anyway starts after one step, so that single
     * characters can still be swiped over. Other swipes need more, a finger rolls a little while it holds.
     */
    fun down(x: Int, y: Int, horizontalSwipeMovesCursor: Boolean, verticalSwipeMovesCursor: Boolean) {
        phase = Phase.PENDING
        downX = x
        downY = y
        lastX = x
        slopX = stepPx * if (horizontalSwipeMovesCursor) 1 else SLOP_STEPS
        slopY = stepPx * if (verticalSwipeMovesCursor) 1 else SLOP_STEPS
    }

    /** The finger is at [x], [y] now. Returns the phase after this move. */
    fun move(x: Int, y: Int): Phase {
        lastX = x
        if (phase == Phase.PENDING && (abs(x - downX) >= slopX || abs(y - downY) >= slopY)) phase = Phase.SWIPE
        return phase
    }

    /** The hold time is over. True if the cursor mode begins now. */
    fun hold(): Boolean {
        if (phase != Phase.PENDING) return false
        phase = Phase.CURSOR
        anchorX = lastX
        return true
    }

    /** Whole steps the finger is ahead of the cursor, negative to the left. */
    fun cursorSteps(): Int = if (phase == Phase.CURSOR) (lastX - anchorX) / stepPx else 0

    /** The cursor has followed by [steps]. */
    fun consume(steps: Int) {
        anchorX += steps * stepPx
    }

    /**
     * True for a swipe which has gone at least [minSteps] steps, more sideways than up or down. [dx] and
     * [dy] are measured from where the swipe is counted from.
     */
    fun isLongSidewaysSwipe(dx: Int, dy: Int, minSteps: Int): Boolean =
        phase == Phase.SWIPE && abs(dx) >= minSteps * stepPx && abs(dx) > abs(dy)

    /** The press is over. True if it was in the cursor mode. */
    fun end(): Boolean {
        val cursor = phase == Phase.CURSOR
        phase = Phase.IDLE
        return cursor
    }

    private companion object {
        const val SLOP_STEPS = 2
    }
}
