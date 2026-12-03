// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import dev.ustno.keyboard.mic.shouldOpenAppSettings

/**
 * Invisible activity that shows the system request for camera access and closes itself.
 * If the system no longer asks, it opens the app's page in the system settings instead.
 */
class CameraPermissionActivity : ComponentActivity() {
    private var rationaleBefore = false

    private val request = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (shouldOpenAppSettings(granted, rationaleBefore, isRationaleDue())) openAppSettings()
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (CameraPermission.isGranted(this)) {
            finish()
        } else if (savedInstanceState == null) {
            rationaleBefore = isRationaleDue()
            request.launch(Manifest.permission.CAMERA)
        } else {
            // recreated while the request is open (rotation, folding): its result is still to come
            rationaleBefore = savedInstanceState.getBoolean(STATE_RATIONALE_BEFORE)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_RATIONALE_BEFORE, rationaleBefore)
    }

    private fun isRationaleDue() =
        ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // a device without this settings page: nothing else can be offered
        }
    }

    private companion object {
        const val STATE_RATIONALE_BEFORE = "rationale_before"
    }
}
