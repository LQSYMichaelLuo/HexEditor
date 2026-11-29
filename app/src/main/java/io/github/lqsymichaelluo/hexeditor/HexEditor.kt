package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton

internal const val HEX_DIGITS = "0123456789ABCDEF"
internal val HexBytes = Array(256) { value ->
    AnnotatedString("${HEX_DIGITS[value shr 4]}${HEX_DIGITS[value and 0x0F]}")
}
internal val ByteChars = Array(256) { if (it in 0x21..0x7E) it.toChar().toString() else "." }

internal fun hexDigits(value: Long): Int = maxOf(2, value.toString(16).length)

internal fun formatHexOffset(value: Long, digits: Int): String =
    value.toString(16).uppercase().padStart(digits, '0')

@Composable
internal fun HexEditor(state: HexEditorState, paddingValues: PaddingValues) {
    val windowSize = currentWindowAdaptiveInfoV2().windowSizeClass
    val bottomPadding = paddingValues.calculateBottomPadding()
    if (windowSize.isWidthAtLeastBreakpoint(600)) {
        Row(Modifier
            .fillMaxSize()
            .padding(start = 8.dp, bottom = bottomPadding)) {
            HexGrid(state, compact = false, modifier = Modifier
                .weight(1f)
                .fillMaxHeight())
            EditorPanel(
                state = state,
                compact = false,
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
            )
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            HexGrid(state, compact = true, modifier = Modifier.weight(1f))
            EditorPanel(
                state = state,
                compact = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            )
            Spacer(Modifier.height(bottomPadding / 8))
        }
    }
}

@Composable
private fun EditorPanel(state: HexEditorState, compact: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val glass = AppFlags.useLiquidGlass.value
    val scroll = if (compact) Modifier else Modifier.verticalScroll(rememberScrollState())
    Surface(modifier, color = if (glass) Color.Gray.copy(0.04f) else scheme.surfaceContainerHigh) {
        Column(
            scroll.padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val cursor = state.cursor
            val value = cursor?.let { state.byteAt(it.offset) }
            if (cursor == null) {
                Text(
                    stringResource(R.string.tap_tip),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            } else {
                ByteDetails(cursor.offset, state.size, value, compact)
            }
            if (state.failedRead) {
                TextButton(onClick = state::retryRead) {
                    Text(stringResource(R.string.retry_read))
                }
            }
            HexKeypad(glass, state.canType(), state::typeDigit)
        }
    }
}

@Composable
private fun ByteDetails(offset: Long, size: Long, value: Int?, compact: Boolean) {
    val address = formatHexOffset(offset, hexDigits(maxOf(size, offset)))
    val hex = value?.let { HexBytes[it].text } ?: "··"
    val decimal = value?.toString() ?: "—"
    val character = value?.let { ByteChars[it] } ?: "—"
    if (compact) {
        Text(
            "0x$address | Hex:$hex | Int:$decimal | Char:$character",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    } else {
        Text("Offset 0x$address", style = MaterialTheme.typography.titleMedium)
        InfoRow("Hex", hex)
        InfoRow("Int", decimal)
        InfoRow("Binary", value?.toString(2)?.padStart(8, '0') ?: "—")
        InfoRow("Char", character)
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
private fun HexKeypad(glass: Boolean, enabled: Boolean, onDigit: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(8) { column ->
                    val digit = row * 8 + column
                    val modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                    if (glass) {
                        LiquidButton(
                            onClick = { if (enabled) onDigit(digit) },
                            backdrop = rememberLayerBackdrop(),
                            haveShadow = false,
                            noPadding = true,
                            isInteractive = false,
                            modifier = modifier
                        ) {
                            KeyLabel(digit)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { onDigit(digit) },
                            enabled = enabled,
                            modifier = modifier,
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            KeyLabel(digit)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyLabel(digit: Int) {
    Text(HEX_DIGITS[digit].toString(), fontFamily = FontFamily.Monospace)
}
