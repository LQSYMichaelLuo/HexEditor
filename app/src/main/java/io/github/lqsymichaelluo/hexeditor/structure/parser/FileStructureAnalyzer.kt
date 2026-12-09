package io.github.lqsymichaelluo.hexeditor.structure.parser

import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisWarning
import io.github.lqsymichaelluo.hexeditor.structure.model.ArrayNode
import io.github.lqsymichaelluo.hexeditor.structure.model.Endian
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldColorKey
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldNode
import io.github.lqsymichaelluo.hexeditor.structure.model.FileStructureAnalysis
import io.github.lqsymichaelluo.hexeditor.structure.model.ScalarType
import io.github.lqsymichaelluo.hexeditor.structure.model.StructNode
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureAnalysisException
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureNode
import io.github.lqsymichaelluo.hexeditor.structure.template.BinaryTemplate
import io.github.lqsymichaelluo.hexeditor.structure.template.FieldKind
import io.github.lqsymichaelluo.hexeditor.structure.template.StructDefinition
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateField
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.math.BigInteger
import java.nio.charset.Charset

class FileStructureAnalyzer(private val limits: ParseLimits = ParseLimits.Default) {
    suspend fun matchPriority(reader: ByteReader, template: BinaryTemplate, fileName: String): Int {
        val extensionMatches = fileName.substringAfterLast('.', "").lowercase() in template.extensions
        if (template.signatures.isNotEmpty()) {
            return try {
                if (!matchesSignature(reader, template)) 0 else if (extensionMatches) 3 else 2
            } catch (_: ParseFailure) {
                0
            }
        }
        return if (extensionMatches) 1 else 0
    }

    suspend fun analyze(reader: ByteReader, template: BinaryTemplate): FileStructureAnalysis {
        val context = ParseContext(reader, limits)
        try {
            if (template.signatures.isNotEmpty() && !matchesSignature(reader, template)) {
                throw ParseFailure(AnalysisIssue.SIGNATURE)
            }
            return Execution(context, template).run()
        } catch (failure: ParseFailure) {
            throw StructureAnalysisException(
                AnalysisWarning(context.offset, failure.issue, template.root.name, failure.detail)
            )
        }
    }

    private suspend fun matchesSignature(reader: ByteReader, template: BinaryTemplate): Boolean {
        for (signature in template.signatures) {
            currentCoroutineContext().ensureActive()
            val size = signature.bytes.size
            if (signature.offset > reader.length || size.toLong() > reader.length - signature.offset) continue
            val actual = try {
                reader.read(signature.offset, size)
            } catch (_: ByteReadException) {
                throw ParseFailure(AnalysisIssue.READ)
            }
            if (actual.size == size && actual.indices.all { actual[it] == signature.bytes[it] }) return true
        }
        return false
    }

    private class Execution(private val ctx: ParseContext, private val template: BinaryTemplate) {
        suspend fun run(): FileStructureAnalysis {
            ctx.reserve(0)
            val scope = ParseScope(endian = template.endian)
            val root = structure(template.root, "root", template.root.name, scope, 0)
            return FileStructureAnalysis(template.name, root, ctx.ranges.values.toList(), ctx.warnings.toList())
        }

        private suspend fun structure(
            definition: StructDefinition,
            path: String,
            name: String,
            scope: ParseScope,
            depth: Int,
            union: Boolean = false
        ): StructNode {
            scope.endian = definition.endianExpr?.let {
                if (ctx.eval(it, scope).signum() == 0) Endian.BIG else Endian.LITTLE
            } ?: definition.endian ?: scope.endian
            val start = ctx.offset
            var end = start
            val children = mutableListOf<StructureNode>()
            for ((index, field) in definition.fields.withIndex()) {
                currentCoroutineContext().ensureActive()
                if (ctx.exhausted) break
                if (union) ctx.offset = start
                val before = ctx.sequentialFailures
                try {
                    if (field.condition?.let { ctx.eval(it, scope).signum() == 0 } == true) continue
                    val child = atFieldOffset(field, scope, depth + 1, "$path.$index")
                    if (child != null) children += child
                } catch (failure: ParseFailure) {
                    ctx.report(ctx.offset, field.name, failure)
                }
                end = maxOf(end, ctx.offset)
                if (!union && ctx.sequentialFailures != before) break
            }
            ctx.offset = end
            return structNode(path, name, start, children)
        }

        private suspend fun atFieldOffset(
            field: TemplateField, scope: ParseScope, depth: Int, id: String
        ): StructureNode? {
            val original = ctx.offset
            val originalBound = ctx.bound
            val originalFailures = ctx.sequentialFailures
            var offset: Long? = null
            try {
                offset = field.offset?.let { ctx.length(it, scope) }
                if (offset != null) {
                    ctx.bound = ctx.fileSize
                    ctx.moveTo(offset)
                }
                return parseField(field, scope, depth, id)
            } catch (failure: ParseFailure) {
                if (field.offset == null) throw failure
                ctx.report(offset ?: original, field.name, failure)
                return null
            } finally {
                if (field.offset != null) {
                    ctx.offset = original
                    ctx.sequentialFailures = originalFailures
                }
                ctx.bound = originalBound
            }
        }

        private suspend fun parseField(
            field: TemplateField, scope: ParseScope, depth: Int, id: String
        ): StructureNode? {
            ctx.reserve(depth)
            return when (field.kind) {
                FieldKind.SCALAR -> scalar(field, scope, id, field.name, depth)
                FieldKind.VARINT -> varint(field, scope, id)
                FieldKind.MAGIC -> magic(field, scope, id)
                FieldKind.BYTES, FieldKind.ASCII, FieldKind.STRING, FieldKind.CSTRING, FieldKind.SKIP ->
                    data(field, scope, id)
                FieldKind.ASSERT -> {
                    if (ctx.eval(requireNotNull(field.selector), scope).signum() == 0) {
                        throw ParseFailure(AnalysisIssue.ASSERTION, field.value)
                    }
                    null
                }
                FieldKind.FIND -> find(field, scope, id)
                FieldKind.STRUCT, FieldKind.UNION, FieldKind.ARRAY, FieldKind.SWITCH ->
                    container(field, scope, depth, id)
            }
        }

        private suspend fun varint(field: TemplateField, scope: ParseScope, id: String): FieldNode {
            val start = ctx.offset
            val signed = field.type == "sleb128"
            var value = BigInteger.ZERO
            for (index in 0 until 10) {
                val byte = ctx.read(start + index, 1)[0].toInt() and 0xFF
                val shift = index * 7
                value = value.or(BigInteger.valueOf((byte and 0x7F).toLong()).shiftLeft(shift))
                if (byte and 0x80 != 0) continue
                if (signed && byte and 0x40 != 0) value -= BigInteger.ONE.shiftLeft(shift + 7)
                if (value.bitLength() > if (signed) 63 else 64) throw ParseFailure(AnalysisIssue.VARINT)
                val length = (index + 1).toLong()
                ctx.offset += length
                scope.define(field.name, value)
                return fieldNode(id, field.name, start, length, requireNotNull(field.type),
                    field.enumValues[value] ?: value.toString(), FieldColorKey.INTEGER)
            }
            throw ParseFailure(AnalysisIssue.VARINT)
        }

        private suspend fun find(field: TemplateField, scope: ParseScope, id: String): FieldNode? {
            val anchor = ctx.offset
            val requested = ctx.length(requireNotNull(field.length), scope)
            if (requested > 1024 * 1024) throw ParseFailure(AnalysisIssue.LIMIT)
            val length = minOf(requested, if (field.reverse) anchor else ctx.bound - anchor).toInt()
            val start = if (field.reverse) anchor - length else anchor
            val bytes = ctx.read(start, length)
            val signature = TemplateParser.hexBytes(requireNotNull(field.value))
            val lastStart = length - signature.size
            val indexes = if (field.reverse) lastStart downTo 0 else 0..lastStart
            for (index in indexes) {
                if (index and 4095 == 0) currentCoroutineContext().ensureActive()
                if (signature.indices.all { bytes[index + it] == signature[it] }) {
                    val found = start + index
                    scope.define(field.name, BigInteger.valueOf(found))
                    return fieldNode(id, field.name, found, signature.size.toLong(), "magic",
                        "0x" + found.toString(16).uppercase(), FieldColorKey.BYTES)
                }
            }
            scope.define(field.name, BigInteger.valueOf(-1L))
            return null
        }

        private suspend fun container(
            field: TemplateField, scope: ParseScope, depth: Int, id: String
        ): StructureNode {
            val childScope = scope.child(ctx.offset, field.endian ?: scope.endian)
            val start = ctx.offset
            val length = field.length?.let { ctx.length(it, scope) }
            val enclosingBound = ctx.bound
            val originalFailures = ctx.sequentialFailures
            if (length != null) {
                ctx.check(length)
                ctx.bound = start + length
            }
            val node = try {
                when (field.kind) {
                    FieldKind.ARRAY -> array(field, childScope, depth, id)
                    FieldKind.SWITCH -> {
                        val key = ctx.eval(requireNotNull(field.selector), scope)
                        val branch = field.cases[key] ?: field.otherwise
                        if (branch == null) structNode(id, field.name, start, emptyList())
                        else structure(branch, id, field.name, childScope, depth)
                    }
                    else -> structure(definition(field), id, field.name, childScope, depth, field.kind == FieldKind.UNION)
                }
            } finally {
                ctx.bound = enclosingBound
            }
            scope.define(field.name, childScope)
            if (length == null) return node
            ctx.offset = start + length
            ctx.sequentialFailures = originalFailures
            ctx.range(id, start, length, FieldColorKey.STRUCT)
            return when (node) {
                is ArrayNode -> node.copy(size = length)
                is StructNode -> node.copy(size = length)
                is FieldNode -> error("Expected a container")
            }
        }

        private fun definition(field: TemplateField): StructDefinition =
            field.definition ?: template.definitions.getValue(requireNotNull(field.reference))

        private suspend fun array(
            field: TemplateField, scope: ParseScope, depth: Int, id: String
        ): ArrayNode {
            val start = ctx.offset
            val declared = field.count?.let { ctx.length(it, scope) }
            val children = mutableListOf<StructureNode>()
            var incomplete = false
            var sum = BigInteger.ZERO
            var firstMatch: ParseScope? = null
            while (!ctx.exhausted && (declared == null || children.size.toLong() < declared)) {
                currentCoroutineContext().ensureActive()
                if (declared == null && ctx.offset == ctx.bound && (field.untilEof || field.until == null)) break
                val index = children.size
                val itemStart = ctx.offset
                val before = ctx.sequentialFailures
                try {
                    if (index >= ctx.limits.maxArrayItems) throw ParseFailure(AnalysisIssue.LIMIT)
                    ctx.reserve(depth + 1)
                    val itemScope = scope.child(itemStart, index = index.toLong())
                    val itemId = "$id[$index]"
                    val name = "[${index}]"
                    val bound = ctx.bound
                    val stride = field.stride?.let { ctx.length(it, itemScope) }
                    if (stride != null) {
                        ctx.check(stride)
                        ctx.bound = itemStart + stride
                    }
                    try {
                        val child = if (field.type != null) {
                            scalar(field, itemScope, itemId, name, depth + 1).also {
                                itemScope.find(name)?.let { value ->
                                    itemScope.define("value", value)
                                    sum += value
                                }
                            }
                        } else {
                            structure(definition(field), itemId, name, itemScope, depth + 1)
                        }
                        if (child.size > 0 || child.children.isNotEmpty() || ctx.sequentialFailures == before) {
                            children += child
                        }
                        if (stride != null) ctx.offset = itemStart + stride
                    } finally {
                        ctx.bound = bound
                    }
                    if (ctx.sequentialFailures != before) {
                        incomplete = true
                        break
                    }
                    if (firstMatch == null && field.match?.let { ctx.eval(it, itemScope).signum() != 0 } == true) {
                        firstMatch = itemScope
                    }
                    if (field.until?.let { ctx.eval(it, itemScope).signum() != 0 } == true) break
                    if (ctx.offset == itemStart && declared == null) throw ParseFailure(AnalysisIssue.NO_PROGRESS)
                } catch (failure: ParseFailure) {
                    ctx.report(itemStart, field.name, failure)
                    incomplete = true
                    break
                }
            }
            val size = ctx.offset - start
            scope.define("count", BigInteger.valueOf(children.size.toLong()))
            scope.define("size", BigInteger.valueOf(size))
            firstMatch?.let { scope.define("match", it) }
            if (field.type != null) scope.define("sum", sum)
            ctx.range(id, start, size, FieldColorKey.STRUCT)
            return ArrayNode(id, field.name, start, size, declared, children.size, incomplete, children)
        }

        private suspend fun scalar(
            field: TemplateField, scope: ParseScope, id: String, name: String, depth: Int
        ): FieldNode {
            val start = ctx.offset
            val type = requireNotNull(ScalarType.fromString(requireNotNull(field.type), field.endian ?: scope.endian))
            val bytes = consume(type.byteSize.toLong(), type.byteSize)
            val number = ScalarDecoder.decode(type, bytes)
            val preview = ScalarDecoder.preview(type, bytes, number, field.format)
            val label = field.enumValues[number]?.let { "$it ($preview)" } ?: preview
            val size = type.byteSize.toLong()
            val bitNodes = mutableListOf<StructureNode>()
            if (number != null) {
                scope.define(name, number)
                if (field.bits.isNotEmpty()) {
                    val bitScope = scope.child(start)
                    scope.define(name, bitScope)
                    for ((index, bit) in field.bits.withIndex()) {
                        try {
                            ctx.reserve(depth + 1)
                        } catch (failure: ParseFailure) {
                            ctx.report(start, bit.name, failure)
                            break
                        }
                        val value = number.shiftRight(bit.start).and(BigInteger.ONE.shiftLeft(bit.width) - BigInteger.ONE)
                        bitScope.define(bit.name, value)
                        val first = bit.start / 8
                        val last = (bit.start + bit.width - 1) / 8
                        val bitStart = start + if (type.endian == Endian.LITTLE) first else type.byteSize - last - 1
                        bitNodes += fieldNode("$id.bit$index", bit.name, bitStart, (last - first + 1).toLong(),
                            "bits[${bit.width}]", value.toString(), FieldColorKey.INTEGER)
                    }
                }
            }
            return fieldNode(id, name, start, size, type.displayName, label,
                if (type.isFloat) FieldColorKey.FLOAT else FieldColorKey.INTEGER, bitNodes)
        }

        private suspend fun magic(field: TemplateField, scope: ParseScope, id: String): FieldNode {
            val start = ctx.offset
            val value = requireNotNull(field.value)
            val type = field.type?.let { ScalarType.fromString(it, field.endian ?: scope.endian) }
            val expected = if (type == null) TemplateParser.hexBytes(value) else null
            val width = type?.byteSize ?: requireNotNull(expected).size
            val bytes = ctx.read(start, width)
            if (type == null) {
                if (!bytes.contentEquals(requireNotNull(expected))) throw ParseFailure(AnalysisIssue.SIGNATURE)
            } else {
                val mask = BigInteger.ONE.shiftLeft(width * 8) - BigInteger.ONE
                val number = requireNotNull(ScalarDecoder.decode(type, bytes))
                if (number.and(mask) != TemplateParser.magicNumber(value).and(mask)) {
                    throw ParseFailure(AnalysisIssue.SIGNATURE)
                }
                scope.define(field.name, number)
            }
            ctx.offset += width
            return fieldNode(id, field.name, start, width.toLong(), type?.displayName ?: "magic", value, FieldColorKey.BYTES)
        }

        private suspend fun data(field: TemplateField, scope: ParseScope, id: String): FieldNode {
            val start = ctx.offset
            val requestedLength = field.length?.let { ctx.length(it, scope) }
            val length = if (field.kind == FieldKind.CSTRING) terminatedLength(requestedLength) else requireNotNull(requestedLength)
            val bytes = consume(length, when (field.kind) {
                FieldKind.SKIP -> 0
                FieldKind.BYTES -> 16
                else -> 64
            })
            val preview = when (field.kind) {
                FieldKind.SKIP -> null
                FieldKind.BYTES -> bytes.joinToString(" ") { "%02X".format(it) } + ellipsis(length > bytes.size)
                else -> {
                    val charset = if (field.kind == FieldKind.ASCII) Charsets.US_ASCII else Charset.forName(field.encoding)
                    val shown = if (field.kind == FieldKind.CSTRING && length <= bytes.size) bytes.copyOf(bytes.size - 1) else bytes
                    String(shown, charset).map { if (it.isISOControl()) '·' else it }.joinToString("") + ellipsis(length > bytes.size)
                }
            }
            val label = field.kind.name.lowercase()
            return fieldNode(id, field.name, start, length, "$label[$length]", preview, FieldColorKey.BYTES)
        }

        private suspend fun consume(length: Long, previewLimit: Int): ByteArray {
            ctx.check(length)
            val bytes = ctx.read(ctx.offset, minOf(length, previewLimit.toLong()).toInt())
            ctx.offset += length
            return bytes
        }

        private suspend fun terminatedLength(requestedLength: Long?): Long {
            val available = ctx.bound - ctx.offset
            val max = minOf(available, requestedLength ?: available, ctx.limits.maxTerminatedStringBytes.toLong())
            var inspected = 0L
            while (inspected < max) {
                currentCoroutineContext().ensureActive()
                val bytes = ctx.read(ctx.offset + inspected, minOf(max - inspected, 4096L).toInt())
                val end = bytes.indexOf(0)
                if (end >= 0) return inspected + end + 1
                inspected += bytes.size
            }
            throw ParseFailure(AnalysisIssue.TERMINATOR)
        }

        private fun structNode(id: String, name: String, start: Long, children: List<StructureNode>): StructNode {
            val size = ctx.offset - start
            ctx.range(id, start, size, FieldColorKey.STRUCT)
            return StructNode(id, name, start, size, children)
        }

        private fun fieldNode(
            id: String, name: String, start: Long, size: Long, type: String, preview: String?,
            color: Int, children: List<StructureNode> = emptyList()
        ): FieldNode {
            ctx.range(id, start, size, color)
            return FieldNode(id, name, start, size, type, preview, children)
        }

        private fun ellipsis(more: Boolean) = if (more) " …" else ""
    }
}
