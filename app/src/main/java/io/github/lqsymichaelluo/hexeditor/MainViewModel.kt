package io.github.lqsymichaelluo.hexeditor

import android.app.Application
import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import androidx.core.net.toUri

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app

    val useLiquidGlass get() = AppFlags.useLiquidGlass
    val sheetShow = mutableStateOf(false)

    private class OpenDocument(val content: ByteDocument, val uri: Uri?) {
        val editor = HexEditorState(content)
    }

    private val documents = mutableStateMapOf<String, OpenDocument>()
    val fileList: List<String>
        field = mutableStateListOf<String>()
    var currentFileName by mutableStateOf("")
        private set
    var openingDocument by mutableStateOf(false)
        private set
    internal var openEditorRequested by mutableStateOf(false)
        private set
    private var exporting by mutableStateOf<OpenDocument?>(null)
    val savingDocument: Boolean get() = exporting != null
    private var pendingSave: OpenDocument? = null

    internal fun editorState(name: String): HexEditorState? = documents[name]?.editor

    fun selectDocument(name: String) {
        if (name in documents) currentFileName = name
    }

    fun openAssetLicense() {
        if (openingDocument) return
        openingDocument = true
        viewModelScope.launch {
            try {
                val cacheFile = withContext(Dispatchers.IO) {
                    val file = java.io.File(context.cacheDir, "LICENSE")
                    if (!file.exists()) {
                        context.assets.open("LICENSE").use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    file
                }
                openingDocument = false
                openDocument(android.net.Uri.fromFile(cacheFile), showEditor = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                openingDocument = false
                showFileError(R.string.open_fail, e)
            }
        }
    }


    fun createDocument() {
        val name = availableName("new_file_${System.currentTimeMillis()}")
        addDocument(name, OpenDocument(ByteDocument(), null))
    }

    internal fun openDocument(uri: Uri, showEditor: Boolean = false) {
        if (openingDocument) return
        documents.entries.firstOrNull { it.value.uri == uri }?.let {
            selectDocument(it.key)
            if (showEditor) openEditorRequested = true
            return
        }

        openingDocument = true
        viewModelScope.launch {
            var opened: ByteDocument? = null
            try {
                val (name, bytes) = withContext(Dispatchers.IO) {
                    val name = displayName(uri)
                    val bytes = ByteDocument(context.openByteSource(uri) { ensureActive() })
                    opened = bytes
                    name to bytes
                }
                addDocument(availableName(name), OpenDocument(bytes, uri))
                opened = null
                if (showEditor) openEditorRequested = true
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                showFileError(R.string.open_fail, failure)
            } finally {
                opened?.let { runCatching { it.close() } }
                openingDocument = false
            }
        }
    }

    internal fun takeOpenEditorRequest(): Boolean {
        if (!openEditorRequested) return false
        openEditorRequested = false
        return true
    }

    internal fun launchDocumentPicker(saving: Boolean = false, launch: () -> Unit) {
        try {
            launch()
        } catch (failure: Exception) {
            if (failure !is ActivityNotFoundException && failure !is SecurityException) throw failure
            if (saving) pendingSave = null
            showFileError(if (saving) R.string.save_fail else R.string.open_fail, failure)
        }
    }

    fun closeDocument(name: String) {
        val document = documents.remove(name) ?: return
        fileList.remove(name)
        if (currentFileName == name) currentFileName = fileList.lastOrNull().orEmpty()
        if (exporting !== document) runCatching { document.content.close() }
    }

    fun prepareSave(): String? {
        if (savingDocument || pendingSave != null) return null
        val name = currentFileName
        pendingSave = documents[name] ?: return null
        return name
    }

    fun saveDocument(uri: Uri?) {
        val document = pendingSave ?: return
        pendingSave = null
        if (uri == null) return
        exporting = document
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (uri == document.uri) throw IOException("Choose a different destination")
                    document.content.export(
                        openOutput = {
                            context.contentResolver.openOutputStream(uri, "wt")
                                ?: throw IOException("Cannot open destination")
                        },
                        checkActive = { ensureActive() }
                    )
                }
                Toast.makeText(context, R.string.save_success, Toast.LENGTH_SHORT).show()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                showFileError(R.string.save_fail, failure)
            } finally {
                exporting = null
                if (document !in documents.values) runCatching { document.content.close() }
            }
        }
    }

    private fun displayName(uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            }
        }.getOrNull()
        return name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "document"
    }

    private fun availableName(name: String): String {
        if (name !in documents) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val stem = name.substring(0, dot)
        val extension = name.substring(dot)
        var suffix = 2
        var candidate = "$stem ($suffix)$extension"
        while (candidate in documents) {
            suffix++
            candidate = "$stem ($suffix)$extension"
        }
        return candidate
    }

    private fun addDocument(name: String, document: OpenDocument) {
        documents[name] = document
        fileList.add(name)
        selectDocument(name)
    }

    private fun showFileError(message: Int, failure: Exception) {
        Log.w("HexEditor", context.getString(message), failure)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        documents.values.forEach { runCatching { it.content.close() } }
        exporting?.let { runCatching { it.content.close() } }
        super.onCleared()
    }

    fun toggleUseLiquidGlass(useLiquidGlass: Boolean) {
        AppFlags.useLiquidGlass.value = useLiquidGlass
        Prefs.setUseLiquidGlass(useLiquidGlass)
    }

    fun print(content:Any){
        Toast.makeText(
            context,
            content.toString(),
            Toast.LENGTH_SHORT
        ).show()
    }
}
