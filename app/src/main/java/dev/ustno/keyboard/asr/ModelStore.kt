// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.content.Context
import android.content.res.AssetManager
import java.io.IOException

/**
 * The model files inside the app. The recognizer reads them straight from the assets, there is no copy on the
 * phone. [assetSize] gives null for an asset that is missing.
 */
class ModelStore(
    private val assetSize: (path: String) -> Long?,
    private val required: List<ModelFile> = ModelCatalog.bundled,
) {
    constructor(context: Context) : this(sizesIn(context.assets))

    // Checked before loading, because on a missing file the native code ends the process. Cheap enough for the
    // main thread: only the sizes are compared, the build has verified SHA-256 and Android verifies the APK.
    fun isReady(): Boolean = required.all { assetSize(it.assetPath) == it.size }

    private companion object {
        // openFd works only for assets stored uncompressed, which is how the build packs the model
        fun sizesIn(assets: AssetManager): (String) -> Long? = { path ->
            try {
                assets.openFd(path).use { it.length }
            } catch (e: IOException) {
                null
            }
        }
    }
}
