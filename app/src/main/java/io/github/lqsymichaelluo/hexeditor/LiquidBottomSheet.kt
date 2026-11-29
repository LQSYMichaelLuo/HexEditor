package io.github.lqsymichaelluo.hexeditor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.roundToInt

enum class SheetValue { Hidden, Visible }

@Composable
fun LiquidBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    var sheetHeight by remember { mutableFloatStateOf(1000f) }
    val hideThresholdPx = with(density) { 24.dp.toPx() }
    val surfaceColor = MaterialTheme.colorScheme.surface

    val dragState = remember {
        AnchoredDraggableState(
            initialValue = SheetValue.Hidden,
            positionalThreshold = { distance: Float ->
                (distance - hideThresholdPx).coerceAtLeast(0f)
            },
            velocityThreshold = { with(density) { 125.dp.toPx() } },
            snapAnimationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            decayAnimationSpec = exponentialDecay()
        )
    }

    LaunchedEffect(sheetHeight) {
        if (sheetHeight > 0f) {
            dragState.updateAnchors(
                DraggableAnchors {
                    SheetValue.Hidden at sheetHeight
                    SheetValue.Visible at 0f
                }
            )
        }
    }

    LaunchedEffect(visible) {
        dragState.animateTo(if (visible) SheetValue.Visible else SheetValue.Hidden)
    }

    LaunchedEffect(dragState.currentValue) {
        if (dragState.currentValue == SheetValue.Hidden && visible) {
            onDismissRequest()
        }
    }

    BackHandler(enabled = visible) {
        onDismissRequest()
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.2f))
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismissRequest() })
                    }
            )
        }

        AnimatedVisibility(
            visible = visible || (dragState.offset.takeIf { !it.isNaN() }
                ?: sheetHeight) < sheetHeight,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .onSizeChanged { sheetHeight = it.height.toFloat() }
                    .offset {
                        val offsetValue = dragState.offset
                        IntOffset(
                            0,
                            (if (offsetValue.isNaN()) sheetHeight else offsetValue).roundToInt()
                        )
                    }
                    .anchoredDraggable(
                        state = dragState,
                        orientation = Orientation.Vertical
                    )
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp) },
                        effects = {
                            vibrancy()
                            blur(8.dp.toPx())
                            lens(24.dp.toPx(), 48.dp.toPx(), true)
                        },
                        onDrawSurface = {
                            drawRect(Color.Unspecified.copy(alpha = 0.1f))
                            drawRect(surfaceColor.copy(0.6f))
                        }
                    )
                    .navigationBarsPadding()

            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .background(Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                content()
            }
        }
    }
}