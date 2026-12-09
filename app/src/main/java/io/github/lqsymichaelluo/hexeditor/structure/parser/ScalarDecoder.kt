package io.github.lqsymichaelluo.hexeditor.structure.parser

import io.github.lqsymichaelluo.hexeditor.structure.model.Endian
import io.github.lqsymichaelluo.hexeditor.structure.model.ScalarType
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

internal object ScalarDecoder {
    fun decode(type: ScalarType, bytes: ByteArray): BigInteger? = when {
        type.isFloat -> null
        type == ScalarType.BOOL -> if (bytes[0] == 0.toByte()) BigInteger.ZERO else BigInteger.ONE
        type.isSigned -> BigInteger(inOrder(type, bytes))
        else -> BigInteger(1, inOrder(type, bytes))
    }

    fun preview(type: ScalarType, bytes: ByteArray, integer: BigInteger?, format: String?): String {
        if (integer == null) {
            val buffer = ByteBuffer.wrap(bytes).order(
                if (type.endian == Endian.BIG) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
            )
            return if (type.byteSize == 4) buffer.float.toString() else buffer.double.toString()
        }
        if (type == ScalarType.BOOL && format == null) return (integer.signum() != 0).toString()
        val unsigned = BigInteger(1, inOrder(type, bytes))
        return when (format) {
            "hex" -> hex(unsigned, type.byteSize)
            "octal" -> "0o" + unsigned.toString(8)
            "binary" -> "0b" + unsigned.toString(2).padStart(type.byteSize * 8, '0')
            "decimal" -> integer.toString()
            "fourcc" -> bytes.map { (it.toInt() and 0xFF).let { code -> if (code in 32..126) code.toChar() else '.' } }.joinToString("")
            else -> if (!type.isSigned && type.byteSize in 2..4) hex(unsigned, type.byteSize) else integer.toString()
        }
    }

    private fun hex(value: BigInteger, size: Int) =
        "0x" + value.toString(16).uppercase(Locale.ROOT).padStart(size * 2, '0')

    private fun inOrder(type: ScalarType, bytes: ByteArray) =
        if (type.endian == Endian.LITTLE) bytes.reversedArray() else bytes
}
