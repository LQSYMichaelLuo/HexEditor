package io.github.lqsymichaelluo.hexeditor

internal data class SearchPattern(
    val values: ByteArray,
    val masks: ByteArray
) {
    init {
        require(values.size == masks.size && values.isNotEmpty())
    }

    val size: Int get() = values.size

    fun matches(byte: Byte, index: Int): Boolean {
        val m = masks[index].toInt() and 0xFF
        return (byte.toInt() and m) == (values[index].toInt() and m)
    }

    fun reversed(): SearchPattern = SearchPattern(
        values.reversedArray(),
        masks.reversedArray()
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SearchPattern) return false
        return values.contentEquals(other.values) && masks.contentEquals(other.masks)
    }

    override fun hashCode(): Int {
        var result = values.contentHashCode()
        result = 31 * result + masks.contentHashCode()
        return result
    }
}

internal enum class SearchMode(val radix: Int?) {
    HEX(16), BINARY(2), OCTAL(8), DECIMAL(10), TEXT(null);

    fun isEmpty(query: String): Boolean =
        if (radix == null) query.isEmpty() else query.isBlank()

    fun parse(query: String): SearchPattern? {
        if (isEmpty(query)) return null
        return when (this) {
            HEX -> parseHexPattern(query)
            TEXT -> {
                val bytes = query.encodeToByteArray()
                if (bytes.isEmpty()) null
                else SearchPattern(bytes, ByteArray(bytes.size) { 0xFF.toByte() })
            }
            else -> {
                val bytes = parseByteValues(query, radix!!) ?: return null
                SearchPattern(bytes, ByteArray(bytes.size) { 0xFF.toByte() })
            }
        }
    }

    private fun parseHexPattern(query: String): SearchPattern? {
        val tokens = ArrayList<Pair<Byte, Byte>>(query.length / 2 + 1)
        var i = 0
        val len = query.length

        while (i < len) {
            while (i < len && query[i].isWhitespace()) i++
            if (i >= len) break

            val c1 = query[i++]
            val c2 = if (i < len && !query[i].isWhitespace()) query[i++] else null

            when {
                c1 == '?' && (c2 == null || c2 == '?') -> {
                    tokens += 0.toByte() to 0.toByte()
                }
                c1 == '?' && c2 != null -> {
                    val low = hexDigit(c2)
                    if (low < 0) return null
                    tokens += low.toByte() to 0x0F.toByte()
                }
                c2 == '?' -> {
                    val high = hexDigit(c1)
                    if (high < 0) return null
                    tokens += (high shl 4).toByte() to 0xF0.toByte()
                }
                c2 != null -> {
                    val high = hexDigit(c1)
                    val low = hexDigit(c2)
                    if (high < 0 || low < 0) return null
                    tokens += ((high shl 4) or low).toByte() to 0xFF.toByte()
                }
                else -> return null
            }
        }

        if (tokens.isEmpty()) return null

        val values = ByteArray(tokens.size) { tokens[it].first }
        val masks = ByteArray(tokens.size) { tokens[it].second }
        return SearchPattern(values, masks)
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

            val digit = character.digitToIntOrNull(radix) ?: return null
            value = value.coerceAtLeast(0) * radix + digit
            if (value > 0xFF) return null
        }
        if (value >= 0) bytes[count++] = value.toByte()
        return if (count == 0) null else bytes.copyOf(count)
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

internal class BytePatternMatcher(private val pattern: SearchPattern) {
    private var matched = 0

    fun reset() {
        matched = 0
    }

    fun accept(value: Byte): Boolean {
        if (matched > 0 && pattern.matches(value, matched)) {
            matched++
            if (matched == pattern.size) {
                matched = 0
                return true
            }
            return false
        }

        matched = 0
        if (pattern.matches(value, 0)) {
            matched = 1
            if (pattern.size == 1) {
                matched = 0
                return true
            }
        }
        return false
    }
}