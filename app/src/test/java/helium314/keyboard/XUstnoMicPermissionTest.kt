// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import dev.ustno.keyboard.mic.MicPermission
import dev.ustno.keyboard.mic.MicPermissionActivity
import dev.ustno.keyboard.mic.shouldOpenAppSettings
import helium314.keyboard.latin.App
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class XUstnoMicPermissionTest { // X prefix for the same reason as in XLinkTest
    private val context = ApplicationProvider.getApplicationContext<App>()

    @Test fun appSettingsOnlyWhenTheSystemDidNotAsk() {
        assertTrue(shouldOpenAppSettings(granted = false, rationaleBefore = false, rationaleAfter = false))
        // first denial
        assertFalse(shouldOpenAppSettings(granted = false, rationaleBefore = false, rationaleAfter = true))
        // the denial that makes it permanent
        assertFalse(shouldOpenAppSettings(granted = false, rationaleBefore = true, rationaleAfter = false))
        // dialog dismissed after an earlier denial
        assertFalse(shouldOpenAppSettings(granted = false, rationaleBefore = true, rationaleAfter = true))
        assertFalse(shouldOpenAppSettings(granted = true, rationaleBefore = false, rationaleAfter = false))
        assertFalse(shouldOpenAppSettings(granted = true, rationaleBefore = true, rationaleAfter = false))
    }

    @Test fun isGrantedFollowsThePermission() {
        assertFalse(MicPermission.isGranted(context))
        shadowOf(context).grantPermissions(Manifest.permission.RECORD_AUDIO)
        assertTrue(MicPermission.isGranted(context))
    }

    @Test fun requestIntentCanBeStartedFromAService() {
        val intent = MicPermission.requestIntent(context)
        assertEquals(MicPermissionActivity::class.java.name, intent.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun activityAsksForTheMicrophone() {
        val activity = Robolectric.buildActivity(MicPermissionActivity::class.java).setup().get()
        val request = assertNotNull(shadowOf(activity).lastRequestedPermission)
        assertContentEquals(arrayOf(Manifest.permission.RECORD_AUDIO), request.requestedPermissions)
        assertFalse(activity.isFinishing)
    }

    @Test fun activityClosesWhenAlreadyGranted() {
        shadowOf(context).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val activity = Robolectric.buildActivity(MicPermissionActivity::class.java).create().get()
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).lastRequestedPermission)
    }

    @Suppress("DEPRECATION")
    @Test fun activityOpensAppSettingsWhenDeniedWithoutAsking() {
        val controller = Robolectric.buildActivity(MicPermissionActivity::class.java).setup()
        val request = assertNotNull(shadowOf(controller.get()).lastRequestedPermission)
        // the result must also arrive after a rotation or folding
        controller.recreate()
        val activity = controller.get()
        activity.onRequestPermissionsResult(
            request.requestCode,
            arrayOf(Manifest.permission.RECORD_AUDIO),
            intArrayOf(PackageManager.PERMISSION_DENIED),
        )
        val started = generateSequence { shadowOf(activity).nextStartedActivity }.toList()
        val settings = started.single { it.action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS }
        assertEquals("package:${context.packageName}", settings.dataString)
        assertTrue(activity.isFinishing)
    }
}
