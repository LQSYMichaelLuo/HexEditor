package io.github.lqsymichaelluo.hexeditor.structure.parser

import io.github.lqsymichaelluo.hexeditor.ByteDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal class DocumentByteReader(private val document: ByteDocument) : ByteReader {
    override val length = document.size
    private var pageOffset = -1L
    private var page = byteArrayOf()

    override suspend fun read(offset: Long, size: Int): ByteArray {
        if (offset < 0 || offset > length || size < 0 || size.toLong() > length - offset) {
            throw ByteReadException(offset, size, "Read outside file")
        }
        val index = offset - pageOffset
        if (pageOffset >= 0 && index >= 0 && index <= page.size && size.toLong() <= page.size - index) {
            return page.copyOfRange(index.toInt(), index.toInt() + size)
        }
        if (size > PAGE_SIZE) return readDocument(offset, size)
        page = readDocument(offset, minOf(length - offset, PAGE_SIZE.toLong()).toInt())
        pageOffset = offset
        return page.copyOfRange(0, size)
    }

    private suspend fun readDocument(offset: Long, size: Int): ByteArray = withContext(Dispatchers.IO) {
        try {
            document.readBytes(offset, size)
        } catch (error: IllegalArgumentException) {
            throw ByteReadException(offset, size, error.message.orEmpty())
        } catch (error: IOException) {
            throw ByteReadException(offset, size, error.message.orEmpty())
        }
    }

    private companion object {
        const val PAGE_SIZE = 16 * 1024
    }
}
