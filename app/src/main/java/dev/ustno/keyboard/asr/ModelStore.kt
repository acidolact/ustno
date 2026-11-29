// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * The model files on the phone. The keyboard has no network access: the files come in as streams.
 * A file gets its final name only after its size and SHA-256 matched the catalog.
 */
class ModelStore(
    private val root: File,
    private val required: List<ModelFile> = ModelCatalog.files,
) {
    // Not backed up: the model is far over the backup limit, and restoring the settings replaces filesDir.
    constructor(context: Context) : this(File(context.noBackupFilesDir, ModelCatalog.MODEL_DIR))

    fun fileFor(spec: ModelFile): File = File(root, spec.name)

    // Cheap enough for the main thread, so only the size is compared: SHA-256 was checked by install().
    fun isInstalled(spec: ModelFile): Boolean {
        val file = fileFor(spec)
        return file.isFile && file.length() == spec.size
    }

    fun isReady(): Boolean = required.all { isInstalled(it) }

    /**
     * Copies [source] into the store as [spec]. Returns false and keeps what was there before if the content
     * isn't exactly that file. Reads and hashes up to hundreds of megabytes: not for the main thread.
     * The caller closes [source]. [onProgress] gets the number of bytes copied so far.
     */
    fun install(
        spec: ModelFile,
        source: InputStream,
        onProgress: (copied: Long) -> Unit = {},
    ): Boolean = synchronized(LOCK) { installLocked(spec, source, onProgress) }

    private fun installLocked(spec: ModelFile, source: InputStream, onProgress: (Long) -> Unit): Boolean {
        if (!root.isDirectory && !root.mkdirs()) throw IOException("cannot create ${root.path}")
        val part = File(root, spec.name + PART)
        try {
            part.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var copied = 0L
                // stops as soon as the source turns out to be longer than the expected file
                while (copied <= spec.size) {
                    val n = source.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    copied += n
                    onProgress(copied)
                }
            }
            if (!Checksum.matches(part, spec.sha256, spec.size)) return false
            if (!part.renameTo(fileFor(spec))) throw IOException("cannot save ${spec.name}")
            return true
        } finally {
            // nothing left to delete after a successful rename
            part.delete()
        }
    }

    private companion object {
        const val PART = ".part"

        // one lock for all instances: two installs must not write the same part file
        val LOCK = Any()
    }
}
