// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File
import java.util.concurrent.atomic.AtomicReference

class Transcriber(
    private val context: Context,
    private val store: ModelStore,
) {
    private val recognizer = AtomicReference<OfflineRecognizer?>(null)

    fun isReady(): Boolean = store.isReady()

    @Synchronized
    fun ensureLoaded() {
        if (recognizer.get() != null) return
        if (!store.isReady()) throw IllegalStateException("model not installed")
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(
                sampleRate = ModelCatalog.SAMPLE_RATE,
                featureDim = 80,
            ),
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = store.fileFor(ModelCatalog.encoder).absolutePath,
                    decoder = store.fileFor(ModelCatalog.decoder).absolutePath,
                    joiner = store.fileFor(ModelCatalog.joiner).absolutePath,
                ),
                tokens = installTokens().absolutePath,
                numThreads = threads,
                debug = false,
                provider = "cpu",
                modelType = "nemo_transducer",
            ),
            decodingMethod = "greedy_search",
        )
        val created = OfflineRecognizer(config = config)
        recognizer.set(created)
        Log.i(TAG, "GigaAM loaded, threads=$threads")
    }

    fun transcribe(samples: FloatArray): String {
        ensureLoaded()
        val rec = recognizer.get() ?: throw IllegalStateException("recognizer missing")
        val stream = rec.createStream()
        return try {
            stream.acceptWaveform(samples, ModelCatalog.SAMPLE_RATE)
            rec.decode(stream)
            rec.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }

    // tokens.txt comes with the app, but with model files given as paths the library reads it from a file too.
    // A damaged one makes the native code end the process, hence the checked install.
    private fun installTokens(): File {
        if (!store.isInstalled(ModelCatalog.tokens)) {
            context.assets.open(ModelCatalog.TOKENS_ASSET).use { source ->
                check(store.install(ModelCatalog.tokens, source)) { "bundled tokens.txt is damaged" }
            }
        }
        return store.fileFor(ModelCatalog.tokens)
    }

    companion object {
        private const val TAG = "ustno"
    }
}
