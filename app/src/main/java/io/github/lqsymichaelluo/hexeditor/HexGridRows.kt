package io.github.lqsymichaelluo.hexeditor

import kotlin.math.roundToInt

internal const val ROW_WINDOW_SIZE = 1_000_000
private const val ROW_WINDOW_MARGIN = 512

internal fun dataRowCount(size: Long, columns: Int): Long =
    (size / columns).coerceAtMost(Long.MAX_VALUE - 1) + 1

@ConsistentCopyVisibility
internal data class HexGridViewport private constructor(
    val fullRows: Int,
    private val hasPartialRow: Boolean,
    val rowHeightPx: Int
) {
    constructor(heightPx: Int, rowHeightPx: Int) : this(
        heightPx / rowHeightPx,
        heightPx % rowHeightPx != 0,
        rowHeightPx
    )

    val rowsToFill = (fullRows + if (hasPartialRow) 1 else 0).coerceAtLeast(1)

    fun displayedRows(dataRows: Long): Long = maxOf(dataRows, rowsToFill.toLong())

    fun canScroll(dataRows: Long): Boolean = dataRows > fullRows
}

internal fun rowOffset(row: Long, column: Int, columns: Int): Long {
    if (row > Long.MAX_VALUE / columns) return Long.MAX_VALUE
    val start = row * columns
    return start + minOf(column.toLong(), Long.MAX_VALUE - start)
}

internal data class HexViewport(
    val firstByte: Long,
    val lastByte: Long,
    val columns: Int
)

internal fun restoredFirstRow(
    viewport: HexViewport?,
    cursorOffset: Long?,
    columns: Int,
    visibleRows: Int
): Long {
    if (viewport == null) return (cursorOffset ?: 0L) / columns
    val firstRow = viewport.firstByte / columns
    if (cursorOffset == null || cursorOffset !in viewport.firstByte..viewport.lastByte) return firstRow

    val cursorRow = cursorOffset / columns
    val firstRowWithCursor = (cursorRow - visibleRows + 1).coerceAtLeast(0L)
    return firstRow.coerceIn(firstRowWithCursor, cursorRow)
}

internal fun windowStartForRow(row: Long, totalRows: Long, previousStart: Long): Long {
    val maxStart = (totalRows - ROW_WINDOW_SIZE).coerceAtLeast(0L)
    val current = previousStart.coerceIn(0L, maxStart)
    val minRow = current + if (current > 0) ROW_WINDOW_MARGIN else 0
    val maxRow = current + ROW_WINDOW_SIZE - if (current < maxStart) ROW_WINDOW_MARGIN else 0
    return if (row in minRow until maxRow) current
    else (row - ROW_WINDOW_SIZE / 2).coerceIn(0L, maxStart)
}

internal data class HexScrollPosition(val row: Long, val offsetPx: Int)

internal class HexScrollRange(totalRows: Long, viewportHeight: Int, private val rowHeight: Int) {
    val visibleFraction = (viewportHeight.toDouble() / rowHeight / totalRows).coerceIn(0.0, 1.0)
    private val fullRowsLeft = (totalRows - viewportHeight / rowHeight).coerceAtLeast(0L)
    private val partialViewportRow = viewportHeight % rowHeight
    private val end = if (fullRowsLeft > 0L && partialViewportRow > 0) {
        HexScrollPosition(fullRowsLeft - 1, rowHeight - partialViewportRow)
    } else {
        HexScrollPosition(fullRowsLeft, 0)
    }
    private val scrollableRows = end.row + end.offsetPx.toDouble() / rowHeight

    fun fraction(row: Long, offsetPx: Int): Float {
        if (scrollableRows <= 0.0) return 0f
        return ((row + offsetPx.toDouble() / rowHeight) / scrollableRows).coerceIn(0.0, 1.0).toFloat()
    }

    fun position(fraction: Float): HexScrollPosition {
        if (fraction <= 0f) return HexScrollPosition(0L, 0)
        if (fraction >= 1f) return end
        val target = fraction.toDouble() * scrollableRows
        val row = target.toLong().coerceAtMost(end.row)
        val offset = ((target - row) * rowHeight).roundToInt()
        return when {
            row == end.row -> HexScrollPosition(row, offset.coerceAtMost(end.offsetPx))
            offset == rowHeight -> HexScrollPosition(row + 1, 0)
            else -> HexScrollPosition(row, offset)
        }
    }
}

