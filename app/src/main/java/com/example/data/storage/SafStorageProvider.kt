package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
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
import java.io.FileOutputStream

class SafStorageProvider(
    private val context: Context
) : StorageProvider {

    private val resolver = context.contentResolver

    private fun rootDocUri(treeUri: Uri): Uri {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    }

    private fun docIdFrom(treeUri: Uri, pathOrUri: String): String {
        val uri = Uri.parse(pathOrUri)
        return if (DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.getDocumentId(uri)
        } else {
            DocumentsContract.getTreeDocumentId(treeUri)
        }
    }

    override suspend fun listChildren(root: StorageRoot, directoryPathOrUri: String): Result<List<FileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val treeUri = Uri.parse(root.pathOrUri)
                val parentDocId = docIdFrom(treeUri, directoryPathOrUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_FLAGS
                )
                val list = mutableListOf<FileEntry>()
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: "Unnamed"
                        val mime = cursor.getString(2) ?: "application/octet-stream"
                        val size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                        val modified = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                        val flags = if (cursor.isNull(5)) 0 else cursor.getInt(5)
                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                        val kind = FileFormatUtils.classifyKind(name, mime, isDir)
                        val canWrite = (flags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0 ||
                            (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0
                        list.add(
                            FileEntry(
                                id = docUri,
                                rootId = root.id,
                                providerType = ProviderType.SAF,
                                name = name,
                                pathOrUri = docUri,
                                parentPathOrUri = directoryPathOrUri,
                                isDirectory = isDir,
                                sizeBytes = if (isDir) 0L else size,
                                lastModifiedMillis = modified,
                                mimeType = mime,
                                kind = kind,
                                canWrite = canWrite,
                                canRead = true
                            )
                        )
                    }
                }
                list
            }
        }

    override suspend fun search(root: StorageRoot, directoryPathOrUri: String, query: String): Result<List<FileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val needle = query.trim().lowercase()
                val matches = mutableListOf<FileEntry>()
                suspend fun walk(dirUri: String, depth: Int) {
                    if (depth > 3) return
                    val children = listChildren(root, dirUri).getOrDefault(emptyList())
                    for (item in children) {
                        if (item.name.lowercase().contains(needle)) {
                            matches.add(item)
                        }
                        if (item.isDirectory) {
                            walk(item.pathOrUri, depth + 1)
                        }
                    }
                }
                walk(directoryPathOrUri, 0)
                matches
            }
        }

    override suspend fun createFolder(root: StorageRoot, parentPathOrUri: String, name: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val treeUri = Uri.parse(root.pathOrUri)
                val parentDocId = docIdFrom(treeUri, parentPathOrUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val clean = FileFormatUtils.sanitizeFileName(name)
                val created = DocumentsContract.createDocument(
                    resolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    clean
                ) ?: throw IllegalStateException("Could not create folder in mounted directory")
                FileEntry(
                    id = created.toString(),
                    rootId = root.id,
                    providerType = ProviderType.SAF,
                    name = clean,
                    pathOrUri = created.toString(),
                    parentPathOrUri = parentPathOrUri,
                    isDirectory = true,
                    sizeBytes = 0L,
                    lastModifiedMillis = System.currentTimeMillis(),
                    mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                    kind = FileFormatUtils.classifyKind(clean, DocumentsContract.Document.MIME_TYPE_DIR, true)
                )
            }
        }

    override suspend fun createTextFile(
        root: StorageRoot,
        parentPathOrUri: String,
        name: String,
        content: String
    ): Result<FileEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(root.pathOrUri)
            val parentDocId = docIdFrom(treeUri, parentPathOrUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val clean = FileFormatUtils.sanitizeFileName(name)
            val mime = FileFormatUtils.guessMimeType(clean, false)
            val created = DocumentsContract.createDocument(resolver, parentUri, mime, clean)
                ?: throw IllegalStateException("Could not create file in mounted directory")
            if (content.isNotEmpty()) {
                resolver.openOutputStream(created, "wt")?.use { it.write(content.toByteArray()) }
            }
            FileEntry(
                id = created.toString(),
                rootId = root.id,
                providerType = ProviderType.SAF,
                name = clean,
                pathOrUri = created.toString(),
                parentPathOrUri = parentPathOrUri,
                isDirectory = false,
                sizeBytes = content.toByteArray().size.toLong(),
                lastModifiedMillis = System.currentTimeMillis(),
                mimeType = mime,
                kind = FileFormatUtils.classifyKind(clean, mime, false)
            )
        }
    }

    override suspend fun rename(root: StorageRoot, entry: FileEntry, newName: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = FileFormatUtils.sanitizeFileName(newName)
                val renamedUri = DocumentsContract.renameDocument(resolver, Uri.parse(entry.pathOrUri), clean)
                    ?: throw IllegalStateException("Could not rename item")
                val mime = FileFormatUtils.guessMimeType(clean, entry.isDirectory)
                entry.copy(
                    id = renamedUri.toString(),
                    name = clean,
                    pathOrUri = renamedUri.toString(),
                    mimeType = mime,
                    kind = FileFormatUtils.classifyKind(clean, mime, entry.isDirectory),
                    lastModifiedMillis = System.currentTimeMillis()
                )
            }
        }

    override suspend fun delete(root: StorageRoot, entry: FileEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val deleted = DocumentsContract.deleteDocument(resolver, Uri.parse(entry.pathOrUri))
                if (!deleted) throw IllegalStateException("Could not delete \"${entry.name}\"")
            }
        }

    override suspend fun copy(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(!entry.isDirectory) { "Folder copy inside mounted storage is not supported yet" }
                val treeUri = Uri.parse(root.pathOrUri)
                val parentDocId = docIdFrom(treeUri, targetDirPathOrUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val destUri = DocumentsContract.createDocument(resolver, parentUri, entry.mimeType, entry.name)
                    ?: throw IllegalStateException("Could not create copy target")
                resolver.openInputStream(Uri.parse(entry.pathOrUri))?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output, bufferSize = 8192)
                    }
                } ?: throw IllegalStateException("Could not read source file")
                entry.copy(
                    id = destUri.toString(),
                    pathOrUri = destUri.toString(),
                    parentPathOrUri = targetDirPathOrUri,
                    lastModifiedMillis = System.currentTimeMillis()
                )
            }
        }

    override suspend fun move(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val copied = copy(root, entry, targetDirPathOrUri).getOrThrow()
                delete(root, entry).getOrThrow()
                copied
            }
        }

    override suspend fun readText(entry: FileEntry): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(entry.sizeBytes <= 2 * 1024 * 1024) { "File exceeds 2 MB in-app editor limit" }
            resolver.openInputStream(Uri.parse(entry.pathOrUri))?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("Could not read file")
        }
    }

    override suspend fun writeText(entry: FileEntry, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openOutputStream(Uri.parse(entry.pathOrUri), "wt")?.use {
                it.write(content.toByteArray())
            } ?: throw IllegalStateException("Could not write file")
        }
    }

    override suspend fun inspect(entry: FileEntry): Result<FileInspection> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(entry.pathOrUri)
            val md5 = if (!entry.isDirectory && entry.sizeBytes <= 50 * 1024 * 1024L) {
                resolver.openInputStream(uri)?.let { HashUtils.digestStream(it, "MD5") } ?: "N/A"
            } else "N/A"
            val sha256 = if (!entry.isDirectory && entry.sizeBytes <= 50 * 1024 * 1024L) {
                resolver.openInputStream(uri)?.let { HashUtils.digestStream(it, "SHA-256") } ?: "N/A"
            } else "N/A"
            FileInspection(
                entry = entry,
                readablePath = Uri.decode(entry.pathOrUri),
                extension = FileFormatUtils.guessExtension(entry.name).ifEmpty { "None" },
                permissions = if (entry.canWrite) "rw-" else "r--",
                md5 = md5,
                sha256 = sha256
            )
        }
    }

    override suspend fun buildBreadcrumbs(root: StorageRoot, currentPathOrUri: String): List<BreadcrumbSegment> {
        val treeUri = Uri.parse(root.pathOrUri)
        val rootDoc = rootDocUri(treeUri).toString()
        if (currentPathOrUri == root.pathOrUri || currentPathOrUri == rootDoc) {
            return listOf(BreadcrumbSegment(root.label, rootDoc))
        }
        val docName = Uri.parse(currentPathOrUri).displayFolderName()
        return listOf(
            BreadcrumbSegment(root.label, rootDoc),
            BreadcrumbSegment(docName, currentPathOrUri)
        )
    }

    override suspend fun getShareUri(entry: FileEntry): Uri? = Uri.parse(entry.pathOrUri)

    override suspend fun listArchiveEntries(entry: FileEntry): Result<List<ArchiveEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                resolver.openInputStream(Uri.parse(entry.pathOrUri))?.use { ZipUtils.listEntries(it) }
                    ?: throw IllegalStateException("Could not open archive")
            }
        }

    override suspend fun extractArchive(
        root: StorageRoot,
        archiveEntry: FileEntry,
        targetDirPathOrUri: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val tempDir = File(context.cacheDir, "saf_unzip_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val count = resolver.openInputStream(Uri.parse(archiveEntry.pathOrUri))?.use {
                    ZipUtils.extractZip(it, tempDir).getOrThrow()
                } ?: throw IllegalStateException("Could not open archive")
                val treeUri = Uri.parse(root.pathOrUri)
                val targetDocId = docIdFrom(treeUri, targetDirPathOrUri)
                val targetUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDocId)
                tempDir.listFiles().orEmpty().forEach { child ->
                    if (child.isFile) {
                        val mime = FileFormatUtils.guessMimeType(child.name, false)
                        val outUri = DocumentsContract.createDocument(resolver, targetUri, mime, child.name)
                        if (outUri != null) {
                            child.inputStream().use { inp ->
                                resolver.openOutputStream(outUri)?.use { out -> inp.copyTo(out) }
                            }
                        }
                    }
                }
                count
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    suspend fun importUriToSaf(sourceUri: Uri, root: StorageRoot, targetDirUri: String, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val treeUri = Uri.parse(root.pathOrUri)
                val parentDocId = docIdFrom(treeUri, targetDirUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val clean = FileFormatUtils.sanitizeFileName(name)
                val mime = FileFormatUtils.guessMimeType(clean, false)
                val destUri = DocumentsContract.createDocument(resolver, parentUri, mime, clean)
                    ?: throw IllegalStateException("Could not create destination file")
                resolver.openInputStream(sourceUri)?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("Could not read imported file")
                Unit
            }
        }

    fun getRootDocumentUriString(treeUriString: String): String =
        rootDocUri(Uri.parse(treeUriString)).toString()

    override suspend fun getStorageStats(root: StorageRoot): StorageStats = withContext(Dispatchers.IO) {
        val items = listChildren(root, getRootDocumentUriString(root.pathOrUri)).getOrDefault(emptyList())
        StorageStats(
            usedBytes = items.filter { !it.isDirectory }.sumOf { it.sizeBytes },
            totalBytes = 0L,
            fileCount = items.count { !it.isDirectory },
            folderCount = items.count { it.isDirectory }
        )
    }

    @Suppress("unused")
    private fun copyStreamToFile(uri: Uri, dest: File) {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
    }
}
