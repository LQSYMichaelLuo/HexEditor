package io.github.lqsymichaelluo.hexeditor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldRange
import io.github.lqsymichaelluo.hexeditor.structure.model.FileStructureAnalysis
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureNode
import io.github.lqsymichaelluo.hexeditor.structure.parser.DocumentByteReader
import io.github.lqsymichaelluo.hexeditor.structure.parser.FileStructureAnalyzer
import io.github.lqsymichaelluo.hexeditor.structure.template.BinaryTemplate
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisWarning
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureAnalysisException
import io.github.lqsymichaelluo.hexeditor.structure.template.ManagedTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

private const val MAX_UNDO_STEPS = 100

internal sealed interface UndoAction {
    val position: Long
    fun undo(document: ByteDocument): Long
    fun redo(document: ByteDocument): Long
}

internal class OverwriteAction(
    override val position: Long,
    val newBytes: ByteArray,
    val oldBytes: ByteArray,
    val oldSize: Long,
    val newSize: Long
) : UndoAction {
    override fun undo(document: ByteDocument): Long {
        document.overwrite(position, oldBytes, newBytes)
        if (newSize > oldSize) {
            document.deleteArray(oldSize, newSize - oldSize)
        }
        return oldSize
    }
    override fun redo(document: ByteDocument): Long {
        document.overwrite(position, newBytes, oldBytes)
        if (newSize > oldSize) {
            document.insertArray(oldSize, ByteArray((newSize - oldSize).toInt()))
        }
        return newSize
    }
}

internal class InsertAction(
    override val position: Long,
    val bytes: ByteArray
) : UndoAction {
    override fun undo(document: ByteDocument): Long {
        return document.deleteArray(position, bytes.size.toLong())
    }
    override fun redo(document: ByteDocument): Long {
        return document.insertArray(position, bytes)
    }
}

internal class DeleteAction(
    override val position: Long,
    val deletedBytes: ByteArray
) : UndoAction {
    override fun undo(document: ByteDocument): Long {
        return document.insertArray(position, deletedBytes)
    }
    override fun redo(document: ByteDocument): Long {
        return document.deleteArray(position, deletedBytes.size.toLong())
    }
}

internal class SetByteAction(
    override val position: Long,
    val newValue: Byte,
    val oldValue: Byte,
    val sourceValue: Byte
) : UndoAction {
    override fun undo(document: ByteDocument): Long {
        document.setByte(position, oldValue, sourceValue)
        return document.size
    }
    override fun redo(document: ByteDocument): Long {
        document.setByte(position, newValue, sourceValue)
        return document.size
    }
}

internal data class FileAnalysisResult(
    val size: Long,
    val detectedType: String,
    val zeroCount: Long,
    val ffCount: Long,
    val asciiRatio: Double,
    val entropy: Double,
    val topBytes: List<Pair<Int, Long>>
)

internal data class HexCursor(
    val offset: Long,
    val anchor: Long = offset,
    val lowNibble: Boolean = false
) {
    val range: LongRange get() = minOf(anchor, offset)..maxOf(anchor, offset)
}

internal class SearchRequest(
    val pattern: SearchPattern,
    val direction: SearchDirection
)
internal sealed interface SearchFeedback {
    class Found(val match: ByteMatch) : SearchFeedback
    data object NotFound : SearchFeedback
    data object ReadFailed : SearchFeedback
}
enum class AddressMode(val radix: Int) {
    HEX(16), DEC(10), OCT(8)
}
internal class HexEditorState(private val document: ByteDocument) {
    val originalSize = document.originalSize
    var size by mutableLongStateOf(document.size)
        private set
    var cursor by mutableStateOf<HexCursor?>(null)
        private set
    var failedRead by mutableStateOf(false)
        private set
    var retryCount by mutableLongStateOf(0L)
        private set
    var searchBarShow by mutableStateOf(false)
        private set
    var searchMode by mutableStateOf(SearchMode.HEX)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var searchRequest by mutableStateOf<SearchRequest?>(null)
        private set
    var searchFeedback by mutableStateOf<SearchFeedback?>(null)
        private set
    var pendingSearchOffset by mutableStateOf<Long?>(null)
        private set
    var pendingJumpOffset by mutableStateOf<Long?>(null)
        private set
    var goToBarShow by mutableStateOf(false)
        private set
    var goToQuery by mutableStateOf("")
        private set
    var goToMode by mutableStateOf(AddressMode.HEX)
        private set
    var quickSelectBarShow by mutableStateOf(false)
        private set
    var quickSelectStart by mutableStateOf("")
        private set
    var quickSelectEnd by mutableStateOf("")
        private set

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val pages = mutableStateMapOf<Long, ByteArray>()
    private var currentStructureRanges by mutableStateOf<List<FieldRange>>(emptyList())
    var fileStructureAnalysis by mutableStateOf<FileStructureAnalysis?>(null)
        private set
    var isAnalyzingStructure by mutableStateOf(false)
        private set
    var structureAnalysisError by mutableStateOf<AnalysisWarning?>(null)
        private set
    var showStructureSheet by mutableStateOf(false)
        private set
    private val editRevision = mutableLongStateOf(0L)
    private val undoStack = ArrayDeque<UndoAction>()
    private val redoStack = ArrayDeque<UndoAction>()
    var viewport: HexViewport? = null

    init {
        if (size == 0L) {
            cursor = HexCursor(0)
        }
    }

    val copyRange: LongRange?
        get() {
            val range = cursor?.range ?: return null
            return (range.first..minOf(range.last, size - 1)).takeUnless { it.isEmpty() }
        }

    val pasteOffset: Long?
        get() = cursor?.range?.first ?: if (size == 0L) 0L else null

    suspend fun copyBytes(range: LongRange): String = withContext(Dispatchers.IO) {
        val count = range.last - range.first + 1
        require(count in 1L..MAX_CLIPBOARD_BYTES.toLong())
        document.readBytes(range.first, count.toInt()).toClipboardHex()
    }

    suspend fun copyByteArray(range: LongRange): ByteArray = withContext(Dispatchers.IO) {
        val count = range.last - range.first + 1
        require(count in 1L..MAX_CLIPBOARD_BYTES.toLong())
        document.readBytes(range.first, count.toInt())
    }

    suspend fun pasteBytes(start: Long, bytes: ByteArray) {
        require(bytes.size in 1..MAX_CLIPBOARD_BYTES)
        val oldSize = size
        val [original, newSize] = withContext(Dispatchers.IO) {
            val orig = document.readOriginalBytes(start, bytes.size)
            val sz = document.overwrite(start, bytes, orig)
            orig to sz
        }

        pushAction(OverwriteAction(start, bytes, original, oldSize, newSize))

        size = newSize
        markEdited()
        clearSearchFeedback()
        cursor = HexCursor(start, start + bytes.size - 1)
    }

    suspend fun insertBytes(start: Long, bytes: ByteArray) {
        require(start in 0L..size)
        require(bytes.isNotEmpty())

        val insertSize = bytes.size.toLong()
        val newSize = withContext(Dispatchers.IO) {
            document.insertArray(start, bytes)
        }

        pushAction(InsertAction(start, bytes))

        size = newSize
        pages.clear()
        retryCount++
        markEdited()
        clearSearchFeedback()
        cursor = HexCursor(start + insertSize - 1, start)
    }

    fun deleteBytes(range: LongRange) {
        require(!range.isEmpty())
        val count = range.last - range.first + 1

        val deletedBytes = document.readBytes(range.first, count.toInt())
        size = document.deleteArray(range.first, count)

        pushAction(DeleteAction(range.first, deletedBytes))

        pages.clear()
        retryCount++
        markEdited()
        clearSearchFeedback()
        cursor = if (size == 0L) HexCursor(0) else HexCursor(minOf(range.first, size - 1))
    }

    fun undo() {
        val action = undoStack.removeLastOrNull() ?: return
        size = action.undo(document)
        redoStack.addLast(action)
        updateUndoRedoState()

        pages.clear()
        retryCount++
        markEdited()
        clearSearchFeedback()
        cursor = if (size == 0L) HexCursor(0) else HexCursor(action.position.coerceIn(0L, size - 1))
    }

    fun redo() {
        val action = redoStack.removeLastOrNull() ?: return
        size = action.redo(document)
        undoStack.addLast(action)
        updateUndoRedoState()

        pages.clear()
        retryCount++
        markEdited()
        clearSearchFeedback()
        cursor = if (size == 0L) HexCursor(0) else HexCursor(action.position.coerceIn(0L, size - 1))
    }

    private fun pushAction(action: UndoAction) {
        undoStack.addLast(action)
        if (undoStack.size > MAX_UNDO_STEPS) undoStack.removeFirst()
        redoStack.clear()
        updateUndoRedoState()
    }

    private fun updateUndoRedoState() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun byteAt(index: Long): Int? {
        if (index < 0) return null
        editRevision.longValue
        return (document.editedByte(index) ?: originalByte(index))?.toInt()?.and(0xFF)
    }

    fun displayBytes(start: Long, columns: Int): IntArray {
        editRevision.longValue
        val values = IntArray(columns) { -1 }
        if (start >= size) {
            document.applyEdits(start, values)
            return values
        }

        val visibleCount = (size - start).coerceIn(0L, columns.toLong()).toInt()
        val visibleEnd = start + visibleCount

        var column = 0
        var offset = start
        while (offset < visibleEnd) {
            val pageIndex = offset / PAGE_BYTES
            val inPage = (offset % PAGE_BYTES).toInt()
            val chunkEnd = minOf(visibleEnd, (pageIndex + 1) * PAGE_BYTES)
            val chunkLen = (chunkEnd - offset).toInt()
            val page = pages[pageIndex]

            if (page == null) {
                if (offset >= originalSize) {
                    for (i in 0 until chunkLen) {
                        values[column + i] = 0
                    }
                }
                offset = chunkEnd
                column += chunkLen
                continue
            }

            val readable = (page.size - inPage).coerceAtLeast(0)
            val knownLen = minOf(chunkLen, readable)
            for (i in 0 until knownLen) {
                values[column + i] = page[inPage + i].toInt() and 0xFF
            }
            for (i in knownLen until chunkLen) {
                values[column + i] = 0
            }

            column += chunkLen
            offset = chunkEnd
        }

        document.applyEdits(start, values)
        return values
    }

    fun canType(): Boolean =
        cursor?.offset?.let { it < Long.MAX_VALUE && originalByte(it) != null } ?: false

    fun openGoTo() {
        goToBarShow = true
        closeSearch()
        closeQuickSelect()
    }

    fun closeGoTo() {
        goToBarShow = false
        goToQuery = ""
    }

    fun openQuickSelect() {
        val range = copyRange
        quickSelectBarShow = true
        quickSelectStart = range?.first?.toString(16)?.uppercase().orEmpty()
        quickSelectEnd = range?.last?.toString(16)?.uppercase().orEmpty()
        closeSearch()
        closeGoTo()
    }

    fun closeQuickSelect() {
        quickSelectBarShow = false
        quickSelectStart = ""
        quickSelectEnd = ""
    }

    fun updateQuickSelectStart(query: String) {
        quickSelectStart = query
    }

    fun updateQuickSelectEnd(query: String) {
        quickSelectEnd = query
    }

    fun confirmQuickSelect() {
        val start = parseQuickSelectOffset(quickSelectStart) ?: return
        val end = parseQuickSelectOffset(quickSelectEnd) ?: return
        val lo = minOf(start, end)
        val hi = maxOf(start, end)
        select(lo)
        extendRange(hi)
        pendingJumpOffset = lo
        closeQuickSelect()
    }

    private fun parseQuickSelectOffset(raw: String): Long? {
        val clean = raw.trim().removePrefix("0x").removePrefix("0X")
        if (clean.isEmpty()) return null
        val value = clean.toLongOrNull(16) ?: return null
        return value.takeIf { it in 0L until size }
    }

    fun updateGoToQuery(query: String) {
        goToQuery = query
    }

    fun updateGoToMode(mode: AddressMode) {
        goToMode = mode
        goToQuery = ""
    }

    fun jumpTo(offset: Long) {
        if (offset in 0L until size) {
            cursor = HexCursor(offset)
            pendingJumpOffset = offset
        }
    }

    fun consumeJumpOffset() {
        pendingJumpOffset = null
    }

    private fun originalByte(index: Long): Byte? {
        if (index < 0) return null
        if (index >= size) return 0
        if (index >= originalSize) return 0

        val page = pages[index / PAGE_BYTES] ?: return null
        val idx = (index % PAGE_BYTES).toInt()
        return if (idx < page.size) page[idx] else 0
    }

    fun select(index: Long) {
        cursor = HexCursor(index)
    }

    fun extendRange(index: Long) {
        val anchor = cursor?.anchor ?: index
        cursor = HexCursor(index, anchor)
    }

    fun openSearch() {
        searchBarShow = true
        closeGoTo()
        closeQuickSelect()
    }

    fun closeSearch() {
        searchBarShow = false
        searchRequest = null
    }

    fun updateSearchMode(mode: SearchMode) {
        if (searchMode == mode) return
        searchMode = mode
        clearSearchFeedback()
    }

    fun updateSearchQuery(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        clearSearchFeedback()
    }

    fun requestSearch(pattern: SearchPattern, direction: SearchDirection) {
        if (searchRequest == null) searchRequest = SearchRequest(pattern, direction)
    }

    suspend fun runSearch(request: SearchRequest) {
        if (searchRequest !== request) return
        val previous = (searchFeedback as? SearchFeedback.Found)?.match?.offset
        try {
            val match = withContext(Dispatchers.IO) {
                document.find(request.pattern, previous, request.direction) { ensureActive() }
            }
            if (searchRequest !== request) return
            searchFeedback =
                if (match == null) SearchFeedback.NotFound else SearchFeedback.Found(match)
            if (match != null) {
                cursor = HexCursor(
                    match.offset,
                    match.offset + request.pattern.size - 1
                )
                pendingSearchOffset = match.offset
            }
        } catch (failure: Exception) {
            if (failure !is IOException && failure !is SecurityException) throw failure
            if (searchRequest === request) searchFeedback = SearchFeedback.ReadFailed
        } finally {
            if (searchRequest === request) searchRequest = null
        }
    }

    fun finishSearchJump() {
        pendingSearchOffset = null
    }

    private fun clearSearchFeedback() {
        searchRequest = null
        searchFeedback = null
        pendingSearchOffset = null
    }

    fun typeDigit(value: Int) {
        val selection = cursor ?: return
        val index = selection.offset
        if (index == Long.MAX_VALUE) return

        if (index >= size) {
            val byteValue = if (selection.lowNibble) {
                value.toByte()
            } else {
                (value shl 4).toByte()
            }
            val bytes = byteArrayOf(byteValue)
            document.insertArray(index, bytes)
            pushAction(InsertAction(index, bytes))
            size = document.size
            markEdited()
            clearSearchFeedback()
            cursor = if (selection.lowNibble) HexCursor(index + 1) else HexCursor(index, lowNibble = true)
            return
        }

        val original = originalByte(index) ?: return
        val current = (document.editedByte(index) ?: original).toInt() and 0xFF
        val updated = if (selection.lowNibble) {
            (current and 0xF0) or value
        } else {
            (value shl 4) or (current and 0x0F)
        }

        if (updated != current) {
            document.setByte(index, updated.toByte(), original)
            pushAction(SetByteAction(index, updated.toByte(), current.toByte(), original))
            markEdited()
            clearSearchFeedback()
        }

        cursor = if (selection.lowNibble) HexCursor(index + 1) else HexCursor(index, lowNibble = true)
    }

    fun retryRead() {
        retryCount++
    }

    suspend fun loadPages(visible: LongRange, selectedPage: Long?) {
        val lastPage = if (size == 0L) -1L else (size - 1) / PAGE_BYTES
        val requested = buildSet {
            addAll(visible)
            selectedPage?.let { add(it) }
            if (!visible.isEmpty()) {
                if (visible.first > 0) add(visible.first - 1)
                if (visible.last < lastPage) add(visible.last + 1)
            }
        }

        pages.keys.filterNot { it in requested }.forEach { pages.remove(it) }
        var failed = false
        for (page in requested) {
            val expected = (size - page * PAGE_BYTES).coerceIn(0L, PAGE_BYTES.toLong()).toInt()
            if (expected == 0) continue

            val pageStart = page * PAGE_BYTES
            if (pageStart >= originalSize) continue

            val existing = pages[page]
            if (existing != null && existing.size >= expected) continue
            try {
                pages[page] = withContext(Dispatchers.IO) {
                    document.readOriginalBytes(pageStart, expected)
                }
            } catch (failure: Exception) {
                if (failure !is IOException && failure !is SecurityException) throw failure
                if (page in visible || page == selectedPage) failed = true
            }
        }
        failedRead = failed
    }

    suspend fun analyzeFile(): FileAnalysisResult = withContext(Dispatchers.Default) {
        val totalSize = document.size
        if (totalSize == 0L) {
            return@withContext FileAnalysisResult(0L, "Empty File", 0L, 0L, 0.0, 0.0, emptyList())
        }

        val byteCounts = LongArray(256)
        val bufferSize = 1024 * 1024
        var offset = 0L
        var asciiCount = 0L
        val magicBytes = ByteArray(16)

        var isFirstChunk = true
        while (offset < totalSize) {
            ensureActive()
            val chunkSize = minOf(bufferSize.toLong(), totalSize - offset).toInt()
            val chunk = document.readBytes(offset, chunkSize)

            if (isFirstChunk) {
                val magicCount = minOf(16, chunk.size)
                chunk.copyInto(magicBytes, 0, 0, magicCount)
                isFirstChunk = false
            }

            for (byte in chunk) {
                val b = byte.toInt() and 0xFF
                byteCounts[b]++
                if (b in 0x20..0x7E || b == 0x09 || b == 0x0A || b == 0x0D) {
                    asciiCount++
                }
            }
            offset += chunkSize
        }

        val zeroCount = byteCounts[0x00]
        val ffCount = byteCounts[0xFF]
        val asciiRatio = asciiCount.toDouble() / totalSize

        var entropy = 0.0
        for (count in byteCounts) {
            if (count > 0) {
                val p = count.toDouble() / totalSize
                entropy -= p * (kotlin.math.ln(p) / kotlin.math.ln(2.0))
            }
        }

        val topBytes = byteCounts.withIndex()
            .sortedByDescending { it.value }
            .take(5)
            .map { it.index to it.value }

        val detectedType = when {
            magicBytes.startsWith(0x50, 0x4B, 0x03, 0x04) -> "ZIP / APK / JAR"
            magicBytes.startsWith(0x89, 0x50, 0x4E, 0x47) -> "PNG Image"
            magicBytes.startsWith(0xFF, 0xD8, 0xFF) -> "JPEG Image"
            magicBytes.startsWith(0x25, 0x50, 0x44, 0x46) -> "PDF Document"
            magicBytes.startsWith(0x7F, 0x45, 0x4C, 0x46) -> "ELF Executable"
            magicBytes.startsWith(0x1F, 0x8B) -> "GZIP Archive"
            magicBytes.startsWith(0x37, 0x7A, 0xBC, 0xAF) -> "7z Archive"
            magicBytes.startsWith(0x52, 0x61, 0x72, 0x21) -> "RAR Archive"
            else -> "Unknown / Raw Data"
        }

        FileAnalysisResult(
            size = totalSize,
            detectedType = detectedType,
            zeroCount = zeroCount,
            ffCount = ffCount,
            asciiRatio = asciiRatio,
            entropy = entropy,
            topBytes = topBytes
        )
    }

    private fun markEdited() {
        editRevision.longValue++
        clearStructureAnalysis()
    }

    suspend fun rankTemplates(templates: List<ManagedTemplate>, fileName: String): List<ManagedTemplate> =
        withContext(Dispatchers.Default) {
            val reader = DocumentByteReader(document)
            val analyzer = FileStructureAnalyzer()
            templates.mapNotNull { managed ->
                val template = managed.template ?: return@mapNotNull null
                val priority = try {
                    analyzer.matchPriority(reader, template, fileName)
                } catch (_: StructureAnalysisException) {
                    0
                }
                managed to priority
            }.sortedByDescending { it.second }.map { it.first }
        }

    suspend fun analyzeFileStructure(template: BinaryTemplate) {
        if (isAnalyzingStructure) return
        isAnalyzingStructure = true
        clearStructureAnalysis()
        val revision = editRevision.longValue

        try {
            val result = withContext(Dispatchers.Default) {
                val analyzer = FileStructureAnalyzer()
                val reader = DocumentByteReader(document)
                analyzer.analyze(reader, template)
            }
            if (revision == editRevision.longValue) {
                fileStructureAnalysis = result
                showStructureSheet = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: StructureAnalysisException) {
            if (revision == editRevision.longValue) structureAnalysisError = e.warning
        } catch (_: Exception) {
            if (revision == editRevision.longValue) {
                structureAnalysisError = AnalysisWarning(0, AnalysisIssue.READ, template.name)
            }
        } finally {
            isAnalyzingStructure = false
        }
    }

    fun closeStructureSheet() {
        showStructureSheet = false
    }

    fun clearStructureAnalysis() {
        showStructureSheet = false
        fileStructureAnalysis = null
        structureAnalysisError = null
        currentStructureRanges = emptyList()
    }

    fun selectStructureNode(node: StructureNode): Boolean {
        val analysis = fileStructureAnalysis ?: return false
        currentStructureRanges = analysis.highlightRanges(node)
        val anchor = analysis.rangesByNode[node.id] ?: currentStructureRanges.firstOrNull() ?: return false
        jumpTo(anchor.offset)
        return true
    }

    internal fun structureRangeAt(offset: Long): FieldRange? {
        val ranges = currentStructureRanges
        val result = ranges.binarySearchBy(offset) { it.offset }
        val range = ranges.getOrNull(if (result >= 0) result else -result - 2)
        return range?.takeIf { offset - it.offset < it.size }
    }

    private fun ByteArray.startsWith(vararg bytes: Int): Boolean {
        if (this.size < bytes.size) return false
        for (i in bytes.indices) {
            if ((this[i].toInt() and 0xFF) != bytes[i]) return false
        }
        return true
    }
}
