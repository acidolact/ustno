// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import dev.ustno.keyboard.hide.HideHandleView
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class XUstnoHideHandleTest { // X prefix for the same reason as in XLinkTest
    private fun hides(dx: Float, dy: Float) = HideHandleView.hides(dx, dy, 10)

    @Test fun aTapHides() {
        assertTrue(hides(0f, 0f))
        assertTrue(hides(-10f, 10f))
    }

    @Test fun aDragDownwardsHides() {
        assertTrue(hides(0f, 40f))
        assertTrue(hides(30f, 40f))
    }

    @Test fun otherDragsDoNothing() {
        assertFalse(hides(0f, -40f))
        assertFalse(hides(40f, 0f))
        assertFalse(hides(40f, 20f))
    }
}
