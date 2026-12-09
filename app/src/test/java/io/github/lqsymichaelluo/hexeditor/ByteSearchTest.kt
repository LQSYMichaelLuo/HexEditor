package io.github.lqsymichaelluo.hexeditor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.CancellationException

class ByteSearchTest {
    @Test
    fun parsesHexPairsAndUtf8Text() {
        assertArrayEquals(byteArrayOf(0x4F, 0x2A, -1), SearchMode.HEX.parse("4f 2A\nFF")?.values)
        assertNull(SearchMode.HEX.parse("123"))
        assertNull(SearchMode.HEX.parse("XY"))
        assertNull(SearchMode.HEX.parse("  "))
        assertArrayEquals(" 搜索 ".encodeToByteArray(), SearchMode.TEXT.parse(" 搜索 ")?.values)
    }

    @Test
    fun numericModesFindTheSameByteSequence() {
        val queries = mapOf(
            SearchMode.BINARY to " 01001111\t101010 11111111\n0 ",
            SearchMode.OCTAL to " 117 052 377 0 ",
            SearchMode.DECIMAL to " 79 42 255 000 "
        )
        val expected = byteArrayOf(0x4F, 0x2A, -1, 0)
        ByteDocument(source(byteArrayOf(0x33) + expected)).use { document ->
            for ((mode, query) in queries) {
                val pattern = checkNotNull(mode.parse(query))
                assertArrayEquals(expected, pattern.values)
                assertMatch(document.find(pattern, null, SearchDirection.NEXT), 1)
            }
        }
    }

    @Test
    fun numericModesRejectInvalidDigitsAndValuesOutsideOneByte() {
        assertNull(SearchMode.BINARY.parse("101 2"))
        assertNull(SearchMode.BINARY.parse("100000000"))
        assertNull(SearchMode.OCTAL.parse("52 18"))
        assertNull(SearchMode.OCTAL.parse("400"))
        assertNull(SearchMode.DECIMAL.parse("256"))
        assertNull(SearchMode.DECIMAL.parse("10 -1"))
        assertNull(SearchMode.DECIMAL.parse("+2"))
        assertNull(SearchMode.DECIMAL.parse(" \t\n "))
    }

    @Test
    fun navigatesOverlappingMatchesInBothDirectionsAndWraps() {
        ByteDocument(source("ABABA".encodeToByteArray())).use { document ->
            val pattern = literal("ABA".encodeToByteArray())
            assertMatch(document.find(pattern, null, SearchDirection.NEXT), 0)
            assertMatch(document.find(pattern, 0, SearchDirection.NEXT), 2)
            assertMatch(document.find(pattern, 2, SearchDirection.NEXT), 0, wrapped = true)
            assertMatch(document.find(pattern, null, SearchDirection.PREVIOUS), 2)
            assertMatch(document.find(pattern, 2, SearchDirection.PREVIOUS), 0)
            assertMatch(document.find(pattern, 0, SearchDirection.PREVIOUS), 2, wrapped = true)
        }
    }

    @Test
    fun findsMatchesAcrossReadChunksAndSearchesTheEditedBytes() {
        val boundary = COPY_BUFFER_BYTES
        val data = ByteArray(boundary * 2)
        data[boundary - 1] = 0x12
        data[boundary] = 0x34
        ByteDocument(source(data)).use { document ->
            val pattern = literal(byteArrayOf(0x12, 0x34))
            for (direction in SearchDirection.entries) {
                assertMatch(document.find(pattern, null, direction), boundary - 1L)
            }
            document.setByte(boundary.toLong(), 0x56, 0x34)
            assertNull(document.find(pattern, null, SearchDirection.NEXT))
            document.setByte(data.size + 1L, 0x12, 0)
            assertMatch(
                document.find(literal(byteArrayOf(0, 0x12)), null, SearchDirection.PREVIOUS),
                data.size.toLong()
            )
        }
    }

    @Test
    fun handlesEmptyDocumentsAndCancelsBetweenReads() {
        ByteDocument().use { document ->
            assertNull(document.find(literal(byteArrayOf(0)), null, SearchDirection.NEXT))
        }
        ByteDocument(source(ByteArray(COPY_BUFFER_BYTES * 2))).use { document ->
            var checks = 0
            assertThrows(CancellationException::class.java) {
                document.find(literal(byteArrayOf(1)), null, SearchDirection.NEXT) {
                    if (++checks == 3) throw CancellationException()
                }
            }
        }
    }

    private fun literal(bytes: ByteArray) = SearchPattern(bytes, ByteArray(bytes.size) { 0xFF.toByte() })

    private fun assertMatch(match: ByteMatch?, offset: Long, wrapped: Boolean = false) {
        assertEquals(offset, checkNotNull(match).offset)
        assertEquals(wrapped, match.wrapped)
    }

    private fun source(data: ByteArray): ByteSource = object : ByteSource {
        override val size = data.size.toLong()

        override fun read(position: Long, target: ByteArray, length: Int) {
            val start = position.toInt()
            data.copyInto(target, startIndex = start, endIndex = start + length)
        }

        override fun close() = Unit
    }
}
