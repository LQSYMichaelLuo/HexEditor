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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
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
    var expanded by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }

    val buttonView = LocalView.current
    val density = LocalDensity.current
    val itemHeightPx = with(density) { 48.dp.toPx() }

    var buttonTopOnScreen by remember { mutableFloatStateOf(0f) }
    var buttonHeightPx by remember { mutableFloatStateOf(0f) }

    fun select(index: Int) {
        SearchMode.entries.getOrNull(index)?.let(onModeChange)
        expanded = false
        hoveredIndex = -1
    }

    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = !expanded },
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .onGloballyPositioned { cords ->
                    val screen = IntArray(2)
                    val inWindow = IntArray(2)
                    buttonView.getLocationOnScreen(screen)
                    buttonView.getLocationInWindow(inWindow)
                    val windowOffsetY = (screen[1] - inWindow[1]).toFloat()
                    buttonTopOnScreen = windowOffsetY + cords.positionInWindow().y
                    buttonHeightPx = cords.size.height.toFloat()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        var dragged = false
                        hoveredIndex = -1

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (change.changedToUp()) {
                                if (dragged) {
                                    change.consume()
                                    select(hoveredIndex)
                                }
                                break
                            }

                            if (!dragged &&
                                (change.position - downPos).getDistance() > viewConfiguration.touchSlop
                            ) {
                                dragged = true
                                expanded = true
                            }

                            if (dragged) {
                                change.consume()
                                val globalY = buttonTopOnScreen + change.position.y
                                val menuTop = buttonTopOnScreen + buttonHeightPx
                                val idx = ((globalY - menuTop) / itemHeightPx).toInt()
                                hoveredIndex = if (idx in SearchMode.entries.indices) idx else -1
                            }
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
                offset = IntOffset(0, buttonHeightPx.toInt()),
                properties = PopupProperties(
                    focusable = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false,
                ),
                onDismissRequest = { expanded = false }
            ) {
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isHovered -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        onModeChange(option)
                                        expanded = false
                                        hoveredIndex = -1
                                    }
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
