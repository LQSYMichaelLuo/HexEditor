package io.github.lqsymichaelluo.hexeditor.structure.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureNode

class StructureTreeState {
    var expandedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    fun isExpanded(node: StructureNode, depth: Int): Boolean {
        return expandedIds.contains(node.id) || (depth <= 1 && !expandedIds.contains("closed_${node.id}"))
    }

    fun toggle(nodeId: String, currentExpanded: Boolean) {
        expandedIds = if (currentExpanded) {
            expandedIds - nodeId + "closed_$nodeId"
        } else {
            expandedIds + nodeId - "closed_$nodeId"
        }
    }

    fun flatten(root: StructureNode): List<VisibleNode> {
        val list = mutableListOf<VisibleNode>()

        fun dfs(node: StructureNode, depth: Int) {
            val expanded = isExpanded(node, depth)
            list.add(VisibleNode(node, depth, expanded))
            if (expanded) {
                node.children.forEach { dfs(it, depth + 1) }
            }
        }

        dfs(root, 0)
        return list
    }
}

data class VisibleNode(
    val node: StructureNode,
    val depth: Int,
    val isExpanded: Boolean
) {
    val hasChildren: Boolean get() = node.children.isNotEmpty()
}