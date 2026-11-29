package io.github.lqsymichaelluo.hexeditor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt

private enum class LiquidSheetValue { Hidden, Visible }

@Composable
fun LiquidBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    var sheetHeight by remember { mutableFloatStateOf(0f) }
    val hideThresholdPx = with(density) { 24.dp.toPx() }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val latestVisible by rememberUpdatedState(visible)
    val dismiss by rememberUpdatedState(onDismissRequest)

    @Suppress("DEPRECATION") val dragState = remember(density) {
        AnchoredDraggableState(
            initialValue = if (visible) LiquidSheetValue.Visible else LiquidSheetValue.Hidden,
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

    LaunchedEffect(dragState, sheetHeight, visible) {
        if (sheetHeight > 0f) {
            dragState.updateAnchors(
                DraggableAnchors {
                    LiquidSheetValue.Hidden at sheetHeight
                    LiquidSheetValue.Visible at 0f
                }
            )
            dragState.animateTo(if (visible) LiquidSheetValue.Visible else LiquidSheetValue.Hidden)
        }
    }

    LaunchedEffect(dragState) {
        snapshotFlow { dragState.settledValue }.drop(1).collect { anchor ->
            if (latestVisible && anchor == LiquidSheetValue.Hidden) dismiss()
        }
    }
    val slidingOut by remember(dragState) {
        derivedStateOf { dragState.offset < sheetHeight }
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
                        detectTapGestures(onTap = { dismiss() })
                    }
            )
        }

        if (visible || slidingOut) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).then(modifier)
                    .fillMaxWidth()
                    .onSizeChanged { sheetHeight = it.height.toFloat() }
                    .offset {
                        val offset = dragState.offset.takeIf { !it.isNaN() }
                            ?: if (dragState.currentValue == LiquidSheetValue.Visible) 0f else sheetHeight
                        IntOffset(0, offset.roundToInt())
                    }
                    .anchoredDraggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        enabled = visible && dragState.settledValue == LiquidSheetValue.Visible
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
                            drawRect(Color.Black.copy(alpha = 0.1f))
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
