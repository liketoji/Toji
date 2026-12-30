package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.core.content.FileProvider
import com.example.core.model.ArchiveEntryInfo
import com.example.core.model.BreadcrumbSegment
import com.example.core.model.FileEntry
import com.example.core.model.FileInspection
import com.example.core.model.ProviderType
import com.example.core.model.StorageRoot
import com.example.core.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class LocalStorageProvider(
    private val context: Context
) : StorageProvider {

    val workspaceRootDir: File by lazy {
        File(context.filesDir, "TojiWorkspace").apply { mkdirs() }
    }

    val builtInRoot: StorageRoot by lazy {
        StorageRoot(
            id = LOCAL_ROOT_ID,
            label = "Toji Workspace",
            pathOrUri = workspaceRootDir.absolutePath,
            providerType = ProviderType.LOCAL,
            subtitle = "Private app storage",
            isBuiltIn = true
        )
    }

    fun ensureWorkspaceDir() {
        workspaceRootDir.mkdirs()
    }

    private fun resolveSafeFile(path: String): File {
        val candidate = File(path).canonicalFile
        val rootCanonical = workspaceRootDir.canonicalFile
        if (candidate.path != rootCanonical.path && !candidate.path.startsWith(rootCanonical.path + File.separator)) {
            throw SecurityException("Access outside Toji workspace is blocked")
        }
        return candidate
    }

    private fun toEntry(file: File, rootId: String): FileEntry {
        val isDir = file.isDirectory
        val mime = FileFormatUtils.guessMimeType(file.name, isDir)
        val kind = FileFormatUtils.classifyKind(file.name, mime, isDir)
        val childCount = if (isDir) {
            file.listFiles()?.count { !it.name.startsWith(".toji_") } ?: 0
        } else 0
        return FileEntry(
            id = file.absolutePath,
            rootId = rootId,
            providerType = ProviderType.LOCAL,
            name = file.name,
            pathOrUri = file.absolutePath,
            parentPathOrUri = file.parentFile?.absolutePath ?: workspaceRootDir.absolutePath,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else file.length(),
            lastModifiedMillis = file.lastModified(),
            mimeType = mime,
            kind = kind,
            childCount = childCount,
            canWrite = file.canWrite(),
            canRead = file.canRead()
        )
    }

    override suspend fun listChildren(root: StorageRoot, directoryPathOrUri: String): Result<List<FileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = resolveSafeFile(directoryPathOrUri)
                if (!dir.exists()) dir.mkdirs()
                dir.listFiles()
                    .orEmpty()
                    .filter { !it.name.startsWith(".toji_") }
                    .map { toEntry(it, root.id) }
            }
        }

    override suspend fun search(root: StorageRoot, directoryPathOrUri: String, query: String): Result<List<FileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val needle = query.trim().lowercase()
                val startDir = resolveSafeFile(directoryPathOrUri)
                val results = mutableListOf<FileEntry>()
                startDir.walkTopDown().maxDepth(6).forEach { file ->
                    if (file.canonicalPath != startDir.canonicalPath &&
                        !file.name.startsWith(".toji_") &&
                        file.name.lowercase().contains(needle)
                    ) {
                        results.add(toEntry(file, root.id))
                    }
                }
                results
            }
        }

    override suspend fun createFolder(root: StorageRoot, parentPathOrUri: String, name: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = FileFormatUtils.sanitizeFileName(name)
                require(clean.isNotBlank()) { "Folder name cannot be empty" }
                val parent = resolveSafeFile(parentPathOrUri)
                val target = resolveSafeFile(File(parent, clean).absolutePath)
                if (target.exists()) throw IllegalStateException("A folder named \"$clean\" already exists")
                if (!target.mkdirs()) throw IllegalStateException("Could not create folder")
                toEntry(target, root.id)
            }
        }

    override suspend fun createTextFile(
        root: StorageRoot,
        parentPathOrUri: String,
        name: String,
        content: String
    ): Result<FileEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = FileFormatUtils.sanitizeFileName(name)
            require(clean.isNotBlank()) { "File name cannot be empty" }
            val parent = resolveSafeFile(parentPathOrUri)
            val target = resolveSafeFile(File(parent, clean).absolutePath)
            if (target.exists()) throw IllegalStateException("A file named \"$clean\" already exists")
            target.writeText(content)
            toEntry(target, root.id)
        }
    }

    override suspend fun rename(root: StorageRoot, entry: FileEntry, newName: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = FileFormatUtils.sanitizeFileName(newName)
                require(clean.isNotBlank()) { "Name cannot be empty" }
                val source = resolveSafeFile(entry.pathOrUri)
                val parent = source.parentFile ?: throw IllegalStateException("Missing parent directory")
                val target = resolveSafeFile(File(parent, clean).absolutePath)
                if (target.canonicalPath == source.canonicalPath) return@runCatching toEntry(source, root.id)
                if (target.exists()) throw IllegalStateException("\"$clean\" already exists here")
                if (!source.renameTo(target)) throw IllegalStateException("Could not rename item")
                toEntry(target, root.id)
            }
        }

    override suspend fun delete(root: StorageRoot, entry: FileEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = resolveSafeFile(entry.pathOrUri)
                if (source.canonicalPath == workspaceRootDir.canonicalPath) {
                    throw SecurityException("Cannot delete workspace root")
                }
                if (!source.deleteRecursively()) {
                    throw IllegalStateException("Could not delete \"${entry.name}\"")
                }
            }
        }

    override suspend fun copy(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = resolveSafeFile(entry.pathOrUri)
                val targetDir = resolveSafeFile(targetDirPathOrUri)
                val dest = uniqueDestination(targetDir, source.name)
                if (source.isDirectory) {
                    if (dest.canonicalPath.startsWith(source.canonicalPath + File.separator)) {
                        throw IllegalArgumentException("Cannot copy a folder into itself")
                    }
                    source.copyRecursively(dest, overwrite = false)
                } else {
                    source.copyTo(dest, overwrite = false)
                }
                toEntry(dest, root.id)
            }
        }

    override suspend fun move(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = resolveSafeFile(entry.pathOrUri)
                val targetDir = resolveSafeFile(targetDirPathOrUri)
                if (source.parentFile?.canonicalPath == targetDir.canonicalPath) {
                    return@runCatching toEntry(source, root.id)
                }
                val dest = uniqueDestination(targetDir, source.name)
                if (source.isDirectory && dest.canonicalPath.startsWith(source.canonicalPath + File.separator)) {
                    throw IllegalArgumentException("Cannot move a folder into itself")
                }
                val moved = source.renameTo(dest)
                if (!moved) {
                    source.copyRecursively(dest, overwrite = false)
                    source.deleteRecursively()
                }
                toEntry(dest, root.id)
            }
        }

    private fun uniqueDestination(targetDir: File, desiredName: String): File {
        var candidate = File(targetDir, desiredName)
        if (!candidate.exists()) return candidate
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(targetDir, "${base}_copy$index$ext")
            index++
        }
        return candidate
    }

    override suspend fun readText(entry: FileEntry): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(entry.pathOrUri)
            require(file.length() <= 2 * 1024 * 1024) { "File exceeds 2 MB in-app editor limit" }
            file.readText()
        }
    }

    override suspend fun writeText(entry: FileEntry, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(entry.pathOrUri)
            file.writeText(content)
        }
    }

    override suspend fun inspect(entry: FileEntry): Result<FileInspection> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(entry.pathOrUri)
            val relativePath = file.canonicalPath
                .removePrefix(workspaceRootDir.canonicalPath)
                .ifEmpty { "/" }
            val perms = buildString {
                append(if (file.canRead()) "r" else "-")
                append(if (file.canWrite()) "w" else "-")
                append(if (file.canExecute()) "x" else "-")
            }
            val md5 = if (file.isFile && file.length() <= 50 * 1024 * 1024L) {
                HashUtils.digestStream(FileInputStream(file), "MD5")
            } else "N/A"
            val sha256 = if (file.isFile && file.length() <= 50 * 1024 * 1024L) {
                HashUtils.digestStream(FileInputStream(file), "SHA-256")
            } else "N/A"
            val countInside = if (file.isDirectory) {
                file.listFiles()?.count { !it.name.startsWith(".toji_") } ?: 0
            } else null
            FileInspection(
                entry = toEntry(file, entry.rootId),
                readablePath = "TojiWorkspace$relativePath",
                extension = FileFormatUtils.guessExtension(file.name).ifEmpty { "None" },
                permissions = perms,
                md5 = md5,
                sha256 = sha256,
                itemCountInside = countInside
            )
        }
    }

    override suspend fun buildBreadcrumbs(root: StorageRoot, currentPathOrUri: String): List<BreadcrumbSegment> {
        val rootPath = workspaceRootDir.canonicalPath
        val current = runCatching { resolveSafeFile(currentPathOrUri).canonicalPath }.getOrDefault(rootPath)
        val segments = mutableListOf(BreadcrumbSegment(root.label, rootPath))
        val rel = current.removePrefix(rootPath).trimStart(File.separatorChar)
        if (rel.isNotEmpty()) {
            var running = rootPath
            rel.split(File.separatorChar).forEach { part ->
                running = "$running${File.separator}$part"
                segments.add(BreadcrumbSegment(part, running))
            }
        }
        return segments
    }

    override suspend fun getShareUri(entry: FileEntry): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(entry.pathOrUri)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    override suspend fun listArchiveEntries(entry: FileEntry): Result<List<ArchiveEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = resolveSafeFile(entry.pathOrUri)
                ZipUtils.listEntries(FileInputStream(file))
            }
        }

    override suspend fun extractArchive(
        root: StorageRoot,
        archiveEntry: FileEntry,
        targetDirPathOrUri: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(archiveEntry.pathOrUri)
            val targetDir = resolveSafeFile(targetDirPathOrUri)
            ZipUtils.extractZip(FileInputStream(file), targetDir).getOrThrow()
        }
    }

    suspend fun compressEntries(entries: List<FileEntry>, targetDirPath: String, zipName: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanZip = FileFormatUtils.sanitizeFileName(
                    if (zipName.endsWith(".zip", ignoreCase = true)) zipName else "$zipName.zip"
                )
                val targetDir = resolveSafeFile(targetDirPath)
                val outFile = uniqueDestination(targetDir, cleanZip)
                val files = entries.map { resolveSafeFile(it.pathOrUri) }
                ZipUtils.compressFiles(files, outFile).getOrThrow()
                toEntry(outFile, LOCAL_ROOT_ID)
            }
        }

    suspend fun importFromUri(uri: Uri, targetDirPath: String, suggestedName: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = FileFormatUtils.sanitizeFileName(suggestedName.ifBlank { "imported_file" })
                val targetDir = resolveSafeFile(targetDirPath)
                val outFile = uniqueDestination(targetDir, cleanName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output, bufferSize = 8192)
                    }
                } ?: throw IllegalStateException("Could not open selected file")
                toEntry(outFile, LOCAL_ROOT_ID)
            }
        }

    override suspend fun getStorageStats(root: StorageRoot): StorageStats = withContext(Dispatchers.IO) {
        var used = 0L
        var files = 0
        var folders = 0
        workspaceRootDir.walkTopDown().forEach { f ->
            if (f.canonicalPath != workspaceRootDir.canonicalPath && !f.name.startsWith(".toji_")) {
                if (f.isDirectory) folders++ else {
                    files++
                    used += f.length()
                }
            }
        }
        val stat = runCatching { StatFs(workspaceRootDir.path) }.getOrNull()
        val total = stat?.totalBytes ?: (used + 1024L * 1024L * 1024L)
        StorageStats(
            usedBytes = used,
            totalBytes = total,
            fileCount = files,
            folderCount = folders
        )
    }

    companion object {
        const val LOCAL_ROOT_ID = "local_workspace"
    }
}
