// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.defaultToolbarPref
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.getPinnedToolbarKeys
import helium314.keyboard.latin.utils.upgradeToolbarPrefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class XUstnoScanToolbarTest { // X prefix for the same reason as in XLinkTest
    private val context = ApplicationProvider.getApplicationContext<App>()

    @Test fun scanKeyIsInTheExpandedToolbarByDefault() {
        val entries = Defaults.PREF_TOOLBAR_KEYS.split(Separators.ENTRY)
        assertTrue(ToolbarKey.SCAN.name + Separators.KV + true in entries)
    }

    // an install from before the scan key has the toolbar saved without it: it must show up enabled
    @Test fun upgradeAddsTheScanKeyEnabledToAnOldToolbar() {
        val prefs = context.getSharedPreferences("scan_toolbar_test", Context.MODE_PRIVATE)
        val old = defaultToolbarPref.split(Separators.ENTRY).filterNot { it.startsWith(ToolbarKey.SCAN.name + Separators.KV) }
        prefs.edit()
            .clear()
            .putString(Settings.PREF_TOOLBAR_KEYS, old.joinToString(Separators.ENTRY))
            .putString(Settings.PREF_PINNED_TOOLBAR_KEYS, old.joinToString(Separators.ENTRY))
            .apply()
        assertFalse(ToolbarKey.SCAN in getEnabledToolbarKeys(prefs))

        upgradeToolbarPrefs(prefs)

        assertTrue(ToolbarKey.SCAN in getEnabledToolbarKeys(prefs))
        // pinned keys are the user's choice: the new key is there but not pinned
        assertFalse(ToolbarKey.SCAN in getPinnedToolbarKeys(prefs))
    }
}
