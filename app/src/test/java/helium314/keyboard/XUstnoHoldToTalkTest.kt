// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import dev.ustno.keyboard.voice.HoldToTalkListener
import helium314.keyboard.latin.App
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class XUstnoHoldToTalkTest { // X prefix for the same reason as in XLinkTest
    private val context = ApplicationProvider.getApplicationContext<App>()
    private val calls = mutableListOf<String>()
    private var clicks = 0
    private var interceptionDisallowed = false

    private val parent = object : FrameLayout(context) {
        override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            interceptionDisallowed = disallowIntercept
            super.requestDisallowInterceptTouchEvent(disallowIntercept)
        }
    }

    private val button = View(context).also {
        it.setOnClickListener { clicks++ }
        it.setOnLongClickListener { calls.add("long click") }
        it.setOnTouchListener(HoldToTalkListener(
            onPress = { calls.add("press") },
            onRelease = { calls.add("release") },
            onCancel = { calls.add("cancel") },
            feedback = {},
        ))
        parent.addView(it)
    }

    private fun touch(action: Int, x: Float = 1f) {
        val event = MotionEvent.obtain(0L, 0L, action, x, 1f, 0)
        assertTrue(button.dispatchTouchEvent(event))
        event.recycle()
    }

    @Test fun downAndUpArePressAndRelease() {
        touch(MotionEvent.ACTION_DOWN)
        assertTrue(interceptionDisallowed)
        assertTrue(button.isPressed)
        touch(MotionEvent.ACTION_UP)
        assertFalse(button.isPressed)
        assertEquals(listOf("press", "release"), calls)
        assertEquals(0, clicks)
    }

    @Test fun leavingTheButtonDoesNotCancel() {
        touch(MotionEvent.ACTION_DOWN)
        touch(MotionEvent.ACTION_MOVE, x = -500f)
        assertEquals(listOf("press"), calls)
        touch(MotionEvent.ACTION_UP, x = -500f)
        assertEquals(listOf("press", "release"), calls)
    }

    @Test fun cancelledTouchCancels() {
        touch(MotionEvent.ACTION_DOWN)
        touch(MotionEvent.ACTION_CANCEL)
        assertFalse(button.isPressed)
        assertEquals(listOf("press", "cancel"), calls)
    }
}
