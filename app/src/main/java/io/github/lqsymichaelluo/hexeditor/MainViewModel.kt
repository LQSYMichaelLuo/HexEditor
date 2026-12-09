package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import com.materialkolor.PaletteStyle
import io.github.lqsymichaelluo.hexeditor.AppFlags.dynamicColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app

    val sheetShow = mutableStateOf(false)

    private class OpenDocument(val content: ByteDocument, val uri: Uri?) {
        val editor = HexEditorState(content)
    }

    private data class OpenRequest(
        val uri: Uri,
        val showEditor: Boolean,
        val assetName: String? = null
    )

    private val documents = mutableStateMapOf<String, OpenDocument>()
    private val openRequests = ArrayDeque<OpenRequest>()
    private var launchIntentHandled = false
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
        val assetName = "LICENSE"
        enqueueOpen(OpenRequest(Uri.fromFile(File(context.cacheDir, assetName)), true, assetName))
    }

    internal fun openExternalDocument(intent: Intent?, initial: Boolean = false) {
        if (initial && launchIntentHandled) return
        launchIntentHandled = true
        if (intent?.action != Intent.ACTION_VIEW) return

        val uri = intent.data ?: intent.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
        if (uri != null && (uri.scheme == ContentResolver.SCHEME_CONTENT || uri.scheme == ContentResolver.SCHEME_FILE)) {
            openDocument(uri, showEditor = true)
        } else {
            Toast.makeText(context, context.getAppString(R.string.open_invalid_uri), Toast.LENGTH_SHORT).show()
        }
    }

    fun createDocument() {
        val name = availableName("new_file_${System.currentTimeMillis()}")
        addDocument(name, OpenDocument(ByteDocument(), null))
    }

    internal fun openDocument(uri: Uri, showEditor: Boolean = false) {
        enqueueOpen(OpenRequest(uri, showEditor))
    }

    private fun enqueueOpen(request: OpenRequest) {
        if (openRequests.lastOrNull() != request) openRequests.addLast(request)
        if (openingDocument) return
        openingDocument = true
        viewModelScope.launch {
            try {
                while (openRequests.isNotEmpty()) {
                    openNextDocument(openRequests.removeFirst())
                }
            } finally {
                openingDocument = false
            }
        }
    }

    private suspend fun openNextDocument(request: OpenRequest) {
        val existing = documents.entries.firstOrNull { it.value.uri == request.uri }
        if (existing != null) {
            selectDocument(existing.key)
            if (request.showEditor) openEditorRequested = true
            return
        }

        var opened: ByteDocument? = null
        try {
            val [name, bytes] = withContext(Dispatchers.IO) {
                val name = request.assetName ?: displayName(request.uri)
                val source = if (request.assetName != null) {
                    context.openAssetByteSource(request.assetName) { ensureActive() }
                } else {
                    context.openByteSource(request.uri) { ensureActive() }
                }
                val bytes = ByteDocument(source)
                opened = bytes
                name to bytes
            }
            addDocument(availableName(name), OpenDocument(bytes, request.uri))
            opened = null
            if (request.showEditor) openEditorRequested = true
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            showFileError(R.string.open_fail, failure)
        } finally {
            opened?.let { runCatching { it.close() } }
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
                Toast.makeText(context, context.getAppString(R.string.save_success), Toast.LENGTH_SHORT).show()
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
        val text = context.getAppString(message)
        Log.w("HexEditor", text, failure)
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        documents.values.forEach { runCatching { it.content.close() } }
        exporting?.let { runCatching { it.content.close() } }
        super.onCleared()
    }

    fun toggleThemeMode(themeMode: ThemeMode) {
        AppFlags.themeMode.value = themeMode
        Prefs.setThemeMode(themeMode)
    }

    fun toggleDynamic(dynamicColor: Boolean) {
        AppFlags.dynamicColor.value = dynamicColor
        Prefs.setDynamicColor(dynamicColor)
    }

    fun toggleThemeColor(themeColor: Long) {
        AppFlags.seedColor.longValue = themeColor
        Prefs.setThemeColor(themeColor)
    }

    fun toggleFontSize(fontSize: Int) {
        AppFlags.fontSize.intValue = fontSize
        Prefs.setFontSize(fontSize)
    }

    fun togglePaletteStyle(paletteStyle: PaletteStyle) {
        AppFlags.paletteStyle.value = paletteStyle
        Prefs.setPaletteStyle(paletteStyle)
    }

    fun toggleAppLanguage(language: AppLanguage) {
        if (AppFlags.appLanguage.value == language) return
        AppFlags.appLanguage.value = language
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Prefs.setAppLanguage(language)
        }
        applyAppLanguage(context, language)
    }

    fun toggleStartShowByte(byte: Int){
        AppFlags.startShowByte.intValue = byte
        Prefs.setStartShowByte(byte)
    }

    fun toggleStopShowByte(byte: Int){
        AppFlags.stopShowByte.intValue = byte
        Prefs.setStopShowByte(byte)
    }

    fun print(content: Any) {
        Toast.makeText(
            context,
            content.toString(),
            Toast.LENGTH_SHORT
        ).show()
    }
}
