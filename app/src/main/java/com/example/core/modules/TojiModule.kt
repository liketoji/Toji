package com.example.core.modules

import com.example.core.model.FileEntry
import com.example.core.model.FileKind

enum class ModuleCategory(val label: String, val tagline: String) {
    ACCESS("Access", "Connect local storage, folders, and media"),
    EDIT("Edit", "Create, transform, compress, and modify files"),
    STANDARD("Standard", "Navigation, search, pins, and file inspection")
}

enum class ModuleCapability(val label: String) {
    LOCAL_BROWSE("Browse"),
    SAF_MOUNT("External Folders"),
    MEDIA_PREVIEW("Image Viewer"),
    FILE_OPS("Copy / Move / Delete"),
    SEARCH_FILTER("Search & Filter"),
    BOOKMARKS_RECENTS("Pins & Recents"),
    TEXT_EDIT("Text Editor"),
    ARCHIVE_ZIP("ZIP Engine"),
    FILE_INSPECT("MD5 / SHA-256"),
    BATCH_RENAME("Batch Rename")
}

enum class ModuleIconKey {
    STORAGE,
    FOLDER_OPEN,
    IMAGE,
    FILES,
    SEARCH,
    BOOKMARK,
    CODE,
    ARCHIVE,
    INFO,
    DRIVE_FILE_RENAME
}

interface TojiModule {
    val id: String
    val title: String
    val shortDescription: String
    val category: ModuleCategory
    val iconKey: ModuleIconKey
    val capability: ModuleCapability
    val isCore: Boolean
    val defaultEnabled: Boolean
    val version: String
    val author: String
    val sourceLabel: String

    fun supportsFile(entry: FileEntry): Boolean = true
}

data class RegisteredModuleState(
    val module: TojiModule,
    val isInstalled: Boolean,
    val sourceUrl: String? = null
)

object ModuleIds {
    const val LOCAL_ACCESS = "access.local_workspace"
    const val SAF_MOUNT = "access.saf_mount"
    const val IMAGE_VIEWER = "access.image_viewer"
    const val STANDARD_OPS = "standard.file_ops"
    const val SEARCH_FILTER = "standard.search_filter"
    const val BOOKMARKS_RECENTS = "standard.bookmarks_recents"
    const val INSPECTOR_HASH = "standard.inspector_hash"
    const val TEXT_EDITOR = "edit.text_editor"
    const val ARCHIVE_ZIP = "edit.archive_zip"
    const val BATCH_RENAME = "edit.batch_rename"
}

private data class BuiltInModule(
    override val id: String,
    override val title: String,
    override val shortDescription: String,
    override val category: ModuleCategory,
    override val iconKey: ModuleIconKey,
    override val capability: ModuleCapability,
    override val isCore: Boolean = false,
    override val defaultEnabled: Boolean = false,
    override val version: String = "1.0",
    override val author: String = "Toji",
    override val sourceLabel: String = "Catalog",
    private val predicate: (FileEntry) -> Boolean = { true }
) : TojiModule {
    override fun supportsFile(entry: FileEntry): Boolean = predicate(entry)
}

/**
 * Barebone registry: zero modules are installed or enabled by default.
 * Users explicitly choose modules online or activate them from a GitHub JSON manifest.
 */
object ModuleRegistry {
    val modules: List<TojiModule> = listOf(
        BuiltInModule(
            id = ModuleIds.LOCAL_ACCESS,
            title = "Local Workspace",
            shortDescription = "Private sandboxed file storage inside Toji with zero extra permissions.",
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.STORAGE,
            capability = ModuleCapability.LOCAL_BROWSE
        ),
        BuiltInModule(
            id = ModuleIds.SAF_MOUNT,
            title = "External Folder Mount",
            shortDescription = "Connect any device folder safely using Android's Storage Access Framework.",
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.FOLDER_OPEN,
            capability = ModuleCapability.SAF_MOUNT
        ),
        BuiltInModule(
            id = ModuleIds.IMAGE_VIEWER,
            title = "Image Previewer",
            shortDescription = "In-app image viewer with pinch-to-zoom, pan controls, and metadata footer.",
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.IMAGE,
            capability = ModuleCapability.MEDIA_PREVIEW,
            predicate = { !it.isDirectory && it.kind == FileKind.IMAGE }
        ),
        BuiltInModule(
            id = ModuleIds.STANDARD_OPS,
            title = "Standard File Ops",
            shortDescription = "Create folders & notes, rename, copy, move, share, and safely delete files.",
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.FILES,
            capability = ModuleCapability.FILE_OPS
        ),
        BuiltInModule(
            id = ModuleIds.SEARCH_FILTER,
            title = "Search & Smart Filter",
            shortDescription = "Recursive folder search, type filter chips, and sorting controls.",
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.SEARCH,
            capability = ModuleCapability.SEARCH_FILTER
        ),
        BuiltInModule(
            id = ModuleIds.BOOKMARKS_RECENTS,
            title = "Pins & Recents",
            shortDescription = "Pin favorite folders and keep local history of recently opened files.",
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.BOOKMARK,
            capability = ModuleCapability.BOOKMARKS_RECENTS
        ),
        BuiltInModule(
            id = ModuleIds.INSPECTOR_HASH,
            title = "Inspector & Checksum",
            shortDescription = "View exact bytes, MIME type, access flags, and real MD5 & SHA-256 hashes.",
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.INFO,
            capability = ModuleCapability.FILE_INSPECT
        ),
        BuiltInModule(
            id = ModuleIds.TEXT_EDITOR,
            title = "Text & Code Editor",
            shortDescription = "Edit .txt, .md, .json, .xml, and code files with line numbers, undo, and find.",
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.CODE,
            capability = ModuleCapability.TEXT_EDIT,
            predicate = { !it.isDirectory && it.kind == FileKind.TEXT }
        ),
        BuiltInModule(
            id = ModuleIds.ARCHIVE_ZIP,
            title = "Archive Studio (ZIP)",
            shortDescription = "Compress selected files into .zip archives, peek inside, and extract safely.",
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.ARCHIVE,
            capability = ModuleCapability.ARCHIVE_ZIP,
            predicate = { !it.isDirectory && it.kind == FileKind.ARCHIVE }
        ),
        BuiltInModule(
            id = ModuleIds.BATCH_RENAME,
            title = "Batch Renamer",
            shortDescription = "Rename multiple files at once with prefix, suffix, replace, and numbering.",
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.DRIVE_FILE_RENAME,
            capability = ModuleCapability.BATCH_RENAME
        )
    )

    fun byId(id: String): TojiModule? = modules.find { it.id == id }
}
