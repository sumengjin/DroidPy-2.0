package org.droidpy.next.runtime

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OfficialPythonRuntimeArchiveExtractorTest {
    private lateinit var root: File
    private val release = OfficialPythonRuntimeCatalog.primary()
    private val extractor = OfficialPythonRuntimeArchiveExtractor()

    @Before
    fun setUp() {
        root = Files.createTempDirectory("droidpy-runtime-extract").toFile()
    }

    @Test
    fun extractsOfficialLayoutAndKeepsSafeRelativeInterpreterSymlink() {
        val archive = createArchive { tar ->
            addDirectory(tar, "./")
            addDirectory(tar, "./prefix")
            addDirectory(tar, "./prefix/bin")
            addDirectory(tar, "./prefix/lib")
            addFile(tar, "./prefix/bin/python3.14", "interpreter".toByteArray(), 0b111101101)
            addSymlink(tar, "./prefix/bin/python3", "python3.14")
            addFile(tar, "./prefix/lib/${release.libpython}", arm64ElfHeader(), 0b110100100)
        }
        val staging = File(root, "staging")

        val prefix = extractor.extractArchivePayload(archive, staging, release)

        assertTrue(File(prefix, "bin/python3").isFile)
        assertTrue(File(prefix, "bin/python3").canExecute())
        assertTrue(Files.isSymbolicLink(File(prefix, "bin/python3").toPath()))
        assertTrue(File(prefix, "lib/${release.libpython}").isFile)
    }

    @Test
    fun rejectsPathTraversalAndRemovesPartialStagingTree() {
        val archive = createArchive { tar ->
            addDirectory(tar, "prefix")
            addFile(tar, "../escape", byteArrayOf(1))
        }
        val staging = File(root, "staging")

        assertThrows(IOException::class.java) {
            extractor.extractArchivePayload(archive, staging, release)
        }

        assertFalse(staging.exists())
        assertFalse(File(root, "escape").exists())
    }

    @Test
    fun rejectsSymbolicLinkThatEscapesStaging() {
        val archive = createArchive { tar ->
            addDirectory(tar, "prefix")
            addDirectory(tar, "prefix/bin")
            addSymlink(tar, "prefix/bin/python3", "../../../../outside")
        }
        val staging = File(root, "staging")

        assertThrows(IOException::class.java) {
            extractor.extractArchivePayload(archive, staging, release)
        }

        assertFalse(staging.exists())
    }

    @Test
    fun rejectsDuplicateNormalizedPaths() {
        val archive = createArchive { tar ->
            addDirectory(tar, "prefix")
            addFile(tar, "prefix/readme", byteArrayOf(1))
            addFile(tar, "./prefix/readme", byteArrayOf(2))
        }

        assertThrows(IOException::class.java) {
            extractor.extractArchivePayload(archive, File(root, "staging"), release)
        }
    }

    @Test
    fun rejectsNonArm64Libpython() {
        val wrongElf = arm64ElfHeader().also { it[18] = 62 }
        val archive = createArchive { tar ->
            addDirectory(tar, "prefix")
            addDirectory(tar, "prefix/bin")
            addDirectory(tar, "prefix/lib")
            addFile(tar, "prefix/bin/python3", "interpreter".toByteArray(), 0b111101101)
            addFile(tar, "prefix/lib/${release.libpython}", wrongElf)
        }

        assertThrows(IOException::class.java) {
            extractor.extractArchivePayload(archive, File(root, "staging"), release)
        }
    }

    private fun createArchive(write: (TarArchiveOutputStream) -> Unit): File {
        val archive = File(root, "fixture.tar.gz")
        val bytes = ByteArrayOutputStream()
        GzipCompressorOutputStream(bytes).use { gzip ->
            TarArchiveOutputStream(gzip).use { tar -> write(tar) }
        }
        archive.writeBytes(bytes.toByteArray())
        return archive
    }

    private fun addDirectory(tar: TarArchiveOutputStream, name: String) {
        val directoryName = if (name.endsWith("/")) name else "$name/"
        val entry = TarArchiveEntry(directoryName, TarArchiveEntry.LF_DIR).apply {
            mode = 0b111101101
            size = 0
        }
        tar.putArchiveEntry(entry)
        tar.closeArchiveEntry()
    }

    private fun addFile(
        tar: TarArchiveOutputStream,
        name: String,
        payload: ByteArray,
        mode: Int = 0b110100100
    ) {
        val entry = TarArchiveEntry(name).apply {
            this.mode = mode
            size = payload.size.toLong()
        }
        tar.putArchiveEntry(entry)
        tar.write(payload)
        tar.closeArchiveEntry()
    }

    private fun addSymlink(tar: TarArchiveOutputStream, name: String, target: String) {
        val entry = TarArchiveEntry(name, TarArchiveEntry.LF_SYMLINK).apply {
            linkName = target
            size = 0
        }
        tar.putArchiveEntry(entry)
        tar.closeArchiveEntry()
    }

    private fun arm64ElfHeader(): ByteArray = ByteArray(20).apply {
        this[0] = 0x7f
        this[1] = 'E'.code.toByte()
        this[2] = 'L'.code.toByte()
        this[3] = 'F'.code.toByte()
        this[4] = 2
        this[5] = 1
        this[18] = 183.toByte()
        this[19] = 0
    }
}
