// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences
import android.os.SystemClock
import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.delay

/**
 * A picture of the keyboard as it looks with the current settings. [overrides] are float preference values (key to
 * value) which are shown instead of the saved ones, so a dialog can show its sliders before the user confirms.
 * [isDialog] must be true for a preview inside a dialog (the pinned panel hides then).
 */
@Composable
fun KeyboardPreview(
    modifier: Modifier = Modifier,
    overrides: Map<String, Float> = emptyMap(),
    isDialog: Boolean = false,
    showModeSwitcher: Boolean = false,
) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.prefs() }
    var prefsVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        // the listener is referenced from onDispose, otherwise SharedPreferences (which holds listeners weakly) may drop it
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> prefsVersion++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (isDialog) {
        DisposableEffect(Unit) {
            KeyboardPreviewState.dialogs++
            onDispose { KeyboardPreviewState.dialogs-- }
        }
    }
    val mode = KeyboardPreviewState.mode
    var result by remember { mutableStateOf<PreviewResult?>(null) }
    val lastBuild = remember { longArrayOf(0L) }
    Column(modifier.fillMaxWidth()) {
        if (showModeSwitcher) PreviewModeSwitcher()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widthPx = constraints.maxWidth
            val overridesSnapshot = overrides.toMap()
            LaunchedEffect(widthPx, overridesSnapshot, mode, prefsVersion) {
                // at most about ten builds per second, also while a slider is dragged
                val wait = 100L - (SystemClock.elapsedRealtime() - lastBuild[0])
                if (result != null && wait > 0) delay(wait)
                result = KeyboardPreviewBuilder.build(ctx, widthPx, overridesSnapshot, mode)
                lastBuild[0] = SystemClock.elapsedRealtime()
            }
            val current = result
            if (current != null) {
                // a new view for every result: KeyboardView keeps colors and backgrounds from its creation
                key(current) {
                    val density = LocalDensity.current
                    val values = current.values
                    val keyboard = current.keyboard
                    Box(
                        Modifier.fillMaxWidth().background(Color(values.mColors.get(ColorType.MAIN_BACKGROUND))),
                        contentAlignment = if (values.mOneHandedModeEnabled && values.mOneHandedModeGravity == Gravity.RIGHT)
                            Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        AndroidView(
                            factory = { PreviewKeyboardView.create(current) },
                            modifier = Modifier.size(
                                with(density) { keyboard.mOccupiedWidth.toDp() },
                                with(density) { keyboard.mOccupiedHeight.toDp() },
                            ),
                            onRelease = { it.deallocateMemory() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewModeSwitcher() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        PreviewMode.entries.forEach { mode ->
            if (mode != PreviewMode.FOLDED || FoldableUtils.isFoldable) {
                val selected = KeyboardPreviewState.mode == mode
                TextButton(onClick = { KeyboardPreviewState.mode = mode }) {
                    Text(
                        text = stringResource(mode.labelRes),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
