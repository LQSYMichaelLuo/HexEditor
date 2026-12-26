package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.materialkolor.PaletteStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app

    val sheetShow = mutableStateOf(false)

    private class OpenDocument(
        val content: ByteDocument,
        val uri: Uri?,
        val path: String? = null
    ) {
        val editor = HexEditorState(content)
    }

    private sealed interface OpenRequest {
        val showEditor: Boolean

        data class UriRequest(
            val uri: Uri,
            override val showEditor: Boolean,
            val assetName: String? = null
        ) : OpenRequest

        data class PathRequest(
            val path: String,
            override val showEditor: Boolean
        ) : OpenRequest
    }

    private val documents = mutableStateMapOf<String, OpenDocument>()
    private val openRequests = ArrayDeque<OpenRequest>()
    private var openJob: Job? = null
    private var pendingShizukuPath: Pair<String, Boolean>? = null
    private var launchIntentHandled = false
    val fileList: List<String>
        field = mutableStateListOf<String>()
    var currentFileName by mutableStateOf("")
        private set
    var openingDocument by mutableStateOf(false)
        private set
    var openingProgress by mutableStateOf<Float?>(null)
        private set
    var openingLoadedBytes by mutableLongStateOf(0L)
        private set
    var openingTotalBytes by mutableLongStateOf(-1L)
        private set
    internal var openEditorRequested by mutableStateOf(false)
        private set
    private var exporting by mutableStateOf<OpenDocument?>(null)
    val savingDocument: Boolean get() = exporting != null
    private var pendingSave: OpenDocument? = null

    init {
        viewModelScope.launch {
            ShizukuManager.permissionResults.collect { granted ->
                val pending = pendingShizukuPath ?: return@collect
                pendingShizukuPath = null
                if (granted) {
                    openPath(pending.first, showEditor = pending.second)
                } else {
                    Toast.makeText(
                        context,
                        context.getAppString(R.string.open_shizuku_permission_denied),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    internal fun editorState(name: String): HexEditorState? = documents[name]?.editor

    fun selectDocument(name: String) {
        if (name in documents) currentFileName = name
    }

    fun openAssetLicense() {
        val assetName = "LICENSE"
        enqueueOpen(
            OpenRequest.UriRequest(
                Uri.fromFile(File(context.cacheDir, assetName)),
                true,
                assetName
            )
        )
    }

    internal fun openExternalDocument(intent: Intent?, initial: Boolean = false) {
        if (initial && launchIntentHandled) return
        launchIntentHandled = true
        if (intent == null) return

        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data
                    ?: intent.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
            }

            Intent.ACTION_SEND -> {
                val fromExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                fromExtra
                    ?: intent.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list?.firstOrNull()
            }

            else -> return
        }

        if (uri != null &&
            (uri.scheme == ContentResolver.SCHEME_CONTENT || uri.scheme == ContentResolver.SCHEME_FILE)
        ) {
            openDocument(uri, showEditor = true)
        } else {
            Toast.makeText(
                context,
                context.getAppString(R.string.open_invalid_uri),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun createDocument() {
        val name = availableName("new_file_${System.currentTimeMillis()}")
        addDocument(name, OpenDocument(ByteDocument(), null))
    }

    internal fun openDocument(uri: Uri, showEditor: Boolean = false) {
        enqueueOpen(OpenRequest.UriRequest(uri, showEditor))
    }

    fun openPath(rawPath: String, showEditor: Boolean = true) {
        when (val target = resolveOpenTarget(rawPath)) {
            is OpenTarget.ContentUri -> openDocument(target.uri, showEditor = showEditor)
            is OpenTarget.FilePath -> enqueueOpen(OpenRequest.PathRequest(target.path, showEditor))
            OpenTarget.Invalid -> {
                Toast.makeText(
                    context,
                    context.getAppString(R.string.open_invalid_path),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun cancelOpening() {
        pendingShizukuPath = null
        openRequests.clear()
        openJob?.cancel()
    }

    private fun enqueueOpen(request: OpenRequest) {
        if (openRequests.lastOrNull() != request) openRequests.addLast(request)
        if (openingDocument) return
        openingDocument = true
        resetOpeningProgress()
        openJob = viewModelScope.launch {
            try {
                while (openRequests.isNotEmpty()) {
                    openNextDocument(openRequests.removeFirst())
                }
            } finally {
                resetOpeningProgress()
                openingDocument = false
                openJob = null
            }
        }
    }

    private suspend fun openNextDocument(request: OpenRequest) {
        when (request) {
            is OpenRequest.UriRequest -> openNextUriDocument(request)
            is OpenRequest.PathRequest -> openNextPathDocument(request)
        }
    }

    private suspend fun openNextUriDocument(request: OpenRequest.UriRequest) {
        val existing = documents.entries.firstOrNull {
            it.value.uri == request.uri && it.value.path == null
        }
        if (existing != null) {
            selectDocument(existing.key)
            if (request.showEditor) openEditorRequested = true
            return
        }

        var opened: ByteDocument? = null
        try {
            val [name, bytes] = withContext(Dispatchers.IO) {
                val name = request.assetName ?: displayName(request.uri)
                val bytes = if (request.assetName != null) {
                    val source = context.openAssetByteSource(request.assetName) { ensureActive() }
                    ByteDocument(source)
                } else {
                    try {
                        val source = context.openByteSource(request.uri) { ensureActive() }
                        ByteDocument(source)
                    } catch (failure: IOException) {
                        val filePath =
                            request.uri.takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path
                        if (filePath != null) {
                            openLintFileWithProgress(filePath) { ensureActive() }
                        } else {
                            throw failure
                        }
                    }
                }
                opened = bytes
                name to bytes
            }
            addDocument(availableName(name), OpenDocument(bytes, request.uri))
            opened = null
            if (request.showEditor) openEditorRequested = true
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            val retry = request.uri
                .takeIf { it.scheme == ContentResolver.SCHEME_FILE }
                ?.path
                ?.let { it to request.showEditor }
            showOpenFailure(failure, retry)
        } finally {
            opened?.let { runCatching { it.close() } }
        }
    }

    private suspend fun openNextPathDocument(request: OpenRequest.PathRequest) {
        val normalizedPath = normalizeFilePath(request.path)
        if (normalizedPath == null) {
            Toast.makeText(
                context,
                context.getAppString(R.string.open_invalid_path),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val existing = documents.entries.firstOrNull { it.value.path == normalizedPath }
        if (existing != null) {
            selectDocument(existing.key)
            if (request.showEditor) openEditorRequested = true
            return
        }

        var opened: ByteDocument? = null
        try {
            val [name, bytes] = withContext(Dispatchers.IO) {
                val name = normalizedPath.substringAfterLast('/').ifBlank { "document" }
                val bytes = openLintFileWithProgress(normalizedPath) { ensureActive() }
                opened = bytes
                name to bytes
            }
            addDocument(availableName(name), OpenDocument(bytes, uri = null, path = normalizedPath))
            opened = null
            if (request.showEditor) openEditorRequested = true
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            showOpenFailure(failure, normalizedPath to request.showEditor)
        } finally {
            opened?.let { runCatching { it.close() } }
        }
    }

    private fun openLintFileWithProgress(
        path: String,
        checkActive: () -> Unit
    ): ByteDocument {
        var lastUpdateMs = 0L
        return openLintFileDocument(
            path = path,
            cacheDir = context.cacheDir,
            checkActive = checkActive,
            onProgress = { copied, total ->
                val now = SystemClock.elapsedRealtime()
                val shouldReport = lastUpdateMs == 0L ||
                        now - lastUpdateMs >= PROGRESS_UPDATE_INTERVAL_MS ||
                        (total in 1..copied)
                if (shouldReport) {
                    lastUpdateMs = now
                    val progress = if (total > 0L) {
                        (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        openingProgress = progress
                        openingLoadedBytes = copied
                        openingTotalBytes = total
                    }
                }
            }
        )
    }

    private fun showOpenFailure(
        failure: Exception,
        retryOnShizukuGrant: Pair<String, Boolean>?
    ) {
        when (failure) {
            is ShizukuPermissionRequiredException -> {
                pendingShizukuPath = retryOnShizukuGrant
                ShizukuManager.requestPermission()
                Toast.makeText(
                    context,
                    context.getAppString(R.string.open_shizuku_requesting),
                    Toast.LENGTH_SHORT
                ).show()
            }

            is StorageAccessRequiredException -> {
                Toast.makeText(
                    context,
                    context.getAppString(R.string.open_storage_access_required),
                    Toast.LENGTH_LONG
                ).show()
                launchAllFilesAccessSettings()
            }

            is ShizukuUnavailableException -> {
                Toast.makeText(
                    context,
                    context.getAppString(R.string.open_shizuku_unavailable),
                    Toast.LENGTH_LONG
                ).show()
            }

            is FileNotFoundException -> {
                Log.w("HexEditor", "File not found", failure)
                Toast.makeText(
                    context,
                    context.getAppString(R.string.open_file_not_found),
                    Toast.LENGTH_SHORT
                ).show()
            }

            else -> showFileError(R.string.open_fail, failure)
        }
    }

    private fun launchAllFilesAccessSettings() {
        val launch = { intent: Intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.isSuccess
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val perApp = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                "package:${context.packageName}".toUri()
            )
            if (launch(perApp)) return
            launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    private fun resetOpeningProgress() {
        openingProgress = null
        openingLoadedBytes = 0L
        openingTotalBytes = -1L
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
                Toast.makeText(
                    context,
                    context.getAppString(R.string.save_success),
                    Toast.LENGTH_SHORT
                ).show()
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
        pendingShizukuPath = null
        openJob?.cancel()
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

    fun toggleStartShowByte(byte: Int) {
        AppFlags.startShowByte.intValue = byte
        Prefs.setStartShowByte(byte)
    }

    fun toggleStopShowByte(byte: Int) {
        AppFlags.stopShowByte.intValue = byte
        Prefs.setStopShowByte(byte)
    }

    fun toggleShowControlChar(show: Boolean) {
        AppFlags.showControlChar.value = show
        Prefs.setShowControlChar(show)
    }

    fun print(content: Any) {
        Toast.makeText(
            context,
            content.toString(),
            Toast.LENGTH_SHORT
        ).show()
    }

    companion object {
        private const val PROGRESS_UPDATE_INTERVAL_MS = 64L
    }
}
