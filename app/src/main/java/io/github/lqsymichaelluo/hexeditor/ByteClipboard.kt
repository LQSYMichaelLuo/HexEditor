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

internal enum class ClipboardFormat(val radix: Int?) {
    HEX(16), BINARY(2), OCTAL(8), DECIMAL(10), BASE64(null), TEXT(null)
}

internal fun parseClipboard(text: String, format: ClipboardFormat): PasteData {
    if (text.isEmpty() || (format != ClipboardFormat.TEXT && text.isBlank())) return PasteData.Empty
    if (format == ClipboardFormat.TEXT && text.length > MAX_CLIPBOARD_BYTES) return PasteData.TooLarge
    val bytes = when (format) {
        ClipboardFormat.HEX -> SearchMode.HEX.parse(text)?.values
        ClipboardFormat.BINARY -> parseRadixBytes(text, 2)
        ClipboardFormat.OCTAL -> parseRadixBytes(text, 8)
        ClipboardFormat.DECIMAL -> parseRadixBytes(text, 10)
        ClipboardFormat.BASE64 -> runCatching {
            android.util.Base64.decode(text, android.util.Base64.DEFAULT)
        }.getOrNull()
        ClipboardFormat.TEXT -> text.encodeToByteArray()
    } ?: return PasteData.InvalidHex
    return if (bytes.size > MAX_CLIPBOARD_BYTES) PasteData.TooLarge else PasteData.Bytes(bytes)
}

private fun parseRadixBytes(text: String, radix: Int): ByteArray? {
    val tokens = text.trim().split(Regex("[\\s,;]+"))
    if (tokens.isEmpty() || tokens.any { it.isEmpty() }) return null
    val values = ByteArray(tokens.size)
    for (index in tokens.indices) {
        val token = tokens[index]
        val clean = when (radix) {
            2 -> token.removePrefix("0b").removePrefix("0B")
            8 -> token.removePrefix("0o").removePrefix("0O")
            10 -> token
            else -> token
        }
        val value = clean.toIntOrNull(radix) ?: return null
        if (value !in 0..255) return null
        values[index] = value.toByte()
    }
    return values
}
