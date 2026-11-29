package io.github.lqsymichaelluo.hexeditor

import java.io.Closeable
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.TreeMap

internal const val PAGE_BYTES = 16 * 1024
internal const val COPY_BUFFER_BYTES = 128 * 1024

internal interface ByteSource : Closeable {
    val size: Long
    fun read(position: Long, target: ByteArray, length: Int)
    fun verifyLength() = Unit
}

internal class ChannelByteSource(
    private val channel: FileChannel,
    private val owner: Closeable
) : ByteSource {
    override val size = channel.size()

    override fun read(position: Long, target: ByteArray, length: Int) {
        val buffer = ByteBuffer.wrap(target, 0, length)
        while (buffer.hasRemaining()) {
            val count = channel.read(buffer, position + buffer.position())
            if (count < 0) throw EOFException("Document ended during a read")
            if (count == 0) throw IOException("Document read made no progress")
        }
    }

    override fun close() = owner.close()

    override fun verifyLength() {
        val currentSize = channel.size()
        if (currentSize < size) throw EOFException("Document was truncated after it was opened")
        if (currentSize > size) throw IOException("Document grew after it was opened")
    }
}

internal class ByteDocument(private val source: ByteSource? = null) : Closeable {
    val originalSize = source?.size ?: 0L
    private val lock = Any()
    private val edits = TreeMap<Long, Byte>()
    private var length = originalSize
    private var closed = false
    private var sourceUsers = 0

    val size: Long
        get() = synchronized(lock) { length }

    fun editedByte(position: Long): Byte? = synchronized(lock) { edits[position] }

    fun applyEdits(start: Long, values: IntArray) {
        require(start >= 0)
        if (values.isEmpty()) return

        synchronized(lock) {
            if (edits.isEmpty()) return
            for ((position, value) in edits.tailMap(start, true)) {
                val index = position - start
                if (index >= values.size) break
                values[index.toInt()] = value.toInt() and 0xFF
            }
        }
    }

    fun setByte(position: Long, value: Byte, original: Byte) {
        require(position in 0L until Long.MAX_VALUE)
        synchronized(lock) {
            check(!closed)
            if (value == original) edits.remove(position) else edits[position] = value
            length = maxOf(length, position + 1)
        }
    }

    fun readPage(page: Long): ByteArray {
        require(page in 0L..(Long.MAX_VALUE / PAGE_BYTES))
        val offset = page * PAGE_BYTES
        val count = (originalSize - offset).coerceIn(0L, PAGE_BYTES.toLong()).toInt()
        return ByteArray(count).also { buffer ->
            if (count != 0) withSource { source!!.read(offset, buffer, count) }
        }
    }

    fun export(openOutput: () -> OutputStream, checkActive: () -> Unit = {}) = withSource {
        checkActive()
        val snapshot = snapshotEdits()
        checkActive()
        source?.verifyLength()
        openOutput().use { output ->
            val buffer = ByteArray(minOf(COPY_BUFFER_BYTES.toLong(), snapshot.size).toInt())
            var offset = 0L
            var editIndex = 0
            while (offset < snapshot.size) {
                checkActive()
                val count = minOf(buffer.size.toLong(), snapshot.size - offset).toInt()
                val fromSource = (originalSize - offset).coerceIn(0L, count.toLong()).toInt()
                if (fromSource != 0) source!!.read(offset, buffer, fromSource)
                if (fromSource < count) buffer.fill(0, fromSource, count)

                val end = offset + count
                while (editIndex < snapshot.positions.size && snapshot.positions[editIndex] < end) {
                    buffer[(snapshot.positions[editIndex] - offset).toInt()] =
                        snapshot.values[editIndex]
                    editIndex++
                }
                output.write(buffer, 0, count)
                offset = end
            }
            checkActive()
            source?.verifyLength()
        }
    }

    private fun snapshotEdits(): ExportSnapshot = synchronized(lock) {
        val positions = LongArray(edits.size)
        val values = ByteArray(edits.size)
        edits.entries.forEachIndexed { index, edit ->
            positions[index] = edit.key
            values[index] = edit.value
        }
        ExportSnapshot(length, positions, values)
    }

    private inline fun <T> withSource(read: () -> T): T {
        synchronized(lock) {
            if (closed) throw IOException("Document is closed")
            sourceUsers++
        }
        return Closeable {
            val release = synchronized(lock) { --sourceUsers == 0 && closed }
            if (release) source?.close()
        }.use { read() }
    }

    override fun close() {
        val release = synchronized(lock) {
            if (closed) return
            closed = true
            sourceUsers == 0
        }
        if (release) source?.close()
    }

    private class ExportSnapshot(val size: Long, val positions: LongArray, val values: ByteArray)
}
