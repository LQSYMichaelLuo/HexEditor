package io.github.lqsymichaelluo.hexeditor.structure.model

data class FieldRange(
    val nodeId: String,
    val offset: Long,
    val size: Long,
    val colorKey: Int
)