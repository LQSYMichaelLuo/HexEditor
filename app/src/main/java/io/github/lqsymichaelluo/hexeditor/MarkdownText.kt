package io.github.lqsymichaelluo.hexeditor

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MarkdownText(md: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val blocks = remember(md, colors) { parseMarkdown(md, colors) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> CodeBlockView(block.lang, block.code, colors)
                is MdBlock.Rich -> RichTextBlock(block.text, block.codeRanges, colors)
                is MdBlock.Table -> TableView(block, colors)
                is MdBlock.Heading -> HeadingView(block.content, block.size, colors)
            }
        }
    }
}

@Composable
private fun HeadingView(content: MdInline, size: TextUnit, colors: ColorScheme) {
    Column(modifier = Modifier.fillMaxWidth()) {
        RichTextBlock(
            text = content.text,
            codeRanges = content.codeRanges,
            colors = colors,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            color = colors.onSurface,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        HorizontalDivider(
            color = colors.outlineVariant
        )
    }
}

@Composable
private fun RichTextBlock(
    text: AnnotatedString,
    codeRanges: List<IntRange>,
    colors: ColorScheme,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        textAlign = textAlign,
        onTextLayout = { layoutResult = it },
        modifier = modifier.drawBehind {
            val lr = layoutResult ?: return@drawBehind
            codeRanges.forEach { range ->
                drawInlineCodeBackground(lr, range, colors.surfaceVariant)
            }
        }
    )
}

private fun DrawScope.drawInlineCodeBackground(
    lr: TextLayoutResult,
    range: IntRange,
    color: Color
) {
    if (range.isEmpty()) return
    val padH = 1.dp.toPx()
    val padV = 0.dp.toPx()
    val corner = 5.dp.toPx()
    for (lineIdx in 0 until lr.lineCount) {
        val lineStart = lr.getLineStart(lineIdx)
        val lineEnd = lr.getLineEnd(lineIdx, visibleEnd = false) - 1
        val s = maxOf(range.first, lineStart)
        val e = minOf(range.last, lineEnd)
        if (s > e) continue
        val startBox = lr.getBoundingBox(s)
        val endBox = lr.getBoundingBox(e)
        val left = minOf(startBox.left, endBox.left)
        val right = maxOf(startBox.right, endBox.right)
        val top = minOf(startBox.top, endBox.top)
        val bottom = maxOf(startBox.bottom, endBox.bottom)
        drawRoundRect(
            color = color,
            topLeft = Offset(left - padH, top - padV),
            size = Size(right - left + padH * 2, bottom - top + padV * 2),
            cornerRadius = CornerRadius(corner)
        )
    }
}

@Composable
private fun CodeBlockView(lang: String, code: String, colors: ColorScheme) {
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500L.milliseconds)
            copied = false
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (lang.isNotEmpty()) {
                Text(
                    text = lang,
                    fontSize = 11.sp,
                    color = colors.outline,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(ClipData.newPlainText("code", code))
                        )
                        copied = true
                    }
                },
                modifier = Modifier.height(24.dp)
            ) {
                Icon(
                    if (copied) painterResource(R.drawable.ic_check) else painterResource(R.drawable.ic_copy_md),
                    contentDescription = null,
                    tint = if (copied) colors.primary else colors.outline,
                    modifier = Modifier.height(16.dp)
                )
            }

        }
        if (lang.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
        }
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TableView(block: MdBlock.Table, colors: ColorScheme) {
    val borderColor = colors.outlineVariant
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .border(1.dp, borderColor, shape)
    ) {
        TableRowView(block.headers, block.aligns, colors, isHeader = true)
        block.rows.forEach { row ->
            HorizontalDivider(color = borderColor)
            TableRowView(row, block.aligns, colors, isHeader = false)
        }
    }
}

@Composable
private fun TableRowView(
    cells: List<MdInline>,
    aligns: List<TableAlign>,
    colors: ColorScheme,
    isHeader: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = if (isHeader) 0.dp else 4.dp)
            .background(if (isHeader) colors.surfaceVariant else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { idx, cell ->
            if (idx > 0) VerticalDivider(color = colors.outlineVariant)
            TableCellView(
                cell = cell,
                align = aligns.getOrElse(idx) { TableAlign.Left },
                isHeader = isHeader,
                colors = colors,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TableCellView(
    cell: MdInline,
    align: TableAlign,
    isHeader: Boolean,
    colors: ColorScheme,
    modifier: Modifier = Modifier
) {
    RichTextBlock(
        text = cell.text,
        codeRanges = cell.codeRanges,
        colors = colors,
        modifier = modifier,
        fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = when (align) {
            TableAlign.Left -> TextAlign.Start
            TableAlign.Center -> TextAlign.Center
            TableAlign.Right -> TextAlign.End
        }
    )
}

internal sealed interface MdBlock {
    data class Rich(val text: AnnotatedString, val codeRanges: List<IntRange>) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Table(
        val headers: List<MdInline>,
        val aligns: List<TableAlign>,
        val rows: List<List<MdInline>>
    ) : MdBlock

    data class Heading(val content: MdInline, val size: TextUnit) : MdBlock
}

internal data class MdInline(val text: AnnotatedString, val codeRanges: List<IntRange>)
internal enum class TableAlign { Left, Center, Right }

internal fun parseMarkdown(md: String, colors: ColorScheme): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    var builder = AnnotatedString.Builder()
    var codeRanges = mutableListOf<IntRange>()
    val lines = md.lines()
    var i = 0
    var inFence = false
    var fenceLang = ""
    val fenceBuffer = StringBuilder()

    fun flushText() {
        if (builder.length > 0) {
            result.add(MdBlock.Rich(builder.toAnnotatedString(), codeRanges))
            builder = AnnotatedString.Builder()
            codeRanges = mutableListOf()
        }
    }

    while (i < lines.size) {
        val line = lines[i]

        if (line.trimStart().startsWith("```")) {
            if (inFence) {
                flushText()
                result.add(MdBlock.Code(fenceLang, fenceBuffer.toString().trimEnd('\n')))
                fenceBuffer.setLength(0)
                fenceLang = ""
                inFence = false
            } else {
                flushText()
                inFence = true
                fenceLang = line.trimStart().removePrefix("```").trim()
            }
            i++
            continue
        }

        if (inFence) {
            fenceBuffer.append(line).append('\n')
            i++
            continue
        }

        if (isTableStart(lines, i)) {
            flushText()
            val headerTexts = splitTableRow(lines[i])
            val aligns = splitTableRow(lines[i + 1]).map { parseAlign(it) }
            val colCount = headerTexts.size
            val headers = headerTexts.map { parseInline(it, colors) }
            val rows = mutableListOf<List<MdInline>>()
            var j = i + 2
            while (j < lines.size && lines[j].isNotBlank() && lines[j].contains('|')) {
                val cells = splitTableRow(lines[j])
                rows.add(List(colCount) { idx -> parseInline(cells.getOrElse(idx) { "" }, colors) })
                j++
            }
            result.add(MdBlock.Table(headers, aligns, rows))
            i = j
            continue
        }

        val headingLevel = headingLevelOf(line)
        if (headingLevel > 0) {
            flushText()
            val text = line.substringAfter(' ').trim()
            result.add(MdBlock.Heading(parseInline(text, colors), headingSize(headingLevel)))
            i++
            while (i < lines.size && lines[i].isBlank()) i++
            continue
        }


        when {
            line.isBlank() -> builder.append("\n")

            line.trim() in setOf("---", "***", "___") -> {
                with(builder) {
                    withStyle(SpanStyle(color = colors.outline)) { append("─".repeat(24)) }
                    append("\n")
                }
            }

            else -> {
                val task = TASK_LIST.find(line)
                val ordered = ORDERED_LIST.find(line)
                val bullet = BULLET_LIST.find(line)
                with(builder) {
                    when {
                        task != null -> {
                            append(task.groupValues[1])
                            append(if (task.groupValues[2].equals("x", true)) "☑ " else "☐ ")
                            appendInline(task.groupValues[3], colors, codeRanges)
                            append("\n")
                        }

                        ordered != null -> {
                            append(ordered.groupValues[1])
                            append("${ordered.groupValues[2]}. ")
                            appendInline(ordered.groupValues[3], colors, codeRanges)
                            append("\n")
                        }

                        bullet != null -> {
                            append(bullet.groupValues[1])
                            append("• ")
                            appendInline(bullet.groupValues[2], colors, codeRanges)
                            append("\n")
                        }

                        line.startsWith("> ") || line == ">" -> {
                            val content = if (line == ">") "" else line.removePrefix("> ")
                            withStyle(
                                SpanStyle(
                                    color = colors.outline,
                                    fontStyle = FontStyle.Italic
                                )
                            ) {
                                append("│ ")
                                appendInline(content, colors, codeRanges)
                                append("\n")
                            }
                        }

                        else -> {
                            appendInline(line, colors, codeRanges)
                            append("\n")
                        }
                    }
                }
            }
        }
        i++
    }

    if (inFence && fenceBuffer.isNotEmpty()) {
        flushText()
        result.add(MdBlock.Code(fenceLang, fenceBuffer.toString().trimEnd('\n')))
    } else {
        flushText()
    }
    return result
}

private fun headingLevelOf(line: String): Int = when {
    line.startsWith("###### ") -> 6
    line.startsWith("##### ") -> 5
    line.startsWith("#### ") -> 4
    line.startsWith("### ") -> 3
    line.startsWith("## ") -> 2
    line.startsWith("# ") -> 1
    else -> 0
}

private fun headingSize(level: Int): TextUnit = when (level) {
    1 -> 24.sp
    2 -> 20.sp
    3 -> 18.sp
    4 -> 16.sp
    5 -> 14.sp
    else -> 13.sp
}

private fun AnnotatedString.Builder.appendInline(
    text: String,
    colors: ColorScheme,
    codeRanges: MutableList<IntRange>
) {
    var last = 0
    INLINE_TOKEN.findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        val token = m.value
        val htmlCode = m.groups[1]?.value
        when {
            htmlCode != null || token.startsWith("`") -> {
                val code = htmlCode ?: token.removeSurrounding("`")
                if (code.isNotEmpty()) {
                    val start = length
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariant,
                        )
                    ) { append(code) }
                    codeRanges.add(start until length)
                }
            }

            token.startsWith("**") && token.endsWith("**") ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.removeSurrounding("**"))
                }

            token.startsWith("__") && token.endsWith("__") ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.removeSurrounding("__"))
                }

            token.startsWith("~~") && token.endsWith("~~") ->
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(token.removeSurrounding("~~"))
                }

            token.startsWith("[") && token.contains("](") -> {
                val close = token.indexOf(']')
                val label = token.substring(1, close)
                val url = token.substring(close + 2, token.length - 1)
                withLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = colors.primary,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                ) { append(label) }
            }

            token.startsWith("*") && token.endsWith("*") ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.removeSurrounding("*"))
                }

            token.startsWith("_") && token.endsWith("_") ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.removeSurrounding("_"))
                }
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

private fun parseInline(text: String, colors: ColorScheme): MdInline {
    val ranges = mutableListOf<IntRange>()
    val annotated = buildAnnotatedString { appendInline(text, colors, ranges) }
    return MdInline(annotated, ranges)
}

private fun isTableStart(lines: List<String>, idx: Int): Boolean {
    if (idx + 1 >= lines.size) return false
    val head = lines[idx]
    if (!head.contains('|')) return false
    val cells = splitTableRow(lines[idx + 1])
    return cells.isNotEmpty() && cells.all { TABLE_SEP.matches(it) }
}

private fun splitTableRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|")) s = s.dropLast(1)
    val cells = mutableListOf<String>()
    var start = 0
    TABLE_TOKEN.findAll(s).forEach { token ->
        if (token.value == "|") {
            cells.add(s.substring(start, token.range.first).trim())
            start = token.range.last + 1
        }
    }
    cells.add(s.substring(start).trim())
    return cells
}

private fun parseAlign(s: String): TableAlign {
    val t = s.trim()
    return when {
        t.startsWith(":") && t.endsWith(":") -> TableAlign.Center
        t.endsWith(":") -> TableAlign.Right
        else -> TableAlign.Left
    }
}

private val TABLE_SEP = Regex(""":?-+:?""")

private const val INLINE_CODE = """(?i:<code>(.*?)</code>)|`[^`]+`"""
private val TABLE_TOKEN = Regex("""$INLINE_CODE|\|""")
private val INLINE_TOKEN = Regex(
    """$INLINE_CODE|\*\*[^*]+\*\*|__[^_]+__|~~[^~]+~~|\[[^]]+]\([^)]+\)|\*[^*]+\*|_[^_]+_"""
)
private val TASK_LIST = Regex("""^(\s*)[-*+]\s+\[([ xX])]\s+(.*)$""")
private val ORDERED_LIST = Regex("""^(\s*)(\d+)\.\s+(.*)$""")
private val BULLET_LIST = Regex("""^(\s*)[-*+]\s+(.*)$""")
