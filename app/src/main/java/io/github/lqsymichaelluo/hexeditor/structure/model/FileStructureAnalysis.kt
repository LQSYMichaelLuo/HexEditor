package io.github.lqsymichaelluo.hexeditor.structure.model

enum class AnalysisIssue { SIGNATURE, ASSERTION, BOUNDS, READ, EXPRESSION, LIMIT, NO_PROGRESS, TERMINATOR, VARINT }

data class AnalysisWarning(
    val offset: Long,
    val issue: AnalysisIssue,
    val field: String,
    val detail: String? = null
)

class StructureAnalysisException(val warning: AnalysisWarning) : Exception(warning.field)

data class FileStructureAnalysis(
    val templateName: String,
    val root: StructureNode,
    val ranges: List<FieldRange> = emptyList(),
    val warnings: List<AnalysisWarning> = emptyList()
) {
    val rangesByNode: Map<String, FieldRange> by lazy { ranges.associateBy(FieldRange::nodeId) }
    private val rootHighlights: List<FieldRange> by lazy { mergeRanges(root) }
    val coveredByteCount: Long get() = rootHighlights.sumOf(FieldRange::size)

    fun highlightRanges(node: StructureNode): List<FieldRange> =
        if (node === root) rootHighlights else mergeRanges(node)

    private fun mergeRanges(node: StructureNode): List<FieldRange> {
        val color = rangesByNode[node.id]?.colorKey ?: FieldColorKey.STRUCT
        val selectedRanges = mutableListOf<FieldRange>()
        fun collect(current: StructureNode) {
            rangesByNode[current.id]?.let(selectedRanges::add)
            current.children.forEach(::collect)
        }
        collect(node)
        val merged = mutableListOf<FieldRange>()
        for (range in selectedRanges.sortedBy(FieldRange::offset)) {
            val previous = merged.lastOrNull()
            if (previous != null && range.offset <= previous.offset + previous.size) {
                val size = maxOf(previous.size, range.offset + range.size - previous.offset)
                merged[merged.lastIndex] = previous.copy(size = size)
            } else {
                merged += range.copy(nodeId = node.id, colorKey = color)
            }
        }
        return merged
    }
}
