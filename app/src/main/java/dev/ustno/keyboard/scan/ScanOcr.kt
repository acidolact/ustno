// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.content.Context
import dev.ustno.keyboard.scan.ocr.FakeOcrEngine
import dev.ustno.keyboard.scan.ocr.OcrEngine

/** Where the scan screen gets its text recognition from. */
internal object ScanOcr {
    /** A new engine, to be closed by the caller. Still the stand-in: the real engine is connected in a later task. */
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context): OcrEngine = FakeOcrEngine()
}
