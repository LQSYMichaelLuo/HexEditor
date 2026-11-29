package io.github.lqsymichaelluo.hexeditor

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream

private const val START_CAPACITY = 64 * 1024

fun Context.readBytesFromUri(uri: Uri): ByteArray {
    val declaredSize = contentResolver.querySize(uri)
    val input = contentResolver.openInputStream(uri)
        ?: throw IllegalStateException()

    return input.use { stream ->
        if (declaredSize in 1..Int.MAX_VALUE - 8) {
            readKnownSize(stream, declaredSize.toInt())
        } else {
            readUnknownSize(stream)
        }
    }
}

private fun ContentResolver.querySize(uri: Uri): Long = try {
    query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val i = c.getColumnIndex(OpenableColumns.SIZE)
            if (i >= 0 && !c.isNull(i)) c.getLong(i) else -1L
        } else -1L
    } ?: -1L
} catch (_: Exception) { -1L }

private fun readKnownSize(input: InputStream, size: Int): ByteArray {
    val buf = ByteArray(size)
    var read = 0
    while (read < size) {
        val n = input.read(buf, read, size - read)
        if (n < 0) return buf.copyOf(read)
        read += n
    }
    val extra = input.read()
    if (extra < 0) return buf
    return readUnknownSize(input, buf, extra)
}


private fun readUnknownSize(input: InputStream): ByteArray =
    readUnknownSize(input, null, -1)

private fun readUnknownSize(input: InputStream, prefix: ByteArray?, firstExtra: Int): ByteArray {
    var buf = prefix?.copyOf(maxOf(prefix.size * 2, START_CAPACITY)) ?: ByteArray(START_CAPACITY)
    var total = prefix?.size ?: 0
    if (firstExtra >= 0) buf[total++] = firstExtra.toByte()

    while (true) {
        if (total == buf.size) buf = buf.copyOf(buf.size * 2)
        val n = input.read(buf, total, buf.size - total)
        if (n < 0) break
        total += n
    }
    return if (total == buf.size) buf else buf.copyOf(total)
}