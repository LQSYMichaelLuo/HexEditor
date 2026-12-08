package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val HexCellWidth = 24.dp
private val AsciiCellMinWidth = 8.dp
private val DividerWidth = 3.dp
private val RowHeight = 32.dp
private val ScrollerWidth = 12.dp
private val GutterWidth = 12.dp
private val EmptyHexCell = AnnotatedString("··")
private val EmptyAsciiCell = AnnotatedString(".")
private val CursorAsciiCell = AnnotatedString("_")
private val AsciiLabels = Array(256) { AnnotatedString(ByteChars[it]) }
private val ActiveNibble = SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold)
private val PlainNibble = SpanStyle()

@Composable
internal fun HexGrid(state: HexEditorState, compact: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val background = Color(
        ColorUtils.blendARGB(
            scheme.surfaceContainer.toArgb(),
            scheme.surface.toArgb(),
            0.35f
        )
    )
    val shape = if (compact) RectangleShape else RoundedCornerShape(8.dp)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontFamily = FontFamily.Monospace))

    BoxWithConstraints(modifier.background(background, shape).clipToBounds()) {
        val contentWidth = maxWidth - GutterWidth - ScrollerWidth
        val columnWidth = HexCellWidth + AsciiCellMinWidth
        val rowHeightPx = with(density) { RowHeight.roundToPx().coerceAtLeast(1) }
        val viewport = HexGridViewport(constraints.maxHeight, rowHeightPx)
        val maxColumns = ((contentWidth - DividerWidth * 2) / columnWidth).toInt().coerceIn(1, 32)
        val lastPaddingOffset = rowOffset(viewport.rowsToFill - 1L, 0, maxColumns)
        val offsetDigits = hexDigits(maxOf(state.size, lastPaddingOffset))
        val naturalOffsetWidth = remember(textMeasurer, density, style, offsetDigits) {
            with(density) {
                textMeasurer.measure(AnnotatedString("F".repeat(offsetDigits)), style).size.width.toDp() + 8.dp
            }
        }
        val maxOffsetWidth = (contentWidth - DividerWidth * 2 - columnWidth).coerceAtLeast(0.dp)
        val offsetWidth = naturalOffsetWidth.coerceAtMost(maxOffsetWidth)
        val dataWidth = contentWidth - offsetWidth - DividerWidth * 2
        val columns = (dataWidth / columnWidth).toInt().coerceIn(1, 32)
        val columnsAt = remember(density, offsetWidth, columns, contentWidth) {
            with(density) {
                val hexStart = (offsetWidth + DividerWidth).toPx()
                val hexWidth = HexCellWidth.toPx()
                val asciiStart = hexStart + columns * hexWidth + DividerWidth.toPx()
                GridColumns(columns, hexStart, hexWidth, asciiStart, (contentWidth.toPx() - asciiStart) / columns)
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            key(state, columns) {
                HexGridContent(state, columnsAt, viewport, offsetDigits, offsetWidth)
            }
        }
    }
}

private class GridColumns(
    val count: Int,
    private val hexStart: Float,
    private val hexWidth: Float,
    private val asciiStart: Float,
    private val asciiWidth: Float
) {
    fun at(x: Float): Int = when {
        x < hexStart -> 0
        x < hexStart + count * hexWidth -> ((x - hexStart) / hexWidth).toInt()
        else -> ((x - asciiStart) / asciiWidth.coerceAtLeast(1f)).toInt()
    }.coerceIn(0, count - 1)
}

@Composable
private fun HexGridContent(
    state: HexEditorState,
    layout: GridColumns,
    viewport: HexGridViewport,
    offsetDigits: Int,
    offsetWidth: Dp
) {
    val columns = layout.count
    val totalRows = dataRowCount(state.size, columns)
    val canScroll = viewport.canScroll(totalRows)
    val listCanScroll by rememberUpdatedState(canScroll)
    val windowRows = minOf(viewport.displayedRows(totalRows), ROW_WINDOW_SIZE.toLong()).toInt()
    val initialRow = remember {
        if (canScroll) {
            restoredFirstRow(state.viewport, state.cursor?.offset, columns, viewport.fullRows.coerceAtLeast(1))
                .coerceAtMost(totalRows - 1)
        } else {
            0L
        }
    }
    val initialWindow = remember { windowStartForRow(initialRow, totalRows, 0L) }
    val list = remember { LazyListState((initialRow - initialWindow).toInt()) }
    var windowStart by remember { mutableLongStateOf(initialWindow) }
    val firstWindowRow = windowStart
    var selectingRange by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val seekToRow by rememberUpdatedState<(Long, Int) -> Unit> { row, scrollOffset ->
        val target = row.coerceIn(0L, totalRows - 1)
        val start = windowStartForRow(target, totalRows, windowStart)
        windowStart = start
        list.requestScrollToItem((target - start).toInt(), scrollOffset)
    }
    val hitTest by rememberUpdatedState<(Offset) -> Long?> { point ->
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull {
            point.y >= it.offset && point.y < it.offset + it.size
        }
        (item?.key as? Long)?.let {
            rowOffset(it, layout.at(point.x), columns).coerceAtMost(state.size)
        }
    }

    LaunchedEffect(list, totalRows) {
        snapshotFlow {
            if (list.isScrollInProgress) null
            else list.measuredRows()?.first?.takeIf { it == windowStart + list.firstVisibleItemIndex }
        }
            .collect { row ->
                if (row != null && windowStartForRow(row, totalRows, windowStart) != windowStart) {
                    seekToRow(row, list.firstVisibleItemScrollOffset)
                }
            }
    }

    LaunchedEffect(list, state.retryCount) {
        snapshotFlow { list.measuredRows() to state.cursor?.offset?.takeIf { it < state.originalSize }?.div(PAGE_BYTES) }
            .map { (measured, cursorPage) ->
                val rows = measured ?: (initialRow..initialRow)
                val first = rowOffset(rows.first, 0, columns)
                val last = rowOffset(rows.last, columns - 1, columns)
                if (measured != null) state.viewport = HexViewport(first, last)

                val visible = if (first < state.originalSize) {
                    (first / PAGE_BYTES)..(minOf(last, state.originalSize - 1) / PAGE_BYTES)
                } else {
                    LongRange.EMPTY
                }
                visible to cursorPage
            }
            .distinctUntilChanged()
            .collectLatest { (visible, cursorPage) -> state.loadPages(visible, cursorPage) }
    }

    LaunchedEffect(list) {
        var previousCursor = state.cursor?.offset
        var wasDragging = selectingRange
        snapshotFlow { Triple(state.cursor?.offset, selectingRange, state.pendingSearchOffset) }
            .collect { (cursor, dragging, match) ->
                val target = match ?: cursor?.takeIf { it != previousCursor || wasDragging }
                if (target != null && !dragging) {
                    val row = target / columns
                    val visible = list.measuredRows()
                    if (visible == null || row !in visible) seekToRow(row, 0)
                    if (match != null) state.finishSearchJump()
                }
                previousCursor = cursor
                wasDragging = dragging
            }
    }

    LaunchedEffect(list, state.pendingJumpOffset) {
        val target = state.pendingJumpOffset ?: return@LaunchedEffect
        if (!selectingRange) {
            val row = target / columns
            val visible = list.measuredRows()
            if (visible == null || row !in visible) seekToRow(row, 0)
            state.consumeJumpOffset()
        }
    }

    Box(Modifier.fillMaxSize().padding(start = GutterWidth)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = ScrollerWidth)
                .pointerInput(state) { detectTapGestures { hitTest(it)?.let(state::select) } }
                .pointerInput(state, haptics) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            hitTest(point)?.let {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectingRange = true
                                state.select(it)
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val height = list.layoutInfo.viewportSize.height.toFloat()
                            if (height > 0f) {
                                val point = change.position
                                val step = when {
                                    point.y < 0f -> -24f
                                    point.y > height -> 24f
                                    else -> 0f
                                }
                                if (step != 0f && listCanScroll) scope.launch { list.scrollBy(step) }
                                hitTest(point.copy(y = point.y.coerceIn(0f, height - 1)))?.let(state::extendRange)
                            }
                        },
                        onDragEnd = { selectingRange = false },
                        onDragCancel = { selectingRange = false }
                    )
                },
            state = list,
            userScrollEnabled = canScroll
        ) {
            items(windowRows, key = { firstWindowRow + it }) { index ->
                val start = rowOffset(firstWindowRow + index, 0, columns)
                HexRow(state, start, columns, offsetDigits, offsetWidth)
            }
        }
        HexScrollbar(
            list = list,
            totalRows = totalRows,
            rowHeight = viewport.rowHeightPx,
            onSeek = { seekToRow(it.row, it.offsetPx) },
            modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 4.dp).fillMaxHeight().width(ScrollerWidth)
        )
    }
}

private fun LazyListState.measuredRows(): LongRange? {
    val items = layoutInfo.visibleItemsInfo
    val first = items.firstOrNull()?.key as? Long ?: return null
    val last = items.last().key as Long
    return first..last
}

private object RowBytesEquality : SnapshotMutationPolicy<IntArray> {
    override fun equivalent(a: IntArray, b: IntArray): Boolean = a.contentEquals(b)
}

private data class RowSelection(val range: IntRange, val cursorColumn: Int, val lowNibble: Boolean)

private fun HexCursor.selectionInRow(start: Long, columns: Int): RowSelection? {
    val selected = range
    val first = (selected.first - start).coerceAtLeast(0L)
    val last = (selected.last - start).coerceAtMost(columns - 1L)
    if (first > last) return null
    val column = (offset - start).takeIf { it in 0L until columns }?.toInt() ?: -1
    return RowSelection(first.toInt()..last.toInt(), column, lowNibble && column >= 0)
}

@Composable
private fun HexRow(state: HexEditorState, start: Long, columns: Int, offsetDigits: Int, offsetWidth: Dp) {
    val values by remember(state, start, columns) {
        derivedStateOf(RowBytesEquality) { state.displayBytes(start, columns) }
    }
    val dataColumns by remember(state, start, columns) {
        derivedStateOf(structuralEqualityPolicy()) { (state.size - start).coerceIn(0L, columns.toLong()).toInt() }
    }
    val selection by remember(state, start, columns) {
        derivedStateOf(structuralEqualityPolicy()) { state.cursor?.selectionInRow(start, columns) }
    }
    val offset = remember(start, offsetDigits) { formatHexOffset(start, offsetDigits) }
    val scheme = MaterialTheme.colorScheme

    Row(Modifier.fillMaxWidth().height(RowHeight), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = offset,
            modifier = Modifier.width(offsetWidth),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = if (dataColumns > 0) scheme.onSurfaceVariant else scheme.outlineVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        ColumnDivider(scheme.outlineVariant)
        repeat(columns) { column ->
            val selected = selection?.cursorColumn == column
            val value = values[column]
            val hasData = column < dataColumns
            val lowNibble = selection?.lowNibble == true
            val label = when {
                selected -> remember(value, lowNibble) { cursorHex(value, lowNibble) }
                hasData && value >= 0 -> HexBytes[value]
                else -> EmptyHexCell
            }
            HexCell(
                label, selected, selection?.range?.contains(column) == true, hasData,
                Modifier.width(HexCellWidth).clip(RoundedCornerShape(4.dp))
            )
        }
        ColumnDivider(scheme.outlineVariant)
        repeat(columns) { column ->
            val selected = selection?.cursorColumn == column
            val value = values[column]
            val hasData = column < dataColumns
            val label = when {
                hasData && value >= 0 -> AsciiLabels[value]
                selected -> CursorAsciiCell
                else -> EmptyAsciiCell
            }
            HexCell(
                label, selected, selection?.range?.contains(column) == true, hasData,
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HexCell(label: AnnotatedString, selected: Boolean, inRange: Boolean, hasData: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val background = when {
        selected -> scheme.primaryContainer
        inRange -> scheme.secondaryContainer
        else -> Color.Transparent
    }
    val color = when {
        selected -> scheme.onPrimaryContainer
        inRange -> scheme.onSecondaryContainer
        hasData -> scheme.onSurface
        else -> scheme.outlineVariant
    }
    Box(
        modifier.fillMaxHeight().padding(vertical = 2.dp).background(background),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = color)
    }
}

@Composable
private fun ColumnDivider(color: Color) {
    Box(Modifier.width(DividerWidth).fillMaxHeight().padding(horizontal = 1.dp).background(color))
}

private fun cursorHex(value: Int, lowNibble: Boolean): AnnotatedString = buildAnnotatedString {
    val high = if (value >= 0) HEX_DIGITS[value shr 4] else '·'
    val low = if (value >= 0) HEX_DIGITS[value and 0x0F] else '·'
    withStyle(if (lowNibble) PlainNibble else ActiveNibble) { append(high) }
    withStyle(if (lowNibble) ActiveNibble else PlainNibble) { append(low) }
}