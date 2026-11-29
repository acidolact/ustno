// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

// unit tests run in the app module directory
class ModelCatalogTest {
    @Test
    fun catalogNamesAndHashesAreWellFormed() {
        val all = ModelCatalog.bundled
        assertEquals(4, all.size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
        all.forEach { file ->
            assertTrue(file.sha256.matches(Regex("[0-9a-f]{64}")))
        }
    }

    @Test
    fun buildDownloadsWhatTheCatalogLists() {
        val script = File("build.gradle.kts").readText()
        val pairs = Regex("\"([^\"]+)\" to \"([0-9a-f]{64})\"").findAll(script)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
        assertEquals(ModelCatalog.downloaded.map { it.name to it.sha256 }, pairs)
    }

    @Test
    fun bundledTokensMatchCatalog() {
        val bytes = File("src/main/assets/" + ModelCatalog.tokens.assetPath).readBytes()
        assertEquals(ModelCatalog.tokens.size, bytes.size.toLong())
        val expected = ModelCatalog.tokens.sha256.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertArrayEquals(expected, MessageDigest.getInstance("SHA-256").digest(bytes))
    }
}
