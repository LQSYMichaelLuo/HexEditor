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
            while (offset < snapshot.size) {
                checkActive()
                val count = minOf(buffer.size.toLong(), snapshot.size - offset).toInt()
                readSnapshot(snapshot, offset, buffer, count)
                output.write(buffer, 0, count)
                offset += count
            }
            checkActive()
            source?.verifyLength()
        }
    }

    /**
     * Finds a match in the edited document. Starting offsets are exclusive of the previous
     * match so consecutive searches can find overlapping occurrences.
     */
    fun find(
        pattern: ByteArray,
        previousOffset: Long?,
        direction: SearchDirection,
        checkActive: () -> Unit = {}
    ): ByteMatch? = withSource {
        require(pattern.isNotEmpty())
        checkActive()
        val snapshot = snapshotEdits()
        val lastOffset = snapshot.size - pattern.size
        if (lastOffset < 0) return@withSource null
        val previous = previousOffset?.takeIf { it in 0L..lastOffset }
        val backwards = direction == SearchDirection.PREVIOUS
        val matcher = BytePatternMatcher(if (backwards) pattern.reversedArray() else pattern)
        val buffer = ByteArray(minOf(COPY_BUFFER_BYTES.toLong(), snapshot.size).toInt())
        source?.verifyLength()

        fun scan(offsets: LongRange): Long? {
            if (offsets.isEmpty()) return null
            matcher.reset()
            val end = offsets.last + pattern.size
            var position = if (backwards) end else offsets.first
            while (if (backwards) position > offsets.first else position < end) {
                checkActive()
                val remaining = if (backwards) position - offsets.first else end - position
                val count = minOf(remaining, buffer.size.toLong()).toInt()
                val start = if (backwards) position - count else position
                readSnapshot(snapshot, start, buffer, count)

                val indices = if (backwards) (count - 1 downTo 0) else (0 until count)
                for (index in indices) {
                    if (matcher.accept(buffer[index])) {
                        return if (backwards) start + index else start + index - pattern.size + 1
                    }
                }
                position = if (backwards) start else start + count
            }
            return null
        }

        val offsets = if (backwards) 0L..(previous?.minus(1) ?: lastOffset)
        else (previous?.plus(1) ?: 0L)..lastOffset
        val match = scan(offsets)?.let { ByteMatch(it, wrapped = false) }
            ?: previous?.let {
                val wrappedOffsets = if (backwards) it..lastOffset else 0L..it
                scan(wrappedOffsets)?.let { offset -> ByteMatch(offset, wrapped = true) }
            }
        checkActive()
        source?.verifyLength()
        match
    }

    private fun readSnapshot(snapshot: EditSnapshot, start: Long, target: ByteArray, count: Int) {
        val fromSource = (originalSize - start).coerceIn(0L, count.toLong()).toInt()
        if (fromSource != 0) source!!.read(start, target, fromSource)
        if (fromSource < count) target.fill(0, fromSource, count)

        val found = snapshot.positions.binarySearch(start)
        var editIndex = if (found >= 0) found else -(found + 1)
        val end = start + count
        while (editIndex < snapshot.positions.size && snapshot.positions[editIndex] < end) {
            target[(snapshot.positions[editIndex] - start).toInt()] = snapshot.values[editIndex]
            editIndex++
        }
    }

    private fun snapshotEdits(): EditSnapshot = synchronized(lock) {
        val positions = LongArray(edits.size)
        val values = ByteArray(edits.size)
        edits.entries.forEachIndexed { index, edit ->
            positions[index] = edit.key
            values[index] = edit.value
        }
        EditSnapshot(length, positions, values)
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

    private class EditSnapshot(val size: Long, val positions: LongArray, val values: ByteArray)
}
