package io.github.lqsymichaelluo.hexeditor.structure.model

enum class Endian { BIG, LITTLE }

enum class ScalarType(
    val byteSize: Int,
    val displayName: String,
    val isSigned: Boolean = false,
    val isFloat: Boolean = false,
    val endian: Endian = Endian.BIG
) {
    UINT8(1, "u8"),
    INT8(1, "i8", isSigned = true),
    UINT16_BE(2, "u16be"),
    UINT16_LE(2, "u16le", endian = Endian.LITTLE),
    INT16_BE(2, "i16be", isSigned = true),
    INT16_LE(2, "i16le", isSigned = true, endian = Endian.LITTLE),
    UINT32_BE(4, "u32be"),
    UINT32_LE(4, "u32le", endian = Endian.LITTLE),
    INT32_BE(4, "i32be", isSigned = true),
    INT32_LE(4, "i32le", isSigned = true, endian = Endian.LITTLE),
    UINT64_BE(8, "u64be"),
    UINT64_LE(8, "u64le", endian = Endian.LITTLE),
    INT64_BE(8, "i64be", isSigned = true),
    INT64_LE(8, "i64le", isSigned = true, endian = Endian.LITTLE),
    FLOAT32_BE(4, "f32be", isFloat = true),
    FLOAT32_LE(4, "f32le", isFloat = true, endian = Endian.LITTLE),
    FLOAT64_BE(8, "f64be", isFloat = true),
    FLOAT64_LE(8, "f64le", isFloat = true, endian = Endian.LITTLE),
    BOOL(1, "bool");

    companion object {
        fun fromString(name: String, endian: Endian = Endian.LITTLE): ScalarType? {
            val key = name.lowercase()
            return entries.firstOrNull { it.displayName == key }
                ?: entries.firstOrNull {
                    it.displayName == key + if (endian == Endian.BIG) "be" else "le"
                }
        }
    }
}
