package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

internal const val HEX_DIGITS = "0123456789ABCDEF"
internal val HexBytes = Array(256) { value ->
    AnnotatedString("${HEX_DIGITS[value shr 4]}${HEX_DIGITS[value and 0x0F]}")
}
internal val ByteChars = Array(256) { if (it in 0x20..0x7E) it.toChar().toString() else "." }

internal fun hexDigits(value: Long): Int = maxOf(2, value.toString(16).length)

internal fun formatHexOffset(value: Long, digits: Int): String =
    value.toString(16).uppercase().padStart(digits, '0')

@Composable
internal fun HexEditor(state: HexEditorState, modifier: Modifier = Modifier) {
    val windowSize = currentWindowAdaptiveInfoV2().windowSizeClass
    val request = state.searchRequest
    LaunchedEffect(state, request) {
        if (request != null) state.runSearch(request)
    }
    if (windowSize.isWidthAtLeastBreakpoint(600)) {
        Row(
            modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HexGrid(
                state, compact = false, modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = state.searchBarShow) {
                    HexSearchPanel(state)
                }
                EditorPanel(
                    state = state,
                    compact = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
    } else {
        val ime = WindowInsets.ime
        val density = LocalDensity.current
        val keyboardVisible by remember(ime, density) {
            derivedStateOf(structuralEqualityPolicy()) { ime.getBottom(density) > 0 }
        }
        Column(modifier.fillMaxSize()) {
            AnimatedVisibility(visible = state.searchBarShow, enter = fadeIn(), exit = fadeOut()) {
                HexSearchPanel(state, Modifier.padding(horizontal = 8.dp))
            }
            HexGrid(state, compact = true, modifier = Modifier.weight(1f))
            if (!keyboardVisible) {
                EditorPanel(
                    state = state,
                    compact = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                )
            }
        }
    }
}

@Composable
private fun EditorPanel(state: HexEditorState, compact: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier, color = scheme.surfaceContainerHigh) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
            HexKeypad(state.canType(), state::typeDigit)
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
private fun HexKeypad(enabled: Boolean, onDigit: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(8) { column ->
                    val digit = row * 8 + column
                    val modifier = Modifier
                        .weight(1f)
                        .height(40.dp)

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

@Composable
private fun KeyLabel(digit: Int) {
    Text(HEX_DIGITS[digit].toString(), fontFamily = FontFamily.Monospace)
}
