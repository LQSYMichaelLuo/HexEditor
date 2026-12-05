package io.github.lqsymichaelluo.hexeditor

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile

internal fun Context.openByteSource(uri: Uri, checkActive: () -> Unit): ByteSource {
    checkActive()
    val resolver = contentResolver
    val descriptor = try {
        resolver.openFileDescriptor(uri, "r")
    } catch (_: FileNotFoundException) {
        null
    }
    if (descriptor != null) {
        val stream = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
        val source = try {
            Os.lseek(descriptor.fileDescriptor, 0, OsConstants.SEEK_CUR)
            ChannelByteSource(stream.channel, stream)
        } catch (_: ErrnoException) {
            null
        } catch (_: IOException) {
            null
        }
        if (source != null) return source
        return cacheStream(stream, checkActive)
    }

    checkActive()
    val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open document")
    return cacheStream(input, checkActive)
}

internal fun Context.openAssetByteSource(name: String, checkActive: () -> Unit): ByteSource =
    cacheStream(assets.open(name), checkActive)

private fun Context.cacheStream(input: InputStream, checkActive: () -> Unit): ByteSource {
    var remainingFile: File? = null
    var cached: RandomAccessFile? = null
    try {
        input.use { stream ->
            val cacheFile = File.createTempFile("hex-source-", ".tmp", cacheDir)
            remainingFile = cacheFile
            val file = RandomAccessFile(cacheFile, "rw")
            cached = file
            if (cacheFile.delete()) remainingFile = null
            val buffer = ByteArray(COPY_BUFFER_BYTES)
            while (true) {
                checkActive()
                val count = stream.read(buffer)
                if (count < 0) break
                if (count == 0) throw IOException("Document stream made no progress")
                file.write(buffer, 0, count)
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
    } catch (failure: Exception) {
        runCatching { cached?.close() }
        runCatching { remainingFile?.delete() }
        throw failure
    }
}
