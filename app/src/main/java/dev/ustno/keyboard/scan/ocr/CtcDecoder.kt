// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

/** Result of decoding one text line. [confidence] is the mean probability of the kept characters, 0..1. */
data class DecodedLine(val text: String, val confidence: Float)

/**
 * Greedy CTC decoding of the recognizer output. Class 0 is the blank, the next classes are the lines of the
 * dictionary in order, and a model may have one more class at the end for the space.
 */
class CtcDecoder(dictionary: List<String>, val classes: Int) {
    private val symbols: Array<String>

    init {
        require(classes == dictionary.size + 1 || classes == dictionary.size + 2) {
            "model has $classes classes, dictionary ${dictionary.size} entries"
        }
        val list = ArrayList<String>(classes)
        list.add("")
        list.addAll(dictionary)
        if (classes == dictionary.size + 2) list.add(" ")
        symbols = list.toTypedArray()
    }

    /** [probabilities] holds [steps] rows of [classes] values. */
    fun decode(probabilities: FloatArray, steps: Int): DecodedLine {
        require(probabilities.size >= steps * classes)
        val text = StringBuilder()
        var sum = 0f
        var kept = 0
        var previous = 0
        for (step in 0 until steps) {
            val base = step * classes
            var best = 0
            var bestValue = probabilities[base]
            for (c in 1 until classes) {
                val value = probabilities[base + c]
                if (value > bestValue) {
                    bestValue = value
                    best = c
                }
            }
            if (best != 0 && best != previous) {
                text.append(symbols[best])
                sum += bestValue
                kept++
            }
            previous = best
        }
        return DecodedLine(text.toString(), if (kept == 0) 0f else sum / kept)
    }

    companion object {
        /** One character per line; only line breaks are removed, because a line may be a space-like symbol. */
        fun parseDictionary(text: String): List<String> =
            text.split('\n').map { it.removeSuffix("\r") }.dropLastWhile { it.isEmpty() }
    }
}
