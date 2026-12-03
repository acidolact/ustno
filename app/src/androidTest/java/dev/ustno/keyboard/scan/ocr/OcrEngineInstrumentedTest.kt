// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Runs the real models on pictures drawn here (Russian text on a light and on a dark background, a phone and an
 * e-mail line). Needs an arm64 phone and a build with the models (not the runTests build type).
 */
class OcrEngineInstrumentedTest {
    private lateinit var engine: OnnxOcrEngine

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("models are not in this build or the phone is not supported", OcrSupport.isReady(context))
        engine = OnnxOcrEngine(context)
    }

    @After
    fun tearDown() {
        if (this::engine.isInitialized) engine.close()
    }

    private fun picture(width: Int, height: Int, background: Int, color: Int, size: Float, lines: List<String>, spacing: Float = 1.4f): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = Typeface.DEFAULT
        }
        var y = size * 1.6f
        for (line in lines) {
            canvas.drawText(line, size, y, paint)
            y += size * spacing
        }
        return bitmap
    }

    private fun normalize(text: String) = text.lowercase().replace('ё', 'е').filter { !it.isWhitespace() }

    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            previous = current
        }
        return previous[b.length]
    }

    /** The recognized text may differ from [expected] by at most [tolerance] of its length (spaces are ignored). */
    private fun assertTextClose(expected: String, actual: String, tolerance: Double = 0.1) {
        val a = normalize(expected)
        val b = normalize(actual)
        val allowed = Math.ceil(a.length * tolerance).toInt()
        assertTrue("expected close to '$expected', got '$actual' (distance ${distance(a, b)}, allowed $allowed)", distance(a, b) <= allowed)
    }

    @Test
    fun russianTextOnLightBackgroundIsOneParagraph() = runBlocking {
        val bitmap = picture(1000, 420, 0xFFF5F5F0.toInt(), 0xFF111111.toInt(), 52f, listOf("Быстрая коричневая лиса", "прыгает через ленивую", "собаку и бежит дальше"))
        val blocks = engine.recognize(bitmap)
        assertEquals(1, blocks.size)
        assertTextClose("Быстрая коричневая лиса прыгает через ленивую собаку и бежит дальше", blocks[0].text)
        assertTrue(blocks[0].left in 0..120 && blocks[0].right <= bitmap.width && blocks[0].bottom <= bitmap.height)
    }

    @Test
    fun russianTextOnDarkBackground() = runBlocking {
        val bitmap = picture(1000, 200, 0xFF202124.toInt(), 0xFFF1F1F1.toInt(), 52f, listOf("Встреча в понедельник в 10:30"))
        val blocks = engine.recognize(bitmap)
        assertEquals(1, blocks.size)
        assertTextClose("Встреча в понедельник в 10:30", blocks[0].text)
    }

    @Test
    fun phoneAndEmailLines() = runBlocking {
        // wide spacing keeps the two lines in separate blocks
        val bitmap = picture(1100, 360, 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 52f, listOf("Тел.: +7 912 345-67-89", "Почта: ivan.petrov@example.com"), spacing = 2.6f)
        val blocks = engine.recognize(bitmap)
        val texts = blocks.map { it.text }
        assertTrue("phone line not found in $texts", texts.any { distance(normalize(it), normalize("Тел.: +7 912 345-67-89")) <= 3 })
        assertTrue("e-mail line not found in $texts", texts.any { distance(normalize(it), normalize("Почта: ivan.petrov@example.com")) <= 3 })
    }

    @Test
    fun emptyPictureGivesNoBlocks() = runBlocking {
        val bitmap = picture(640, 360, 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 40f, emptyList())
        assertTrue(engine.recognize(bitmap).isEmpty())
    }

    /** Timing of a 1280 px frame with a page of text; read the numbers in logcat (tag OcrTiming). */
    @Test
    fun timeOfOneFrame() = runBlocking {
        val lines = List(14) { "Строка номер ${it + 1}: быстрая коричневая лиса прыгает" }
        val bitmap = picture(1280, 720, 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 30f, lines, spacing = 1.2f)
        engine.recognize(bitmap) // loads the models and warms up
        val times = (1..3).map {
            val start = SystemClock.elapsedRealtime()
            engine.recognize(bitmap)
            SystemClock.elapsedRealtime() - start
        }
        Log.i("OcrTiming", "1280x720, 14 lines, ms per frame: $times")
        assertTrue("frame took $times ms", times.all { it < 5000 })
    }
}
