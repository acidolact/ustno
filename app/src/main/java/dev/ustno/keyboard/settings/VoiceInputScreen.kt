// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.ustno.keyboard.asr.ImportOutcome
import dev.ustno.keyboard.asr.ImportResult
import dev.ustno.keyboard.asr.ModelCatalog
import dev.ustno.keyboard.asr.ModelStore
import dev.ustno.keyboard.mic.MicPermissionSection
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.preferences.PreferenceCategory

// opened in the browser: the keyboard itself has no network access
private const val DOWNLOAD_PAGE =
    "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28/tree/main"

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
                MicPermissionSection()
                ModelSection()
            }
        }
    }
}

@Composable
private fun ModelSection() {
    val context = LocalContext.current
    val store = remember { ModelStore(context.applicationContext) }
    val state by ModelImportController.state.collectAsState()
    // read again whenever the import state changes; only looks at the file sizes
    val installed = ModelCatalog.files.map { store.isInstalled(it) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        ModelImportController.start(context, uris)
    }
    fun startOrExplain(start: () -> Unit) {
        try {
            start()
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.ustno_model_no_app, Toast.LENGTH_LONG).show()
        }
    }

    PreferenceCategory(stringResource(R.string.ustno_model_category))
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val ready = installed.all { it }
        Text(
            text = stringResource(if (ready) R.string.ustno_model_ready else R.string.ustno_model_not_ready),
            color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
        )
        ModelCatalog.files.forEachIndexed { index, spec ->
            Column {
                Text(spec.name)
                Text(
                    text = stringResource(
                        if (installed[index]) R.string.ustno_model_file_installed
                        else R.string.ustno_model_file_missing,
                        Formatter.formatShortFileSize(context, spec.size),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (state.running) ImportProgress(state)
        state.results.forEach { ResultMessage(it) }
        val names = ModelCatalog.files.joinToString(", ") { it.name }
        Text(
            text = stringResource(R.string.ustno_model_hint, names),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = { startOrExplain { picker.launch(arrayOf("*/*")) } },
            enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.ustno_model_choose)) }
        OutlinedButton(
            onClick = {
                startOrExplain { context.startActivity(Intent(Intent.ACTION_VIEW, DOWNLOAD_PAGE.toUri())) }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.ustno_model_download_page)) }
    }
}

@Composable
private fun ImportProgress(state: ModelImportState) {
    val progress = state.progress
    val number = (state.results.size + 1).coerceAtMost(state.total)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.ustno_model_progress, number, state.total))
        if (progress == null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else if (progress.percent < 100) {
            Text(stringResource(R.string.ustno_model_copying, progress.spec.name, progress.percent))
            LinearProgressIndicator(progress = { progress.percent / 100f }, modifier = Modifier.fillMaxWidth())
        } else {
            Text(stringResource(R.string.ustno_model_checking, progress.spec.name))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ResultMessage(result: ImportResult) {
    val context = LocalContext.current
    val specName = result.spec?.name.orEmpty()
    val text = when (result.outcome) {
        ImportOutcome.INSTALLED -> stringResource(R.string.ustno_model_result_installed, result.fileName, specName)
        ImportOutcome.DAMAGED -> stringResource(R.string.ustno_model_result_damaged, result.fileName, specName)
        ImportOutcome.WRONG_SIZE -> stringResource(R.string.ustno_model_result_wrong_size, result.fileName, specName)
        ImportOutcome.UNKNOWN -> stringResource(R.string.ustno_model_result_unknown, result.fileName)
        ImportOutcome.FAILED -> stringResource(
            R.string.ustno_model_result_failed,
            result.fileName,
            Formatter.formatShortFileSize(context, ModelCatalog.totalBytes),
        )
    }
    Text(
        text = text,
        color = if (result.outcome == ImportOutcome.INSTALLED) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}
