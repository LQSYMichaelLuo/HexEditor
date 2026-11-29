package io.github.lqsymichaelluo.hexeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.concurrent.CancellationException

class ByteDocumentTest {
    @Test
    fun overlaysOnlyEditsInTheRowWithoutReadingTheSource() {
        val source = PatternSource(PAGE_BYTES * 2L)
        ByteDocument(source).use { document ->
            val start = PAGE_BYTES.toLong()
            document.setByte(start - 1, 42, source.valueAt(start - 1))
            document.setByte(start, 0xff.toByte(), source.valueAt(start))
            document.setByte(start + 2, 0, source.valueAt(start + 2))
            document.setByte(start + 3, 42, source.valueAt(start + 3))
            val cells = intArrayOf(-1, 99, -1)

            document.applyEdits(start, cells)

            assertArrayEquals(intArrayOf(255, 99, 0), cells)
            assertEquals(0, source.reads)
        }
    }

    @Test
    fun overlaysFinalRowWithoutOverflowingItsEnd() {
        ByteDocument().use { document ->
            document.setByte(Long.MAX_VALUE - 1, 42, 0)
            val cells = intArrayOf(0, 0, -1, -1)

            document.applyEdits(Long.MAX_VALUE - 2, cells)

            assertArrayEquals(intArrayOf(0, 42, -1, -1), cells)
        }
    }

    @Test
    fun readsAndExportsThreeGiBWithFixedBuffers() {
        val size = 3L * 1024 * 1024 * 1024 + 19
        val source = PatternSource(size)
        ByteDocument(source).use { document ->
            assertEquals(size, document.size)
            assertEquals(0, source.reads)

            val page = size / PAGE_BYTES
            val tail = document.readPage(page)
            assertEquals(19, tail.size)
            assertEquals(source.valueAt(page * PAGE_BYTES), tail[0])
            assertEquals(1, source.reads)
            val highOffset = Int.MAX_VALUE.toLong() + 2
            val changes = sortedMapOf(
                COPY_BUFFER_BYTES - 1L to 0x11.toByte(),
                COPY_BUFFER_BYTES.toLong() to 0x22.toByte(),
                highOffset to 0x33.toByte(),
                size - 1 to 0x44.toByte(),
                size + 2 to 0x55.toByte()
            )
            changes.forEach { (offset, value) -> document.setByte(offset, value, source.valueAt(offset)) }
            assertEquals(0x33.toByte(), document.editedByte(highOffset))
            assertEquals(1, source.reads)

            val positions = changes.keys.flatMap { listOf(it - 1, it, it + 1) }
                .filter { it in 0 until document.size }.distinct().sorted()
            var written = 0L
            var verified = 0
            document.export(openOutput = {
                object : OutputStream() {
                    override fun write(value: Int) = error("Expected a buffered write")

                    override fun write(buffer: ByteArray, offset: Int, count: Int) {
                        assertTrue(count in 1..COPY_BUFFER_BYTES)
                        assertEquals(COPY_BUFFER_BYTES, buffer.size)
                        val end = written + count
                        while (verified < positions.size && positions[verified] < end) {
                            val position = positions[verified++]
                            val expected = changes[position] ?: source.valueAt(position)
                            assertEquals("Byte at $position", expected, buffer[offset + (position - written).toInt()])
                        }
                        written = end
                    }
                }
            })
            assertEquals(positions.size, verified)
            assertEquals(size + 3, written)
            assertEquals(COPY_BUFFER_BYTES, source.largestRead)
        }
        assertTrue(source.closed)
    }

    @Test
    fun exportKeepsItsEditsAndSourceWhenTheTabCloses() {
        val source = PatternSource(3)
        val document = ByteDocument(source)
        document.setByte(1, 0x55, source.valueAt(1))
        val output = ByteArrayOutputStream()

        document.export(openOutput = {
            document.setByte(1, source.valueAt(1), source.valueAt(1))
            document.setByte(3, 0, 0)
            document.close()
            assertTrue(!source.closed)
            output
        })
        assertEquals(listOf<Byte>(1, 0x55, 1), output.toByteArray().toList())
        assertEquals(4L, document.size)
        assertTrue(source.closed)
        assertThrows(IOException::class.java) { document.readPage(0) }
    }

    @Test
    fun exportPreservesCancellationWhenDeferredCloseAlsoFails() {
        val closeFailure = IOException("Source close failed")
        val cancelled = CancellationException("Export was cancelled")
        val source = object : ByteSource {
            override val size = 0L
            override fun read(position: Long, target: ByteArray, length: Int) = error("No reads expected")
            override fun close() = throw closeFailure
        }
        val document = ByteDocument(source)

        val failure = assertThrows(CancellationException::class.java) {
            document.export(openOutput = {
                document.close()
                throw cancelled
            })
        }

        assertSame(cancelled, failure)
        assertArrayEquals(arrayOf(closeFailure), failure.suppressed)
    }

    @Test
    fun detectsTruncatedSourceBeforeOpeningExportDestination() {
        val path = Files.createTempFile("hex-original-", ".bin")
        try {
            RandomAccessFile(path.toFile(), "rw").use { file ->
                file.setLength(COPY_BUFFER_BYTES + 1L)
                ByteDocument(ChannelByteSource(file.channel, file)).use { document ->
                    file.setLength(COPY_BUFFER_BYTES.toLong())
                    var outputOpened = false

                    assertThrows(EOFException::class.java) {
                        document.export(openOutput = {
                            outputOpened = true
                            ByteArrayOutputStream()
                        })
                    }

                    assertFalse(outputOpened)
                }
            }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test
    fun detectsSourceGrowthDuringExport() {
        val path = Files.createTempFile("hex-original-", ".bin")
        try {
            RandomAccessFile(path.toFile(), "rw").use { file ->
                file.setLength(1L)
                ByteDocument(ChannelByteSource(file.channel, file)).use { document ->
                    val written = ByteArrayOutputStream()
                    assertThrows(IOException::class.java) {
                        document.export(openOutput = {
                            file.setLength(2L)
                            written
                        })
                    }
                    assertEquals(1, written.size())
                }
            }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test
    fun newFileCanGrowWithZeroesAndExportWhenEmpty() {
        ByteDocument().use { document ->
            val empty = ByteArrayOutputStream()
            document.export(openOutput = { empty })
            assertEquals(0, empty.size())
            document.setByte(4, 0, 0)
            document.setByte(1, 0x20, 0)
            val output = ByteArrayOutputStream()
            document.export(openOutput = { output })
            assertEquals(listOf<Byte>(0, 0x20, 0, 0, 0), output.toByteArray().toList())
        }
    }

    private class PatternSource(override val size: Long) : ByteSource {
        var reads = 0
        var largestRead = 0
        var closed = false

        fun valueAt(position: Long): Byte =
            if (position < size) ((position / COPY_BUFFER_BYTES) % 97 + 1).toByte() else 0

        override fun read(position: Long, target: ByteArray, length: Int) {
            assertTrue(!closed)
            assertTrue(position >= 0 && position + length <= size)
            reads++
            largestRead = maxOf(largestRead, length)
            target.fill(valueAt(position), 0, length)
        }

        override fun close() {
            assertTrue(!closed)
            closed = true
        }
    }
}
