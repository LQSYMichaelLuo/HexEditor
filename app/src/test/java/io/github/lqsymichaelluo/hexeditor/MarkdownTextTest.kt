package io.github.lqsymichaelluo.hexeditor

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTextTest {
    private val colors = lightColorScheme()

    @Test
    fun htmlCodeAndBackticksShareInlineStyling() {
        val block = parseMarkdown("Use <code>a*b</code> and `c`. <CODE></CODE>", colors)
            .single() as MdBlock.Rich

        assertEquals("Use a*b and c. \n", block.text.text)
        assertEquals(listOf(4..6, 12..12), block.codeRanges)
        assertEquals(listOf(FontFamily.Monospace, FontFamily.Monospace), block.text.spanStyles.map {
            it.item.fontFamily
        })
    }

    @Test
    fun htmlCodeWorksInHeadingsAndTableCells() {
        val markdown = """
            # <code>Header</code>
            | Name | Value |
            | --- | --- |
            | Mask | <code>a|b</code> |
        """.trimIndent()
        val blocks = parseMarkdown(markdown, colors)
        val heading = (blocks[0] as MdBlock.Heading).content
        val row = (blocks[1] as MdBlock.Table).rows.single()

        assertEquals("Header", heading.text.text)
        assertEquals(listOf(0..5), heading.codeRanges)
        assertEquals(listOf("Mask", "a|b"), row.map { it.text.text })
        assertEquals(listOf(0..2), row[1].codeRanges)
    }

    @Test
    fun fencedCodeAndUnclosedTagsStayLiteral() {
        val markdown = """
            ```html
            <code>example</code>
            ```
            Unclosed <code>example
        """.trimIndent()
        val blocks = parseMarkdown(markdown, colors)
        val literal = blocks[1] as MdBlock.Rich

        assertEquals(MdBlock.Code("html", "<code>example</code>"), blocks[0])
        assertEquals("Unclosed <code>example\n", literal.text.text)
        assertEquals(emptyList<IntRange>(), literal.codeRanges)
    }
}
