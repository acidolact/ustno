// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class ModelStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    // SHA-256 of "abc" and of "xyz"
    private val abc = ModelFile("abc.bin", 3L, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    private val xyz = ModelFile("xyz.bin", 3L, "3608bca1e44ea6c4d268eb6db02260269892c0b42b86bbf1e77a6fa16c3c9282")

    private val root: File by lazy { File(folder.root, "model") }
    private val store: ModelStore by lazy { ModelStore(root, listOf(abc)) }

    private fun storedNames(): List<String> = root.list()!!.sorted()

    @Test
    fun checksumIsSha256() {
        assertEquals(abc.sha256, Checksum.sha256("abc".byteInputStream()))
    }

    @Test
    fun installsMatchingFile() {
        assertFalse(store.isReady())
        assertTrue(store.install(abc, "abc".byteInputStream()))
        assertTrue(store.isReady())
        assertEquals("abc", store.fileFor(abc).readText())
        assertEquals(listOf("abc.bin"), storedNames())
    }

    @Test
    fun readyOnlyWithEveryRequiredFile() {
        val both = ModelStore(root, listOf(abc, xyz))
        assertTrue(both.install(abc, "abc".byteInputStream()))
        assertFalse(both.isReady())
        assertTrue(both.install(xyz, "xyz".byteInputStream()))
        assertTrue(both.isReady())
    }

    @Test
    fun rejectsOtherContent() {
        listOf("abd", "ab", "abcd", "").forEach { text ->
            assertFalse(store.install(abc, text.byteInputStream()))
            assertEquals(emptyList<String>(), storedNames())
        }
    }

    @Test
    fun failedInstallKeepsPreviousFile() {
        assertTrue(store.install(abc, "abc".byteInputStream()))
        assertFalse(store.install(abc, "abd".byteInputStream()))
        assertEquals("abc", store.fileFor(abc).readText())
        assertEquals(listOf("abc.bin"), storedNames())
    }

    @Test
    fun brokenSourceLeavesNothing() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("broken")
        }
        assertThrows(IOException::class.java) { store.install(abc, broken) }
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test(timeout = 10_000)
    fun stopsReadingTooLongSource() {
        val endless = object : InputStream() {
            override fun read(): Int = 'a'.code
        }
        assertFalse(store.install(abc, endless))
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test
    fun reportsCopiedBytes() {
        val progress = mutableListOf<Long>()
        store.install(abc, "abc".byteInputStream()) { progress.add(it) }
        assertEquals(listOf(3L), progress)
    }

    @Test
    fun wrongSizeIsNotReady() {
        root.mkdirs()
        store.fileFor(abc).writeText("ab")
        assertFalse(store.isReady())
    }
}
