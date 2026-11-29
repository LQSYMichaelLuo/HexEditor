package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.content.Context
import java.io.File
import kotlin.math.log10
import kotlin.math.pow

object CacheManager {

    fun getCacheSize(context: Context): Long {
        var size = getDirSize(context.cacheDir)
        context.externalCacheDir?.let { size += getDirSize(it) }
        return size
    }

    fun clearCache(context: Context): Boolean {
        var success = deleteDirContent(context.cacheDir)
        context.externalCacheDir?.let { success = deleteDirContent(it) && success }
        return success
    }

    private fun getDirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkBottomUp()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private fun deleteDirContent(dir: File?): Boolean {
        if (dir == null || !dir.exists()) return true
        var success = true
        dir.listFiles()?.forEach { file ->
            success = if (file.isDirectory) {
                deleteDirContent(file) && file.delete() && success
            } else {
                file.delete() && success
            }
        }
        return success
    }


    @SuppressLint("DefaultLocale")
    fun formatSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val group = (log10(size.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        return String.format("%.2f %s", size / 1024.0.pow(group), units[group])
    }
}