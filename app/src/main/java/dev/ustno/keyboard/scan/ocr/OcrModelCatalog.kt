// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

/** One model file of the text recognition. [assetPath] is where the app finds it. */
data class OcrModelFile(
    val name: String,
    val size: Long,
    val sha256: String,
) {
    val assetPath: String get() = "${OcrModelCatalog.ASSET_DIR}/$name"
}

/**
 * PP-OCR mobile models converted to ONNX (Apache-2.0), from huggingface.co/monkt/paddleocr-onnx at the revision
 * pinned in app/build.gradle.kts: a PP-OCRv3 text detector and a PP-OCRv5 East Slavic (Russian, Ukrainian,
 * Belarusian, Bulgarian, plus Latin letters) recognizer. See docs/ocr-models.md.
 */
object OcrModelCatalog {
    const val ASSET_DIR = "ocr"

    val detector = OcrModelFile(
        name = "ppocrv3_mobile_det.onnx",
        size = 2_429_873L,
        sha256 = "ee40e80071ba3a320d4efda75f3e22047a7d049e9bf7bcaaf9daea23fc21b935",
    )
    val recognizer = OcrModelFile(
        name = "ppocrv5_eslav_mobile_rec.onnx",
        size = 7_870_092L,
        sha256 = "dc6bf0e855247decce214ba6dae5bc135fa0ad725a5918a7fcfb59fad6c9cdee",
    )

    /** Kept in git. */
    val dictionary = OcrModelFile(
        name = "ppocrv5_eslav_dict.txt",
        size = 1_663L,
        sha256 = "3e95f1581557162870cacdba5af91a4c6be2890710d395b0c3c7578e7ee5e6eb",
    )

    /** The files the build downloads, see app/build.gradle.kts. */
    val downloaded: List<OcrModelFile> = listOf(detector, recognizer)
}
