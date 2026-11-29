// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import dev.ustno.keyboard.asr.AudioCapture
import dev.ustno.keyboard.asr.ModelCatalog
import dev.ustno.keyboard.asr.ModelStore
import dev.ustno.keyboard.asr.Transcriber
import java.util.concurrent.Executors

/**
 * The recognizer and the voice detector, loaded once per process and used off the main thread.
 * Must not be used before the first unlock of the phone: the caller checks that.
 */
internal object VoiceEngine {
    private const val TAG = "ustno"

    private val main = Handler(Looper.getMainLooper())

    // two threads, so that a recognition still running does not delay the start of the next recording
    private val preparation = Executors.newSingleThreadExecutor()
    private val recognition = Executors.newSingleThreadExecutor()

    @Volatile
    private var transcriber: Transcriber? = null

    // preparation thread only
    private var detector: Vad? = null

    /**
     * Checks that the model is there and starts loading it. [onResult] runs on the main thread; the detector
     * is null if it could not be created, then a phrase ends only by a tap or the length limit.
     */
    fun prepare(context: Context, onResult: (modelReady: Boolean, detector: Vad?) -> Unit) {
        val app = context.applicationContext
        // an exception escaping an executor thread would end the whole keyboard, hence runCatching
        preparation.execute {
            val ready = runCatching {
                val current = transcriber ?: Transcriber(app, ModelStore(app)).also { transcriber = it }
                val installed = current.isReady()
                if (installed) {
                    recognition.execute {
                        // a failure shows up again, and is reported, when the phrase gets recognized
                        runCatching { current.ensureLoaded() }.onFailure { Log.w(TAG, "model not loaded", it) }
                    }
                }
                installed
            }.onFailure { Log.w(TAG, "model check failed", it) }.getOrDefault(false)
            if (ready && detector == null) {
                detector = runCatching { createDetector(app) }
                    .onFailure { Log.w(TAG, "no voice detector", it) }
                    .getOrNull()
            }
            val result = detector
            main.post { onResult(ready, result) }
        }
    }

    /** Recognizes [samples] and erases them. [onResult] runs on the main thread, with null on failure. */
    fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) {
        recognition.execute {
            if (!isWanted()) {
                samples.fill(0f)
                return@execute
            }
            val text = runCatching { checkNotNull(transcriber).transcribe(samples) }
                .onFailure { Log.w(TAG, "recognition failed", it) }
                .getOrNull()
            samples.fill(0f)
            main.post { onResult(text) }
        }
    }

    private fun createDetector(context: Context) = Vad(
        assetManager = context.assets,
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = "silero_vad.onnx",
                threshold = 0.5f,
                minSilenceDuration = 0.6f,
                minSpeechDuration = 0.2f,
                windowSize = AudioCapture.VAD_WINDOW,
                maxSpeechDuration = ModelCatalog.MAX_SECONDS.toFloat(),
            ),
            sampleRate = ModelCatalog.SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu",
        ),
    )
}
