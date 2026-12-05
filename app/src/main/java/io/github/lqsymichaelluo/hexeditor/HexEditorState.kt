package io.github.lqsymichaelluo.hexeditor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

internal data class HexCursor(
    val offset: Long,
    val anchor: Long = offset,
    val lowNibble: Boolean = false
) {
    val range: LongRange get() = minOf(anchor, offset)..maxOf(anchor, offset)
}

internal class SearchRequest(val pattern: ByteArray, val direction: SearchDirection)

internal sealed interface SearchFeedback {
    class Found(val match: ByteMatch) : SearchFeedback
    data object NotFound : SearchFeedback
    data object ReadFailed : SearchFeedback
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
    private val pages = mutableStateMapOf<Long, ByteArray>()
    private val editRevision = mutableLongStateOf(0L)
    var viewport: HexViewport? = null

    fun byteAt(index: Long): Int? {
        if (index < 0) return null
        editRevision.longValue
        return (document.editedByte(index) ?: originalByte(index))?.toInt()?.and(0xFF)
    }

    fun displayBytes(start: Long, columns: Int): IntArray {
        editRevision.longValue
        val values = IntArray(columns) { -1 }
        val originalColumns = (originalSize - start).coerceIn(0L, columns.toLong()).toInt()
        var column = 0
        while (column < originalColumns) {
            val offset = start + column
            val indexInPage = (offset % PAGE_BYTES).toInt()
            val count = minOf(originalColumns - column, PAGE_BYTES - indexInPage)
            pages[offset / PAGE_BYTES]?.let { page ->
                for (index in 0 until count) {
                    values[column + index] = page[indexInPage + index].toInt() and 0xFF
                }
            }
            column += count
        }
        val columnsThroughEof = (size - start).coerceIn(-1L, columns - 1L).toInt() + 1
        values.fill(0, originalColumns, columnsThroughEof)
        document.applyEdits(start, values)
        return values
    }

    fun canType(): Boolean =
        cursor?.offset?.let { it < Long.MAX_VALUE && originalByte(it) != null } ?: false

    private fun originalByte(index: Long): Byte? =
        if (index >= originalSize) 0
        else pages[index / PAGE_BYTES]?.get((index % PAGE_BYTES).toInt())

    fun select(index: Long) {
        cursor = HexCursor(index)
    }

    fun extendRange(index: Long) {
        val anchor = cursor?.anchor ?: index
        cursor = HexCursor(index, anchor)
    }

    fun openSearch() {
        searchBarShow = true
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

    fun requestSearch(pattern: ByteArray, direction: SearchDirection) {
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
            searchFeedback = if (match == null) SearchFeedback.NotFound else SearchFeedback.Found(match)
            if (match != null) {
                cursor = HexCursor(match.offset, match.offset + request.pattern.size - 1)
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
        val original = originalByte(index) ?: return
        val current = (document.editedByte(index) ?: original).toInt() and 0xFF
        val updated = if (selection.lowNibble) {
            (current and 0xF0) or value
        } else {
            (value shl 4) or (current and 0x0F)
        }
        if (updated != current || index == size) {
            document.setByte(index, updated.toByte(), original)
            size = maxOf(size, index + 1)
            editRevision.longValue++
            clearSearchFeedback()
        }

        cursor =
            if (selection.lowNibble) HexCursor(index + 1) else HexCursor(index, lowNibble = true)
    }

    fun retryRead() {
        retryCount++
    }

    suspend fun loadPages(visible: LongRange, selectedPage: Long?) {
        val lastPage = (originalSize - 1) / PAGE_BYTES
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
            if (page in pages) continue
            try {
                pages[page] = withContext(Dispatchers.IO) { document.readPage(page) }
            } catch (failure: Exception) {
                if (failure !is IOException && failure !is SecurityException) throw failure
                if (page in visible || page == selectedPage) failed = true
            }
        }
        failedRead = failed
    }
}
