// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanLayoutTest {
    @Test
    fun narrowPanelHasTheActionsBelow() {
        // a phone in portrait: 412 dp at density 2.625 = 1081 px
        assertFalse(ScanLayout.isWide(1081, 2.625f))
        assertFalse(ScanLayout.isWide(1039, 2f)) // 519.5 dp
    }

    @Test
    fun widePanelHasTheListOnTheSide() {
        assertTrue(ScanLayout.isWide(1040, 2f)) // exactly 520 dp
        assertTrue(ScanLayout.isWide(2232, 2.625f)) // a phone in landscape
        assertTrue(ScanLayout.isWide(1812, 2.625f)) // an unfolded Fold, 690 dp
    }

    @Test
    fun unknownDensityIsNarrow() {
        assertFalse(ScanLayout.isWide(2000, 0f))
    }

    @Test
    fun phoneInLandscapeGetsTheWholeScreen() {
        assertTrue(ScanLayout.coversWholeScreen(landscape = true, smallestWidthDp = 411))
    }

    @Test
    fun portraitAndUnfoldedFoldKeepTheKeyboardPlace() {
        assertFalse(ScanLayout.coversWholeScreen(landscape = false, smallestWidthDp = 411))
        assertFalse(ScanLayout.coversWholeScreen(landscape = true, smallestWidthDp = 690))
        assertFalse(ScanLayout.coversWholeScreen(landscape = false, smallestWidthDp = 690))
    }

    @Test
    fun portraitHeightIsTheKeyboardWithoutTheHandle() {
        assertEquals(800, ScanLayout.portraitHeight(keyboardHeightPx = 900, handleHeightPx = 100, density = 2f))
    }

    @Test
    fun portraitHeightHasAMinimum() {
        assertEquals(480, ScanLayout.portraitHeight(keyboardHeightPx = 300, handleHeightPx = 50, density = 2f))
        assertEquals(480, ScanLayout.portraitHeight(keyboardHeightPx = 0, handleHeightPx = 0, density = 2f))
    }

    @Test
    fun hintFollowsTheState() {
        assertEquals(ScanHint.AIM, ScanHint.of(frozen = false, recognizing = false, failed = false, blocks = 0, picked = 0))
        assertEquals(ScanHint.AIM, ScanHint.of(frozen = false, recognizing = false, failed = false, blocks = 3, picked = 0))
        assertEquals(ScanHint.PICKED, ScanHint.of(frozen = false, recognizing = false, failed = false, blocks = 3, picked = 1))
        assertEquals(ScanHint.RECOGNIZING, ScanHint.of(frozen = true, recognizing = true, failed = false, blocks = 0, picked = 0))
        assertEquals(ScanHint.NOTHING_FOUND, ScanHint.of(frozen = true, recognizing = false, failed = false, blocks = 0, picked = 0))
        assertEquals(ScanHint.FROZEN_PICK, ScanHint.of(frozen = true, recognizing = false, failed = false, blocks = 2, picked = 0))
        assertEquals(ScanHint.FROZEN_PICKED, ScanHint.of(frozen = true, recognizing = false, failed = false, blocks = 2, picked = 1))
        assertEquals(ScanHint.ERROR, ScanHint.of(frozen = true, recognizing = false, failed = true, blocks = 0, picked = 0))
    }
}
