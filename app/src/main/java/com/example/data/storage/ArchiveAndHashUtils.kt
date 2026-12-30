package com.example.data.storage

import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.core.model.ArchiveEntryInfo
import com.example.core.model.BatchRenamePreview
import com.example.core.model.BatchRenameRule
import com.example.core.model.FileEntry
import com.example.core.model.FileKind
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object FileFormatUtils {
    private val textExtensions = setOf(
        "txt", "md", "markdown", "json", "xml", "csv", "tsv", "log",
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "html",
        "htm", "css", "scss", "yaml", "yml", "toml", "ini", "cfg",
        "conf", "properties", "sh", "bash", "sql", "gradle", "gitignore"
    )
    private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic")
    private val archiveExtensions = setOf("zip", "jar", "cbz")
    private val audioExtensions = setOf("mp3", "wav", "m4a", "ogg", "flac", "aac")
    private val videoExtensions = setOf("mp4", "mkv", "mov", "webm", "avi")
    private val documentExtensions = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub")

    fun guessExtension(name: String): String {
        val idx = name.lastIndexOf('.')
        if (idx <= 0 || idx == name.lastIndex) return ""
        return name.substring(idx + 1).lowercase(Locale.ROOT)
    }

    fun guessMimeType(name: String, isDirectory: Boolean): String {
        if (isDirectory) return "vnd.android.document/directory"
        val ext = guessExtension(name)
        if (ext.isEmpty()) return "application/octet-stream"
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        return when (ext) {
            "md", "markdown", "kt", "kts", "py", "toml", "yaml", "yml", "ini", "cfg", "log" -> "text/plain"
            "json" -> "application/json"
            "xml" -> "text/xml"
            "csv" -> "text/csv"
            else -> "application/octet-stream"
        }
    }

    fun classifyKind(name: String, mimeType: String, isDirectory: Boolean): FileKind {
        if (isDirectory) return FileKind.FOLDER
        val ext = guessExtension(name)
        return when {
            ext in imageExtensions || mimeType.startsWith("image/") -> FileKind.IMAGE
            ext in archiveExtensions || mimeType == "application/zip" -> FileKind.ARCHIVE
            ext in textExtensions || mimeType.startsWith("text/") || mimeType == "application/json" -> FileKind.TEXT
            ext in audioExtensions || mimeType.startsWith("audio/") -> FileKind.AUDIO
            ext in videoExtensions || mimeType.startsWith("video/") -> FileKind.VIDEO
            ext in documentExtensions || mimeType == "application/pdf" -> FileKind.DOCUMENT
            else -> FileKind.OTHER
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "—"
        if (bytes < 1024) return "$bytes B"
        val df = DecimalFormat("0.#")
        val kb = bytes / 1024.0
        if (kb < 1024) return "${df.format(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024) return "${df.format(mb)} MB"
        val gb = mb / 1024.0
        return "${df.format(gb)} GB"
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        val now = System.currentTimeMillis()
        val diff = now - millis
        val dayMs = 86_400_000L
        return when {
            diff in 0 until 60_000L -> "Just now"
            diff in 0 until 3_600_000L -> "${diff / 60_000L}m ago"
            diff in 0 until dayMs -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
            diff in 0 until (dayMs * 7) -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(millis))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatFullDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("MMM d, yyyy • HH:mm:ss", Locale.getDefault()).format(Date(millis))
    }

    fun sanitizeFileName(name: String): String {
        return name.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
    }
}

object HashUtils {
    fun digestStream(input: InputStream, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        val buffer = ByteArray(8192)
        input.use { stream ->
            var read = stream.read(buffer)
            while (read != -1) {
                md.update(buffer, 0, read)
                read = stream.read(buffer)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

object ZipUtils {
    fun compressFiles(sources: List<File>, outputZip: File): Result<File> = runCatching {
        outputZip.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZip))).use { zos ->
            sources.forEach { source ->
                if (source.exists()) {
                    addFileToZip(zos, source, source.name)
                }
            }
        }
        outputZip
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        if (file.isDirectory) {
            val dirName = if (entryName.endsWith("/")) entryName else "$entryName/"
            val children = file.listFiles().orEmpty()
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry(dirName))
                zos.closeEntry()
            } else {
                children.forEach { child ->
                    addFileToZip(zos, child, "$dirName${child.name}")
                }
            }
        } else {
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { bis ->
                bis.copyTo(zos, bufferSize = 8192)
            }
            zos.closeEntry()
        }
    }

    fun listEntries(input: InputStream): List<ArchiveEntryInfo> {
        val entries = mutableListOf<ArchiveEntryInfo>()
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(
                    ArchiveEntryInfo(
                        entryPath = entry.name,
                        isDirectory = entry.isDirectory,
                        sizeBytes = if (entry.size >= 0) entry.size else 0L,
                        compressedBytes = if (entry.compressedSize >= 0) entry.compressedSize else 0L
                    )
                )
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    fun extractZip(input: InputStream, targetDir: File): Result<Int> = runCatching {
        targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalPath + File.separator
        var extractedCount = 0
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                val canonicalOut = outFile.canonicalPath
                if (!canonicalOut.startsWith(canonicalTarget) && canonicalOut != targetDir.canonicalPath) {
                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                        zis.copyTo(bos, bufferSize = 8192)
                    }
                    extractedCount++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        extractedCount
    }
}

object BatchRenameEngine {
    fun buildPreviews(entries: List<FileEntry>, rule: BatchRenameRule): List<BatchRenamePreview> {
        return entries.mapIndexed { index, entry ->
            val originalName = entry.name
            val dotIndex = if (!entry.isDirectory && rule.keepExtension) {
                originalName.lastIndexOf('.')
            } else -1
            val base = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
            val ext = if (dotIndex > 0) originalName.substring(dotIndex) else ""

            var transformed = base
            if (rule.findText.isNotEmpty()) {
                transformed = transformed.replace(rule.findText, rule.replaceText, ignoreCase = false)
            }
            val seq = if (rule.addNumbering) {
                "_%02d".format(rule.startNumber + index)
            } else ""
            val proposed = FileFormatUtils.sanitizeFileName(
                "${rule.prefix}${transformed}${rule.suffix}${seq}${ext}"
            )
            BatchRenamePreview(
                entry = entry,
                proposedName = proposed,
                hasChanged = proposed != originalName,
                isValid = proposed.isNotBlank() && !proposed.contains('/')
            )
        }
    }
}

fun Uri.displayFolderName(): String {
    val last = lastPathSegment ?: return "Mounted Folder"
    val afterColon = last.substringAfter(':', last)
    return afterColon.substringAfterLast('/').ifBlank { "Mounted Folder" }
}
