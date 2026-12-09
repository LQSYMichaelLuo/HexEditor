package io.github.lqsymichaelluo.hexeditor.structure.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisWarning
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldColorKey
import io.github.lqsymichaelluo.hexeditor.structure.model.FileStructureAnalysis
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureNode
import io.github.lqsymichaelluo.hexeditor.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileStructureSheet(
    analysis: FileStructureAnalysis,
    onNodeClick: (StructureNode) -> Unit,
    onDismissRequest: () -> Unit
) {
    val treeState = remember { StructureTreeState() }
    val visibleNodes = remember(analysis, treeState.expandedIds) {
        treeState.flatten(analysis.root)
    }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 450.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = analysis.templateName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.structure_size, analysis.coveredByteCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (analysis.warnings.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_warning),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.structure_warning_count, analysis.warnings.size),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                items(analysis.warnings) { warning ->
                    Text(
                        structureWarningText(warning),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                items(visibleNodes, key = { it.node.id }) { visibleNode ->
                    val colorKey = analysis.rangesByNode[visibleNode.node.id]?.colorKey ?: FieldColorKey.STRUCT

                    StructureNodeRow(
                        visibleNode = visibleNode,
                        isSelected = selectedNodeId == visibleNode.node.id,
                        colorKey = colorKey,
                        onToggle = {
                            treeState.toggle(visibleNode.node.id, visibleNode.isExpanded)
                        },
                        onClick = {
                            selectedNodeId = visibleNode.node.id
                            onNodeClick(visibleNode.node)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.5f))
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}