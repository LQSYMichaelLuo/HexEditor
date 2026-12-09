package io.github.lqsymichaelluo.hexeditor.structure.template

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest

data class ManagedTemplate(
    val fileName: String,
    val template: BinaryTemplate?,
    val isBuiltIn: Boolean,
    val isModified: Boolean = false,
    val error: String? = null
)

enum class TemplateStorageIssue { NAME, EXISTS, TOO_LARGE }

class TemplateStorageException(val issue: TemplateStorageIssue) : IOException()

class TemplateRepository(context: Context) {
    private val assets = context.applicationContext.assets
    private val directory = File(context.applicationContext.filesDir, "templates")
    private val installedDefaults = context.applicationContext
        .getSharedPreferences("structure_template_defaults", Context.MODE_PRIVATE)
    val path: String get() = directory.absolutePath

    suspend fun loadAllTemplates(): List<ManagedTemplate> = inStorage {
        val bundled = bundledNames()
        val files = directory.listFiles().orEmpty().filter(File::isFile).filter { it.name.isTemplateName() }
        val fileNames = (bundled + files.map(File::getName)).distinct().sorted()
        fileNames.map { name ->
            val isBuiltIn = name in bundled
            val diskFile = File(directory, name)
            try {
                val defaults = if (isBuiltIn) readAsset(name) else null
                val raw = if (defaults != null) installedCopy(diskFile, defaults) else read(diskFile)
                ManagedTemplate(name, TemplateParser.parse(raw), isBuiltIn, defaults != null && defaults != raw)
            } catch (error: IOException) {
                ManagedTemplate(name, null, isBuiltIn, isBuiltIn, error.message ?: name)
            } catch (error: TemplateParseException) {
                ManagedTemplate(name, null, isBuiltIn, isBuiltIn, error.message ?: name)
            }
        }.sortedWith(compareBy({ !it.isBuiltIn }, { it.template?.name ?: it.fileName }))
    }

    suspend fun getRawContent(fileName: String): String = inStorage {
        val name = normalizedName(fileName)
        val file = File(directory, name)
        if (file.exists()) read(file) else readAsset(name)
    }

    suspend fun saveTemplate(fileName: String, content: String, replace: Boolean = false) = inStorage {
        val name = normalizedName(fileName)
        if (!replace && (directory.list().orEmpty().any { it.equals(name, true) } ||
                    bundledNames().any { it.equals(name, true) })) {
            throw TemplateStorageException(TemplateStorageIssue.EXISTS)
        }
        TemplateParser.parse(content)
        write(File(directory, name), content)
    }

    suspend fun readImportedContent(stream: () -> InputStream?): String = withContext(Dispatchers.IO) {
        (stream() ?: throw IOException()).use(::readText)
    }

    suspend fun resetTemplate(fileName: String) = inStorage {
        val name = normalizedName(fileName)
        val defaults = readAsset(name)
        write(File(directory, name), defaults)
        installedDefaults.edit().putString(name, digest(defaults)).apply()
    }

    suspend fun deleteTemplate(fileName: String) = inStorage {
        val name = normalizedName(fileName)
        val file = File(directory, name)
        if (name !in bundledNames() && file.exists() && !file.delete()) throw IOException()
    }

    private fun bundledNames() = assets.list("templates").orEmpty().filter { it.isTemplateName() }

    private fun readAsset(name: String) = assets.open("templates/$name").use(::readText)

    private fun read(file: File) = AtomicFile(file).openRead().use(::readText)

    private fun installedCopy(file: File, defaults: String): String {
        val local = if (file.exists()) read(file) else null
        val previousDigest = installedDefaults.getString(file.name, null)
        if (local != null && local != defaults && previousDigest != digest(local)) return local
        if (local != defaults) {
            try {
                write(file, defaults)
            } catch (_: IOException) {
                return local ?: defaults
            }
        }
        val currentDigest = digest(defaults)
        if (previousDigest != currentDigest) installedDefaults.edit().putString(file.name, currentDigest).apply()
        return defaults
    }

    private fun digest(text: String): String = Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)),
        Base64.NO_WRAP
    )

    private fun write(file: File, content: String) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(content.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: IOException) {
            atomic.failWrite(stream)
            throw error
        }
    }

    private fun readText(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > TemplateParser.MAX_TEMPLATE_BYTES - output.size()) {
                throw TemplateStorageException(TemplateStorageIssue.TOO_LARGE)
            }
            output.write(buffer, 0, count)
        }
        return try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(output.toByteArray())).toString()
        } catch (error: CharacterCodingException) {
            throw IOException("UTF-8", error)
        }
    }

    private fun normalizedName(fileName: String): String {
        val trimmed = fileName.trim()
        val name = if (trimmed.endsWith(".json", true)) trimmed else "$trimmed.json"
        if (!name.isTemplateName()) throw TemplateStorageException(TemplateStorageIssue.NAME)
        return name
    }

    private fun String.isTemplateName() =
        length <= 128 && endsWith(".json", true) && namePattern.matches(dropLast(5))

    private suspend fun <T> inStorage(action: () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock { action() }
    }

    private companion object {
        val lock = Mutex()
        val namePattern = Regex("""[\p{L}\p{N}_-][\p{L}\p{N}_. -]*""")
    }
}
