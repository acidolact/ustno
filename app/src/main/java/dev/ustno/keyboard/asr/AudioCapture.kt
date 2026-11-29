// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

class AudioCapture(
    // called on the recording thread when recording ends without stop(): the microphone failed
    private val onError: () -> Unit = {},
    private val onFrame: (FloatArray) -> Unit,
) {
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            // an exception escaping this thread would end the whole keyboard
            runCatching { recordLoop() }.onFailure { Log.w("ustno", "recording failed", it) }
            if (running.getAndSet(false)) onError()
        }, "ustno-mic").also { it.start() }
    }

    fun stop() {
        running.set(false)
        thread?.join(1_000)
        thread = null
    }

    @SuppressLint("MissingPermission")
    private fun recordLoop() {
        val minBuf = AudioRecord.getMinBufferSize(
            ModelCatalog.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val frameBytes = VAD_WINDOW * 2
        val bufferSize = maxOf(minBuf, frameBytes * 4)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            ModelCatalog.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }
        val shortBuf = ShortArray(VAD_WINDOW)
        val pending = FloatArray(VAD_WINDOW)
        var filled = 0
        try {
            recorder.startRecording()
            while (running.get()) {
                val n = recorder.read(shortBuf, 0, shortBuf.size)
                if (n < 0) break // an error code, reading again would only spin
                var i = 0
                while (i < n) {
                    pending[filled] = shortBuf[i] / 32768f
                    filled++
                    i++
                    if (filled == VAD_WINDOW) {
                        onFrame(pending.copyOf())
                        filled = 0
                    }
                }
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    companion object {
        const val VAD_WINDOW = 512
    }
}
