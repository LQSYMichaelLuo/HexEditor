package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
internal fun HexSearchPanel(
    state: HexEditorState,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val mode = state.searchMode
    val radix = mode.radix
    val query = state.searchQuery
    val pattern = remember(mode, query) { mode.parse(query) }
    val invalid = !mode.isEmpty(query) && pattern == null
    val searching = state.searchRequest != null
    val canSearch = pattern != null && !searching
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

    fun search(direction: SearchDirection) {
        val bytes = pattern ?: return
        if (searching) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        focusManager.clearFocus()
        keyboard?.hide()
        state.requestSearch(bytes, direction)
    }

    val status = when {
        searching -> stringResource(R.string.search_in_progress)
        invalid && mode == SearchMode.HEX -> stringResource(R.string.search_invalid_hex)
        invalid && radix != null -> stringResource(R.string.search_invalid_byte_values, 0xFF.toString(radix))
        else -> when (val feedback = state.searchFeedback) {
            is SearchFeedback.Found -> {
                val offset = formatHexOffset(feedback.match.offset, hexDigits(state.size))
                stringResource(
                    if (feedback.match.wrapped) R.string.search_match_wrapped else R.string.search_match,
                    offset
                )
            }
            SearchFeedback.NotFound -> stringResource(R.string.search_no_match)
            SearchFeedback.ReadFailed -> stringResource(R.string.search_read_failed)
            null -> null
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = state::updateSearchQuery,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                singleLine = true,
                isError = invalid,
                label = { Text(stringResource(R.string.search)) },
                placeholder = { Text(stringResource(mode.hintRes)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.updateSearchQuery("")
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }) {
                            Icon(
                                painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.search_clear)
                            )
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search(SearchDirection.NEXT) }),
                shape = RoundedCornerShape(12.dp)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SearchModePicker(mode, state::updateSearchMode, Modifier.weight(1f))
                IconButton(enabled = canSearch, onClick = { search(SearchDirection.PREVIOUS) }) {
                    Icon(
                        painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                        contentDescription = stringResource(R.string.search_previous),
                        modifier = Modifier.rotate(180f)
                    )
                }
                IconButton(enabled = canSearch, onClick = { search(SearchDirection.NEXT) }) {
                    Icon(
                        painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                        contentDescription = stringResource(R.string.search_next)
                    )
                }
            }
            if (status != null) {
                Text(
                    status,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (invalid || state.searchFeedback == SearchFeedback.ReadFailed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SearchModePicker(
    mode: SearchMode,
    onModeChange: (SearchMode) -> Unit,
    modifier: Modifier
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var buttonHeightPx by remember { mutableIntStateOf(0) }
    var buttonCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val itemCoordinates = remember { arrayOfNulls<LayoutCoordinates>(SearchMode.entries.size) }
    val currentOnModeChange by rememberUpdatedState(onModeChange)

    fun dismiss() {
        expanded = false
        hoveredIndex = -1
    }

    fun select(index: Int) {
        SearchMode.entries.getOrNull(index)?.let {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnModeChange(it)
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

    Box(modifier) {
        OutlinedButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (expanded) dismiss() else expanded = true
            },
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    buttonCoordinates = coordinates
                    buttonHeightPx = coordinates.size.height
                }
                .pointerInput(Unit) {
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
        ) {
            Text(stringResource(mode.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(
                painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                contentDescription = null,
                modifier = Modifier.padding(start = 4.dp).size(20.dp)
            )
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopStart,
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
                        SearchMode.entries.forEachIndexed { index, option ->
                            val isSelected = option == mode
                            val isHovered = index == hoveredIndex
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .onGloballyPositioned { itemCoordinates[index] = it }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isHovered -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { select(index) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    stringResource(option.labelRes),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else null,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SearchMode.labelRes: Int
    get() = when (this) {
        SearchMode.HEX -> R.string.search_hex_mode
        SearchMode.BINARY -> R.string.search_binary_mode
        SearchMode.OCTAL -> R.string.search_octal_mode
        SearchMode.DECIMAL -> R.string.search_decimal_mode
        SearchMode.TEXT -> R.string.search_text_mode
    }

private val SearchMode.hintRes: Int
    get() = when (this) {
        SearchMode.HEX -> R.string.search_hex_hint
        SearchMode.BINARY -> R.string.search_binary_hint
        SearchMode.OCTAL -> R.string.search_octal_hint
        SearchMode.DECIMAL -> R.string.search_decimal_hint
        SearchMode.TEXT -> R.string.search_text_hint
    }