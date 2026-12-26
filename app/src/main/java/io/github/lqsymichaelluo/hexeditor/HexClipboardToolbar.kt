@file:Suppress("UsePropertyAccessSyntax")

package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Base64
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import java.security.MessageDigest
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
        if (pasteRequestState != null) pasteRequestState.value = request else localPasteRequest =
            request
    }

    var deleteRequest by remember(state) { mutableStateOf<DeleteRequest?>(null) }
    var feedback by remember(state) { mutableStateOf<ClipboardFeedback?>(null) }
    var working by remember(state) { mutableStateOf(false) }
    val range = state.copyRange
    val pasteOffset = state.pasteOffset
    val selectedBytes = range?.let { it.last - it.first + 1 } ?: 0L
    val tooLarge = stringResource(R.string.clipboard_too_large, MAX_CLIPBOARD_BYTES / 1024)
    fun copySelection(format: String) {
        haptic.tick()
        val selection = state.copyRange ?: return
        val count = selection.last - selection.first + 1
        if (count > MAX_CLIPBOARD_BYTES) {
            feedback = ClipboardFeedback(tooLarge, isError = true)
            return
        }
        working = true
        feedback = null
        scope.launch {
            try {
                val bytes = state.copyByteArray(selection)
                val text = formatCopyBytes(bytes, format)
                val copied = runCatching {
                    clipboard.setPrimaryClip(ClipData.newPlainText(format, text))
                }.isSuccess
                feedback = if (copied) {
                    ClipboardFeedback(context.getString(R.string.clipboard_copied, count))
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
    }

    val copyActions = listOf(
        CopyAction(
            stringResource(R.string.search_hex_mode),
            range != null && !working
        ) { copySelection("Hex") },
        CopyAction(
            stringResource(R.string.search_decimal_mode),
            range != null && !working
        ) { copySelection("Decimal") },
        CopyAction(
            stringResource(R.string.search_octal_mode),
            range != null && !working
        ) { copySelection("Octal") },
        CopyAction(
            stringResource(R.string.search_binary_mode),
            range != null && !working
        ) { copySelection("Binary") },
        CopyAction("ASCII", range != null && !working) { copySelection("ASCII") },
        CopyAction("Base64", range != null && !working) { copySelection("Base64") },
        CopyAction("MD5", range != null && !working) { copySelection("MD5") },
        CopyAction("SHA1", range != null && !working) { copySelection("SHA1") }
    )
    val clearActions = listOf(
        ClearAction(
            stringResource(R.string.delete),
            range != null && !working,
            R.drawable.ic_delete,
            MaterialTheme.colorScheme.error
        ) {
            haptic.threshold()
            val selection = state.copyRange ?: return@ClearAction
            feedback = null
            deleteRequest = DeleteRequest(selection)
        },
        ClearAction(
            stringResource(R.string.zero_fill),
            range != null && !working,
            R.drawable.ic_zero_fill
        ) {
            haptic.threshold()
            val range = state.copyRange ?: return@ClearAction
            val count = (range.last - range.first + 1).toInt()
            scope.launch {
                state.pasteBytes(range.first, ByteArray(count))
            }
        }
    )
    val insertActions = listOf(
        InsertAction2(stringResource(R.string.insert_front)) {
            val cursor = state.cursor ?: return@InsertAction2
            val offset = cursor.range.first
            scope.launch {
                state.insertBytes(offset, byteArrayOf(0x00))
            }
        },
        InsertAction2(stringResource(R.string.insert_behind)) {
            val cursor = state.cursor ?: return@InsertAction2
            val offset = minOf(cursor.range.last + 1, state.size)
            scope.launch {
                state.insertBytes(offset, byteArrayOf(0x00))
            }
        }
    )

    LaunchedEffect(feedback) {
        if (feedback != null) {
            if (feedback?.isError == true) haptic.reject() else haptic.confirm()
            delay(4000.milliseconds)
            feedback = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DragToOpenMenu(
                modifier = Modifier.weight(1f),
                items = copyActions,
                onItemSelected = { if (it.enabled) it.onClick() },
                triggerContent = {
                    OutlinedButton(
                        onClick = {
                            copySelection("Hex")
                        },
                        enabled = range != null && !working,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)
                    ) {
                        ClipboardButtonLabel(R.drawable.ic_copy, R.string.clipboard_copy)
                    }
                },
                itemContent = { action, _ ->
                    val contentColor = if (action.enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    Text(stringResource(R.string.copy_as, action.label), color = contentColor)
                }
            )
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
            DragToOpenMenu(
                modifier = Modifier.weight(1f),
                items = clearActions,
                onItemSelected = { if (it.enabled) it.onClick() },
                triggerContent = {
                    OutlinedButton(
                        onClick = {
                            haptic.threshold()
                            val selection = state.copyRange ?: return@OutlinedButton
                            feedback = null
                            deleteRequest = DeleteRequest(selection)
                        },
                        enabled = range != null && !working,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        ClipboardButtonLabel(R.drawable.ic_delete, R.string.delete)
                    }
                },
                itemContent = { action, _ ->
                    val contentColor = if (action.enabled) {
                        action.contentColor ?: MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(action.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = contentColor
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(text = action.label, color = contentColor)
                    }
                }
            )
            DragToOpenMenu(
                modifier = Modifier.weight(1f),
                items = insertActions,
                onItemSelected = { if (state.cursor != null && !working) it.onClick() },
                triggerContent = {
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
                                        ClipboardFeedback(
                                            context.getString(
                                                R.string.clipboard_pasted,
                                                1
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
                                }
                            }
                        },
                        enabled = state.cursor != null && !working,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)
                    ) {
                        ClipboardButtonLabel(R.drawable.ic_insert, R.string.insert)
                    }
                },
                itemContent = { action, _ ->
                    val contentColor =
                        if (state.cursor != null && !working) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    Text(action.label, color = contentColor)
                }
            )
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

data class CopyAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit
)

data class ClearAction(
    val label: String,
    val enabled: Boolean,
    val iconRes: Int,
    val contentColor: Color? = null,
    val onClick: () -> Unit
)

data class InsertAction2(
    val label: String,
    val onClick: () -> Unit
)

private fun formatCopyBytes(bytes: ByteArray, format: String): String = when (format) {
    "Hex" -> bytes.toClipboardHex()
    "Decimal" -> bytes.joinToString(" ") { (it.toInt() and 0xFF).toString() }
    "Octal" -> bytes.joinToString(" ") { (it.toInt() and 0xFF).toString(8) }
    "Binary" -> bytes.joinToString(" ") { (it.toInt() and 0xFF).toString(2).padStart(8, '0') }
    "ASCII" -> bytes.joinToString("") { byteCharFor(it.toInt() and 0xFF, true) }
    "Base64" -> Base64.encodeToString(bytes, Base64.NO_WRAP)
    "MD5" -> bytes.digestHex("MD5")
    "SHA1" -> bytes.digestHex("SHA-1")
    else -> bytes.toClipboardHex()
}

private fun ByteArray.digestHex(algorithm: String): String = MessageDigest.getInstance(algorithm)
    .digest(this)
    .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

internal class HexClipboardActions(
    val copy: () -> Unit,
    val paste: () -> Unit,
    val zerofill: () -> Unit,
    val cut: () -> Unit,
    val insertBefore: () -> Unit,
    val insertBehind: () -> Unit,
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
            zerofill = {
                val range = state.copyRange ?: return@HexClipboardActions
                val count = (range.last - range.first + 1).toInt()
                scope.launch {
                    state.pasteBytes(range.first, ByteArray(count))
                }
            },
            cut = {
                val selected = latestState.copyRange ?: return@HexClipboardActions
                val count = selected.last - selected.first + 1
                if (count <= MAX_CLIPBOARD_BYTES) scope.launch {
                    runCatching { latestState.copyBytes(selected) }.onSuccess { hex ->
                        runCatching {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Hex", hex))
                        }
                    }
                }
                val request = DeleteRequest(selected)
                scope.launch {
                    try {
                        state.deleteBytes(request.range)
                    } catch (_: Exception) {
                    }
                }
            },
            insertBefore = {
                val cursor = state.cursor ?: return@HexClipboardActions
                val offset = cursor.range.first
                scope.launch {
                    state.insertBytes(offset, byteArrayOf(0x00))
                }
            },
            insertBehind = {
                val cursor = state.cursor ?: return@HexClipboardActions
                val offset = minOf(cursor.range.last + 1, state.size)
                scope.launch {
                    state.insertBytes(offset, byteArrayOf(0x00))
                }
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
    var format by remember(request) { mutableStateOf(ClipboardFormat.HEX) }
    val content = remember(request, format, asText) {
        parseClipboard(request.text, if (asText) ClipboardFormat.TEXT else format)
    }
    val bytes = (content as? PasteData.Bytes)?.value
    val error = when (content) {
        PasteData.Empty -> stringResource(R.string.clipboard_empty)
        PasteData.InvalidHex -> stringResource(R.string.clipboard_invalid, format.name)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(
                        R.string.clipboard_paste_offset,
                        formatHexOffset(request.offset, hexDigits(documentSize))
                    ),
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        ClipboardFormat.HEX to stringResource(R.string.clipboard_hex_label),
                        ClipboardFormat.BASE64 to "Base64",
                        ClipboardFormat.BINARY to stringResource(R.string.search_binary_mode),
                        ClipboardFormat.OCTAL to stringResource(R.string.search_octal_mode),
                        ClipboardFormat.DECIMAL to stringResource(R.string.search_decimal_mode),
                        ClipboardFormat.TEXT to stringResource(R.string.search_text_mode)
                    ).forEach { [itemFormat, label] ->
                        FilterChip(
                            selected = if (itemFormat == ClipboardFormat.TEXT) asText else !asText && format == itemFormat,
                            onClick = {
                                haptic.tick()
                                asText = itemFormat == ClipboardFormat.TEXT
                                if (!asText) format = itemFormat
                            },
                            enabled = !working,
                            label = { Text(label) }
                        )
                    }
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
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            val preview = bytes.toClipboardHex()
                            Text(
                                text = preview,
                                modifier = Modifier.padding(10.dp),
                                fontFamily = FontFamily.Monospace
                            )
                        }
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
