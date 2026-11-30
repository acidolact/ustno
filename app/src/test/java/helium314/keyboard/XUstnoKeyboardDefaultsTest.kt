// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.settings.findIndexOfDefaultSetting
import helium314.keyboard.latin.utils.FoldableUtils
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class XUstnoKeyboardDefaultsTest { // X prefix for the same reason as in XLinkTest
    private val prefs = ApplicationProvider.getApplicationContext<App>()
        .getSharedPreferences("keyboard defaults", Context.MODE_PRIVATE)

    private val bothStates = listOf(false, true)

    @BeforeTest fun nothingIsChosen() {
        prefs.edit { clear() }
    }

    @Test fun heightIs63PercentInEveryPosition() {
        for (landscape in bothStates) for (folded in bothStates)
            assertEquals(0.63f, Settings.readHeightScale(prefs, landscape, folded))
    }

    @Test fun aChosenHeightIsKept() {
        val key = createPrefKeyForBooleanSettings(
            Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, findIndexOfDefaultSetting(false, false), 2
        )
        prefs.edit { putFloat(key, 1.2f) }
        assertEquals(1.2f, Settings.readHeightScale(prefs, false, false))
        assertEquals(0.63f, Settings.readHeightScale(prefs, true, false))
    }

    // the test device is no foldable
    @Test fun otherPhonesAreNotSplit() {
        assertEquals(false, FoldableUtils.isFoldable)
        for (landscape in bothStates) for (folded in bothStates)
            assertEquals(false, Settings.readSplitKeyboardEnabled(prefs, landscape, folded))
    }

    @Test fun aChosenSplitIsKept() {
        prefs.edit { putBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD, true) }
        assertEquals(true, Settings.readSplitKeyboardEnabled(prefs, false, false))
        assertEquals(false, Settings.readSplitKeyboardEnabled(prefs, true, false))
    }

    @Test fun onlyTheInnerScreenOfAFoldableIsSplit() {
        assertEquals(true, Defaults.PREF_ENABLE_SPLIT_KEYBOARD(folded = false, foldable = true))
        assertEquals(false, Defaults.PREF_ENABLE_SPLIT_KEYBOARD(folded = true, foldable = true))
        assertEquals(false, Defaults.PREF_ENABLE_SPLIT_KEYBOARD(folded = false, foldable = false))
        assertEquals(false, Defaults.PREF_ENABLE_SPLIT_KEYBOARD(folded = true, foldable = false))
    }
}
