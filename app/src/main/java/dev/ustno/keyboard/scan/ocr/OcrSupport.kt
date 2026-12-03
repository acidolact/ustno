// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.content.Context
import android.os.Build
import java.io.IOException

/** Whether this phone and this build can run the text recognition. */
object OcrSupport {
    // onnxruntime-android needs API 24, the app itself reaches down to 21
    const val MIN_SDK = 24

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= MIN_SDK && Build.SUPPORTED_ABIS.contains("arm64-v8a")

    /** Supported, and the model files are inside the app (builds for unit tests go without them). */
    fun isReady(context: Context): Boolean {
        if (!isSupported()) return false
        val assets = context.assets
        return try {
            // openFd works only for assets stored uncompressed, which is how the build packs the models
            OcrModelCatalog.downloaded.all { file -> assets.openFd(file.assetPath).use { it.length } == file.size }
        } catch (e: IOException) {
            false
        }
    }
}
