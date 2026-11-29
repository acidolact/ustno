// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStoreTest {
    // the asset sizes of a complete app
    private val complete: Map<String, Long> = ModelCatalog.bundled.associate { it.assetPath to it.size }

    private fun store(assets: Map<String, Long>) = ModelStore({ path -> assets[path] })

    @Test
    fun readyWithEveryModelFile() {
        assertTrue(store(complete).isReady())
    }

    @Test
    fun notReadyWithoutAnyOneFile() {
        complete.keys.forEach { path ->
            assertFalse(path, store(complete - path).isReady())
        }
    }

    @Test
    fun notReadyWithWrongSize() {
        complete.forEach { (path, size) ->
            assertFalse(path, store(complete + (path to size - 1)).isReady())
        }
    }

    @Test
    fun looksIntoTheModelFolderOfTheAssets() {
        val asked = mutableListOf<String>()
        ModelStore({ path -> asked.add(path); complete[path] }).isReady()
        assertEquals(
            listOf("models/encoder.int8.onnx", "models/decoder.onnx", "models/joiner.onnx", "models/tokens.txt"),
            asked,
        )
    }
}
