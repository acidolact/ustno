// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.mic

import android.Manifest
import android.content.Context
import android.content.Intent
import helium314.keyboard.latin.permissions.PermissionsUtil

/** Microphone access of the keyboard, needed for voice input. */
object MicPermission {
    fun isGranted(context: Context): Boolean =
        PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.RECORD_AUDIO)

    /**
     * Intent that asks the user for microphone access. An input method service cannot show the system
     * request itself, so this opens [MicPermissionActivity]; it may be started from the service.
     */
    fun requestIntent(context: Context): Intent =
        Intent(context, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
