package io.github.lqsymichaelluo.hexeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HexGridRowsTest {
    @Test
    fun viewportChangesOnlyWhenTheRowLayoutChanges() {
        val viewport = HexGridViewport(heightPx = 257, rowHeightPx = 32)

        assertEquals(viewport, HexGridViewport(heightPx = 287, rowHeightPx = 32))
        assertNotEquals(viewport, HexGridViewport(heightPx = 256, rowHeightPx = 32))
        assertNotEquals(viewport, HexGridViewport(heightPx = 288, rowHeightPx = 32))
        assertEquals(9, viewport.rowsToFill)
        assertTrue(viewport.canScroll(9))
    }

    @Test
    fun mapsRowsBeyondIntRangeAndKeepsTheEndReachable() {
        val columns = 4
        val size = 12L * 1024 * 1024 * 1024
        val lastRow = dataRowCount(size, columns) - 1
        assertTrue(lastRow > Int.MAX_VALUE)
        assertEquals(size, rowOffset(lastRow, 0, columns))

        val start = windowStartForRow(lastRow, lastRow + 1, 0L)
        assertEquals(ROW_WINDOW_SIZE - 1L, lastRow - start)
        assertEquals(0L, windowStartForRow(0L, lastRow + 1, start))

        val edge = ROW_WINDOW_SIZE - 1L
        val next = windowStartForRow(edge, lastRow + 1, 0L)
        assertEquals((ROW_WINDOW_SIZE / 2).toLong(), edge - next)
    }

    @Test
    fun hasAnAppendRowAtExactRowBoundaries() {
        assertEquals(1L, dataRowCount(0, 16))
        assertEquals(1L, dataRowCount(15, 16))
        assertEquals(2L, dataRowCount(16, 16))
        assertEquals(Long.MAX_VALUE, rowOffset(Long.MAX_VALUE / 10, 9, 10))
        assertEquals(Long.MAX_VALUE, dataRowCount(Long.MAX_VALUE, 1))
    }

    @Test
    fun keepsPreviouslyVisibleCursorOnScreenAfterChangingColumnsAndHeight() {
        val viewport = HexViewport(480L, 575L)
        val cursor = 557L
        val row = restoredFirstRow(viewport, cursor, columns = 8, visibleRows = 4)

        assertEquals(66L, row)
        assertTrue(cursor / 8 in row until row + 4)
    }

    @Test
    fun restoresBrowsingPositionWhenCursorWasAlreadyOffScreen() {
        val viewport = HexViewport(480L, 575L)
        assertEquals(60L, restoredFirstRow(viewport, 320L, columns = 8, visibleRows = 4))
        assertEquals(60L, restoredFirstRow(viewport, null, columns = 8, visibleRows = 4))
    }

    @Test
    fun scrollbarMidpointUsesScrollableRows() {
        val range = HexScrollRange(totalRows = 12L, viewportHeight = 8 * 32, rowHeight = 32)

        assertEquals(HexScrollPosition(2L, 0), range.position(0.5f))
        assertEquals(HexScrollPosition(4L, 0), range.position(1f))
        assertEquals(0.5f, range.fraction(2L, 0), 0f)
    }

    @Test
    fun scrollbarIncludesPartiallyVisibleRowsAndPreservesLongOffsets() {
        val range = HexScrollRange(totalRows = 12L, viewportHeight = 8 * 32 + 4, rowHeight = 32)

        assertEquals(HexScrollPosition(1L, 30), range.position(0.5f))
        assertEquals(HexScrollPosition(3L, 28), range.position(1f))
        assertEquals(1f, range.fraction(3L, 28), 0f)

        val huge = HexScrollRange(totalRows = Long.MAX_VALUE, viewportHeight = 32 * 8 + 1, rowHeight = 32)
        assertEquals(HexScrollPosition(Long.MAX_VALUE - 9, 31), huge.position(1f))
    }

    @Test
    fun scrollbarHasNoTravelWhenAllRowsFit() {
        val range = HexScrollRange(totalRows = 1L, viewportHeight = 8 * 32, rowHeight = 32)

        assertEquals(1.0, range.visibleFraction, 0.0)
        assertEquals(HexScrollPosition(0L, 0), range.position(1f))
    }
}
