// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.ustno.keyboard.mic.MicPermissionSection
import dev.ustno.keyboard.voice.PREF_VOICE_KEYBOARD
import dev.ustno.keyboard.voice.PREF_VOICE_KEYBOARD_DEFAULT
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.preferences.SwitchPreference

@Composable
fun VoiceInputScreen(onClickBack: () -> Unit) {
    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.ustno_voice_input),
        settings = emptyList(),
    ) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) { innerPadding ->
            Column(
                Modifier.verticalScroll(rememberScrollState()).then(Modifier.padding(innerPadding))
            ) {
                SwitchPreference(
                    name = stringResource(R.string.ustno_voice_keyboard_setting),
                    key = PREF_VOICE_KEYBOARD,
                    default = PREF_VOICE_KEYBOARD_DEFAULT,
                    description = stringResource(R.string.ustno_voice_keyboard_setting_summary),
                )
                MicPermissionSection()
            }
        }
    }
}
