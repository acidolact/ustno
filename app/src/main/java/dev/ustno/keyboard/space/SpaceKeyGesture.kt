// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.space

import dev.ustno.keyboard.voice.Schedule
import kotlin.math.abs

/** The settings of the space bar which matter for one press. */
data class SpaceKeySettings(
    val holdMovesCursor: Boolean,
    val holdPicksInputMethod: Boolean,
    val horizontalMovesCursor: Boolean,
    val horizontalSwitchesLanguage: Boolean,
    val verticalMovesCursor: Boolean,
    /** Whether a swipe in either direction has an action. */
    val swipes: Boolean,
    /** The long press time of the keyboard. */
    val longPressMs: Long,
)

/** What a [SpaceKeyGesture] can make happen. */
interface SpaceKeyActions {
    fun settings(): SpaceKeySettings

    /** Types a space. */
    fun tap()

    fun cursorMode(active: Boolean)

    /** Moves the cursor by [steps]. False if that was not possible. */
    fun moveCursor(steps: Int): Boolean

    /** A swipe of [steps] for the language. True once the language has been switched for them. */
    fun slideLanguage(steps: Int): Boolean

    fun endSwipe()

    /** True if the list of input methods has been opened. */
    fun pickInputMethod(): Boolean
}

/**
 * The gestures of a space bar which is not part of a keyboard layout, like the one of the voice keyboard.
 * It follows the rules of the space bar of the letters (see PointerTracker): a tap types a space, a hold
 * moves the cursor, a quick swipe does what the swipe settings say. Of the vertical swipe actions none
 * apply here. Main thread only.
 */
class SpaceKeyGesture(
    private val stepPx: Int,
    private val schedule: Schedule,
    private val actions: SpaceKeyActions,
) {
    private val hold = SpaceHold(stepPx)

    /** Null while the key is not pressed. */
    private var press: SpaceKeySettings? = null

    /** Where a swipe is counted from. */
    private var startX = 0
    private var startY = 0
    private var swiping = false
    private var vertical = false
    private var cancelLongPress: (() -> Unit)? = null

    fun press(x: Int, y: Int) {
        cancel()
        val settings = actions.settings()
        press = settings
        startX = x
        startY = y
        if (settings.holdMovesCursor)
            hold.down(x, y, settings.horizontalMovesCursor, settings.verticalMovesCursor)
        val delay = when {
            settings.holdMovesCursor -> settings.longPressMs
            // as long as HeliBoard waits on the space bar of the letters
            settings.holdPicksInputMethod -> settings.longPressMs * 3 / 2
            else -> return
        }
        cancelLongPress = schedule(delay) { onLongPress() }
    }

    fun move(x: Int, y: Int) {
        val settings = press ?: return
        when (hold.move(x, y)) {
            SpaceHold.Phase.PENDING -> return
            SpaceHold.Phase.CURSOR -> {
                val steps = hold.cursorSteps()
                if (steps != 0 && actions.moveCursor(steps)) hold.consume(steps)
                return
            }
            SpaceHold.Phase.SWIPE, SpaceHold.Phase.IDLE -> Unit
        }
        val dx = x - startX
        val dy = y - startY
        if (!swiping) {
            if (!settings.swipes && !settings.holdMovesCursor) return
            if (abs(dx) < stepPx && abs(dy) < stepPx) return
            swiping = true
            vertical = abs(dy) > abs(dx)
            stopTimer()
        }
        if (vertical) return
        val steps = dx / stepPx
        if (steps == 0) return
        val done = when {
            settings.horizontalMovesCursor -> actions.moveCursor(steps)
            settings.horizontalSwitchesLanguage -> actions.slideLanguage(steps)
            else -> false
        }
        if (done) startX += steps * stepPx
    }

    /** The finger goes up. */
    fun release() {
        if (press == null) return
        val tap = !swiping && hold.phase != SpaceHold.Phase.CURSOR
        finish()
        if (tap) actions.tap()
    }

    /** The touch or the key goes away: nothing gets typed. Safe to call at any time. */
    fun cancel() {
        if (press != null) finish()
    }

    private fun finish() {
        stopTimer()
        press = null
        val swiped = swiping
        swiping = false
        if (hold.end()) actions.cursorMode(false) else if (swiped) actions.endSwipe()
    }

    private fun onLongPress() {
        cancelLongPress = null
        val settings = press ?: return
        if (hold.hold()) actions.cursorMode(true)
        // without a list to pick from, letting go still types a space
        else if (settings.holdPicksInputMethod && actions.pickInputMethod()) finish()
    }

    private fun stopTimer() {
        cancelLongPress?.invoke()
        cancelLongPress = null
    }
}
