package io.github.lqsymichaelluo.hexeditor

internal const val HEX_DIGITS = "0123456789ABCDEF"
internal const val MAX_CLIPBOARD_BYTES = 64 * 1024

internal fun ByteArray.toClipboardHex(limit: Int = size): String {
    val count = minOf(size, limit)
    return buildString((count * 3 - 1).coerceAtLeast(0)) {
        for (index in 0 until count) {
            if (index != 0) append(' ')
            val value = this@toClipboardHex[index].toInt() and 0xFF
            append(HEX_DIGITS[value shr 4])
            append(HEX_DIGITS[value and 0xF])
        }
    }
}

internal sealed interface PasteData {
    class Bytes(val value: ByteArray) : PasteData
    data object Empty : PasteData
    data object InvalidHex : PasteData
    data object TooLarge : PasteData
}

internal fun parseClipboard(text: String, asText: Boolean): PasteData {
    if (text.isEmpty() || (!asText && text.isBlank())) return PasteData.Empty
    if (asText && text.length > MAX_CLIPBOARD_BYTES) return PasteData.TooLarge
    val mode = if (asText) SearchMode.TEXT else SearchMode.HEX
    val pattern = mode.parse(text) ?: return PasteData.InvalidHex
    if (pattern.masks.any { it.toInt() and 0xFF != 0xFF }) return PasteData.InvalidHex
    val bytes = pattern.values
    return if (bytes.size > MAX_CLIPBOARD_BYTES) PasteData.TooLarge else PasteData.Bytes(bytes)
}