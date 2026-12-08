package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
fun <T> DragToOpenMenu(
    items: List<T>,
    onItemSelected: (T) -> Unit,
    triggerContent: @Composable () -> Unit,
    itemContent: @Composable (T, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var buttonHeightPx by remember { mutableIntStateOf(0) }
    var buttonCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val itemCoordinates = remember { arrayOfNulls<LayoutCoordinates>(items.size) }

    fun dismiss() {
        expanded = false
        hoveredIndex = -1
    }

    fun select(index: Int) {
        items.getOrNull(index)?.let {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onItemSelected(it)
        }
        dismiss()
    }

    fun menuIndexAt(pointerPosition: Offset): Int {
        val button = buttonCoordinates?.takeIf { it.isAttached } ?: return -1
        if (!pointerPosition.isSpecified) return -1
        val screenPosition = button.localToScreen(pointerPosition)
        if (!screenPosition.isSpecified) return -1

        return itemCoordinates.indexOfFirst { item ->
            if (item == null || !item.isAttached) return@indexOfFirst false
            val position = item.screenToLocal(screenPosition)
            position.isSpecified &&
                    position.x >= 0f && position.x < item.size.width &&
                    position.y >= 0f && position.y < item.size.height
        }
    }

    Box (modifier = modifier) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    buttonCoordinates = coordinates
                    buttonHeightPx = coordinates.size.height
                }
                .pointerInput(items) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        var dragged = false
                        hoveredIndex = -1

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                                if (!change.pressed) {
                                    if (dragged && change.changedToUp()) {
                                        change.consume()
                                        select(menuIndexAt(change.position))
                                    }
                                    break
                                }

                                if (!dragged &&
                                    (change.position - downPos).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    dragged = true
                                    expanded = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }

                                if (dragged) {
                                    change.consume()
                                    val newHovered = menuIndexAt(change.position)
                                    if (newHovered != hoveredIndex) {
                                        if (newHovered != -1) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        hoveredIndex = newHovered
                                    }
                                }
                            }
                        } finally {
                            if (dragged && expanded) dismiss()
                        }
                    }
                }
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (expanded) dismiss() else expanded = true
                }
        ) {
            triggerContent()
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, buttonHeightPx),
                properties = PopupProperties(
                    focusable = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false,
                ),
                onDismissRequest = ::dismiss
            ) {
                DisposableEffect(Unit) {
                    onDispose { itemCoordinates.fill(null) }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp,
                ) {
                    Column(
                        Modifier
                            .width(IntrinsicSize.Max)
                            .padding(8.dp)
                    ) {
                        items.forEachIndexed { index, item ->
                            val isHovered = index == hoveredIndex
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .onGloballyPositioned { itemCoordinates[index] = it }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isHovered) MaterialTheme.colorScheme.primaryContainer.copy(
                                            alpha = 0.3f
                                        )
                                        else Color.Transparent
                                    )
                                    .clickable { select(index) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                itemContent(item, isHovered)
                            }
                        }
                    }
                }
            }
        }
    }
}