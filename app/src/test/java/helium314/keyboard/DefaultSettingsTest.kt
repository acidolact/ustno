// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.utils.ToolbarKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DefaultSettingsTest {
    @Test fun numberRowIsShownByDefault() {
        assertTrue(Defaults.PREF_SHOW_NUMBER_ROW)
    }

    @Test fun keysVibrateByDefault() {
        assertTrue(Defaults.PREF_VIBRATE_ON)
    }

    // hold moves the cursor, a quick swipe switches the language
    @Test fun spaceBarGesturesByDefault() {
        assertTrue(Defaults.PREF_SPACE_HOLD_CURSOR)
        assertEquals(KeyboardActionListener.SwipeAction.SWITCH_LANGUAGE.name, Defaults.PREF_SPACE_HORIZONTAL_SWIPE)
        assertEquals(KeyboardActionListener.SwipeAction.NONE.name, Defaults.PREF_SPACE_VERTICAL_SWIPE)
        assertFalse(Defaults.PREF_SPACE_TO_CHANGE_LANG)
    }

    @Test fun keyBordersAreEnabledByDefault() {
        assertTrue(Defaults.PREF_THEME_KEY_BORDERS)
    }

    // the microphone on the strip is the push-to-talk button, not a pinned toolbar key
    @Test fun noToolbarKeyIsPinnedByDefault() {
        val enabled = Defaults.PREF_PINNED_TOOLBAR_KEYS.split(Separators.ENTRY)
            .filter { it.endsWith(Separators.KV + true) }
        assertEquals(emptyList(), enabled)
    }

    @Test fun allToolbarKeysCanStillBePinned() {
        val names = Defaults.PREF_PINNED_TOOLBAR_KEYS.split(Separators.ENTRY)
            .map { it.substringBefore(Separators.KV) }
        assertEquals(ToolbarKey.entries.filterNot { it == ToolbarKey.CLOSE_HISTORY }.map { it.name }, names)
    }

    @Test fun voiceKeyStaysInExpandedToolbar() {
        val entries = Defaults.PREF_TOOLBAR_KEYS.split(Separators.ENTRY)
        assertTrue(ToolbarKey.VOICE.name + Separators.KV + true in entries)
    }
}
