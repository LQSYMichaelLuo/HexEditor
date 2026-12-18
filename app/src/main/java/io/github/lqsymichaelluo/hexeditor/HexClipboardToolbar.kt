package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

internal class PasteRequest(val offset: Long, val text: String)
private class DeleteRequest(val range: LongRange)
private class ClipboardFeedback(val text: String, val isError: Boolean = false)

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
internal fun HexClipboardToolbar(
    state: HexEditorState,
    pasteRequestState: androidx.compose.runtime.MutableState<PasteRequest?>? = null
) {
    val context = LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    val haptic = rememberEditorHaptics()
    val scope = rememberCoroutineScope()
    var localPasteRequest by remember(state) { mutableStateOf<PasteRequest?>(null) }
    val pasteRequest = pasteRequestState?.value ?: localPasteRequest
    fun updatePasteRequest(request: PasteRequest?) {
        if (pasteRequestState != null) pasteRequestState.value = request else localPasteRequest = request
    }
    var deleteRequest by remember(state) { mutableStateOf<DeleteRequest?>(null) }
    var feedback by remember(state) { mutableStateOf<ClipboardFeedback?>(null) }
    var working by remember(state) { mutableStateOf(false) }
    val range = state.copyRange
    val pasteOffset = state.pasteOffset
    val selectedBytes = range?.let { it.last - it.first + 1 } ?: 0L
    val tooLarge = stringResource(R.string.clipboard_too_large, MAX_CLIPBOARD_BYTES / 1024)

    LaunchedEffect(feedback) {
        if (feedback != null) {
            if (feedback?.isError == true) haptic.reject() else haptic.confirm()
            delay(4000.milliseconds)
            feedback = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(
                onClick = {
                    haptic.tick()
                    val selection = state.copyRange ?: return@OutlinedButton
                    val count = selection.last - selection.first + 1
                    if (count > MAX_CLIPBOARD_BYTES) {
                        feedback = ClipboardFeedback(tooLarge, isError = true)
                        return@OutlinedButton
                    }
                    working = true
                    feedback = null
                    scope.launch {
                        try {
                            val hex = state.copyBytes(selection)
                            val copied = runCatching {
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(
                                        context.getString(R.string.clipboard_hex_label),
                                        hex
                                    )
                                )
                            }.isSuccess
                            feedback = if (copied) {
                                ClipboardFeedback(
                                    context.getString(
                                        R.string.clipboard_copied,
                                        count
                                    )
                                )
                            } else {
                                ClipboardFeedback(
                                    context.getString(R.string.clipboard_unavailable),
                                    isError = true
                                )
                            }
                        } catch (_: IOException) {
                            feedback = ClipboardFeedback(
                                context.getString(R.string.clipboard_copy_failed),
                                isError = true
                            )
                        } catch (_: SecurityException) {
                            feedback = ClipboardFeedback(
                                context.getString(R.string.clipboard_copy_failed),
                                isError = true
                            )
                        } finally {
                            working = false
                        }
                    }
                },
                enabled = range != null && !working,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)
            ) {
                ClipboardButtonLabel(R.drawable.ic_copy, R.string.clipboard_copy)
            }
            FilledTonalButton(
                onClick = {
                    haptic.tick()
                    val offset = state.pasteOffset ?: return@FilledTonalButton
                    feedback = null
                    val clip = runCatching { clipboard.primaryClip }
                    val text = clip.getOrNull()?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.text?.toString()
                    if (text.isNullOrEmpty()) {
                        val message =
                            if (clip.isFailure) R.string.clipboard_unavailable else R.string.clipboard_empty
                        feedback = ClipboardFeedback(context.getString(message), isError = true)
                    } else {
                        updatePasteRequest(PasteRequest(offset, text))
                    }
                },
                enabled = pasteOffset != null && !working,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)
            ) {
                ClipboardButtonLabel(R.drawable.ic_paste, R.string.clipboard_paste)
            }
            OutlinedButton(
                onClick = {
                    haptic.threshold()
                    val selection = state.copyRange ?: return@OutlinedButton
                    feedback = null
                    deleteRequest = DeleteRequest(selection)
                },
                enabled = range != null && !working,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                ClipboardButtonLabel(R.drawable.ic_delete, R.string.delete)
            }
            FilledTonalButton(
                onClick = {
                    haptic.tick()
                    val selection = state.cursor ?: return@FilledTonalButton
                    val insertOffset = minOf(selection.range.last + 1, state.size)
                    working = true
                    feedback = null
                    scope.launch {
                        try {
                            state.insertBytes(insertOffset, byteArrayOf(0x00))
                            feedback =
                                ClipboardFeedback(context.getString(R.string.clipboard_pasted, 1))
                        } catch (_: IOException) {
                            feedback = ClipboardFeedback(
                                context.getString(R.string.clipboard_paste_failed),
                                isError = true
                            )
                        } catch (_: SecurityException) {
                            feedback = ClipboardFeedback(
                                context.getString(R.string.clipboard_paste_failed),
                                isError = true
                            )
                        } finally {
                            working = false
                        }
                    }
                },
                enabled = state.cursor != null && !working,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)
            ) {
                ClipboardButtonLabel(R.drawable.ic_insert, R.string.insert)
            }
        }
        val message = feedback
        if (message != null || selectedBytes > 1) {
            Text(
                text = message?.text ?: stringResource(R.string.clipboard_selected, selectedBytes),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = if (message?.isError == true) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    pasteRequest?.let { request ->
        PastePreviewDialog(
            request = request,
            documentSize = state.size,
            working = working,
            onDismiss = { updatePasteRequest(null) },
            onApply = { bytes ->
                working = true
                scope.launch {
                    try {
                        state.pasteBytes(request.offset, bytes)
                        feedback = ClipboardFeedback(
                            context.getString(
                                R.string.clipboard_pasted,
                                bytes.size
                            )
                        )
                    } catch (_: IOException) {
                        feedback = ClipboardFeedback(
                            context.getString(R.string.clipboard_paste_failed),
                            isError = true
                        )
                    } catch (_: SecurityException) {
                        feedback = ClipboardFeedback(
                            context.getString(R.string.clipboard_paste_failed),
                            isError = true
                        )
                    } finally {
                        working = false
                        updatePasteRequest(null)
                    }
                }
            }
        )
    }

    deleteRequest?.let { request ->
        DeleteConfirmDialog(
            request = request,
            documentSize = state.size,
            working = working,
            onDismiss = { deleteRequest = null },
            onApply = {
                working = true
                scope.launch {
                    val count = request.range.last - request.range.first + 1
                    try {
                        state.deleteBytes(request.range)
                        feedback =
                            ClipboardFeedback(context.getString(R.string.clipboard_deleted, count))
                    } catch (_: Exception) {
                        feedback = ClipboardFeedback(
                            context.getString(R.string.clipboard_delete_failed),
                            isError = true
                        )
                    } finally {
                        working = false
                        deleteRequest = null
                    }
                }
            }
        )
    }
}

internal class HexClipboardActions(
    val copy: () -> Unit,
    val paste: () -> Unit,
    val pasteRequest: androidx.compose.runtime.MutableState<PasteRequest?>
)

@Composable
internal fun rememberHexClipboardActions(
    state: HexEditorState,
    pasteRequest: androidx.compose.runtime.MutableState<PasteRequest?>
): HexClipboardActions {
    val context = LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    val scope = rememberCoroutineScope()
    val latestState by androidx.compose.runtime.rememberUpdatedState(state)

    return remember(state, clipboard, scope, pasteRequest) {
        HexClipboardActions(
            copy = {
                val selected = latestState.copyRange ?: return@HexClipboardActions
                val count = selected.last - selected.first + 1
                if (count <= MAX_CLIPBOARD_BYTES) scope.launch {
                    runCatching { latestState.copyBytes(selected) }.onSuccess { hex ->
                        runCatching {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Hex", hex))
                        }
                    }
                }
            },
            paste = {
                val offset = latestState.pasteOffset ?: return@HexClipboardActions
                val text = runCatching {
                    clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                }.getOrNull() ?: return@HexClipboardActions
                pasteRequest.value = PasteRequest(offset, text)
            },
            pasteRequest = pasteRequest
        )
    }
}

@Composable
private fun ClipboardButtonLabel(icon: Int, label: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun PastePreviewDialog(
    request: PasteRequest,
    documentSize: Long,
    working: Boolean,
    onDismiss: () -> Unit,
    onApply: (ByteArray) -> Unit
) {
    val haptic = rememberEditorHaptics()
    var asText by remember(request) { mutableStateOf(false) }
    val content = remember(request, asText) { parseClipboard(request.text, asText) }
    val bytes = (content as? PasteData.Bytes)?.value
    val error = when (content) {
        PasteData.Empty -> stringResource(R.string.clipboard_empty)
        PasteData.InvalidHex -> stringResource(R.string.clipboard_invalid_hex)
        PasteData.TooLarge -> stringResource(
            R.string.clipboard_too_large,
            MAX_CLIPBOARD_BYTES / 1024
        )

        is PasteData.Bytes -> if (content.value.size > Long.MAX_VALUE - request.offset) {
            stringResource(R.string.clipboard_offset_overflow)
        } else null
    }
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(stringResource(R.string.clipboard_paste_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(
                        R.string.clipboard_paste_offset,
                        formatHexOffset(request.offset, hexDigits(documentSize))
                    ),
                    fontFamily = FontFamily.Monospace
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !asText,
                        onClick = {
                            haptic.tick()
                            asText = false
                        },
                        enabled = !working,
                        label = { Text(stringResource(R.string.clipboard_hex_label)) }
                    )
                    FilterChip(
                        selected = asText,
                        onClick = {
                            haptic.tick()
                            asText = true
                        },
                        enabled = !working,
                        label = { Text(stringResource(R.string.search_text_mode)) }
                    )
                }
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                } else if (bytes != null) {
                    val overwritten =
                        minOf(bytes.size.toLong(), documentSize - request.offset).toInt()
                    val appended = bytes.size - overwritten
                    Text(
                        when {
                            appended == 0 -> stringResource(
                                R.string.clipboard_overwrite,
                                overwritten
                            )

                            overwritten == 0 -> stringResource(R.string.clipboard_append, appended)
                            else -> stringResource(
                                R.string.clipboard_overwrite_append,
                                overwritten,
                                appended
                            )
                        }
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        val preview = bytes.toClipboardHex(limit = 16)
                        Text(
                            text = if (bytes.size > 16) "$preview …" else preview,
                            modifier = Modifier.padding(10.dp),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.tick()
                    bytes?.let(onApply)
                },
                enabled = bytes != null && error == null && !working
            ) {
                Text(stringResource(if (working) R.string.clipboard_pasting else R.string.clipboard_paste))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.tick()
                    onDismiss()
                },
                enabled = !working
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun DeleteConfirmDialog(
    request: DeleteRequest,
    documentSize: Long,
    working: Boolean,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val haptic = rememberEditorHaptics()
    val count = request.range.last - request.range.first + 1
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(stringResource(R.string.clipboard_delete_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(
                        R.string.clipboard_delete_offset,
                        formatHexOffset(request.range.first, hexDigits(documentSize))
                    ),
                    fontFamily = FontFamily.Monospace
                )
                Text(stringResource(R.string.clipboard_delete_warning, count))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.threshold()
                    onApply()
                },
                enabled = !working,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(stringResource(if (working) R.string.clipboard_deleting else R.string.delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.tick()
                    onDismiss()
                },
                enabled = !working
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}
