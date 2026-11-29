package io.github.lqsymichaelluo.hexeditor

import android.content.Context
import android.net.Uri
import java.io.Closeable
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

class SafByteSource(context: Context, uri: Uri) : Closeable {

    private val pfd = requireNotNull(context.contentResolver.openFileDescriptor(uri, "rw")) {
        "Cannot open $uri"
    }
    private val reader: FileChannel = FileInputStream(pfd.fileDescriptor).channel
    private val writer: FileChannel = FileOutputStream(pfd.fileDescriptor).channel

    @Volatile
    private var closed = false

    val size: Long
        get() = if (closed) 0L else reader.size()

    fun read(position: Long, buffer: ByteArray): Int {
        if (closed) return 0
        val bb = ByteBuffer.wrap(buffer)
        while (bb.hasRemaining()) {
            val n = reader.read(bb, position + bb.position())
            if (n < 0) break
        }
        return bb.position()
    }

    fun write(position: Long, value: Byte) {
        if (closed) return
        writer.write(ByteBuffer.wrap(byteArrayOf(value)), position)
    }

    fun flush() {
        if (closed) return
        writer.force(true)
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { writer.close() }
        runCatching { reader.close() }
        runCatching { pfd.close() }
    }
}