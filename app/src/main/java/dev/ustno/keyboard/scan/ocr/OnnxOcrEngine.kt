// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Text recognition with PP-OCR models on onnxruntime: a detector finds text lines, a recognizer reads each of
 * them, and [Paragraphs] joins the lines. Everything stays on the device, nothing is logged but timings.
 *
 * [maxSide] limits the long side of the image the detector sees (the lines are still read from the full image),
 * a smaller value is faster. Models load on the first call. Calls are served one at a time; [close] may come at any moment.
 */
class OnnxOcrEngine(
    private val context: Context,
    private val maxSide: Int = DEFAULT_MAX_SIDE,
    private val threads: Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
) : OcrEngine {
    // [runLock] serves one recognition at a time; [state] guards the counters and never waits for a recognition,
    // so close() returns at once even while a recognition runs, and the models are freed when it is over.
    private val runLock = Any()
    private val state = Any()
    private var active = 0
    private var closeRequested = false
    private var environment: OrtEnvironment? = null
    private var detector: OrtSession? = null
    private var recognizer: OrtSession? = null
    private var dictionary: List<String> = emptyList()
    private var decoder: CtcDecoder? = null

    override suspend fun recognize(bitmap: Bitmap): List<OcrBlock> = withContext(Dispatchers.Default) {
        synchronized(state) {
            check(!closeRequested) { "engine is closed" }
            active++
        }
        try {
            synchronized(runLock) {
                check(!synchronized(state) { closeRequested }) { "engine is closed" }
                load()
                run(bitmap)
            }
        } finally {
            synchronized(state) {
                active--
                if (closeRequested && active == 0) release()
            }
        }
    }

    /** Safe at any time: the models are freed now, or by the last running recognition when one is going on. */
    override fun close() {
        synchronized(state) {
            closeRequested = true
            if (active == 0) release()
        }
    }

    /** Called with [state] held and no recognition running. */
    private fun release() {
        detector?.close()
        recognizer?.close()
        detector = null
        recognizer = null
        decoder = null
    }

    private fun load() {
        if (detector != null && recognizer != null) return
        val env = OrtEnvironment.getEnvironment()
        environment = env
        dictionary = CtcDecoder.parseDictionary(readAsset(OcrModelCatalog.dictionary).toString(Charsets.UTF_8))
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(threads)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            // both sessions or none: a failure of the second one must not leave the first one open
            val first = env.createSession(readAsset(OcrModelCatalog.detector), options)
            val second = try {
                env.createSession(readAsset(OcrModelCatalog.recognizer), options)
            } catch (e: Throwable) {
                first.close()
                throw e
            }
            detector = first
            recognizer = second
        }
    }

    private fun readAsset(file: OcrModelFile): ByteArray = context.assets.open(file.assetPath).use { it.readBytes() }

    private fun run(input: Bitmap): List<OcrBlock> {
        if (input.width < 2 || input.height < 2) return emptyList()
        val started = SystemClock.elapsedRealtime()
        val source = softwareCopy(input)
        try {
            val boxes = detect(source)
            val detected = SystemClock.elapsedRealtime()
            val lines = boxes.take(MAX_LINES).mapNotNull { read(source, it) }
            val blocks = Paragraphs.group(lines)
            Log.i(TAG, "ocr ${input.width}x${input.height}: detect ${detected - started} ms, " +
                "read ${SystemClock.elapsedRealtime() - detected} ms, ${boxes.size} boxes, ${blocks.size} blocks")
            return blocks
        } finally {
            if (source !== input) source.recycle()
        }
    }

    /** onnxruntime reads pixels from the bitmap, which a hardware bitmap does not allow. */
    private fun softwareCopy(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= 26 && bitmap.config == Bitmap.Config.HARDWARE) {
            return checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false)) { "cannot copy the bitmap" }
        }
        return bitmap
    }

    /** Boxes of the text lines in pixels of [source], from left to right and top to bottom as found. */
    private fun detect(source: Bitmap): List<PixelBox> {
        val (width, height) = OcrImage.detectorSize(source.width, source.height, maxSide)
        val scaled = if (width == source.width && height == source.height) source
        else Bitmap.createScaledBitmap(source, width, height, true)
        val input = try {
            OcrImage.detectorInput(pixels(scaled), width, height)
        } finally {
            if (scaled !== source) scaled.recycle()
        }
        val session = checkNotNull(detector)
        val map = runModel(session, input, longArrayOf(1, 3, height.toLong(), width.toLong())) { _, values -> values }
        val found = TextDetection.boxes(map, width, height)
        val sx = source.width.toFloat() / width
        val sy = source.height.toFloat() / height
        return found.map {
            PixelBox(
                left = (it.left * sx).toInt().coerceIn(0, source.width - 1),
                top = (it.top * sy).toInt().coerceIn(0, source.height - 1),
                right = Math.round(it.right * sx).coerceIn(1, source.width),
                bottom = Math.round(it.bottom * sy).coerceIn(1, source.height),
            )
        }.filter { it.width >= 2 && it.height >= 2 }
    }

    /** Reads the text of one line, null when there is nothing or the model is not sure. */
    private fun read(source: Bitmap, box: PixelBox): TextLine? {
        val pad = box.height / 10
        val left = (box.left - pad).coerceAtLeast(0)
        val right = (box.right + pad).coerceAtMost(source.width)
        if (right - left < 2) return null
        val crop = Bitmap.createBitmap(source, left, box.top, right - left, box.height)
        val width = OcrImage.recognizerWidth(crop.width, crop.height)
        val scaled = Bitmap.createScaledBitmap(crop, width, OcrImage.REC_HEIGHT, true)
        val input = try {
            OcrImage.recognizerInput(pixels(scaled), width, OcrImage.REC_HEIGHT)
        } finally {
            // createBitmap and createScaledBitmap hand back their source when nothing has to change
            if (scaled !== crop) scaled.recycle()
            if (crop !== source) crop.recycle()
        }
        val session = checkNotNull(recognizer)
        val decoded = runModel(
            session, input, longArrayOf(1, 3, OcrImage.REC_HEIGHT.toLong(), width.toLong()),
        ) { shape, values ->
            val classes = shape.last().toInt()
            val steps = shape[shape.size - 2].toInt()
            val ctc = decoder?.takeIf { it.classes == classes } ?: CtcDecoder(dictionary, classes).also { decoder = it }
            ctc.decode(values, steps)
        }
        if (decoded.text.isBlank() || decoded.confidence < MIN_CONFIDENCE) return null
        return TextLine(decoded.text, box.left, box.top, box.right, box.bottom)
    }

    private fun pixels(bitmap: Bitmap): IntArray {
        val out = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(out, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return out
    }

    /** Runs a model with one float input named after its only input; [convert] gets the shape and values of the first output. */
    private fun <T> runModel(
        session: OrtSession,
        input: FloatArray,
        shape: LongArray,
        convert: (LongArray, FloatArray) -> T,
    ): T {
        val env = checkNotNull(environment)
        val buffer: FloatBuffer = ByteBuffer.allocateDirect(input.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(input)
        buffer.rewind()
        return OnnxTensor.createTensor(env, buffer, shape).use { tensor ->
            session.run(mapOf(session.inputNames.first() to tensor)).use { result ->
                val output = result.get(0) as OnnxTensor
                val outputShape = output.info.shape
                val values = output.floatBuffer.let { out -> FloatArray(out.remaining()).also { out.get(it) } }
                convert(outputShape, values)
            }
        }
    }

    companion object {
        private const val TAG = "OcrEngine"
        const val DEFAULT_MAX_SIDE = 960
        private const val MAX_LINES = 60
        private const val MIN_CONFIDENCE = 0.5f
    }
}
