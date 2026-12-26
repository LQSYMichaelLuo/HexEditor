package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

internal val HexBytes = Array(256) { value ->
    AnnotatedString("${HEX_DIGITS[value shr 4]}${HEX_DIGITS[value and 0x0F]}")
}

internal fun byteCharFor(value: Int, origin: Boolean = false): String {
    val start = AppFlags.startShowByte.intValue
    val stop = AppFlags.stopShowByte.intValue
    return if (value in start..stop) if (AppFlags.showControlChar.value && !origin) value.toByte().toAsciiDisplay() else value.toChar().toString() else "."
}

internal fun buildAsciiLabels(start: Int, stop: Int): Array<AnnotatedString> =
    Array(256) { AnnotatedString(if (it in start..stop)
        if (AppFlags.showControlChar.value) it.toByte().toAsciiDisplay() else it.toChar().toString()
    else ".") }

internal fun hexDigits(value: Long): Int = maxOf(2, value.toString(16).length)

internal fun formatHexOffset(value: Long, digits: Int): String =
    value.toString(16).uppercase().padStart(digits, '0')

@Composable
internal fun HexEditor(
    state: HexEditorState,
    modifier: Modifier = Modifier,
    pasteRequestState: androidx.compose.runtime.MutableState<PasteRequest?>? = null
) {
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
                AnimatedVisibility(
                    visible = state.goToBarShow,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    HexGoToPanel(state)
                }
                AnimatedVisibility(
                    visible = state.quickSelectBarShow,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    HexQuickSelectPanel(state)
                }
                EditorPanel(
                    state = state,
                    pasteRequestState = pasteRequestState,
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
            AnimatedVisibility(visible = state.goToBarShow, enter = fadeIn(), exit = fadeOut()) {
                HexGoToPanel(state, Modifier.padding(horizontal = 8.dp))
            }
            AnimatedVisibility(visible = state.quickSelectBarShow, enter = fadeIn(), exit = fadeOut()) {
                HexQuickSelectPanel(state, Modifier.padding(horizontal = 8.dp))
            }
            HexGrid(state, compact = true, modifier = Modifier.weight(1f))
            if (!keyboardVisible) {
                EditorPanel(
                    state = state,
                    pasteRequestState = pasteRequestState,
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
private fun EditorPanel(
    state: HexEditorState,
    compact: Boolean,
    modifier: Modifier = Modifier,
    pasteRequestState: androidx.compose.runtime.MutableState<PasteRequest?>? = null
) {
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
                ByteDetails(
                    offset = cursor.offset,
                    size = state.size,
                    value = value,
                    compact = compact
                )
            }
            if (state.failedRead) {
                TextButton(onClick = state::retryRead) {
                    Text(stringResource(R.string.retry_read))
                }
            }
            HexClipboardToolbar(state, pasteRequestState)
            HexKeypad(state.canType(), state::typeDigit)
        }
    }
}

@Composable
private fun ByteDetails(
    offset: Long,
    size: Long,
    value: Int?,
    compact: Boolean
) {
    val address = formatHexOffset(offset, hexDigits(maxOf(size, offset)))
    val hex = value?.let { HexBytes[it].text } ?: "··"
    val decimal = value?.toString() ?: "—"
    val character = value?.let { byteCharFor(it) } ?: "—"

    if (compact) {
        Text(
            "0x$address | Hex:$hex | Int:$decimal | Char:$character",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    } else {
        Text(
            "Offset 0x$address",
            style = MaterialTheme.typography.titleMedium
        )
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
    val haptic = rememberEditorHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(8) { column ->
                    val digit = row * 8 + column
                    val modifier = Modifier
                        .weight(1f)
                        .height(40.dp)

                    FilledTonalButton(
                        onClick = {
                            haptic.tick()
                            onDigit(digit)
                        },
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

@Composable
internal fun HexGoToPanel(
    state: HexEditorState,
    modifier: Modifier = Modifier
) {
    val haptic = rememberEditorHaptics()
    val mode = state.goToMode
    val query = state.goToQuery
    val parsedAddress = remember(mode, query, state.size) {
        val clean = query.trim().let {
            if (mode == AddressMode.HEX) it.removePrefix("0x").removePrefix("0X") else it
        }
        val value = clean.toLongOrNull(mode.radix)
        if (value != null && value in 0L until state.size) value else null
    }
    val invalid = query.isNotEmpty() && parsedAddress == null
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

    fun jump() {
        val address = parsedAddress ?: return
        haptic.tick()
        focusManager.clearFocus()
        keyboard?.hide()
        state.jumpTo(address)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = state::updateGoToQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                isError = invalid,
                label = { Text(stringResource(R.string.goto_textfield_title)) },
                placeholder = { Text(stringResource(R.string.goto_textfield_tint, stringResource(mode.labelRes))) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            haptic.tick()
                            state.updateGoToQuery("")
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { jump() }),
                shape = RoundedCornerShape(12.dp)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoToModePicker(
                        selectedMode = mode,
                        onSelect = { state.updateGoToMode(it) }
                    )
                }
                TextButton(onClick = {
                    haptic.tick()
                    state.closeGoTo()
                }) {
                    Text(stringResource(R.string.close))
                }
                TextButton(enabled = parsedAddress != null, onClick = { jump() }) {
                    Text(stringResource(R.string.goto_jump_tip))
                }
            }
            if (invalid) {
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

@Composable
private fun GoToModePicker(selectedMode: AddressMode, onSelect: (AddressMode) -> Unit) {
    DragToOpenMenu(
        items = AddressMode.entries,
        onItemSelected = { mode -> if (mode != selectedMode) onSelect(mode) },
        modifier = Modifier.clip(CircleShape),
        triggerContent = {
            Row(
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(selectedMode.labelRes),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        itemContent = { mode, _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(mode.labelRes),
                    modifier = Modifier.weight(1f)
                )
                if (mode == selectedMode) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null
                    )
                }
            }
        }
    )
}

private val AddressMode.labelRes: Int
    get() = when (this) {
        AddressMode.HEX -> R.string.search_hex_mode
        AddressMode.OCT-> R.string.search_octal_mode
        AddressMode.DEC -> R.string.search_decimal_mode
    }
