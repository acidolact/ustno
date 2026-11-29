// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelCatalogTest {
    @Test
    fun catalogSizesAddUp() {
        assertEquals(3, ModelCatalog.files.size)
        assertEquals(247_390_195L, ModelCatalog.totalBytes)
        assertEquals(ModelCatalog.files.sumOf { it.size }, ModelCatalog.totalBytes)
    }

    @Test
    fun catalogNamesAndHashesAreWellFormed() {
        val all = ModelCatalog.files + ModelCatalog.tokens
        assertEquals(all.size, all.map { it.name }.toSet().size)
        all.forEach { file ->
            assertTrue(file.sha256.matches(Regex("[0-9a-f]{64}")))
        }
    }

    @Test
    fun bundledTokensMatchCatalog() {
        // unit tests run in the app module directory
        val asset = File("src/main/assets/" + ModelCatalog.TOKENS_ASSET)
        assertTrue(Checksum.matches(asset, ModelCatalog.tokens.sha256, ModelCatalog.tokens.size))
    }
}
