// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

// unit tests run in the app module directory
class OcrModelCatalogTest {
    @Test
    fun catalogHashesAreWellFormed() {
        val all = OcrModelCatalog.downloaded + OcrModelCatalog.dictionary
        assertEquals(all.size, all.map { it.name }.toSet().size)
        all.forEach { assertTrue(it.sha256.matches(Regex("[0-9a-f]{64}"))) }
    }

    @Test
    fun buildDownloadsWhatTheCatalogLists() {
        val script = File("build.gradle.kts").readText()
        val calls = Regex("registerOcrDownload\\(\"[^\"]+\", \"[^\"]+\", \"([^\"]+)\", \"([0-9a-f]{64})\"\\)")
            .findAll(script)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
        assertEquals(OcrModelCatalog.downloaded.map { it.name to it.sha256 }, calls)
    }

    @Test
    fun bundledDictionaryMatchesCatalog() {
        val bytes = File("src/main/assets/" + OcrModelCatalog.dictionary.assetPath).readBytes()
        assertEquals(OcrModelCatalog.dictionary.size, bytes.size.toLong())
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(OcrModelCatalog.dictionary.sha256, digest)
    }

    @Test
    fun dictionaryFitsTheRecognizer() {
        val text = File("src/main/assets/" + OcrModelCatalog.dictionary.assetPath).readText(Charsets.UTF_8)
        val dictionary = CtcDecoder.parseDictionary(text)
        // the recognizer has 519 classes: blank, the dictionary and the space
        assertEquals(517, dictionary.size)
        assertTrue(dictionary.contains("Я") && dictionary.contains("ё") && dictionary.contains("@") && dictionary.contains("+"))
        CtcDecoder(dictionary, 519)
    }
}
