// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class ModelImporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    // SHA-256 of "abc", "xyz" and "hello": two files of the same size and one of another
    private val abc = ModelFile("abc.bin", 3L, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    private val xyz = ModelFile("xyz.bin", 3L, "3608bca1e44ea6c4d268eb6db02260269892c0b42b86bbf1e77a6fa16c3c9282")
    private val hello = ModelFile("hello.bin", 5L, "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824")
    private val files = listOf(abc, xyz, hello)

    private val root: File by lazy { File(folder.root, "model") }
    private val store: ModelStore by lazy { ModelStore(root, files) }
    private val importer: ModelImporter by lazy { ModelImporter(store, files) }

    private fun picked(name: String, content: String, size: Long? = content.length.toLong()) =
        PickedFile(name, size) { content.byteInputStream() }

    private fun storedNames(): List<String> = root.list()?.sorted().orEmpty()

    @Test
    fun installsFileWithItsOwnName() {
        val result = importer.importFile(picked("hello.bin", "hello"))
        assertEquals(ImportResult("hello.bin", ImportOutcome.INSTALLED, hello), result)
        assertEquals(listOf("hello.bin"), storedNames())
    }

    @Test
    fun recognizesRenamedFileBySize() {
        val result = importer.importFile(picked("hello (1).bin", "hello"))
        assertEquals(ImportResult("hello (1).bin", ImportOutcome.INSTALLED, hello), result)
        assertEquals(listOf("hello.bin"), storedNames())
    }

    @Test
    fun triesEveryFileOfThatSize() {
        assertEquals(xyz, importer.importFile(picked("download", "xyz")).spec)
        assertEquals(abc, importer.importFile(picked("download-2", "abc")).spec)
        assertEquals(listOf("abc.bin", "xyz.bin"), storedNames())
    }

    @Test
    fun contentDecidesOverName() {
        val result = importer.importFile(picked("abc.bin", "xyz"))
        assertEquals(ImportResult("abc.bin", ImportOutcome.INSTALLED, xyz), result)
        assertEquals(listOf("xyz.bin"), storedNames())
    }

    @Test
    fun reportsDamagedFileByItsName() {
        val result = importer.importFile(picked("xyz.bin", "xyy"))
        assertEquals(ImportResult("xyz.bin", ImportOutcome.DAMAGED, xyz), result)
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test
    fun reportsWrongSizeOfNamedFile() {
        val result = importer.importFile(picked("Hello.bin", "hell"))
        assertEquals(ImportResult("Hello.bin", ImportOutcome.WRONG_SIZE, hello), result)
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test
    fun doesNotReadUnknownFile() {
        val result = importer.importFile(PickedFile("photo.jpg", 100L) { throw AssertionError("opened") })
        assertEquals(ImportResult("photo.jpg", ImportOutcome.UNKNOWN), result)
    }

    @Test
    fun wrongFileKeepsInstalledOne() {
        importer.importFile(picked("abc.bin", "abc"))
        assertEquals(ImportOutcome.DAMAGED, importer.importFile(picked("abc.bin", "abd")).outcome)
        assertEquals(ImportOutcome.WRONG_SIZE, importer.importFile(picked("abc.bin", "ab")).outcome)
        assertEquals(ImportOutcome.UNKNOWN, importer.importFile(picked("other", "ab")).outcome)
        assertTrue(store.isInstalled(abc))
        assertEquals("abc", store.fileFor(abc).readText())
        assertEquals(listOf("abc.bin"), storedNames())
    }

    @Test
    fun readyAfterAllFiles() {
        importer.importFile(picked("a", "abc"))
        importer.importFile(picked("b", "xyz"))
        assertFalse(store.isReady())
        importer.importFile(picked("c", "hello"))
        assertTrue(store.isReady())
    }

    @Test
    fun measuresFileOfUnknownSize() {
        val result = importer.importFile(picked("download", "hello", size = null))
        assertEquals(ImportResult("download", ImportOutcome.INSTALLED, hello), result)
    }

    @Test(timeout = 10_000)
    fun stopsMeasuringEndlessFile() {
        val endless = PickedFile("endless", null) {
            object : InputStream() {
                override fun read(): Int = 'a'.code
            }
        }
        assertEquals(ImportOutcome.UNKNOWN, importer.importFile(endless).outcome)
    }

    @Test
    fun reportsFileThatCannotBeOpened() {
        val missing = importer.importFile(PickedFile("abc.bin", 3L) { null })
        assertEquals(ImportResult("abc.bin", ImportOutcome.FAILED, abc), missing)
        val denied = importer.importFile(PickedFile("hello.bin", 5L) { throw SecurityException("denied") })
        assertEquals(ImportResult("hello.bin", ImportOutcome.FAILED, hello), denied)
        val unsized = importer.importFile(PickedFile("abc.bin", null) { throw IOException("gone") })
        assertEquals(ImportResult("abc.bin", ImportOutcome.FAILED), unsized)
    }

    @Test
    fun brokenReadLeavesNothing() {
        val broken = PickedFile("abc.bin", 3L) {
            object : InputStream() {
                override fun read(): Int = throw IOException("broken")
            }
        }
        assertEquals(ImportOutcome.FAILED, importer.importFile(broken).outcome)
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test
    fun reportsProgressOfRecognizedFile() {
        val progress = mutableListOf<Pair<ModelFile, Long>>()
        importer.importFile(picked("download", "hello")) { spec, copied -> progress.add(spec to copied) }
        assertEquals(listOf(hello to 5L), progress)
    }

    @Test
    fun catalogSizesTellTheModelFilesApart() {
        assertEquals(ModelCatalog.files.size, ModelCatalog.files.map { it.size }.toSet().size)
    }
}
