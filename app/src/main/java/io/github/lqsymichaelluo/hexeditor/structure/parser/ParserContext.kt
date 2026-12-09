package io.github.lqsymichaelluo.hexeditor.structure.parser

import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisWarning
import io.github.lqsymichaelluo.hexeditor.structure.model.Endian
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldRange
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateExpression
import java.math.BigInteger

internal class ParseFailure(val issue: AnalysisIssue, val detail: String? = null) : Exception(detail)

internal class ParseScope(
    private val parent: ParseScope? = null,
    var endian: Endian = Endian.LITTLE,
    val start: Long = 0,
    val index: Long = 0
) {
    private val values = mutableMapOf<String, BigInteger>()
    private val members = mutableMapOf<String, ParseScope>()

    fun define(name: String, value: BigInteger) { values[name] = value }
    fun define(name: String, scope: ParseScope) { members[name] = scope }

    fun child(start: Long, endian: Endian = this.endian, index: Long = this.index) =
        ParseScope(this, endian, start, index)

    fun find(name: String): BigInteger? = local(name) ?: parent?.find(name)

    private fun local(name: String): BigInteger? =
        values[name] ?: members[name.substringBefore('.')]?.let {
            val member = name.substringAfter('.', missingDelimiterValue = "")
            if (member.isEmpty()) null else it.local(member)
        }
}

internal class ParseContext(val reader: ByteReader, val limits: ParseLimits) {
    val fileSize = reader.length
    var offset = 0L
    var bound = fileSize
    val warnings = mutableListOf<AnalysisWarning>()
    val ranges = linkedMapOf<String, FieldRange>()
    var sequentialFailures = 0
    var exhausted = false
        private set
    private var nodeCount = 0

    fun reserve(depth: Int) {
        if (depth > limits.maxDepth || nodeCount >= limits.maxFields) {
            exhausted = true
            throw ParseFailure(AnalysisIssue.LIMIT)
        }
        nodeCount++
    }

    fun report(offset: Long, field: String, failure: ParseFailure) {
        sequentialFailures++
        if (warnings.size < 100) warnings += AnalysisWarning(offset, failure.issue, field, failure.detail)
    }

    fun range(id: String, start: Long, size: Long, colorKey: Int) {
        if (size > 0) ranges[id] = FieldRange(id, start, size, colorKey)
    }

    fun check(length: Long) {
        if (length < 0 || offset < 0 || offset > bound || length > bound - offset) {
            throw ParseFailure(AnalysisIssue.BOUNDS)
        }
    }

    fun moveTo(target: Long) {
        if (target !in 0..bound) throw ParseFailure(AnalysisIssue.BOUNDS)
        offset = target
    }

    suspend fun read(at: Long, count: Int): ByteArray {
        if (count == 0) return byteArrayOf()
        if (at < 0 || at > bound || count.toLong() > bound - at) throw ParseFailure(AnalysisIssue.BOUNDS)
        return try {
            reader.read(at, count).also {
                if (it.size != count) throw ParseFailure(AnalysisIssue.READ)
            }
        } catch (_: ByteReadException) {
            throw ParseFailure(AnalysisIssue.READ)
        }
    }

    fun eval(expression: TemplateExpression, scope: ParseScope): BigInteger = try {
        expression.evaluate { name ->
            when (name) {
                "\$offset" -> BigInteger.valueOf(offset)
                "\$size" -> BigInteger.valueOf(fileSize)
                "\$end" -> BigInteger.valueOf(bound)
                "\$remaining" -> BigInteger.valueOf(bound - offset)
                "\$start" -> BigInteger.valueOf(scope.start)
                "\$index" -> BigInteger.valueOf(scope.index)
                else -> scope.find(name) ?: throw ParseFailure(AnalysisIssue.EXPRESSION, name)
            }
        }
    } catch (error: IllegalArgumentException) {
        throw ParseFailure(AnalysisIssue.EXPRESSION, error.message)
    } catch (error: ArithmeticException) {
        throw ParseFailure(AnalysisIssue.EXPRESSION, error.message)
    }

    fun length(expression: TemplateExpression, scope: ParseScope): Long {
        val value = eval(expression, scope)
        if (value.signum() < 0 || value.bitLength() > 63) throw ParseFailure(AnalysisIssue.BOUNDS)
        return value.toLong()
    }
}
