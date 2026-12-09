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
    private val shifts = TreeMap<Long, Long>()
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
            for ([position, value] in edits.tailMap(start, true)) {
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
            storeEdit(position, value, original)
            length = maxOf(length, position + 1)
        }
    }

    fun readBytes(start: Long, count: Int): ByteArray {
        val result = readOriginalBytes(start, count)
        synchronized(lock) {
            require(start + count <= length)
            for ([position, value] in edits.subMap(start, true, start + count, false)) {
                result[(position - start).toInt()] = value
            }
        }
        return result
    }

    fun readOriginalBytes(start: Long, count: Int): ByteArray {
        require(count >= 0 && start in 0L..(Long.MAX_VALUE - count))
        return withSource { ByteArray(count).also { readOriginal(start, it, count) } }
    }

    fun overwrite(start: Long, bytes: ByteArray, original: ByteArray): Long {
        require(bytes.isNotEmpty() && bytes.size == original.size)
        require(start in 0L..(Long.MAX_VALUE - bytes.size))
        return synchronized(lock) {
            if (closed) throw IOException("Document is closed")
            require(start <= length)
            bytes.forEachIndexed { index, value ->
                storeEdit(
                    start + index,
                    value,
                    original[index]
                )
            }
            length = maxOf(length, start + bytes.size)
            length
        }
    }

    fun deleteArray(start: Long, count: Long): Long {
        require(start >= 0L && count >= 0L)
        if (count == 0L) return synchronized(lock) { length }
        return synchronized(lock) {
            if (closed) throw IOException("Document is closed")
            require(start <= length && count <= length - start) { "Deletion exceeds the document length" }
            val end = start + count
            val newLength = length - count

            edits.subMap(start, true, end, false).clear()

            val editTail = edits.tailMap(end, true)
            if (editTail.isNotEmpty()) {
                val moves = ArrayList<Pair<Long, Byte>>(editTail.size)
                editTail.forEach { [pos, v] -> moves.add((pos - count) to v) }
                editTail.clear()
                moves.forEach { [pos, v] -> edits[pos] = v }
            }

            var merged = count
            val shiftToMerge = shifts.subMap(start, true, end, true)
            for (v in shiftToMerge.values) merged += v
            shiftToMerge.clear()

            val shiftTail = shifts.tailMap(end, true)
            if (shiftTail.isNotEmpty()) {
                val moves = ArrayList<Pair<Long, Long>>(shiftTail.size)
                shiftTail.forEach { [k, v] -> moves.add((k - count) to v) }
                shiftTail.clear()
                moves.forEach { [k, v] -> shifts[k] = v }
            }
            shifts[start] = (shifts[start] ?: 0L) + merged

            length = newLength
            length
        }
    }

    fun insertArray(start: Long, bytes: ByteArray): Long {
        if (bytes.isEmpty()) return synchronized(lock) { length }
        val insertSize = bytes.size.toLong()
        return synchronized(lock) {
            if (closed) throw IOException("Document is closed")
            require(start in 0L..length) { "Insertion out of bounds" }

            var currentOffset = 0L
            for (v in shifts.headMap(start, true).values) currentOffset += v
            val startOffset = currentOffset

            val shiftAtStart = shifts[start]
            shifts.remove(start)

            val editTail = edits.tailMap(start, true)
            if (editTail.isNotEmpty()) {
                val moves = ArrayList<Pair<Long, Byte>>(editTail.size)
                editTail.forEach { [pos, v] -> moves.add((pos + insertSize) to v) }
                editTail.clear()
                moves.forEach { [pos, v] -> edits[pos] = v }
            }

            val shiftTail = shifts.tailMap(start, true)
            if (shiftTail.isNotEmpty()) {
                val moves = ArrayList<Pair<Long, Long>>(shiftTail.size)
                shiftTail.forEach { [k, v] -> moves.add((k + insertSize) to v) }
                shiftTail.clear()
                moves.forEach { [k, v] -> shifts[k] = v }
            }

            val exactDelta1 = originalSize - start - startOffset + (shiftAtStart ?: 0L)
            shifts[start] = exactDelta1

            val exactDelta2 = startOffset - insertSize - originalSize + start
            shifts[start + insertSize] = (shifts[start + insertSize] ?: 0L) + exactDelta2

            bytes.forEachIndexed { index, value ->
                if (value != 0.toByte()) {
                    edits[start + index] = value
                }
            }

            length += insertSize
            length
        }
    }

    private fun storeEdit(position: Long, value: Byte, original: Byte) {
        if (value == original) edits.remove(position) else edits[position] = value
    }

    fun readPage(page: Long): ByteArray {
        require(page in 0L..(Long.MAX_VALUE / PAGE_BYTES))
        val offset = page * PAGE_BYTES
        val count = (length - offset).coerceIn(0L, PAGE_BYTES.toLong()).toInt()
        return ByteArray(count).also { buffer ->
            if (count != 0) withSource { readOriginal(offset, buffer, count) }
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

    fun find(
        pattern: SearchPattern,
        previousOffset: Long?,
        direction: SearchDirection,
        checkActive: () -> Unit = {}
    ): ByteMatch? = withSource {
        require(pattern.size > 0)
        checkActive()
        val snapshot = snapshotEdits()
        val lastOffset = snapshot.size - pattern.size
        if (lastOffset < 0) return@withSource null
        val previous = previousOffset?.takeIf { it in 0L..lastOffset }
        val backwards = direction == SearchDirection.PREVIOUS
        val matcher = BytePatternMatcher(
            if (backwards) pattern.reversed() else pattern
        )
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
        readOriginal(start, target, count)

        val found = snapshot.positions.binarySearch(start)
        var editIndex = if (found >= 0) found else -(found + 1)
        val end = start + count
        while (editIndex < snapshot.positions.size && snapshot.positions[editIndex] < end) {
            target[(snapshot.positions[editIndex] - start).toInt()] = snapshot.values[editIndex]
            editIndex++
        }
    }

    private fun offsetAt(position: Long): Long {
        var sum = 0L
        for (v in shifts.headMap(position, true).values) sum += v
        return sum
    }

    private fun readOriginal(start: Long, target: ByteArray, count: Int) {
        if (count == 0) return
        val end = start + count.toLong()

        val nextBoundary = shifts.higherKey(start)
        if (nextBoundary == null || nextBoundary >= end) {
            val origStart = start + offsetAt(start)
            val fromSource = if (origStart < 0) 0 else (originalSize - origStart).coerceIn(0L, count.toLong()).toInt()
            if (fromSource != 0) source!!.read(origStart, target, fromSource)
            if (fromSource < count) target.fill(0, fromSource, count)
            return
        }

        var filled = 0
        var cur = start
        while (filled < count) {
            val boundary = shifts.higherKey(cur) ?: Long.MAX_VALUE
            val segEnd = minOf(end, boundary)
            val segLen = (segEnd - cur).toInt()
            val origStart = cur + offsetAt(cur)
            val fromSource = if (origStart < 0) 0 else (originalSize - origStart).coerceIn(0L, segLen.toLong()).toInt()
            if (fromSource != 0) {
                val temp = ByteArray(fromSource)
                source!!.read(origStart, temp, fromSource)
                System.arraycopy(temp, 0, target, filled, fromSource)
            }
            if (fromSource < segLen) target.fill(0, filled + fromSource, filled + segLen)
            filled += segLen
            cur = segEnd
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