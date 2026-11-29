// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.mic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import helium314.keyboard.latin.R

/** Settings block that shows whether the keyboard may use the microphone and lets the user allow it. */
@Composable
fun MicPermissionSection() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(MicPermission.isGranted(context)) }
    // runs again after the request or the system settings are closed
    LifecycleResumeEffect(Unit) {
        granted = MicPermission.isGranted(context)
        onPauseOrDispose { }
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.ustno_mic_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(if (granted) R.string.ustno_mic_granted else R.string.ustno_mic_not_granted),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!granted) {
            Text(stringResource(R.string.ustno_mic_hint), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { context.startActivity(MicPermission.requestIntent(context)) }) {
                Text(stringResource(R.string.ustno_mic_allow))
            }
        }
    }
}
