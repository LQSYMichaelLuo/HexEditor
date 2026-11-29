package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

class HexEditorState(val fileName: String) {
    var bytes by mutableStateOf(AppFlags.bytesList[fileName] ?: ByteArray(256))
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var anchor by mutableStateOf<Int?>(null)
        private set
    var lowNibble by mutableStateOf(false)
        private set

    val selectionRange: IntRange?
        get() {
            val a = anchor ?: return null
            val c = selected ?: return null
            return minOf(a, c)..maxOf(a, c)
        }

    fun byteAt(i: Int): Int =
        if (i < bytes.size) bytes[i].toInt() and 0xFF else 0

    fun select(index: Int) {
        selected = index
        anchor = index
        lowNibble = false
    }

    fun extendRange(index: Int) {
        selected = index
        lowNibble = false
    }

    fun typeDigit(value: Int) {
        val i = selected ?: return
        val current = byteAt(i)
        val updated = if (lowNibble) {
            (current and 0xF0) or value
        } else {
            (value shl 4) or (current and 0x0F)
        }
        val grown = bytes.copyOf(maxOf(bytes.size, i + 1))
        grown[i] = updated.toByte()
        bytes = grown

        AppFlags.bytesList[fileName] = grown

        if (lowNibble) {
            select(i + 1)
        } else {
            lowNibble = true
            anchor = i
        }
    }
}

fun offsetToRowCol(offset: Int, perRow: Int): Pair<Int, Int> =
    (offset / perRow) to (offset % perRow)

fun rowColToOffset(row: Int, col: Int, perRow: Int): Int =
    row * perRow + col

private fun cursorHex(value: Int, lowNibble: Boolean): AnnotatedString = buildAnnotatedString {
    val active = SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold)
    withStyle(if (!lowNibble) active else SpanStyle()) { append("%X".format(value shr 4)) }
    withStyle(if (lowNibble) active else SpanStyle()) { append("%X".format(value and 0x0F)) }
}

private val HexCellWidth = 24.dp
private val MinAsciiCellWidth = 8.dp
private val DividerWidth = 3.dp
private val RowHeight = 32.dp
private val ScrollerWidth = 12.dp

private fun charOf(b: Int): String =
    if (b in 0x21..0xFF)
        b.toChar().toString()
    else
        "."

private fun hexDigits(maxValue: Int): Int =
    maxOf(2, Integer.toHexString(maxValue.coerceAtLeast(1)).length)

private fun cellBackground(selected: Boolean, inRange: Boolean, scheme: ColorScheme): Color =
    when {
        selected -> scheme.primaryContainer
        inRange -> scheme.secondaryContainer
        else -> Color.Transparent
    }

@Composable
fun HexEditor(state: HexEditorState, paddingValues: PaddingValues) {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    when {
        windowSizeClass.isWidthAtLeastBreakpoint(600) -> {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(
                        bottom = paddingValues.calculateBottomPadding()
                    )
            ) {
                Spacer(
                    modifier = Modifier.width(
                        8.dp
                    )
                )
                HexGrid(
                    state,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    compact = false,
                )
                EditorPanel(
                    state,
                    paddingValues,
                    compact = false,
                    Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }

        else -> {
            Column(
                Modifier
                    .fillMaxSize()
            ) {
                HexGrid(
                    state,
                    Modifier.weight(1f),
                    compact = true
                )
                EditorPanel(
                    state,
                    paddingValues,
                    compact = true,
                    Modifier
                        .fillMaxWidth()
                        .clip(
                            RoundedCornerShape(
                                topStart = 12.dp,
                                topEnd = 12.dp,
                                bottomEnd = 0.dp,
                                bottomStart = 0.dp
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun HexGrid(state: HexEditorState, modifier: Modifier = Modifier, compact: Boolean) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val labelStyle = MaterialTheme.typography.bodySmall.merge(
        TextStyle(fontFamily = FontFamily.Monospace)
    )
    val offsetDigits = hexDigits(state.bytes.size)
    val offsetWidth: Dp = with(density) {
        textMeasurer.measure(AnnotatedString("F".repeat(offsetDigits)), labelStyle)
            .size.width.toDp()
    } + 8.dp

    BoxWithConstraints(
        modifier
            .background(
                color = if (AppFlags.useLiquidGlass.value)
                    MaterialTheme.colorScheme.surface
                else
                    MaterialTheme.colorScheme.surfaceContainer,
                shape = if (compact)
                    RectangleShape
                else
                    RoundedCornerShape(8.dp)
            )
            .clipToBounds()
    ) {
        val perRow = ((maxWidth - ScrollerWidth - offsetWidth - DividerWidth * 2 - 2.dp) /
                (HexCellWidth + MinAsciiCellWidth))
            .toInt()
            .coerceIn(4, 32)
        val dataRows = (state.bytes.size + perRow - 1) / perRow
        val screenRows = (maxHeight / RowHeight).toInt()
        val rowCount = maxOf(dataRows, screenRows)

        val listState = rememberLazyListState()
        var dragging by remember { mutableStateOf(false) }
        val gridScope = rememberCoroutineScope()

        val gridWidthPx = with(density) { (maxWidth - 12.dp - ScrollerWidth).toPx() }
        val hexStartPx = with(density) { (offsetWidth + DividerWidth).toPx() }
        val hexCellPx = with(density) { HexCellWidth.toPx() }
        val hexEndPx = hexStartPx + perRow * hexCellPx
        val asciiStartPx = hexEndPx + with(density) { DividerWidth.toPx() }
        val asciiCellPx = ((gridWidthPx - asciiStartPx) / perRow).coerceAtLeast(1f)

        val hitTest: (Offset) -> Int? = { pos ->
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { pos.y >= it.offset && pos.y < it.offset + it.size }
                ?.let { item ->
                    val col = when {
                        pos.x < hexStartPx -> 0
                        pos.x < hexEndPx -> ((pos.x - hexStartPx) / hexCellPx).toInt()
                        else -> ((pos.x - asciiStartPx) / asciiCellPx).toInt()
                    }.coerceIn(0, perRow - 1)
                    rowColToOffset(item.index, col, perRow).coerceAtMost(state.bytes.size)
                }
        }
        val currentHitTest by rememberUpdatedState(hitTest)

        LaunchedEffect(state.selected, perRow, dragging) {
            if (dragging) return@LaunchedEffect
            val sel = state.selected ?: return@LaunchedEffect
            val (row, _) = offsetToRowCol(sel, perRow)
            val first = listState.firstVisibleItemIndex
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: first
            if (row !in first..<last) listState.animateScrollToItem(row)
        }

        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp)
        ) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(end = ScrollerWidth)
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            currentHitTest(pos)?.let { state.select(it) }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { pos ->
                                currentHitTest(pos)?.let {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragging = true
                                    state.select(it)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val viewport = listState.layoutInfo.viewportSize.height.toFloat()
                                val y = change.position.y.coerceIn(0f, viewport - 1f)
                                val step = when {
                                    change.position.y < 0f -> -24f
                                    change.position.y > viewport -> 24f
                                    else -> 0f
                                }
                                if (step != 0f) gridScope.launch { listState.scrollBy(step) }
                                currentHitTest(Offset(change.position.x, y))?.let { state.extendRange(it) }
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false }
                        )
                    },
                state = listState
            ) {
                items(rowCount) { row ->
                    HexRow(
                        state = state,
                        start = rowColToOffset(row, 0, perRow),
                        perRow = perRow,
                        offsetDigits = offsetDigits,
                        offsetWidth = offsetWidth,
                        range = state.selectionRange
                    )
                }
            }
            FastScroller(
                listState = listState,
                totalRows = rowCount,
                rowToOffset = { row -> rowColToOffset(row, 0, perRow) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(vertical = 4.dp)
                    .fillMaxHeight()
                    .width(ScrollerWidth)
            )
        }
    }
}

@Composable
private fun HexRow(
    state: HexEditorState,
    start: Int,
    perRow: Int,
    offsetDigits: Int,
    offsetWidth: Dp,
    range: IntRange?
) {
    val size = state.bytes.size
    val scheme = MaterialTheme.colorScheme

    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(Modifier.width(offsetWidth), contentAlignment = Alignment.CenterStart) {
            Text(
                text = "%0${offsetDigits}X".format(start),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (start < size) scheme.onSurfaceVariant else scheme.outlineVariant,
                maxLines = 1,
                softWrap = false
            )
        }

        ColumnDivider(scheme.outlineVariant)

        for (col in 0 until perRow) {
            val i = start + col
            val selected = state.selected == i
            val inRange = range?.contains(i) == true
            Box(
                Modifier
                    .width(HexCellWidth)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(cellBackground(selected, inRange, scheme)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        selected -> cursorHex(state.byteAt(i), state.lowNibble)
                        i < size -> AnnotatedString("%02X".format(state.byteAt(i)))
                        else -> AnnotatedString("··")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = when {
                        selected -> scheme.onPrimaryContainer
                        inRange -> scheme.onSecondaryContainer
                        i < size -> scheme.onSurface
                        else -> scheme.outlineVariant
                    }
                )
            }
        }

        ColumnDivider(scheme.outlineVariant)

        for (col in 0 until perRow) {
            val i = start + col
            val selected = state.selected == i
            val inRange = range?.contains(i) == true
            val ch = when {
                i < size -> charOf(state.byteAt(i))
                selected -> "_"
                else -> "."
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .background(cellBackground(selected, inRange, scheme)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ch,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = when {
                        selected -> scheme.onPrimaryContainer
                        inRange -> scheme.onSecondaryContainer
                        i < size -> scheme.onSurface
                        else -> scheme.outlineVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun ColumnDivider(color: Color) {
    Spacer(Modifier.width(1.dp))
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(color)
    )
    Spacer(Modifier.width(1.dp))
}

private val MinThumbHeight = 56.dp

@SuppressLint("FrequentlyChangingValue")
@Composable
private fun FastScroller(
    listState: LazyListState,
    totalRows: Int,
    rowToOffset: (Int) -> Int,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var showScroller by remember { mutableStateOf(false) }

    val isScrolling = listState.isScrollInProgress

    LaunchedEffect(isScrolling, dragging) {
        if (isScrolling || dragging) {
            showScroller = true
        } else {
            delay(900.milliseconds)
            showScroller = false
        }
    }

    fun seekTo(y: Float) {
        dragFraction = (y / trackHeightPx).coerceIn(0f, 1f)
        val index = (dragFraction * (totalRows - 1)).roundToInt()
        scope.launch { listState.scrollToItem(index) }
    }

    BoxWithConstraints(modifier) {
        val visibleRows = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
        val fits = totalRows <= visibleRows

        val thumbHeight = if (fits) {
            maxHeight
        } else {
            maxOf(MinThumbHeight, maxHeight * (visibleRows.toFloat() / totalRows))
        }
        val travel = maxHeight - thumbHeight

        val scrollable = (totalRows - visibleRows).coerceAtLeast(1)
        val scrollFraction = if (fits) 0f
        else (listState.firstVisibleItemIndex.toFloat() / scrollable).coerceIn(0f, 1f)
        val thumbFraction = if (dragging) dragFraction else scrollFraction
        val thumbY = travel * thumbFraction

        AnimatedVisibility(
            visible = showScroller,
            modifier = Modifier.matchParentSize(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .width(8.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(scheme.inverseOnSurface)
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = thumbY)
                            .width(8.dp)
                            .height(thumbHeight)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (dragging) scheme.primary else scheme.outline)
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { trackHeightPx = it.height.toFloat() }
                        .pointerInput(totalRows) {
                            detectTapGestures { offset -> seekTo(offset.y) }
                        }
                        .pointerInput(totalRows) {
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    dragging = true
                                    seekTo(offset.y)
                                },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false },
                                onVerticalDrag = { change, _ ->
                                    change.consume()
                                    seekTo(change.position.y)
                                }
                            )
                        }
                )
            }
        }
    }
}

@Composable
private fun EditorPanel(
    state: HexEditorState,
    paddingValues: PaddingValues,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier, color =
            if (AppFlags.useLiquidGlass.value)
                Color.Gray.copy(0.04f)
            else
                scheme.surfaceContainerHigh
    ) {
        Column(
            Modifier.padding(
                horizontal = 12.dp,
                vertical = if (compact)
                    10.dp
                else
                    0.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val i = state.selected
            if (i == null) {
                Text(
                    stringResource(R.string.tap_tip),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            } else {
                val b = state.byteAt(i)
                val digits = hexDigits(maxOf(state.bytes.size, i))
                if (compact) {
                    Text(
                        "0x%0${digits}X | Hex:%02X | Int:%d | Char:%s".format(i, b, b, charOf(b)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        "Offset 0x%0${digits}X".format(i),
                        style = MaterialTheme.typography.titleMedium
                    )
                    InfoRow("Hex", "%02X".format(b))
                    InfoRow("Int", "$b")
                    InfoRow("Binary", Integer.toBinaryString(b).padStart(8, '0'))
                    InfoRow("Char", charOf(b))
                }
            }
            HexKeypad(
                enabled = i != null,
                onDigit = { state.typeDigit(it) }
            )
            if (compact) {
                Card(
                    modifier = Modifier.height(
                        paddingValues.calculateBottomPadding() / 8
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {}
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun HexKeypad(enabled: Boolean, onDigit: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        "0123456789ABCDEF".chunked(
            8
        ).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                keys.forEach { ch ->
                    if (AppFlags.useLiquidGlass.value)
                        LiquidButton(
                            onClick = { if (enabled) onDigit(ch.digitToInt(16)) },
                            backdrop = rememberLayerBackdrop(),
                            haveShadow = false,
                            noPadding = true,
                            isInteractive = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Text(ch.toString(), fontFamily = FontFamily.Monospace)
                        }
                    else
                        FilledTonalButton(
                            onClick = { onDigit(ch.digitToInt(16)) },
                            enabled = enabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(ch.toString(), fontFamily = FontFamily.Monospace)
                        }
                }
            }
        }
    }
}