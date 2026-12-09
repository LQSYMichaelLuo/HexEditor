package io.github.lqsymichaelluo.hexeditor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun HexSearchPanel(
    state: HexEditorState,
    modifier: Modifier = Modifier
) {
    val haptic = rememberEditorHaptics()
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
    LaunchedEffect(state.searchFeedback) {
        when (state.searchFeedback) {
            is SearchFeedback.Found -> haptic.confirm()
            SearchFeedback.NotFound, SearchFeedback.ReadFailed -> haptic.reject()
            null -> Unit
        }
    }

    fun search(direction: SearchDirection) {
        val p = pattern ?: return
        if (searching) return
        haptic.tick()
        focusManager.clearFocus()
        keyboard?.hide()
        state.requestSearch(p, direction)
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
                            haptic.tick()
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
    val triggerContent: @Composable () -> Unit = {
        Text(stringResource(mode.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(
            painterResource(R.drawable.baseline_keyboard_arrow_down_24),
            contentDescription = null,
            modifier = Modifier.padding(start = 4.dp).size(20.dp)
        )
    }
    DragToOpenMenu(
        items = SearchMode.entries,
        onItemSelected = onModeChange,
        modifier = modifier,
        popupAlignment = Alignment.TopStart,
        isSelected = { it == mode },
        triggerContent = triggerContent,
        trigger = { triggerModifier, onClick ->
            OutlinedButton(
                modifier = triggerModifier,
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) { triggerContent() }
        },
        itemContent = { option, _ ->
            Text(
                stringResource(option.labelRes),
                fontWeight = if (option == mode) FontWeight.SemiBold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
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