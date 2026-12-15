package io.github.lqsymichaelluo.hexeditor

import android.net.Uri
import android.os.Build
import android.os.Environment
import io.github.lumkit.io.LintFile
import io.github.lumkit.io.LintFileConfiguration
import io.github.lumkit.io.data.IoModel
import io.github.lumkit.io.file
import io.github.lumkit.io.impl.DefaultFile
import io.github.lumkit.io.openInputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer

internal sealed interface OpenTarget {
    data class FilePath(val path: String) : OpenTarget
    data class ContentUri(val uri: Uri) : OpenTarget
    data object Invalid : OpenTarget
}

internal class ShizukuUnavailableException(
    message: String = "Shizuku is not running"
) : IOException(message)

internal class ShizukuPermissionRequiredException(
    message: String = "Shizuku permission is required"
) : IOException(message)

internal class StorageAccessRequiredException(
    message: String = "All files access permission is required"
) : IOException(message)

private val otherSchemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

internal fun resolveOpenTarget(rawInput: String): OpenTarget {
    val cleaned = stripWrappingQuotes(rawInput.trim())
    if (cleaned.isEmpty() || cleaned.contains('\u0000')) return OpenTarget.Invalid

    if (cleaned.startsWith("content://", ignoreCase = true)) {
        val uri = Uri.parse(cleaned)
        return if (!uri.scheme.isNullOrEmpty()) OpenTarget.ContentUri(uri) else OpenTarget.Invalid
    }

    if (cleaned.startsWith("file://", ignoreCase = true)) {
        val path = normalizeFilePath(cleaned) ?: return OpenTarget.Invalid
        return OpenTarget.FilePath(path)
    }

    if (otherSchemeRegex.containsMatchIn(cleaned)) return OpenTarget.Invalid

    val path = normalizeFilePath(cleaned) ?: return OpenTarget.Invalid
    return OpenTarget.FilePath(path)
}

internal fun normalizeFilePath(rawInput: String): String? {
    val cleaned = stripWrappingQuotes(rawInput.trim()).replace("\u200d", "")
    if (cleaned.isEmpty() || cleaned.contains('\u0000')) return null

    val rawPath = if (cleaned.startsWith("file://", ignoreCase = true)) {
        val stripped = cleaned.substring("file://".length)
        val decoded = percentDecodeUtf8(stripped) ?: return null
        if (decoded.isEmpty() || !decoded.startsWith('/')) return null
        decoded
    } else {
        cleaned
    }

    val normalized = collapseTrailingSlashes(rawPath)
    if (normalized.isEmpty()) return null
    return normalized
}

private fun percentDecodeUtf8(input: String): String? {
    if (!input.contains('%')) return input
    val bytes = ArrayList<Byte>(input.length)
    var index = 0
    while (index < input.length) {
        val ch = input[index]
        if (ch == '%') {
            if (index + 2 >= input.length) return null
            val hi = input[index + 1].digitToIntOrNull(16) ?: return null
            val lo = input[index + 2].digitToIntOrNull(16) ?: return null
            bytes.add(((hi shl 4) or lo).toByte())
            index += 3
        } else {
            bytes.addAll(ch.toString().toByteArray(Charsets.UTF_8).toList())
            index++
        }
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}

private fun stripWrappingQuotes(value: String): String {
    if (value.length < 2) return value
    val first = value.first()
    val last = value.last()
    return if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
        value.substring(1, value.length - 1).trim()
    } else {
        value
    }
}

private fun collapseTrailingSlashes(path: String): String {
    var end = path.length
    while (end > 1 && path[end - 1] == '/') {
        end--
    }
    return path.substring(0, end)
}

internal fun openLintFileDocument(
    path: String,
    cacheDir: File,
    checkActive: () -> Unit = {},
    onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    lintFileFactory: (String) -> LintFile = ::resolveLintFileForPath
): ByteDocument {
    val normalizedPath = normalizeFilePath(path)
        ?: throw FileNotFoundException("Invalid file path")
    val source = openLintFileByteSourceWithFallback(
        normalizedPath = normalizedPath,
        cacheDir = cacheDir,
        checkActive = checkActive,
        onProgress = onProgress,
        lintFileFactory = lintFileFactory
    )
    return try {
        ByteDocument(source)
    } catch (failure: Throwable) {
        runCatching { source.close() }
        throw failure
    }
}

private fun openLintFileByteSourceWithFallback(
    normalizedPath: String,
    cacheDir: File,
    checkActive: () -> Unit,
    onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
    lintFileFactory: (String) -> LintFile
): ByteSource {
    val lintFile = lintFileFactory(normalizedPath)
    return try {
        openLintFileByteSource(
            lintFile = lintFile,
            cacheDir = cacheDir,
            checkActive = checkActive,
            onProgress = onProgress
        )
    } catch (directFailure: IOException) {
        val mode = runCatching { LintFileConfiguration.instance.ioMode }.getOrDefault(IoModel.SHIZUKU)
        if (lintFile is DefaultFile && mode == IoModel.SHIZUKU) {
            ensureShizukuAndStorageAvailable()
            openLintFileByteSource(
                lintFile = file(normalizedPath),
                cacheDir = cacheDir,
                checkActive = checkActive,
                onProgress = onProgress
            )
        } else {
            throw directFailure
        }
    }
}

private fun resolveLintFileForPath(normalizedPath: String): LintFile {
    val mode = runCatching { LintFileConfiguration.instance.ioMode }.getOrDefault(IoModel.SHIZUKU)
    if (mode == IoModel.SHIZUKU) {
        val directFile = File(normalizedPath)
        if (directFile.exists() && directFile.isFile && directFile.canRead()) {
            return DefaultFile(normalizedPath)
        }
        ensureShizukuAndStorageAvailable()
        return file(normalizedPath)
    }
    return file(normalizedPath)
}

private fun ensureShizukuAndStorageAvailable() {
    val shizuku = ShizukuManager.refreshAndGetState()
    when {
        !shizuku.binderAlive -> throw ShizukuUnavailableException()
        !shizuku.permissionGranted -> throw ShizukuPermissionRequiredException()
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
        throw StorageAccessRequiredException()
    }
}

internal fun openLintFileByteSource(
    lintFile: LintFile,
    cacheDir: File,
    checkActive: () -> Unit = {},
    onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> }
): ByteSource {
    checkActive()
    if (!lintFile.exists()) {
        throw FileNotFoundException("No such file: ${lintFile.path}")
    }
    if (lintFile.isDirectory()) {
        throw IOException("Path is a directory: ${lintFile.path}")
    }
    if (!lintFile.canRead()) {
        throw IOException("Permission denied: ${lintFile.path}")
    }

    val expectedSize = lintFile.length().coerceAtLeast(0L)
    checkActive()
    onProgress(0L, expectedSize)

    val input = lintFile.openInputStream()
    try {
        tryOpenDirectChannel(input, expectedSize)?.let { return it }
        return cacheLintStream(
            input = input,
            cacheDir = cacheDir,
            expectedSize = expectedSize,
            checkActive = checkActive,
            onProgress = onProgress
        )
    } catch (failure: Throwable) {
        runCatching { input.close() }
        throw failure
    }
}

private fun tryOpenDirectChannel(input: InputStream, expectedSize: Long): ByteSource? {
    if (input !is FileInputStream) return null
    return try {
        val channel = input.channel
        val channelSize = channel.size()
        if (channelSize < 0L) return null
        if (expectedSize > 0L && channelSize != expectedSize) return null
        if (input.javaClass != FileInputStream::class.java && channelSize > 0L) {
            val probe = ByteBuffer.allocate(1)
            val read = channel.read(probe, 0L)
            if (read < 0) return null
        }
        ChannelByteSource(channel, input)
    } catch (_: Throwable) {
        null
    }
}

private fun cacheLintStream(
    input: InputStream,
    cacheDir: File,
    expectedSize: Long,
    checkActive: () -> Unit,
    onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
): ByteSource {
    var remainingFile: File? = null
    var cached: RandomAccessFile? = null
    try {
        input.use { stream ->
            checkActive()
            val cacheFile = File.createTempFile("hex-lint-", ".tmp", cacheDir)
            remainingFile = cacheFile
            val file = RandomAccessFile(cacheFile, "rw")
            cached = file
            if (cacheFile.delete()) remainingFile = null

            val buffer = ByteArray(COPY_BUFFER_BYTES)
            var copied = 0L
            while (true) {
                checkActive()
                val count = stream.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val single = stream.read()
                    if (single < 0) break
                    file.write(single)
                    copied += 1L
                    onProgress(copied, expectedSize)
                    continue
                }
                file.write(buffer, 0, count)
                copied += count
                onProgress(copied, expectedSize)
            }
        }
        val file = checkNotNull(cached)
        val fileToDelete = remainingFile
        val owner = Closeable {
            try {
                file.close()
            } finally {
                fileToDelete?.delete()
            }
        }
        return ChannelByteSource(file.channel, owner)
    } catch (failure: Throwable) {
        runCatching { cached?.close() }
        runCatching { remainingFile?.delete() }
        throw failure
    }
}
