package io.github.lqsymichaelluo.hexeditor.structure.model

sealed interface StructureNode {
    val id: String
    val name: String
    val offset: Long
    val size: Long
    val children: List<StructureNode>
}

data class StructNode(
    override val id: String,
    override val name: String,
    override val offset: Long,
    override val size: Long,
    override val children: List<StructureNode>
) : StructureNode

data class FieldNode(
    override val id: String,
    override val name: String,
    override val offset: Long,
    override val size: Long,
    val typeLabel: String,
    val valuePreview: String? = null,
    override val children: List<StructureNode> = emptyList()
) : StructureNode

data class ArrayNode(
    override val id: String,
    override val name: String,
    override val offset: Long,
    override val size: Long,
    val declaredCount: Long?,
    val parsedCount: Int,
    val truncated: Boolean = false,
    override val children: List<StructureNode> = emptyList()
) : StructureNode
