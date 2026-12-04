// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.content.Context
import dev.ustno.keyboard.scan.ocr.OcrEngine
import dev.ustno.keyboard.scan.ocr.OcrSupport
import dev.ustno.keyboard.scan.ocr.OnnxOcrEngine

/** Where the scan screen gets its text recognition from. */
internal object ScanOcr {
    /** Whether this phone and this build can recognize text (supported processor, model files inside the app). */
    fun isAvailable(context: Context): Boolean =
        OcrSupport.isSupported() && OcrSupport.isReady(context) && nativeLibraryLoads

    /** Loading the native runtime once up front: when it cannot be linked, the scan stays off instead of crashing the keyboard. */
    private val nativeLibraryLoads: Boolean by lazy {
        try {
            ai.onnxruntime.OrtEnvironment.getEnvironment()
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** A new real engine, to be closed by the caller; null when the recognition is not available. */
    fun create(context: Context): OcrEngine? =
        if (isAvailable(context)) OnnxOcrEngine(context.applicationContext) else null
}
