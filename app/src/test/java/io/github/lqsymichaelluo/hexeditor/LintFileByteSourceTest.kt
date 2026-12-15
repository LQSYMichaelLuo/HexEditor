package io.github.lqsymichaelluo.hexeditor

import io.github.lumkit.io.impl.DefaultFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files

class LintFileByteSourceTest {

    @Test
    fun normalizesPlainQuotedAndUriPaths() {
        assertEquals("/storage/emulated/0/a.bin", normalizeFilePath("/storage/emulated/0/a.bin"))
        assertEquals(
            "/storage/emulated/0/a.bin",
            normalizeFilePath(" /storage/emulated/0/a.bin/ ")
        )
        assertEquals("/storage/emulated/0/a.bin", normalizeFilePath("\"/storage/emulated/0/a.bin\""))
        assertEquals("/storage/emulated/0/a.bin", normalizeFilePath("'/storage/emulated/0/a.bin'"))
        assertEquals(
            "/storage/emulated/0/Android/data/a.bin",
            normalizeFilePath("/storage/emulated/0/A\u200dndroid/data/a.bin")
        )
        assertEquals(
            "/storage/emulated/0/a b.bin",
            normalizeFilePath("file:///storage/emulated/0/a%20b.bin")
        )
        assertEquals(
            "/storage/emulated/0/a b.bin",
            normalizeFilePath("FILE:///storage/emulated/0/a%20b.bin")
        )
    }

    @Test
    fun rejectsInvalidPaths() {
        assertNull(normalizeFilePath(""))
        assertNull(normalizeFilePath("   "))
        assertNull(normalizeFilePath("file://"))
        assertNull(normalizeFilePath("file://a.bin"))
        assertNull(normalizeFilePath("file:///a%2.bin"))
        assertNull(normalizeFilePath("/a\u0000b"))
    }

    @Test
    fun resolvesOpenTargets() {
        assertTrue(resolveOpenTarget("/tmp/x.bin") is OpenTarget.FilePath)
        assertTrue(resolveOpenTarget("\"/tmp/x.bin\"") is OpenTarget.FilePath)
        assertTrue(
            resolveOpenTarget("file:///tmp/x.bin") is OpenTarget.FilePath
        )
        assertEquals(OpenTarget.Invalid, resolveOpenTarget(""))
        assertEquals(OpenTarget.Invalid, resolveOpenTarget("https://example.com/a.bin"))
        assertEquals(OpenTarget.Invalid, resolveOpenTarget("ftp://example.com/a.bin"))
    }

    @Test
    fun opensPathDocumentWithRandomAccess() {
        val dir = Files.createTempDirectory("hex-lint-test").toFile()
        val file = File(dir, "sample.bin")
        val size = 300_000
        val data = ByteArray(size) { (it % 251).toByte() }
        Files.write(file.toPath(), data)
        val progressReports = mutableListOf<Pair<Long, Long>>()

        openLintFileDocument(
            path = file.absolutePath,
            cacheDir = dir,
            onProgress = { copied, total -> progressReports.add(copied to total) },
            lintFileFactory = { DefaultFile(it) }
        ).use { document ->
            assertEquals(size.toLong(), document.size)
            assertEquals(300L % 251, document.readOriginalBytes(300, 1)[0].toLong())
            val tail = document.readPage(size.toLong() / PAGE_BYTES)
            assertEquals((size % PAGE_BYTES).toLong(), tail.size.toLong())
            assertEquals((size - 1L) % 251, tail[(size - 1) % PAGE_BYTES].toLong())
            assertEquals(listOf(0L to size.toLong()), progressReports)
        }
    }

    @Test
    fun opensQuotedPathsAndEmptyFiles() {
        val dir = Files.createTempDirectory("hex-lint-test").toFile()
        val file = File(dir, "empty.bin")
        Files.write(file.toPath(), ByteArray(0))

        openLintFileDocument(
            path = "\"${file.absolutePath}\"",
            cacheDir = dir,
            lintFileFactory = { DefaultFile(it) }
        ).use { document ->
            assertEquals(0L, document.size)
        }
    }

    @Test
    fun reportsMissingFiles() {
        val dir = Files.createTempDirectory("hex-lint-test").toFile()
        assertThrows(FileNotFoundException::class.java) {
            openLintFileDocument(
                path = File(dir, "missing.bin").absolutePath,
                cacheDir = dir,
                lintFileFactory = { DefaultFile(it) }
            )
        }
        assertThrows(FileNotFoundException::class.java) {
            openLintFileDocument(
                path = "\"missing.bin\"",
                cacheDir = dir,
                lintFileFactory = { DefaultFile(it) }
            )
        }
    }
}
