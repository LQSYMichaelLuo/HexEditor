package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun HexQuickSelectPanel(
    state: HexEditorState,
    modifier: Modifier = Modifier
) {
    val haptic = rememberEditorHaptics()
    val startQuery = state.quickSelectStart
    val endQuery = state.quickSelectEnd
    val startAddress = remember(startQuery, state.size) { parseHexAddress(startQuery, state.size) }
    val endAddress = remember(endQuery, state.size) { parseHexAddress(endQuery, state.size) }
    val startInvalid = startQuery.isNotEmpty() && startAddress == null
    val endInvalid = endQuery.isNotEmpty() && endAddress == null
    val canConfirm = startAddress != null && endAddress != null
    val startFocus = remember { FocusRequester() }
    val endFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(startFocus) { startFocus.requestFocus() }

    fun confirm() {
        if (!canConfirm) return
        haptic.tick()
        focusManager.clearFocus()
        keyboard?.hide()
        state.confirmQuickSelect()
    }

    fun close() {
        haptic.tick()
        focusManager.clearFocus()
        keyboard?.hide()
        state.closeQuickSelect()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.quick_select_tip),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "0x",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = startQuery,
                    onValueChange = state::updateQuickSelectStart,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 72.dp)
                        .focusRequester(startFocus),
                    singleLine = true,
                    isError = startInvalid,
                    placeholder = { Text(stringResource(R.string.start_tip)) },
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { endFocus.requestFocus() }
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = "~",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Text(
                    text = "0x",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = endQuery,
                    onValueChange = state::updateQuickSelectEnd,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 72.dp)
                        .focusRequester(endFocus),
                    singleLine = true,
                    isError = endInvalid,
                    placeholder = { Text(stringResource(R.string.end_tip)) },
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { close() }) {
                    Text(stringResource(R.string.close))
                }
                TextButton(enabled = canConfirm, onClick = { confirm() }) {
                    Text(stringResource(R.string.confirm))
                }
            }
            if (startInvalid || endInvalid) {
                Text(
                    stringResource(R.string.invalid_address),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
        }
    }
}

private fun parseHexAddress(raw: String, size: Long): Long? {
    val clean = raw.trim().removePrefix("0x").removePrefix("0X")
    if (clean.isEmpty()) return null
    val value = clean.toLongOrNull(16) ?: return null
    return value.takeIf { it in 0L until size }
}
