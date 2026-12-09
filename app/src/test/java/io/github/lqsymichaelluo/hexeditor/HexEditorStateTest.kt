package io.github.lqsymichaelluo.hexeditor

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HexEditorStateTest {
    @Test
    fun resumesTheLowNibbleAfterReflowAtAnOffsetBeyondTwoGiB() = runBlocking {
        val offset = 2L * 1024 * 1024 * 1024 + 35
        val source = FilledSource(offset + 96)
        ByteDocument(source).use { document ->
            val editor = HexEditorState(document)
            editor.loadPages(offset / PAGE_BYTES..offset / PAGE_BYTES, null)
            editor.select(offset)
            editor.typeDigit(0xA)
            editor.viewport = HexViewport(offset - 32, offset + 31)

            val row = restoredFirstRow(editor.viewport, editor.cursor?.offset, columns = 8, visibleRows = 3)
            assertTrue(offset / 8 in row until row + 3)
            assertEquals(HexCursor(offset, lowNibble = true), editor.cursor)
            assertEquals(0xA4, editor.byteAt(offset))

            editor.typeDigit(0xB)
            assertEquals(0xAB, editor.byteAt(offset))
            assertEquals(HexCursor(offset + 1), editor.cursor)
        }
    }

    @Test
    fun retainsRangeDirectionAndKeepsDocumentsIndependent() {
        ByteDocument().use { first ->
            ByteDocument().use { second ->
                val firstEditor = HexEditorState(first)
                val secondEditor = HexEditorState(second)
                firstEditor.select(42L)
                firstEditor.extendRange(17L)
                firstEditor.viewport = HexViewport(16L, 47L)
                secondEditor.select(0L)
                secondEditor.typeDigit(3)

                assertEquals(HexCursor(17L, anchor = 42L), firstEditor.cursor)
                assertEquals(17L..42L, firstEditor.cursor?.range)
                assertEquals(HexViewport(16L, 47L), firstEditor.viewport)
                assertEquals(HexCursor(0L, lowNibble = true), secondEditor.cursor)
                assertNull(secondEditor.viewport)
            }
        }
    }

    @Test
    fun readsAcrossPageBoundaryAndKeepsEofOutOfDocument() = runBlocking {
        val boundary = PAGE_BYTES.toLong()
        ByteDocument(FilledSource(boundary + 1)).use { document ->
            val editor = HexEditorState(document)
            editor.select(boundary)
            assertFalse(editor.canType())
            editor.loadPages(0L..1L, 1L)
            assertNull(editor.byteAt(-1))
            assertTrue(editor.canType())
            editor.typeDigit(0xC)

            assertArrayEquals(intArrayOf(0x34, 0xC4, -1, -1), editor.displayBytes(boundary - 1, 4))
        }
    }

    @Test
    fun typingZeroAtEofStillAddsAByte() {
        ByteDocument().use { document ->
            val editor = HexEditorState(document)
            editor.select(0L)
            editor.typeDigit(0)
            editor.typeDigit(0)

            assertEquals(1L, editor.size)
            assertEquals(1L, document.size)
            assertEquals(HexCursor(1L), editor.cursor)
            assertEquals(0, editor.byteAt(0L))
            assertArrayEquals(intArrayOf(0, -1, -1), editor.displayBytes(0L, 3))
        }
    }

    @Test
    fun asciiPreviewDisplaysPrintableBytesAndSpace() {
        val labels = buildAsciiLabels(0x20, 0x7E)
        assertEquals(" ", labels[0x20].text)
        assertEquals("A", labels[0x41].text)
        assertEquals("~", labels[0x7E].text)
        for (value in listOf(0x00, 0x1F, 0x7F, 0x85, 0xFF)) {
            assertEquals(".", labels[value].text)
        }
    }

    private class FilledSource(override val size: Long) : ByteSource {
        override fun read(position: Long, target: ByteArray, length: Int) {
            target.fill(0x34, 0, length)
        }

        override fun close() = Unit
    }
}
