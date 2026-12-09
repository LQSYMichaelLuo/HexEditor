package io.github.lqsymichaelluo.hexeditor.structure.parser

interface ByteReader {
    val length: Long

    suspend fun read(offset: Long, size: Int): ByteArray
}

class ByteReadException(
    val offset: Long,
    val size: Int,
    message: String
) : Exception(message)

suspend fun ByteReader.readByte(offset: Long): Int =
    read(offset, 1)[0].toInt() and 0xFF

suspend fun ByteReader.readBytes(offset: Long, size: Int): ByteArray =
    read(offset, size)