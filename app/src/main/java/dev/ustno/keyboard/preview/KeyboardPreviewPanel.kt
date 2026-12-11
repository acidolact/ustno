// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R

/**
 * Keyboard preview pinned to the bottom of a settings screen, collapsible. [screen] names the screen for remembering
 * the state (in memory only), [expandedByDefault] is the state before the user has changed it.
 */
@Composable
fun KeyboardPreviewPanel(screen: String, expandedByDefault: Boolean) {
    val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
    if (KeyboardPreviewState.dialogs > 0) {
        // a dialog shows its own preview; keep the space of the system bar so the list does not jump
        Spacer(Modifier.windowInsetsPadding(bottomInsets))
    } else {
        val expanded = KeyboardPreviewState.isExpanded(screen, expandedByDefault)
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.windowInsetsPadding(bottomInsets)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { KeyboardPreviewState.setExpanded(screen, !expanded) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ustno_preview_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = null,
                        modifier = Modifier.rotate(if (expanded) -90f else 90f),
                    )
                }
                if (expanded) KeyboardPreview(showModeSwitcher = true)
            }
        }
    }
}
