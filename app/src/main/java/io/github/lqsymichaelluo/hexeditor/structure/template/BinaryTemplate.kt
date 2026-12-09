package io.github.lqsymichaelluo.hexeditor.structure.template

import io.github.lqsymichaelluo.hexeditor.structure.model.Endian
import java.math.BigInteger

data class BinaryTemplate(
    val name: String,
    val description: String = "",
    val root: StructDefinition,
    val definitions: Map<String, StructDefinition> = emptyMap(),
    val signatures: List<TemplateSignature> = emptyList(),
    val extensions: Set<String> = emptySet(),
    val endian: Endian = Endian.LITTLE
)

data class TemplateSignature(val offset: Long, val bytes: List<Byte>)

data class StructDefinition(
    val name: String,
    val fields: List<TemplateField>,
    val endian: Endian? = null,
    val endianExpr: TemplateExpression? = null
)

enum class FieldKind {
    SCALAR, VARINT, BYTES, ASCII, STRING, CSTRING, STRUCT, ARRAY, MAGIC, SWITCH, UNION, SKIP, ASSERT, FIND
}

data class BitDefinition(val name: String, val start: Int, val width: Int)

data class TemplateField(
    val kind: FieldKind,
    val name: String,
    val type: String? = null,
    val value: String? = null,
    val length: TemplateExpression? = null,
    val count: TemplateExpression? = null,
    val condition: TemplateExpression? = null,
    val offset: TemplateExpression? = null,
    val stride: TemplateExpression? = null,
    val selector: TemplateExpression? = null,
    val until: TemplateExpression? = null,
    val match: TemplateExpression? = null,
    val untilEof: Boolean = false,
    val reverse: Boolean = false,
    val definition: StructDefinition? = null,
    val reference: String? = null,
    val cases: Map<BigInteger, StructDefinition> = emptyMap(),
    val otherwise: StructDefinition? = null,
    val endian: Endian? = null,
    val format: String? = null,
    val encoding: String = "UTF-8",
    val enumValues: Map<BigInteger, String> = emptyMap(),
    val bits: List<BitDefinition> = emptyList()
)
