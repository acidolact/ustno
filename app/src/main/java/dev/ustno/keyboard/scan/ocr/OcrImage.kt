// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

/** Pixel arithmetic of the models, kept free of Android classes. */
object OcrImage {
    const val REC_HEIGHT = 48
    private const val REC_MIN_WIDTH = 16
    private const val REC_MAX_WIDTH = 2048
    private const val DET_STEP = 32

    private val DET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val DET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    /** Size the detector gets: the long side at most [maxSide], both sides multiples of 32 and at least 32. */
    fun detectorSize(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
        val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height))
        return roundToStep(width * scale) to roundToStep(height * scale)
    }

    private fun roundToStep(value: Float): Int = (Math.round(value / DET_STEP) * DET_STEP).coerceAtLeast(DET_STEP)

    /** Width of a text line image of [width] x [height] after it is scaled to [REC_HEIGHT] high. */
    fun recognizerWidth(width: Int, height: Int): Int =
        Math.round(REC_HEIGHT.toFloat() * width / height).coerceIn(REC_MIN_WIDTH, REC_MAX_WIDTH)

    /** ARGB pixels to planar RGB floats for the detector: x / 255, then minus mean and divided by std. */
    fun detectorInput(argb: IntArray, width: Int, height: Int): FloatArray = planar(argb, width, height) { value, channel ->
        (value / 255f - DET_MEAN[channel]) / DET_STD[channel]
    }

    /** ARGB pixels to planar RGB floats for the recognizer: (x / 255 - 0.5) / 0.5. */
    fun recognizerInput(argb: IntArray, width: Int, height: Int): FloatArray = planar(argb, width, height) { value, _ ->
        value / 127.5f - 1f
    }

    private inline fun planar(argb: IntArray, width: Int, height: Int, convert: (Int, Int) -> Float): FloatArray {
        val plane = width * height
        require(argb.size >= plane)
        val out = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val pixel = argb[i]
            out[i] = convert((pixel shr 16) and 0xFF, 0)
            out[plane + i] = convert((pixel shr 8) and 0xFF, 1)
            out[2 * plane + i] = convert(pixel and 0xFF, 2)
        }
        return out
    }
}
