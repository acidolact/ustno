// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

/** A piece of recognized text and its frame in pixels of the recognized bitmap. */
data class OcrBlock(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int)
