// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.ustno.keyboard.asr.ModelStore
import dev.ustno.keyboard.asr.Transcriber
import java.util.concurrent.Executors

/**
 * The recognizer, loaded once per process and used off the main thread.
 * Must not be used before the first unlock of the phone: the caller checks that.
 */
internal object VoiceEngine {
    private const val TAG = "ustno"

    private val main = Handler(Looper.getMainLooper())

    // one thread: the recognizer exists before a phrase gets to it, and phrases keep their order
    private val worker = Executors.newSingleThreadExecutor()

    // worker thread only
    private var transcriber: Transcriber? = null

    /** Checks that the model is there and loads it. [onResult] runs on the main thread. */
    fun prepare(context: Context, onResult: (modelReady: Boolean) -> Unit) {
        val app = context.applicationContext
        // an exception escaping an executor thread would end the whole keyboard, hence runCatching
        worker.execute {
            val current = runCatching {
                val store = ModelStore(app)
                if (store.isReady()) transcriber ?: Transcriber(app, store).also { transcriber = it }
                else null
            }.onFailure { Log.w(TAG, "model check failed", it) }.getOrNull()
            main.post { onResult(current != null) }
            // a failure shows up again, and is reported, when the phrase gets recognized
            runCatching { current?.ensureLoaded() }.onFailure { Log.w(TAG, "model not loaded", it) }
        }
    }

    /** Recognizes [samples] and erases them. [onResult] runs on the main thread, with null on failure. */
    fun recognize(samples: FloatArray, isWanted: () -> Boolean, onResult: (text: String?) -> Unit) {
        worker.execute {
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
}
