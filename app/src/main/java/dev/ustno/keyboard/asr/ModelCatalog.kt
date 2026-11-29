// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

data class ModelFile(
    val name: String,
    val size: Long,
    val sha256: String,
) {
    val assetPath: String get() = "${ModelCatalog.ASSET_DIR}/$name"
}

/**
 * GigaAM v4 e2e RNN-T (Russian and English, with punctuation) as exported for sherpa-onnx:
 * csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28 on Hugging Face.
 */
object ModelCatalog {
    const val SAMPLE_RATE = 16_000
    const val MAX_SECONDS = 25
    const val ASSET_DIR = "models"

    val encoder = ModelFile(
        name = "encoder.int8.onnx",
        size = 240_077_125L,
        sha256 = "fb46dc31e87e4984dae9a2505dceb2cb9bf7b45dc12992dd09425dc0a773ce9d",
    )
    val decoder = ModelFile(
        name = "decoder.onnx",
        size = 4_600_143L,
        sha256 = "af4b2b18119edd8886f7f1707e425fdf6d33b04fecee10694946c097b75073d2",
    )
    val joiner = ModelFile(
        name = "joiner.onnx",
        size = 2_712_927L,
        sha256 = "5dd00da87105cefba92ee239a04d6e1fdb8b22c3e8240223aa435da732828aee",
    )

    /** Kept in git. */
    val tokens = ModelFile(
        name = "tokens.txt",
        size = 9_982L,
        sha256 = "4af4f59269ff664ea6a55838b12fa0cb5e07bd5e019202b4d38b3fbc9275e923",
    )

    /** The files the build downloads, see app/build.gradle.kts. */
    val downloaded: List<ModelFile> = listOf(encoder, decoder, joiner)

    /** Everything of the model that is in the assets of the app. */
    val bundled: List<ModelFile> = downloaded + tokens
}
