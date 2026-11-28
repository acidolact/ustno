// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class XUstnoIdentityTest { // X prefix for the same reason as in XLinkTest
    private val isDebugBuild = BuildConfig.BUILD_TYPE == "debug" || BuildConfig.BUILD_TYPE == "debugNoMinify"

    @Test fun applicationId() {
        val context = ApplicationProvider.getApplicationContext<App>()
        val expected = if (isDebugBuild) "dev.ustno.keyboard.debug" else "dev.ustno.keyboard"
        assertEquals(expected, context.packageName)
    }

    @Test fun providerAuthoritiesFollowApplicationId() {
        val context = ApplicationProvider.getApplicationContext<App>()
        assertEquals(context.packageName + ".clipprovider", context.getString(R.string.clipboard_provider_authority))
        assertEquals(context.packageName + ".provider", context.getString(R.string.gesture_data_provider_authority))
    }

    @Test fun appName() {
        val suffix = if (isDebugBuild) " debug" else ""
        assertEquals("Ustno Keyboard$suffix", appNameFor(Locale.ENGLISH))
        assertEquals("Ustno Keyboard$suffix", appNameFor(Locale.GERMAN))
        assertEquals("Устно Клавиатура$suffix", appNameFor(Locale("ru", "RU")))
    }

    private fun appNameFor(locale: Locale): String {
        val context = ApplicationProvider.getApplicationContext<App>()
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config).getString(R.string.english_ime_name)
    }
}
