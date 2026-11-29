// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import java.io.IOException
import java.io.InputStream

/** A file the user picked. [size] is null when it is not known. [open] may be called more than once. */
class PickedFile(
    val name: String,
    val size: Long?,
    val open: () -> InputStream?,
)

enum class ImportOutcome {
    INSTALLED,

    /** The size is that of a model file, the content isn't. */
    DAMAGED,

    /** The name is that of a model file, the size isn't. */
    WRONG_SIZE,

    /** Neither the name nor the size fits a model file. */
    UNKNOWN,

    /** Reading the picked file or saving it failed. */
    FAILED,
}

/** [spec] is the model file the picked file was taken for, null if none. */
data class ImportResult(
    val fileName: String,
    val outcome: ImportOutcome,
    val spec: ModelFile? = null,
)

/**
 * Finds out which model file a picked file is and puts it into the [store]. A browser may rename a download,
 * so the size and then the SHA-256 (checked by the store) decide; the name only matters between equal sizes
 * and for telling what is wrong with a file.
 */
class ModelImporter(
    private val store: ModelStore,
    private val files: List<ModelFile> = ModelCatalog.files,
) {
    /** Reads up to hundreds of megabytes: not for the main thread. Doesn't throw if the file can't be read. */
    fun importFile(
        picked: PickedFile,
        onProgress: (spec: ModelFile, copied: Long) -> Unit = { _, _ -> },
    ): ImportResult {
        var current: ModelFile? = null
        try {
            val size = picked.size ?: measure(picked)
            val candidates = files.filter { it.size == size }.sortedByDescending { it.isNamed(picked.name) }
            if (candidates.isEmpty()) {
                val named = files.firstOrNull { it.isNamed(picked.name) }
                val outcome = if (named == null) ImportOutcome.UNKNOWN else ImportOutcome.WRONG_SIZE
                return ImportResult(picked.name, outcome, named)
            }
            for (spec in candidates) {
                current = spec
                val installed = open(picked).use { source ->
                    store.install(spec, source) { onProgress(spec, it) }
                }
                if (installed) return ImportResult(picked.name, ImportOutcome.INSTALLED, spec)
            }
            return ImportResult(picked.name, ImportOutcome.DAMAGED, candidates.first())
        } catch (e: Exception) {
            // a document provider may fail with IOException, SecurityException and other runtime exceptions
            return ImportResult(picked.name, ImportOutcome.FAILED, current)
        }
    }

    // Only needed without a known size. Stops once the file is longer than any model file.
    private fun measure(picked: PickedFile): Long = open(picked).use { source ->
        val limit = files.maxOf { it.size }
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (total <= limit) {
            val n = source.read(buffer)
            if (n < 0) break
            total += n
        }
        total
    }

    private fun open(picked: PickedFile): InputStream =
        picked.open() ?: throw IOException("cannot open the picked file")

    private fun ModelFile.isNamed(other: String): Boolean = name.equals(other, ignoreCase = true)
}
