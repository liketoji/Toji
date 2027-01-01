package com.example.core.modules

import com.example.core.model.FileEntry
import com.example.core.model.FileKind

enum class ModuleTier(val label: String, val rank: Int, val tagline: String) {
    CORE("Core", 0, "Essential storage, safe access & file operations"),
    UTILITY("Utility", 1, "Everyday editing, media previews, ZIP & checksums"),
    GOLD("Gold", 2, "PDF reading, media playback, conversion & diff"),
    PRO("Pro", 3, "Binary hex, Markdown preview, SQLite & regex"),
    INDUSTRY("Industry", 4, "Sandboxed HTML/JS runner & data format studio")
}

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
    BATCH_RENAME("Batch Rename"),
    PDF_READ("PDF Reader"),
    MEDIA_PLAY("Media Player"),
    IMAGE_CONVERT("Image Converter"),
    TEXT_DIFF("Text Diff"),
    HEX_VIEW("Hex Viewer"),
    MARKDOWN_PREVIEW("Markdown Preview"),
    SQLITE_VIEW("SQLite Viewer"),
    REGEX_LAB("Regex Lab"),
    HTML_SANDBOX("HTML/JS Runner"),
    DATA_STUDIO("JSON / CSV Studio")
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
    DRIVE_FILE_RENAME,
    PDF,
    MEDIA,
    CONVERT,
    DIFF,
    HEX,
    MARKDOWN,
    DATABASE,
    REGEX,
    HTML_RUNNER,
    DATA_STUDIO
}

interface TojiModule {
    val id: String
    val title: String
    val shortDescription: String
    val tier: ModuleTier
    val category: ModuleCategory
    val iconKey: ModuleIconKey
    val capability: ModuleCapability
    val isCore: Boolean
    val defaultEnabled: Boolean
    val version: String
    val author: String
    val sourceLabel: String
    val isStandaloneTool: Boolean

    fun supportsFile(entry: FileEntry): Boolean = true
}

data class RegisteredModuleState(
    val module: TojiModule,
    val isInstalled: Boolean,
    val sourceUrl: String? = null
)

object ModuleIds {
    // Core (5)
    const val LOCAL_ACCESS = "access.local_workspace"
    const val SAF_MOUNT = "access.saf_mount"
    const val STANDARD_OPS = "standard.file_ops"
    const val SEARCH_FILTER = "standard.search_filter"
    const val BOOKMARKS_RECENTS = "standard.bookmarks_recents"

    // Utility (5)
    const val IMAGE_VIEWER = "access.image_viewer"
    const val TEXT_EDITOR = "edit.text_editor"
    const val ARCHIVE_ZIP = "edit.archive_zip"
    const val INSPECTOR_HASH = "standard.inspector_hash"
    const val BATCH_RENAME = "edit.batch_rename"

    // Gold (4)
    const val PDF_VIEWER = "gold.pdf_viewer"
    const val MEDIA_PLAYER = "gold.media_player"
    const val IMAGE_CONVERTER = "gold.image_converter"
    const val TEXT_DIFF = "gold.text_diff"

    // Pro (4)
    const val HEX_VIEWER = "pro.hex_viewer"
    const val MARKDOWN_STUDIO = "pro.markdown_studio"
    const val SQLITE_VIEWER = "pro.sqlite_viewer"
    const val REGEX_LAB = "pro.regex_lab"

    // Industry (2)
    const val HTML_SANDBOX = "industry.html_sandbox"
    const val DATA_CONVERTER = "industry.data_converter"
}

private data class BuiltInModule(
    override val id: String,
    override val title: String,
    override val shortDescription: String,
    override val tier: ModuleTier,
    override val category: ModuleCategory,
    override val iconKey: ModuleIconKey,
    override val capability: ModuleCapability,
    override val isCore: Boolean = false,
    override val defaultEnabled: Boolean = false,
    override val version: String = "1.0.0",
    override val author: String = "Toji",
    override val sourceLabel: String = "Offline Engine",
    override val isStandaloneTool: Boolean = false,
    private val predicate: (FileEntry) -> Boolean = { true }
) : TojiModule {
    override fun supportsFile(entry: FileEntry): Boolean = predicate(entry)
}

/**
 * Pure barebone registry: zero modules are pre-installed by default.
 * All 20 engines are compiled inside the signed APK and work 100% offline once unlocked
 * via Fetch Modules (online) or Load from Storage (offline JSON).
 */
object ModuleRegistry {
    val modules: List<TojiModule> = listOf(
        // --- CORE (5) ---
        BuiltInModule(
            id = ModuleIds.LOCAL_ACCESS,
            title = "Local Workspace",
            shortDescription = "Private sandboxed file storage inside Toji with zero extra permissions.",
            tier = ModuleTier.CORE,
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.STORAGE,
            capability = ModuleCapability.LOCAL_BROWSE
        ),
        BuiltInModule(
            id = ModuleIds.SAF_MOUNT,
            title = "External Folder Mount",
            shortDescription = "Connect real device folders safely using guided Storage Access Framework.",
            tier = ModuleTier.CORE,
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.FOLDER_OPEN,
            capability = ModuleCapability.SAF_MOUNT
        ),
        BuiltInModule(
            id = ModuleIds.STANDARD_OPS,
            title = "Standard File Ops",
            shortDescription = "Create folders & notes, rename, copy, move, share, and safely delete files.",
            tier = ModuleTier.CORE,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.FILES,
            capability = ModuleCapability.FILE_OPS
        ),
        BuiltInModule(
            id = ModuleIds.SEARCH_FILTER,
            title = "Search & Smart Filter",
            shortDescription = "Recursive folder search, type filter chips, and sorting controls.",
            tier = ModuleTier.CORE,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.SEARCH,
            capability = ModuleCapability.SEARCH_FILTER
        ),
        BuiltInModule(
            id = ModuleIds.BOOKMARKS_RECENTS,
            title = "Pins & Recents",
            shortDescription = "Pin favorite folders and keep offline history of recently opened files.",
            tier = ModuleTier.CORE,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.BOOKMARK,
            capability = ModuleCapability.BOOKMARKS_RECENTS
        ),

        // --- UTILITY (5) ---
        BuiltInModule(
            id = ModuleIds.IMAGE_VIEWER,
            title = "Image Previewer",
            shortDescription = "Offline image viewer with pinch-to-zoom, pan controls, and metadata footer.",
            tier = ModuleTier.UTILITY,
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.IMAGE,
            capability = ModuleCapability.MEDIA_PREVIEW,
            predicate = { !it.isDirectory && it.kind == FileKind.IMAGE }
        ),
        BuiltInModule(
            id = ModuleIds.TEXT_EDITOR,
            title = "Text & Code Editor",
            shortDescription = "Edit notes, JSON, XML, Markdown & source code with line numbers, undo & find.",
            tier = ModuleTier.UTILITY,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.CODE,
            capability = ModuleCapability.TEXT_EDIT,
            predicate = { !it.isDirectory && it.kind == FileKind.TEXT }
        ),
        BuiltInModule(
            id = ModuleIds.ARCHIVE_ZIP,
            title = "Archive Studio (ZIP)",
            shortDescription = "Compress files into .zip archives, peek inside, and extract safely offline.",
            tier = ModuleTier.UTILITY,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.ARCHIVE,
            capability = ModuleCapability.ARCHIVE_ZIP,
            predicate = { !it.isDirectory && it.kind == FileKind.ARCHIVE }
        ),
        BuiltInModule(
            id = ModuleIds.INSPECTOR_HASH,
            title = "Inspector & Checksum",
            shortDescription = "Exact bytes, MIME type, access flags, and real MD5 & SHA-256 verification.",
            tier = ModuleTier.UTILITY,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.INFO,
            capability = ModuleCapability.FILE_INSPECT
        ),
        BuiltInModule(
            id = ModuleIds.BATCH_RENAME,
            title = "Batch Renamer",
            shortDescription = "Rename multiple files at once with prefix, suffix, replace & sequence numbers.",
            tier = ModuleTier.UTILITY,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.DRIVE_FILE_RENAME,
            capability = ModuleCapability.BATCH_RENAME
        ),

        // --- GOLD (4) ---
        BuiltInModule(
            id = ModuleIds.PDF_VIEWER,
            title = "PDF Reader",
            shortDescription = "Native offline PDF viewer with crisp page rendering, pager & zoom controls.",
            tier = ModuleTier.GOLD,
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.PDF,
            capability = ModuleCapability.PDF_READ,
            predicate = { !it.isDirectory && it.name.endsWith(".pdf", ignoreCase = true) }
        ),
        BuiltInModule(
            id = ModuleIds.MEDIA_PLAYER,
            title = "Audio & Video Player",
            shortDescription = "Play local music, voice notes, and video files offline with seek & duration bar.",
            tier = ModuleTier.GOLD,
            category = ModuleCategory.ACCESS,
            iconKey = ModuleIconKey.MEDIA,
            capability = ModuleCapability.MEDIA_PLAY,
            predicate = { !it.isDirectory && (it.kind == FileKind.AUDIO || it.kind == FileKind.VIDEO) }
        ),
        BuiltInModule(
            id = ModuleIds.IMAGE_CONVERTER,
            title = "Image Converter",
            shortDescription = "Convert images between PNG, JPEG & WebP offline with quality & resize sliders.",
            tier = ModuleTier.GOLD,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.CONVERT,
            capability = ModuleCapability.IMAGE_CONVERT,
            isStandaloneTool = true,
            predicate = { !it.isDirectory && it.kind == FileKind.IMAGE }
        ),
        BuiltInModule(
            id = ModuleIds.TEXT_DIFF,
            title = "Text & File Diff",
            shortDescription = "Compare two snippets or files side-by-side to spot added & removed lines.",
            tier = ModuleTier.GOLD,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.DIFF,
            capability = ModuleCapability.TEXT_DIFF,
            isStandaloneTool = true
        ),

        // --- PRO (4) ---
        BuiltInModule(
            id = ModuleIds.HEX_VIEWER,
            title = "Hex & Binary Inspector",
            shortDescription = "Inspect raw file bytes with offset columns, hexadecimal dump & ASCII preview.",
            tier = ModuleTier.PRO,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.HEX,
            capability = ModuleCapability.HEX_VIEW,
            predicate = { !it.isDirectory }
        ),
        BuiltInModule(
            id = ModuleIds.MARKDOWN_STUDIO,
            title = "Markdown Live Preview",
            shortDescription = "Render .md headings, lists, checkboxes, quotes & code blocks 100% offline.",
            tier = ModuleTier.PRO,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.MARKDOWN,
            capability = ModuleCapability.MARKDOWN_PREVIEW,
            isStandaloneTool = true,
            predicate = { !it.isDirectory && (it.name.endsWith(".md", true) || it.name.endsWith(".markdown", true)) }
        ),
        BuiltInModule(
            id = ModuleIds.SQLITE_VIEWER,
            title = "SQLite Table Viewer",
            shortDescription = "Open .db / .sqlite databases read-only offline and browse tables & rows.",
            tier = ModuleTier.PRO,
            category = ModuleCategory.STANDARD,
            iconKey = ModuleIconKey.DATABASE,
            capability = ModuleCapability.SQLITE_VIEW,
            predicate = {
                !it.isDirectory && (it.name.endsWith(".db", true) || it.name.endsWith(".sqlite", true) || it.name.endsWith(".sqlite3", true))
            }
        ),
        BuiltInModule(
            id = ModuleIds.REGEX_LAB,
            title = "Regex & Text Lab",
            shortDescription = "Test regular expressions offline with live match highlights & replace preview.",
            tier = ModuleTier.PRO,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.REGEX,
            capability = ModuleCapability.REGEX_LAB,
            isStandaloneTool = true
        ),

        // --- INDUSTRY (2) ---
        BuiltInModule(
            id = ModuleIds.HTML_SANDBOX,
            title = "HTML & JS Live Runner",
            shortDescription = "Run HTML, CSS & JS safely in an offline, network-isolated preview sandbox.",
            tier = ModuleTier.INDUSTRY,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.HTML_RUNNER,
            capability = ModuleCapability.HTML_SANDBOX,
            isStandaloneTool = true,
            predicate = { !it.isDirectory && (it.name.endsWith(".html", true) || it.name.endsWith(".htm", true)) }
        ),
        BuiltInModule(
            id = ModuleIds.DATA_CONVERTER,
            title = "JSON / CSV Studio",
            shortDescription = "Format, minify, validate JSON and convert between JSON & CSV completely offline.",
            tier = ModuleTier.INDUSTRY,
            category = ModuleCategory.EDIT,
            iconKey = ModuleIconKey.DATA_STUDIO,
            capability = ModuleCapability.DATA_STUDIO,
            isStandaloneTool = true,
            predicate = { !it.isDirectory && (it.name.endsWith(".json", true) || it.name.endsWith(".csv", true)) }
        )
    )

    fun byId(id: String): TojiModule? = modules.find { it.id == id }
    fun byTier(tier: ModuleTier): List<TojiModule> = modules.filter { it.tier == tier }
}
