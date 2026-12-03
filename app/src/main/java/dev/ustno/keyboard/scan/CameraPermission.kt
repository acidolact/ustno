// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import helium314.keyboard.latin.permissions.PermissionsUtil

/** Camera access of the keyboard, needed only for scanning text. */
object CameraPermission {
    fun isGranted(context: Context): Boolean =
        PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.CAMERA)

    /**
     * Intent that asks the user for camera access. An input method service cannot show the system
     * request itself, so this opens [CameraPermissionActivity]; it may be started from the service.
     */
    fun requestIntent(context: Context): Intent =
        Intent(context, CameraPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
