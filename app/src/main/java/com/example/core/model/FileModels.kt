package com.example.core.model

enum class ProviderType {
    LOCAL,
    SAF
}

data class StorageRoot(
    val id: String,
    val label: String,
    val pathOrUri: String,
    val providerType: ProviderType,
    val subtitle: String,
    val isBuiltIn: Boolean = false
)

enum class FileKind(val label: String) {
    FOLDER("Folders"),
    TEXT("Text & Code"),
    IMAGE("Images"),
    ARCHIVE("Archives"),
    AUDIO("Audio"),
    VIDEO("Video"),
    DOCUMENT("Documents"),
    OTHER("Other")
}

data class FileEntry(
    val id: String,
    val rootId: String,
    val providerType: ProviderType,
    val name: String,
    val pathOrUri: String,
    val parentPathOrUri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String,
    val kind: FileKind,
    val childCount: Int = 0,
    val canWrite: Boolean = true,
    val canRead: Boolean = true
)

enum class FileSortOption(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    DATE_DESC("Newest first"),
    SIZE_DESC("Largest first"),
    TYPE("File type")
}

enum class FileFilter(val label: String, val kind: FileKind?) {
    ALL("All", null),
    FOLDERS("Folders", FileKind.FOLDER),
    TEXT("Text", FileKind.TEXT),
    IMAGES("Images", FileKind.IMAGE),
    ARCHIVES("Archives", FileKind.ARCHIVE),
    OTHER("Other", FileKind.OTHER)
}

enum class ClipboardMode {
    COPY,
    MOVE
}

data class ClipboardState(
    val mode: ClipboardMode,
    val items: List<FileEntry>
)

data class ArchiveEntryInfo(
    val entryPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedBytes: Long
)

data class FileInspection(
    val entry: FileEntry,
    val readablePath: String,
    val extension: String,
    val permissions: String,
    val md5: String,
    val sha256: String,
    val itemCountInside: Int? = null
)

data class BatchRenameRule(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1,
    val keepExtension: Boolean = true
)

data class BatchRenamePreview(
    val entry: FileEntry,
    val proposedName: String,
    val hasChanged: Boolean,
    val isValid: Boolean
)

data class BreadcrumbSegment(
    val label: String,
    val pathOrUri: String
)

data class StorageStats(
    val usedBytes: Long,
    val totalBytes: Long,
    val fileCount: Int,
    val folderCount: Int
)
