package io.github.lqsymichaelluo.hexeditor.structure.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lqsymichaelluo.hexeditor.structure.model.*
import io.github.lqsymichaelluo.hexeditor.R

@Composable
fun StructureNodeRow(
    visibleNode: VisibleNode,
    isSelected: Boolean,
    colorKey: Int,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val node = visibleNode.node
    val rowColor = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowColor)
            .clickable {
                onClick()
                if (visibleNode.hasChildren) onToggle()
            }
            .padding(start = (visibleNode.depth * 16).dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            if (visibleNode.hasChildren) {
                Icon(
                    painter = if (visibleNode.isExpanded)
                        painterResource(R.drawable.ic_arrow_down)
                    else
                        painterResource(R.drawable.ic_arrow_right),
                    contentDescription = stringResource(if (visibleNode.isExpanded) R.string.structure_collapse else R.string.structure_expand),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .size(10.dp)
                .background(fieldColor(colorKey), shape = MaterialTheme.shapes.extraSmall)
        )

        Text(
            text = node.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (visibleNode.hasChildren) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(end = 6.dp)
                .widthIn(max = 256.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            val type = when (node) {
                is FieldNode -> node.typeLabel
                is ArrayNode -> if (node.truncated && node.declaredCount != null) {
                    "array[${node.parsedCount}/${node.declaredCount}]"
                } else "array[${node.parsedCount}]"
                is StructNode -> "struct"
            }
            Text(
                text = type,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (node is FieldNode && !node.valuePreview.isNullOrEmpty()) {
                Text(
                    text = node.valuePreview,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}