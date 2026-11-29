// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.settings

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import dev.ustno.keyboard.asr.ImportResult
import dev.ustno.keyboard.asr.ModelFile
import dev.ustno.keyboard.asr.ModelImporter
import dev.ustno.keyboard.asr.ModelStore
import dev.ustno.keyboard.asr.PickedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The model file being copied. At 100 percent its checksum is being verified. */
data class ModelImportProgress(val spec: ModelFile, val percent: Int)

/** [results] belong to the running import or, once [running] is false, to the last one. */
data class ModelImportState(
    val running: Boolean = false,
    val total: Int = 0,
    val progress: ModelImportProgress? = null,
    val results: List<ImportResult> = emptyList(),
)

/**
 * Runs the import independently of any screen, so leaving the screen or rotating the phone doesn't touch it.
 */
object ModelImportController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow(ModelImportState())
    val state: StateFlow<ModelImportState> = mutableState.asStateFlow()

    /** Call on the main thread with the files from the system picker. Ignored while an import is running. */
    fun start(context: Context, uris: List<Uri>) {
        if (uris.isEmpty() || mutableState.value.running) return
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        mutableState.value = ModelImportState(running = true, total = uris.size)
        // The access granted by the picker may end with the settings activity, a persisted one doesn't.
        // Not every provider offers that.
        val persisted = uris.filter {
            runCatching { resolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
        }
        scope.launch {
            try {
                val importer = ModelImporter(ModelStore(appContext))
                uris.forEach { uri ->
                    val result = importer.importFile(pickedFile(resolver, uri)) { spec, copied ->
                        val percent = (copied * 100 / spec.size).coerceAtMost(100L).toInt()
                        mutableState.update { it.copy(progress = ModelImportProgress(spec, percent)) }
                    }
                    mutableState.update { it.copy(progress = null, results = it.results + result) }
                }
            } finally {
                persisted.forEach {
                    runCatching { resolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                }
                mutableState.update { it.copy(running = false, progress = null) }
            }
        }
    }

    private fun pickedFile(resolver: ContentResolver, uri: Uri): PickedFile {
        var name: String? = null
        var size: Long? = null
        // if the provider fails here, the name comes from the address and the size from reading the file
        runCatching {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            resolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use
                name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    .takeIf { it >= 0 }
                    ?.let { cursor.getString(it) }
                size = cursor.getColumnIndex(OpenableColumns.SIZE)
                    .takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { cursor.getLong(it) }
                    ?.takeIf { it > 0 }
            }
        }
        return PickedFile(name ?: uri.lastPathSegment.orEmpty(), size) { resolver.openInputStream(uri) }
    }
}
