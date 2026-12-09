package io.github.lqsymichaelluo.hexeditor.structure.parser

class ByteArrayByteReader(private val bytes: ByteArray) : ByteReader {
    override val length = bytes.size.toLong()

    override suspend fun read(offset: Long, size: Int): ByteArray {
        if (offset < 0 || offset > length || size < 0 || size.toLong() > length - offset) {
            throw ByteReadException(offset, size, "Read outside file")
        }
        return bytes.copyOfRange(offset.toInt(), offset.toInt() + size)
    }
}
