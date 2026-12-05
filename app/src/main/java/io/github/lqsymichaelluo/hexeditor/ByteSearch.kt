package io.github.lqsymichaelluo.hexeditor

internal enum class SearchMode(val radix: Int?) {
    HEX(16), BINARY(2), OCTAL(8), DECIMAL(10), TEXT(null);

    fun isEmpty(query: String): Boolean = if (radix == null) query.isEmpty() else query.isBlank()

    fun parse(query: String): ByteArray? {
        if (isEmpty(query)) return null
        return when (radix) {
            null -> query.encodeToByteArray()
            16 -> parseHex(query)
            else -> parseByteValues(query, radix)
        }
    }

    private fun parseHex(query: String): ByteArray? {
        val digits = query.filterNot(Char::isWhitespace)
        if (digits.length % 2 != 0) return null
        return ByteArray(digits.length / 2) { index ->
            val high = hexDigit(digits[index * 2])
            val low = hexDigit(digits[index * 2 + 1])
            if (high < 0 || low < 0) return null
            (high * 16 + low).toByte()
        }
    }

    private fun parseByteValues(query: String, radix: Int): ByteArray? {
        val bytes = ByteArray(query.length / 2 + 1)
        var count = 0
        var value = -1
        for (character in query) {
            if (character.isWhitespace()) {
                if (value >= 0) {
                    bytes[count++] = value.toByte()
                    value = -1
                }
                continue
            }

            val digit = character - '0'
            if (digit !in 0 until radix) return null
            value = value.coerceAtLeast(0) * radix + digit
            if (value > 0xFF) return null
        }
        if (value >= 0) bytes[count++] = value.toByte()
        return bytes.copyOf(count)
    }

    private fun hexDigit(value: Char): Int = when (value) {
        in '0'..'9' -> value - '0'
        in 'a'..'f' -> value - 'a' + 10
        in 'A'..'F' -> value - 'A' + 10
        else -> -1
    }
}

internal enum class SearchDirection { PREVIOUS, NEXT }

internal class ByteMatch(val offset: Long, val wrapped: Boolean)

internal class BytePatternMatcher(private val pattern: ByteArray) {
    private val prefixes = IntArray(pattern.size)
    private var matched = 0

    init {
        for (index in 1 until pattern.size) {
            matched = advance(matched, pattern[index])
            prefixes[index] = matched
        }
        matched = 0
    }

    fun reset() {
        matched = 0
    }

    fun accept(value: Byte): Boolean {
        matched = advance(matched, value)
        if (matched != pattern.size) return false
        matched = prefixes.last()
        return true
    }


    private fun advance(prefix: Int, value: Byte): Int {
        var length = prefix
        while (length > 0 && pattern[length] != value) length = prefixes[length - 1]
        return if (pattern[length] == value) length + 1 else length
    }
}
