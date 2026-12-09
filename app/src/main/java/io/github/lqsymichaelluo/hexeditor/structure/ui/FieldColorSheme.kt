package io.github.lqsymichaelluo.hexeditor.structure.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldColorKey

@Composable
fun fieldColor(colorKey: Int, alpha: Float = 1f): Color {
    val base = when (colorKey) {
        FieldColorKey.INTEGER -> MaterialTheme.colorScheme.primary
        FieldColorKey.FLOAT -> MaterialTheme.colorScheme.tertiary
        FieldColorKey.BYTES -> MaterialTheme.colorScheme.secondary
        FieldColorKey.STRUCT -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    return base.copy(alpha = alpha)
}