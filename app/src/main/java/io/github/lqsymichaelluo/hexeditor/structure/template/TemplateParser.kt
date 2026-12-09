package io.github.lqsymichaelluo.hexeditor.structure.template

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import io.github.lqsymichaelluo.hexeditor.structure.model.Endian
import io.github.lqsymichaelluo.hexeditor.structure.model.ScalarType
import java.io.IOException
import java.io.StringReader
import java.nio.charset.Charset
import java.util.Locale

class TemplateParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

object TemplateParser {
    const val MAX_TEMPLATE_BYTES = 1024 * 1024

    fun parse(text: String): BinaryTemplate {
        try {
            require(text.toByteArray(Charsets.UTF_8).size <= MAX_TEMPLATE_BYTES) { "JSON > 1 MiB" }
            val reader = JsonReader(StringReader(text.removePrefix("\uFEFF"))).apply {
                strictness = Strictness.STRICT
            }
            val objectValue = JsonParser.parseReader(reader).objectValue("JSON")
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Unexpected data after JSON" }
            return parseTemplate(objectValue)
        } catch (error: JsonParseException) {
            throw TemplateParseException(error.message.orEmpty(), error)
        } catch (error: IOException) {
            throw TemplateParseException(error.message.orEmpty(), error)
        } catch (error: IllegalArgumentException) {
            throw TemplateParseException(error.message.orEmpty(), error)
        }
    }

    private fun parseTemplate(json: JsonObject): BinaryTemplate {
        val definitions = json.optionalObject("definitions")?.entrySet()?.associate { (name, value) ->
            name to definition(value.objectValue(name), name, 0)
        }.orEmpty()
        val root = definition(json.requiredObject("root"), "Root", 0)
        fun checkReferences(struct: StructDefinition) {
            for (field in struct.fields) {
                field.reference?.let { require(it in definitions) { "${field.name}: unknown definition $it" } }
                field.definition?.let(::checkReferences)
                field.cases.values.forEach(::checkReferences)
                field.otherwise?.let(::checkReferences)
            }
        }
        checkReferences(root)
        definitions.values.forEach(::checkReferences)
        val signatures = json.list("signatures").map {
            val signature = it.objectValue("signatures")
            val bytes = hexBytes(signature.string("hex"))
            val offset = signature.optionalString("offset")?.toLong() ?: 0L
            require(offset in 0..Long.MAX_VALUE - bytes.size) { "Invalid signature offset: $offset" }
            TemplateSignature(offset, bytes.toList())
        }
        return BinaryTemplate(
            name = json.string("name").also { require(it.isNotBlank()) { "name is empty" } },
            description = json.optionalString("description").orEmpty(),
            root = root,
            definitions = definitions,
            signatures = signatures,
            extensions = json.list("extensions").map {
                it.stringValue("extensions").trimStart('.').lowercase(Locale.ROOT).also { extension ->
                    require(extension.isNotBlank()) { "Empty file extension" }
                }
            }.toSet(),
            endian = json.endian() ?: Endian.LITTLE
        )
    }

    private fun definition(json: JsonObject, name: String, depth: Int): StructDefinition {
        require(depth <= 32) { "Template definitions are nested too deeply" }
        require(json.has("fields")) { "$name: fields is required" }
        return StructDefinition(
            name = json.optionalString("name") ?: name,
            fields = json.list("fields").map { field(it.objectValue("Field"), depth) },
            endian = json.endian(),
            endianExpr = json.expression("endianExpr")
        )
    }

    private fun field(json: JsonObject, depth: Int): TemplateField {
        val name = json.string("name").also { require(it.isNotBlank()) { "Field name is empty" } }
        try {
            return parseField(json, name, depth)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("$name: ${error.message}", error)
        }
    }

    private fun parseField(json: JsonObject, name: String, depth: Int): TemplateField {
        val kind = FieldKind.valueOf(json.string("kind").uppercase(Locale.ROOT))
        val type = json.optionalString("type")
        val value = json.optionalString("value")
        val length = json.expression("lengthExpr") ?: json.expression("length")
        val count = json.expression("countExpr") ?: json.expression("count")
        val selector = json.expression("selector")
        val until = json.expression("untilExpr")
        val match = json.expression("matchExpr")
        require(match == null || kind == FieldKind.ARRAY) { "matchExpr is only supported by array" }
        val untilEof = json.optionalBoolean("untilEof")
        val stride = json.expression("strideExpr")
        val reference = json.optionalString("ref")
        val structure = json.optionalObject(if (kind == FieldKind.ARRAY) "element" else "definition")
            ?.let { definition(it, name, depth + 1) }
        val cases = json.optionalObject("cases")?.entrySet()?.associate { (key, branch) ->
            TemplateExpression.integer(key) to definition(branch.objectValue("cases"), key, depth + 1)
        }.orEmpty()
        val otherwise = json.optionalObject("default")?.let { definition(it, name, depth + 1) }
        val formats = setOf("hex", "decimal", "binary", "octal", "fourcc")
        val format = json.optionalString("format")?.also { require(it in formats) { "Unknown format $it" } }
        val encoding = json.optionalString("encoding") ?: "UTF-8"
        if (kind == FieldKind.STRING || kind == FieldKind.CSTRING) {
            val charset = Charset.forName(encoding)
            require(kind != FieldKind.CSTRING || charset.newEncoder().canEncode('\u0000') &&
                "\u0000".toByteArray(charset).contentEquals(byteArrayOf(0))) { "cstring requires a single-byte NUL" }
        }

        val scalar = type?.takeUnless { kind == FieldKind.VARINT }?.let {
            requireNotNull(ScalarType.fromString(it)) { "Unknown scalar type $it" }
        }
        when (kind) {
            FieldKind.SCALAR -> require(scalar != null) { "type is required" }
            FieldKind.VARINT -> require(type == "uleb128" || type == "sleb128") { "Expected uleb128 or sleb128" }
            FieldKind.MAGIC -> {
                require(value != null) { "value is required" }
                if (scalar == null) {
                    hexBytes(value)
                } else {
                    require(!scalar.isFloat) { "magic type must be an integer" }
                    val expected = magicNumber(value)
                    require(expected.bitLength() <= scalar.byteSize * 8) { "magic value exceeds type width" }
                }
            }
            FieldKind.STRUCT, FieldKind.UNION -> require((reference == null) != (structure == null)) {
                "Provide definition or ref"
            }
            FieldKind.ARRAY -> {
                require(listOfNotNull(scalar, structure, reference).size == 1) { "Provide element, ref or type" }
                require(count != null || untilEof || until != null) { "Provide count, untilEof or untilExpr" }
            }
            FieldKind.SWITCH -> require(selector != null && (cases.isNotEmpty() || otherwise != null)) {
                "Provide selector and cases or default"
            }
            FieldKind.BYTES, FieldKind.ASCII, FieldKind.STRING, FieldKind.SKIP ->
                require(length != null) { "length or lengthExpr is required" }
            FieldKind.ASSERT -> require(selector != null) { "selector is required" }
            FieldKind.FIND -> {
                require(value != null && length != null) { "value and length are required" }
                hexBytes(value)
            }
            FieldKind.CSTRING -> Unit
        }
        val enumValues = json.optionalObject("enum")?.entrySet()?.associate { (key, label) ->
            TemplateExpression.integer(key) to label.stringValue("enum")
        }.orEmpty()
        val bits = json.list("bits").map {
            val bit = it.objectValue("bits")
            val start = bit.string("start").toInt()
            val width = bit.optionalString("width")?.toInt() ?: 1
            require(scalar != null && !scalar.isFloat && start in 0 until scalar.byteSize * 8 &&
                width in 1..(scalar.byteSize * 8 - start)) { "bits must fit the scalar type" }
            BitDefinition(bit.string("name"), start, width)
        }
        return TemplateField(
            kind = kind, name = name, type = type, value = value, length = length, count = count,
            condition = json.expression("if"), offset = json.expression("offsetExpr") ?: json.expression("offset"),
            stride = stride, selector = selector, until = until, match = match, untilEof = untilEof,
            reverse = json.optionalBoolean("reverse"),
            definition = structure, reference = reference, cases = cases, otherwise = otherwise,
            endian = json.endian(), format = format, encoding = encoding, enumValues = enumValues, bits = bits
        )
    }

    internal fun hexBytes(value: String): ByteArray {
        val digits = value.removePrefix("0x").removePrefix("0X").filterNot(Char::isWhitespace)
        require(digits.length in 2..512 && digits.length % 2 == 0 && digits.all { it.isDigit() && it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) {
            "Expected 1–256 bytes in hexadecimal"
        }
        return ByteArray(digits.length / 2) { digits.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
 
    internal fun magicNumber(value: String) = TemplateExpression.integer(
        if (value.startsWith("0x", true) || value.startsWith("-0x", true)) value else "0x$value"
    )

    private fun JsonElement.objectValue(key: String): JsonObject {
        require(isJsonObject) { "$key must be an object" }
        return asJsonObject
    }

    private fun JsonElement.stringValue(key: String): String {
        require(isJsonPrimitive && !asJsonPrimitive.isBoolean) { "$key must be a string or number" }
        return asString
    }

    private fun JsonObject.optionalObject(key: String) = get(key)?.takeUnless { it.isJsonNull }?.objectValue(key)
    private fun JsonObject.requiredObject(key: String) = requireNotNull(optionalObject(key)) { "$key is required" }
    private fun JsonObject.optionalString(key: String) = get(key)?.takeUnless { it.isJsonNull }?.stringValue(key)
    private fun JsonObject.string(key: String) = requireNotNull(optionalString(key)) { "$key is required" }
    private fun JsonObject.expression(key: String) = optionalString(key)?.let(TemplateExpression::compile)
    private fun JsonObject.list(key: String): List<JsonElement> = get(key)?.let {
        require(it.isJsonArray) { "$key must be an array" }
        it.asJsonArray.toList()
    }.orEmpty()

    private fun JsonObject.optionalBoolean(key: String): Boolean = get(key)?.let {
        require(it.isJsonPrimitive && it.asJsonPrimitive.isBoolean) { "$key must be a boolean" }
        it.asBoolean
    } ?: false

    private fun JsonObject.endian(): Endian? = optionalString("endian")?.let {
        when (it.lowercase(Locale.ROOT)) {
            "le", "little" -> Endian.LITTLE
            "be", "big" -> Endian.BIG
            else -> throw IllegalArgumentException("Unknown endian $it")
        }
    }
}
