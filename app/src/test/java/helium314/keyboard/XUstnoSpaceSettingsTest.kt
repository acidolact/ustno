// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.settings.Settings
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class XUstnoSpaceSettingsTest { // X prefix for the same reason as in XLinkTest
    private val prefs = ApplicationProvider.getApplicationContext<App>()
        .getSharedPreferences("space", Context.MODE_PRIVATE)

    private fun holdMovesCursor() = Settings.readSpaceHoldMovesCursor(prefs)

    @Test fun holdingMovesTheCursorByDefault() {
        assertTrue(holdMovesCursor())
    }

    @Test fun aLongPressChosenForTheInputMethodsIsKept() {
        prefs.edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, true) }
        assertFalse(holdMovesCursor())
    }

    @Test fun aLongPressTurnedOffLeavesRoomForTheCursor() {
        prefs.edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        assertTrue(holdMovesCursor())
    }

    @Test fun theChoiceForTheCursorCounts() {
        prefs.edit {
            putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, true)
            putBoolean(Settings.PREF_SPACE_HOLD_CURSOR, true)
        }
        assertTrue(holdMovesCursor())
        prefs.edit {
            putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false)
            putBoolean(Settings.PREF_SPACE_HOLD_CURSOR, false)
        }
        assertFalse(holdMovesCursor())
    }
}
