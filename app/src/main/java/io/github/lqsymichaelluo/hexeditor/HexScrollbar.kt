package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private val ThumbMinHeight = 56.dp
private val TrackWidth = 8.dp
private val TrackShape = RoundedCornerShape(4.dp)
private val OffsetBubbleShape = CircleShape
private val OffsetBubbleGap = 6.dp

@Composable
internal fun HexScrollbar(
    list: LazyListState,
    totalRows: Long,
    rowHeight: Int,
    onSeek: (HexScrollPosition) -> Unit,
    columns: Int,
    offsetDigits: Int,
    modifier: Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    val viewportHeight by remember(list) {
        derivedStateOf(structuralEqualityPolicy()) { list.layoutInfo.viewportSize.height }
    }
    val range = remember(totalRows, viewportHeight, rowHeight) {
        HexScrollRange(
            totalRows,
            viewportHeight,
            rowHeight
        )
    }

    LaunchedEffect(list.isScrollInProgress, dragging) {
        if (list.isScrollInProgress || dragging) {
            visible = true
        } else {
            delay(900.milliseconds)
            visible = false
        }
    }

    BoxWithConstraints(modifier) {
        val thumbHeight = maxOf(
            minOf(ThumbMinHeight, maxHeight * 0.5f),
            maxHeight * range.visibleFraction.toFloat()
        )
        val travel = maxHeight - thumbHeight
        val thumbCenter = with(density) { thumbHeight.toPx() / 2 }
        val travelPx = with(density) { travel.toPx().coerceAtLeast(1f) }
        val seekTo by rememberUpdatedState<(Float) -> Unit> { y ->
            dragFraction = ((y - thumbCenter) / travelPx).coerceIn(0f, 1f)
            onSeek(range.position(dragFraction))
        }

        AnimatedVisibility(
            visible && viewportHeight > 0 && range.visibleFraction < 1.0,
            Modifier.matchParentSize(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .width(TrackWidth)
                        .fillMaxHeight()
                        .clip(TrackShape)
                        .background(scheme.inverseOnSurface)
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset {
                                val fraction = if (dragging) dragFraction else {
                                    val firstRow =
                                        list.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? Long
                                            ?: 0L
                                    range.fraction(firstRow, list.firstVisibleItemScrollOffset)
                                }
                                IntOffset(0, (travel * fraction).roundToPx())
                            }
                            .width(TrackWidth)
                            .height(thumbHeight)
                            .clip(TrackShape)
                            .background(if (dragging) scheme.primary else scheme.outline)
                    )
                }
                if (dragging) {
                    val row = range.position(dragFraction).row
                    Text(
                        text = formatHexOffset(rowOffset(row, 0, columns), offsetDigits),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset {
                                IntOffset(
                                    -(TrackWidth * 4 + OffsetBubbleGap).roundToPx(),
                                    (travel * dragFraction + thumbHeight / 4).roundToPx()
                                )
                            }
                            .wrapContentWidth(unbounded = true)
                            .clip(OffsetBubbleShape)
                            .background(scheme.surfaceContainerHighest)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { seekTo(it.y) } }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragging = true
                                    seekTo(it.y)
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
