package io.github.lqsymichaelluo.hexeditor.structure.parser

data class ParseLimits(
    val maxDepth: Int = 32,
    val maxFields: Int = 100_000,
    val maxArrayItems: Int = 10_000,
    val maxTerminatedStringBytes: Int = 1024 * 1024
) {
    init {
        require(maxDepth >= 0 && maxFields > 0 && maxArrayItems > 0 && maxTerminatedStringBytes > 0)
    }

    companion object {
        val Default = ParseLimits()
    }
}
