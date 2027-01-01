package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.ArchiveEntryInfo
import com.example.core.model.BatchRenameRule
import com.example.core.model.BreadcrumbSegment
import com.example.core.model.ClipboardMode
import com.example.core.model.ClipboardState
import com.example.core.model.FileEntry
import com.example.core.model.FileFilter
import com.example.core.model.FileInspection
import com.example.core.model.FileKind
import com.example.core.model.FileSortOption
import com.example.core.model.ProviderType
import com.example.core.model.StorageRoot
import com.example.core.modules.ModuleIds
import com.example.core.modules.ModuleRegistry
import com.example.core.modules.RegisteredModuleState
import com.example.data.local.BookmarkEntity
import com.example.data.local.ModuleSourceEntity
import com.example.data.local.TojiRepository
import com.example.data.remote.FetchTargetKind
import com.example.data.remote.GitHubModuleLoader
import com.example.data.remote.IntegrityStatus
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.NetworkStatus
import com.example.data.remote.RemoteModuleManifest
import com.example.data.storage.BatchRenameEngine
import com.example.data.storage.LocalStorageProvider
import com.example.data.storage.SafStorageProvider
import com.example.data.storage.StorageProvider
import com.example.data.storage.displayFolderName
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab {
    FILES,
    TOOLS,
    MODULES
}

enum class PendingAccessAction {
    MOUNT_FOLDER,
    IMPORT_FILE,
    IMPORT_PHOTO
}

sealed interface ActiveToolOverlay {
    data class PdfReader(val entry: FileEntry) : ActiveToolOverlay
    data class MediaPlayer(val entry: FileEntry) : ActiveToolOverlay
    data class ImageConverter(val entry: FileEntry?) : ActiveToolOverlay
    data class TextDiff(val initialLeft: String = "", val initialRight: String = "") : ActiveToolOverlay
    data class HexViewer(val entry: FileEntry) : ActiveToolOverlay
    data class MarkdownPreview(val title: String, val initialMarkdown: String) : ActiveToolOverlay
    data class SqliteViewer(val entry: FileEntry) : ActiveToolOverlay
    data object RegexLab : ActiveToolOverlay
    data class HtmlSandbox(val title: String, val initialHtml: String) : ActiveToolOverlay
    data class DataStudio(val initialInput: String = "") : ActiveToolOverlay
}

enum class CloudFetchPhase {
    IDLE,
    FETCHING,
    LOADED,
    EMPTY_NOT_FOUND,
    ERROR
}

data class CloudFetchUiState(
    val repoTargetInput: String = "",
    val targetKind: FetchTargetKind = FetchTargetKind.PUBLIC_SEARCH,
    val phase: CloudFetchPhase = CloudFetchPhase.IDLE,
    val manifests: List<RemoteModuleManifest> = emptyList(),
    val statusMessage: String? = null,
    val discoveredRepoCount: Int = 0
)

data class EditorUiState(
    val entry: FileEntry,
    val originalContent: String,
    val content: String,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val showLineNumbers: Boolean = true,
    val searchQuery: String = "",
    val showSearchBar: Boolean = false
) {
    val isDirty: Boolean get() = content != originalContent
}

data class ArchiveSheetState(
    val entry: FileEntry,
    val entries: List<ArchiveEntryInfo> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

data class InspectorSheetState(
    val entry: FileEntry,
    val inspection: FileInspection? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

data class BrowserUiState(
    val activeRoot: StorageRoot,
    val currentPathOrUri: String,
    val breadcrumbs: List<BreadcrumbSegment> = emptyList(),
    val rawEntries: List<FileEntry> = emptyList(),
    val displayedEntries: List<FileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sortOption: FileSortOption = FileSortOption.NAME_ASC,
    val activeFilter: FileFilter = FileFilter.ALL,
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val isGridView: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val selectedEntries: List<FileEntry> get() = rawEntries.filter { it.id in selectedIds }
}

class TojiViewModel(
    private val repository: TojiRepository,
    private val localStorage: LocalStorageProvider,
    private val safStorage: SafStorageProvider,
    private val networkMonitor: NetworkMonitor,
    private val gitHubLoader: GitHubModuleLoader
) : ViewModel() {

    private val _currentTab = MutableStateFlow(AppTab.MODULES)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    val networkStatus: StateFlow<NetworkStatus> = networkMonitor.statusStream
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = networkMonitor.currentStatus()
        )

    private val _hasLoadedModules = MutableStateFlow(false)
    val hasLoadedModules: StateFlow<Boolean> = _hasLoadedModules.asStateFlow()

    val moduleStates: StateFlow<List<RegisteredModuleState>> = repository.moduleStates
        .map { list ->
            _hasLoadedModules.value = true
            list
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val installedModuleIds: StateFlow<Set<String>> = moduleStates
        .map { list -> list.filter { it.isInstalled }.map { it.module.id }.toSet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val savedSources: StateFlow<List<ModuleSourceEntity>> = repository.savedSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageRoots: StateFlow<List<StorageRoot>> = combine(
        repository.mountedRoots,
        installedModuleIds
    ) { mounted, installed ->
        val roots = mutableListOf<StorageRoot>()
        if (ModuleIds.LOCAL_ACCESS in installed) {
            roots.add(localStorage.builtInRoot)
        }
        if (ModuleIds.SAF_MOUNT in installed) {
            roots.addAll(mounted)
        }
        roots
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _browserState = MutableStateFlow(
        BrowserUiState(
            activeRoot = localStorage.builtInRoot,
            currentPathOrUri = localStorage.builtInRoot.pathOrUri
        )
    )
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    private val _cloudFetchState = MutableStateFlow(CloudFetchUiState())
    val cloudFetchState: StateFlow<CloudFetchUiState> = _cloudFetchState.asStateFlow()

    private val _editorState = MutableStateFlow<EditorUiState?>(null)
    val editorState: StateFlow<EditorUiState?> = _editorState.asStateFlow()

    private val _imageViewerEntry = MutableStateFlow<FileEntry?>(null)
    val imageViewerEntry: StateFlow<FileEntry?> = _imageViewerEntry.asStateFlow()

    private val _archiveSheet = MutableStateFlow<ArchiveSheetState?>(null)
    val archiveSheet: StateFlow<ArchiveSheetState?> = _archiveSheet.asStateFlow()

    private val _inspectorSheet = MutableStateFlow<InspectorSheetState?>(null)
    val inspectorSheet: StateFlow<InspectorSheetState?> = _inspectorSheet.asStateFlow()

    private val _batchRenameTargets = MutableStateFlow<List<FileEntry>?>(null)
    val batchRenameTargets: StateFlow<List<FileEntry>?> = _batchRenameTargets.asStateFlow()

    private val _showFetchSheet = MutableStateFlow(false)
    val showFetchSheet: StateFlow<Boolean> = _showFetchSheet.asStateFlow()

    private val _showSafetyGuide = MutableStateFlow(false)
    val showSafetyGuide: StateFlow<Boolean> = _showSafetyGuide.asStateFlow()

    private val _pendingAccessAction = MutableStateFlow<PendingAccessAction?>(null)
    val pendingAccessAction: StateFlow<PendingAccessAction?> = _pendingAccessAction.asStateFlow()

    private val _activeTool = MutableStateFlow<ActiveToolOverlay?>(null)
    val activeTool: StateFlow<ActiveToolOverlay?> = _activeTool.asStateFlow()

    val localWorkspaceDir: File
        get() = localStorage.workspaceRootDir

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            storageRoots.collect { roots ->
                val active = _browserState.value.activeRoot
                if (roots.isNotEmpty() && roots.none { it.id == active.id }) {
                    val first = roots.first()
                    val start = if (first.providerType == ProviderType.LOCAL) {
                        first.pathOrUri
                    } else {
                        safStorage.getRootDocumentUriString(first.pathOrUri)
                    }
                    _browserState.update {
                        it.copy(
                            activeRoot = first,
                            currentPathOrUri = start,
                            selectedIds = emptySet()
                        )
                    }
                    refreshBrowser()
                }
            }
        }
    }

    private fun providerFor(root: StorageRoot): StorageProvider =
        when (root.providerType) {
            ProviderType.LOCAL -> localStorage
            ProviderType.SAF -> safStorage
        }

    fun isModuleInstalled(moduleId: String): Boolean = moduleId in installedModuleIds.value

    fun selectTab(tab: AppTab) {
        if (tab == AppTab.FILES && storageRoots.value.isEmpty()) {
            emitMessage("Install a storage access module first")
            return
        }
        _currentTab.value = tab
        if (tab == AppTab.FILES) {
            refreshBrowser()
        }
    }

    fun openFetchSheet() {
        _showFetchSheet.value = true
    }

    fun dismissFetchSheet() {
        _showFetchSheet.value = false
    }

    fun openSafetyGuide() {
        _showSafetyGuide.value = true
    }

    fun dismissSafetyGuide() {
        _showSafetyGuide.value = false
    }

    fun requestAccessAction(action: PendingAccessAction) {
        _pendingAccessAction.value = action
    }

    fun dismissAccessNotice() {
        _pendingAccessAction.value = null
    }

    fun unmountRoot(rootId: String) {
        viewModelScope.launch {
            repository.removeMountedRoot(rootId)
            emitMessage("Folder disconnected safely")
        }
    }

    fun loadManifestFromStorageBytes(bytes: ByteArray, displayName: String) {
        viewModelScope.launch {
            gitHubLoader.loadManifestFromLocalBytes(bytes, displayName)
                .onSuccess { manifest ->
                    repository.saveSource(manifest)
                    _cloudFetchState.update {
                        it.copy(
                            phase = CloudFetchPhase.LOADED,
                            manifests = listOf(manifest),
                            statusMessage = null
                        )
                    }
                    _showFetchSheet.value = true
                    emitMessage("Loaded ${manifest.modules.size} module entries from $displayName")
                }
                .onFailure { err ->
                    _cloudFetchState.update {
                        it.copy(
                            phase = CloudFetchPhase.ERROR,
                            manifests = emptyList(),
                            statusMessage = err.message ?: "Invalid module manifest JSON"
                        )
                    }
                    _showFetchSheet.value = true
                    emitMessage(err.message ?: "Could not load manifest JSON")
                }
        }
    }

    // --- Cloud Fetch from GitHub Repo (Explicit only, never auto-fetched) ---

    fun updateRepoTarget(input: String) {
        _cloudFetchState.update {
            it.copy(
                repoTargetInput = input,
                targetKind = gitHubLoader.classifyTarget(input)
            )
        }
    }

    fun fetchModulesFromGitHub(overrideTarget: String? = null) {
        val status = networkMonitor.currentStatus()
        if (!status.isOnline) {
            _cloudFetchState.update {
                it.copy(
                    phase = CloudFetchPhase.ERROR,
                    statusMessage = "Offline. Connect to the internet and tap Fetch."
                )
            }
            return
        }

        val target = (overrideTarget ?: _cloudFetchState.value.repoTargetInput).trim()
        val classified = gitHubLoader.classifyTarget(target)
        if (overrideTarget != null) {
            _cloudFetchState.update {
                it.copy(
                    repoTargetInput = overrideTarget,
                    targetKind = classified
                )
            }
        }
        if (classified == FetchTargetKind.INSECURE_HTTP) {
            _cloudFetchState.update {
                it.copy(
                    phase = CloudFetchPhase.ERROR,
                    manifests = emptyList(),
                    statusMessage = "Plain http:// URLs are blocked for security. Use https:// instead."
                )
            }
            return
        }

        viewModelScope.launch {
            _cloudFetchState.update {
                it.copy(
                    phase = CloudFetchPhase.FETCHING,
                    statusMessage = null
                )
            }
            gitHubLoader.searchAndFetchFromGitHub(target)
                .onSuccess { outcome ->
                    outcome.manifests
                        .filter { it.integrityStatus != IntegrityStatus.MISMATCH }
                        .forEach { repository.saveSource(it) }
                    if (outcome.manifests.isNotEmpty()) {
                        val hasMismatch = outcome.manifests.any { it.integrityStatus == IntegrityStatus.MISMATCH }
                        _cloudFetchState.update {
                            it.copy(
                                phase = CloudFetchPhase.LOADED,
                                manifests = outcome.manifests,
                                discoveredRepoCount = outcome.discoveredRepoCount,
                                statusMessage = if (hasMismatch) {
                                    "SHA-256 mismatch detected — installation blocked for safety."
                                } else null
                            )
                        }
                    } else {
                        _cloudFetchState.update {
                            it.copy(
                                phase = CloudFetchPhase.EMPTY_NOT_FOUND,
                                manifests = emptyList(),
                                discoveredRepoCount = outcome.discoveredRepoCount,
                                statusMessage = if (target.isEmpty()) {
                                    "No published toji-modules repository with a manifest was found on GitHub yet."
                                } else {
                                    "No toji-modules.json or catalog.json found at \"$target\"."
                                }
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _cloudFetchState.update {
                        it.copy(
                            phase = CloudFetchPhase.ERROR,
                            manifests = emptyList(),
                            statusMessage = err.message ?: if (classified == FetchTargetKind.CUSTOM_HTTPS) {
                                "Could not reach custom HTTPS module server"
                            } else {
                                "Could not reach GitHub cloud repository"
                            }
                        )
                    }
                }
        }
    }

    fun clearFetchedModules() {
        _cloudFetchState.update {
            it.copy(
                phase = CloudFetchPhase.IDLE,
                manifests = emptyList(),
                statusMessage = null
            )
        }
    }

    fun installModule(moduleId: String, sourceUrl: String? = null) {
        val matchingManifest = sourceUrl?.let { url ->
            _cloudFetchState.value.manifests.find { it.sourceUrl == url }
        }
        if (matchingManifest?.integrityStatus == IntegrityStatus.MISMATCH) {
            emitMessage("Blocked: SHA-256 mismatch on manifest")
            return
        }
        val isLocalImport = matchingManifest?.isLocalImport == true || sourceUrl?.startsWith("local://") == true
        if (!networkMonitor.isOnlineNow() && sourceUrl == null && !isLocalImport) {
            emitMessage("Connect to the internet to install modules")
            return
        }
        viewModelScope.launch {
            val hadNone = installedModuleIds.value.isEmpty()
            repository.setModuleInstalled(moduleId, installed = true, sourceUrl = sourceUrl)
            val title = ModuleRegistry.byId(moduleId)?.title ?: moduleId
            emitMessage("Installed $title")
            if (hadNone) {
                _showFetchSheet.value = false
                if (moduleId == ModuleIds.LOCAL_ACCESS || moduleId == ModuleIds.SAF_MOUNT) {
                    _currentTab.value = AppTab.FILES
                    refreshBrowser()
                } else if (ModuleRegistry.byId(moduleId)?.isStandaloneTool == true) {
                    _currentTab.value = AppTab.TOOLS
                }
            }
        }
    }

    fun installAllSupportedFromManifest(manifest: RemoteModuleManifest) {
        if (manifest.integrityStatus == IntegrityStatus.MISMATCH) {
            emitMessage("Blocked: SHA-256 mismatch on ${manifest.name}")
            return
        }
        viewModelScope.launch {
            val hadNone = installedModuleIds.value.isEmpty()
            var count = 0
            manifest.modules.filter { it.isSupportedByApp }.forEach { remote ->
                repository.setModuleInstalled(remote.id, installed = true, sourceUrl = manifest.sourceUrl)
                count++
            }
            if (count > 0) {
                _showFetchSheet.value = false
                emitMessage("Installed $count module${if (count == 1) "" else "s"} from ${manifest.name}")
                if (hadNone && (manifest.modules.any { it.id == ModuleIds.LOCAL_ACCESS || it.id == ModuleIds.SAF_MOUNT })) {
                    _currentTab.value = AppTab.FILES
                    refreshBrowser()
                }
            } else {
                emitMessage("No compatible module IDs found in this manifest")
            }
        }
    }

    fun uninstallModule(moduleId: String) {
        viewModelScope.launch {
            repository.setModuleInstalled(moduleId, installed = false)
            if (moduleId == ModuleIds.SEARCH_FILTER) {
                _browserState.update {
                    it.copy(
                        isSearchOpen = false,
                        searchQuery = "",
                        activeFilter = FileFilter.ALL,
                        displayedEntries = applySortAndFilter(it.rawEntries, FileFilter.ALL, it.sortOption)
                    )
                }
            }
            val title = ModuleRegistry.byId(moduleId)?.title ?: moduleId
            emitMessage("Removed $title")
            if (moduleId == ModuleIds.LOCAL_ACCESS || moduleId == ModuleIds.SAF_MOUNT) {
                val remainingRoots = storageRoots.value.filter { it.id != LocalStorageProvider.LOCAL_ROOT_ID || moduleId != ModuleIds.LOCAL_ACCESS }
                if (remainingRoots.isEmpty()) {
                    _currentTab.value = AppTab.MODULES
                }
            }
        }
    }

    fun resetToBarebone() {
        viewModelScope.launch {
            repository.uninstallAllModules()
            clearFetchedModules()
            _editorState.value = null
            _imageViewerEntry.value = null
            _archiveSheet.value = null
            _inspectorSheet.value = null
            _batchRenameTargets.value = null
            _activeTool.value = null
            _showFetchSheet.value = false
            _showSafetyGuide.value = false
            _pendingAccessAction.value = null
            _currentTab.value = AppTab.MODULES
            emitMessage("All modules removed — back to barebone")
        }
    }

    fun removeSavedSource(url: String) {
        viewModelScope.launch {
            repository.removeSource(url)
            emitMessage("Removed saved source")
        }
    }

    // --- File Browser ---

    fun openRoot(root: StorageRoot, startPath: String? = null) {
        val targetPath = startPath ?: when (root.providerType) {
            ProviderType.LOCAL -> root.pathOrUri
            ProviderType.SAF -> safStorage.getRootDocumentUriString(root.pathOrUri)
        }
        _browserState.update {
            it.copy(
                activeRoot = root,
                currentPathOrUri = targetPath,
                searchQuery = "",
                isSearchOpen = false,
                activeFilter = FileFilter.ALL,
                selectedIds = emptySet()
            )
        }
        _currentTab.value = AppTab.FILES
        refreshBrowser()
    }

    fun navigateToPath(pathOrUri: String) {
        _browserState.update {
            it.copy(
                currentPathOrUri = pathOrUri,
                searchQuery = "",
                isSearchOpen = false,
                selectedIds = emptySet()
            )
        }
        refreshBrowser()
    }

    fun navigateUp(): Boolean {
        val state = _browserState.value
        if (state.isSelectionMode) {
            clearSelection()
            return true
        }
        if (state.isSearchOpen) {
            closeSearch()
            return true
        }
        if (state.breadcrumbs.size > 1) {
            navigateToPath(state.breadcrumbs[state.breadcrumbs.size - 2].pathOrUri)
            return true
        }
        return false
    }

    fun refreshBrowser() {
        val roots = storageRoots.value
        if (roots.isEmpty()) return
        val state = _browserState.value
        val activeRoot = if (roots.any { it.id == state.activeRoot.id }) state.activeRoot else roots.first()
        val provider = providerFor(activeRoot)
        viewModelScope.launch {
            _browserState.update { it.copy(activeRoot = activeRoot, isLoading = true, errorMessage = null) }
            val query = state.searchQuery.trim()
            val result = if (query.isNotEmpty() && isModuleInstalled(ModuleIds.SEARCH_FILTER)) {
                provider.search(activeRoot, state.currentPathOrUri, query)
            } else {
                provider.listChildren(activeRoot, state.currentPathOrUri)
            }
            val breadcrumbs = provider.buildBreadcrumbs(activeRoot, state.currentPathOrUri)
            result.onSuccess { entries ->
                _browserState.update { current ->
                    current.copy(
                        rawEntries = entries,
                        breadcrumbs = breadcrumbs,
                        displayedEntries = applySortAndFilter(entries, current.activeFilter, current.sortOption),
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _browserState.update { current ->
                    current.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to read this folder"
                    )
                }
            }
        }
    }

    private fun applySortAndFilter(
        entries: List<FileEntry>,
        filter: FileFilter,
        sort: FileSortOption
    ): List<FileEntry> {
        val filtered = when (filter) {
            FileFilter.ALL -> entries
            FileFilter.FOLDERS -> entries.filter { it.isDirectory }
            FileFilter.TEXT -> entries.filter { it.kind == FileKind.TEXT }
            FileFilter.IMAGES -> entries.filter { it.kind == FileKind.IMAGE }
            FileFilter.ARCHIVES -> entries.filter { it.kind == FileKind.ARCHIVE }
            FileFilter.OTHER -> entries.filter {
                it.kind == FileKind.AUDIO || it.kind == FileKind.VIDEO ||
                    it.kind == FileKind.DOCUMENT || it.kind == FileKind.OTHER
            }
        }
        val comparator = when (sort) {
            FileSortOption.NAME_ASC -> compareBy<FileEntry>({ !it.isDirectory }, { it.name.lowercase() })
            FileSortOption.NAME_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.name.lowercase() }
            FileSortOption.DATE_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.lastModifiedMillis }
            FileSortOption.SIZE_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.sizeBytes }
            FileSortOption.TYPE -> compareBy<FileEntry>({ !it.isDirectory }, { it.kind.name }, { it.name.lowercase() })
        }
        return filtered.sortedWith(comparator)
    }

    fun setFilter(filter: FileFilter) {
        _browserState.update {
            it.copy(
                activeFilter = filter,
                displayedEntries = applySortAndFilter(it.rawEntries, filter, it.sortOption)
            )
        }
    }

    fun setSort(sort: FileSortOption) {
        _browserState.update {
            it.copy(
                sortOption = sort,
                displayedEntries = applySortAndFilter(it.rawEntries, it.activeFilter, sort)
            )
        }
    }

    fun toggleGridView() {
        _browserState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun openSearch() {
        if (!isModuleInstalled(ModuleIds.SEARCH_FILTER)) {
            emitMessage("Install Search & Smart Filter first")
            return
        }
        _browserState.update { it.copy(isSearchOpen = true) }
    }

    fun closeSearch() {
        _browserState.update { it.copy(isSearchOpen = false, searchQuery = "") }
        refreshBrowser()
    }

    fun updateSearchQuery(query: String) {
        _browserState.update { it.copy(searchQuery = query) }
        refreshBrowser()
    }

    fun toggleSelection(entry: FileEntry) {
        _browserState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            if (!updated.add(entry.id)) updated.remove(entry.id)
            state.copy(selectedIds = updated)
        }
    }

    fun selectAllDisplayed() {
        _browserState.update { state ->
            state.copy(selectedIds = state.displayedEntries.map { it.id }.toSet())
        }
    }

    fun clearSelection() {
        _browserState.update { it.copy(selectedIds = emptySet()) }
    }

    fun onFileTapped(entry: FileEntry) {
        val state = _browserState.value
        if (state.isSelectionMode) {
            toggleSelection(entry)
            return
        }
        if (entry.isDirectory) {
            navigateToPath(entry.pathOrUri)
            return
        }
        val lower = entry.name.lowercase()
        when {
            lower.endsWith(".pdf") && isModuleInstalled(ModuleIds.PDF_VIEWER) -> {
                _activeTool.value = ActiveToolOverlay.PdfReader(entry)
                recordRecent(entry)
            }
            (entry.kind == FileKind.AUDIO || entry.kind == FileKind.VIDEO) && isModuleInstalled(ModuleIds.MEDIA_PLAYER) -> {
                _activeTool.value = ActiveToolOverlay.MediaPlayer(entry)
                recordRecent(entry)
            }
            (lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3")) &&
                isModuleInstalled(ModuleIds.SQLITE_VIEWER) -> {
                _activeTool.value = ActiveToolOverlay.SqliteViewer(entry)
                recordRecent(entry)
            }
            (lower.endsWith(".md") || lower.endsWith(".markdown")) && isModuleInstalled(ModuleIds.MARKDOWN_STUDIO) -> {
                openMarkdownPreview(entry)
            }
            (lower.endsWith(".html") || lower.endsWith(".htm")) && isModuleInstalled(ModuleIds.HTML_SANDBOX) -> {
                openHtmlSandbox(entry)
            }
            (lower.endsWith(".json") || lower.endsWith(".csv")) && isModuleInstalled(ModuleIds.DATA_CONVERTER) -> {
                openDataStudio(entry)
            }
            entry.kind == FileKind.TEXT -> {
                if (isModuleInstalled(ModuleIds.TEXT_EDITOR)) openTextEditor(entry)
                else if (isModuleInstalled(ModuleIds.HEX_VIEWER)) openHexViewer(entry)
                else emitMessage("Install Text & Code Editor to edit this file")
            }
            entry.kind == FileKind.IMAGE -> {
                if (isModuleInstalled(ModuleIds.IMAGE_VIEWER)) {
                    _imageViewerEntry.value = entry
                    recordRecent(entry)
                } else if (isModuleInstalled(ModuleIds.IMAGE_CONVERTER)) {
                    openImageConverter(entry)
                } else emitMessage("Install Image Previewer to view images")
            }
            entry.kind == FileKind.ARCHIVE -> {
                if (isModuleInstalled(ModuleIds.ARCHIVE_ZIP)) openArchiveInspector(entry)
                else emitMessage("Install Archive Studio (ZIP) to inspect archives")
            }
            else -> {
                if (isModuleInstalled(ModuleIds.HEX_VIEWER)) openHexViewer(entry)
                else if (isModuleInstalled(ModuleIds.INSPECTOR_HASH)) openInspector(entry)
                else emitMessage("Install a compatible module to open this file")
            }
        }
    }

    // --- Gold / Pro / Industry Offline Tools ---

    fun launchStandaloneTool(moduleId: String) {
        when (moduleId) {
            ModuleIds.IMAGE_CONVERTER -> _activeTool.value = ActiveToolOverlay.ImageConverter(null)
            ModuleIds.TEXT_DIFF -> _activeTool.value = ActiveToolOverlay.TextDiff()
            ModuleIds.MARKDOWN_STUDIO -> _activeTool.value = ActiveToolOverlay.MarkdownPreview(
                title = "Markdown Studio",
                initialMarkdown = "# Offline Note\n\nWrite Markdown here and tap **Preview** to render locally.\n\n- [x] Works 100% offline\n- [ ] Save or share when ready"
            )
            ModuleIds.REGEX_LAB -> _activeTool.value = ActiveToolOverlay.RegexLab
            ModuleIds.HTML_SANDBOX -> _activeTool.value = ActiveToolOverlay.HtmlSandbox(
                title = "HTML & JS Sandbox",
                initialHtml = ""
            )
            ModuleIds.DATA_CONVERTER -> _activeTool.value = ActiveToolOverlay.DataStudio()
            else -> emitMessage("Open a file from the Files tab to use this module")
        }
    }

    fun openHexViewer(entry: FileEntry) {
        _activeTool.value = ActiveToolOverlay.HexViewer(entry)
        recordRecent(entry)
    }

    fun openImageConverter(entry: FileEntry) {
        _activeTool.value = ActiveToolOverlay.ImageConverter(entry)
        recordRecent(entry)
    }

    fun openTextDiffWithFile(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            val content = providerFor(root).readText(entry).getOrDefault("")
            _activeTool.value = ActiveToolOverlay.TextDiff(initialLeft = content, initialRight = content)
            recordRecent(entry)
        }
    }

    private fun openMarkdownPreview(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            providerFor(root).readText(entry)
                .onSuccess { text ->
                    _activeTool.value = ActiveToolOverlay.MarkdownPreview(entry.name, text)
                    recordRecent(entry)
                }
                .onFailure {
                    if (isModuleInstalled(ModuleIds.TEXT_EDITOR)) openTextEditor(entry)
                    else emitMessage(it.message ?: "Could not open Markdown file")
                }
        }
    }

    private fun openHtmlSandbox(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            providerFor(root).readText(entry)
                .onSuccess { text ->
                    _activeTool.value = ActiveToolOverlay.HtmlSandbox(entry.name, text)
                    recordRecent(entry)
                }
                .onFailure {
                    if (isModuleInstalled(ModuleIds.TEXT_EDITOR)) openTextEditor(entry)
                    else emitMessage(it.message ?: "Could not open HTML file")
                }
        }
    }

    private fun openDataStudio(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            providerFor(root).readText(entry)
                .onSuccess { text ->
                    _activeTool.value = ActiveToolOverlay.DataStudio(initialInput = text)
                    recordRecent(entry)
                }
                .onFailure {
                    if (isModuleInstalled(ModuleIds.TEXT_EDITOR)) openTextEditor(entry)
                    else emitMessage(it.message ?: "Could not open data file")
                }
        }
    }

    fun closeActiveTool() {
        _activeTool.value = null
    }

    private fun recordRecent(entry: FileEntry) {
        if (!isModuleInstalled(ModuleIds.BOOKMARKS_RECENTS)) return
        viewModelScope.launch { repository.recordRecent(entry) }
    }

    fun toggleBookmark(entry: FileEntry) {
        if (!isModuleInstalled(ModuleIds.BOOKMARKS_RECENTS)) return
        viewModelScope.launch {
            val exists = bookmarks.value.any { it.pathOrUri == entry.pathOrUri }
            if (exists) {
                repository.removeBookmark(entry.pathOrUri)
                emitMessage("Unpinned \"${entry.name}\"")
            } else {
                repository.addBookmark(entry)
                emitMessage("Pinned \"${entry.name}\"")
            }
        }
    }

    fun createFolder(name: String) {
        val state = _browserState.value
        viewModelScope.launch {
            providerFor(state.activeRoot).createFolder(state.activeRoot, state.currentPathOrUri, name)
                .onSuccess {
                    emitMessage("Created \"${it.name}\"")
                    refreshBrowser()
                }
                .onFailure { emitMessage(it.message ?: "Could not create folder") }
        }
    }

    fun createTextFile(name: String) {
        val state = _browserState.value
        val finalName = if (name.contains('.')) name else "$name.txt"
        viewModelScope.launch {
            providerFor(state.activeRoot).createTextFile(state.activeRoot, state.currentPathOrUri, finalName, "")
                .onSuccess { created ->
                    emitMessage("Created \"${created.name}\"")
                    refreshBrowser()
                    if (isModuleInstalled(ModuleIds.TEXT_EDITOR)) openTextEditor(created)
                }
                .onFailure { emitMessage(it.message ?: "Could not create file") }
        }
    }

    fun renameEntry(entry: FileEntry, newName: String) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            providerFor(root).rename(root, entry, newName)
                .onSuccess {
                    emitMessage("Renamed to \"${it.name}\"")
                    clearSelection()
                    refreshBrowser()
                }
                .onFailure { emitMessage(it.message ?: "Rename failed") }
        }
    }

    fun deleteEntries(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        val state = _browserState.value
        val provider = providerFor(state.activeRoot)
        viewModelScope.launch {
            var deleted = 0
            entries.forEach { entry ->
                provider.delete(state.activeRoot, entry).onSuccess {
                    deleted++
                    repository.removeBookmark(entry.pathOrUri)
                    repository.removeRecent(entry.pathOrUri)
                }
            }
            clearSelection()
            emitMessage(if (deleted == 1) "Deleted 1 item" else "Deleted $deleted items")
            refreshBrowser()
        }
    }

    fun setClipboard(mode: ClipboardMode, items: List<FileEntry>) {
        if (items.isEmpty()) return
        _browserState.update { it.copy(clipboard = ClipboardState(mode, items), selectedIds = emptySet()) }
        emitMessage("${items.size} item${if (items.size == 1) "" else "s"} ready to paste")
    }

    fun clearClipboard() {
        _browserState.update { it.copy(clipboard = null) }
    }

    fun pasteClipboardHere() {
        val state = _browserState.value
        val clip = state.clipboard ?: return
        val provider = providerFor(state.activeRoot)
        viewModelScope.launch {
            var count = 0
            clip.items.forEach { item ->
                if (item.rootId != state.activeRoot.id) return@forEach
                val res = if (clip.mode == ClipboardMode.COPY) {
                    provider.copy(state.activeRoot, item, state.currentPathOrUri)
                } else {
                    provider.move(state.activeRoot, item, state.currentPathOrUri)
                }
                res.onSuccess { count++ }
            }
            _browserState.update { it.copy(clipboard = null) }
            emitMessage(if (count > 0) "Pasted $count item${if (count == 1) "" else "s"}" else "Paste failed")
            refreshBrowser()
        }
    }

    fun onFolderMounted(treeUri: Uri) {
        viewModelScope.launch {
            val label = treeUri.displayFolderName()
            val root = repository.addMountedRoot(label, treeUri.toString())
            emitMessage("Mounted \"$label\"")
            openRoot(root)
        }
    }

    fun importExternalUri(uri: Uri, suggestedName: String) {
        val state = _browserState.value
        viewModelScope.launch {
            if (state.activeRoot.providerType == ProviderType.LOCAL) {
                localStorage.importFromUri(uri, state.currentPathOrUri, suggestedName)
                    .onSuccess {
                        emitMessage("Imported \"${it.name}\"")
                        refreshBrowser()
                    }
                    .onFailure { emitMessage(it.message ?: "Import failed") }
            } else {
                safStorage.importUriToSaf(uri, state.activeRoot, state.currentPathOrUri, suggestedName)
                    .onSuccess {
                        emitMessage("Imported \"$suggestedName\"")
                        refreshBrowser()
                    }
                    .onFailure { emitMessage(it.message ?: "Import failed") }
            }
        }
    }

    suspend fun getShareUri(entry: FileEntry): Uri? =
        providerFor(storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot)
            .getShareUri(entry)

    // --- Editor ---

    fun openTextEditor(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        _editorState.value = EditorUiState(entry = entry, originalContent = "", content = "", isLoading = true)
        viewModelScope.launch {
            providerFor(root).readText(entry)
                .onSuccess { text ->
                    _editorState.value = EditorUiState(entry = entry, originalContent = text, content = text)
                    recordRecent(entry)
                }
                .onFailure {
                    _editorState.value = null
                    emitMessage(it.message ?: "Could not open file")
                }
        }
    }

    fun updateEditorContent(newContent: String) {
        _editorState.update { state ->
            if (state == null || state.content == newContent) state
            else state.copy(content = newContent, undoStack = (state.undoStack + state.content).takeLast(20))
        }
    }

    fun undoEditorChange() {
        _editorState.update { state ->
            if (state == null || state.undoStack.isEmpty()) state
            else state.copy(content = state.undoStack.last(), undoStack = state.undoStack.dropLast(1))
        }
    }

    fun toggleEditorLineNumbers() = _editorState.update { it?.copy(showLineNumbers = !it.showLineNumbers) }
    fun toggleEditorSearch() = _editorState.update { it?.copy(showSearchBar = !it.showSearchBar, searchQuery = "") }
    fun updateEditorSearch(query: String) = _editorState.update { it?.copy(searchQuery = query) }

    fun saveEditorContent(closeAfter: Boolean = false) {
        val state = _editorState.value ?: return
        val root = storageRoots.value.find { it.id == state.entry.rootId } ?: _browserState.value.activeRoot
        viewModelScope.launch {
            _editorState.update { it?.copy(isSaving = true) }
            providerFor(root).writeText(state.entry, state.content)
                .onSuccess {
                    emitMessage("Saved \"${state.entry.name}\"")
                    if (closeAfter) _editorState.value = null
                    else _editorState.update { it?.copy(originalContent = state.content, isSaving = false) }
                    refreshBrowser()
                }
                .onFailure {
                    _editorState.update { it?.copy(isSaving = false) }
                    emitMessage(it.message ?: "Save failed")
                }
        }
    }

    fun closeEditor() { _editorState.value = null }
    fun closeImageViewer() { _imageViewerEntry.value = null }

    // --- Archive Studio ---

    fun openArchiveInspector(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        _archiveSheet.value = ArchiveSheetState(entry = entry, isLoading = true)
        viewModelScope.launch {
            providerFor(root).listArchiveEntries(entry)
                .onSuccess {
                    _archiveSheet.value = ArchiveSheetState(entry = entry, entries = it, isLoading = false)
                    recordRecent(entry)
                }
                .onFailure {
                    _archiveSheet.value = ArchiveSheetState(entry = entry, isLoading = false, error = it.message)
                }
        }
    }

    fun closeArchiveInspector() { _archiveSheet.value = null }

    fun extractArchiveToSubfolder(archiveEntry: FileEntry) {
        val state = _browserState.value
        val provider = providerFor(state.activeRoot)
        val folderName = archiveEntry.name.substringBeforeLast('.').ifBlank { "extracted" }
        viewModelScope.launch {
            val target = provider.createFolder(state.activeRoot, state.currentPathOrUri, folderName)
                .getOrNull()?.pathOrUri ?: state.currentPathOrUri
            provider.extractArchive(state.activeRoot, archiveEntry, target)
                .onSuccess {
                    emitMessage("Extracted $it file${if (it == 1) "" else "s"}")
                    _archiveSheet.value = null
                    refreshBrowser()
                }
                .onFailure { emitMessage(it.message ?: "Extraction failed") }
        }
    }

    fun compressEntriesToZip(entries: List<FileEntry>, zipName: String) {
        val state = _browserState.value
        if (state.activeRoot.providerType != ProviderType.LOCAL) {
            emitMessage("ZIP creation requires Local Workspace")
            return
        }
        viewModelScope.launch {
            localStorage.compressEntries(entries, state.currentPathOrUri, zipName)
                .onSuccess {
                    clearSelection()
                    emitMessage("Created \"${it.name}\"")
                    refreshBrowser()
                }
                .onFailure { emitMessage(it.message ?: "Compression failed") }
        }
    }

    // --- Inspector & Hash ---

    fun openInspector(entry: FileEntry) {
        val root = storageRoots.value.find { it.id == entry.rootId } ?: _browserState.value.activeRoot
        _inspectorSheet.value = InspectorSheetState(entry = entry, isLoading = true)
        viewModelScope.launch {
            providerFor(root).inspect(entry)
                .onSuccess {
                    _inspectorSheet.value = InspectorSheetState(entry = entry, inspection = it, isLoading = false)
                }
                .onFailure {
                    _inspectorSheet.value = InspectorSheetState(entry = entry, isLoading = false, error = it.message)
                }
        }
    }

    fun closeInspector() { _inspectorSheet.value = null }

    // --- Batch Rename ---

    fun openBatchRename(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        _batchRenameTargets.value = entries
    }

    fun closeBatchRename() { _batchRenameTargets.value = null }

    fun applyBatchRename(entries: List<FileEntry>, rule: BatchRenameRule) {
        val state = _browserState.value
        val provider = providerFor(state.activeRoot)
        val previews = BatchRenameEngine.buildPreviews(entries, rule)
        viewModelScope.launch {
            var count = 0
            previews.filter { it.hasChanged && it.isValid }.forEach { p ->
                provider.rename(state.activeRoot, p.entry, p.proposedName).onSuccess { count++ }
            }
            _batchRenameTargets.value = null
            clearSelection()
            emitMessage("Renamed $count item${if (count == 1) "" else "s"}")
            refreshBrowser()
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    class Factory(
        private val repository: TojiRepository,
        private val localStorage: LocalStorageProvider,
        private val safStorage: SafStorageProvider,
        private val networkMonitor: NetworkMonitor,
        private val gitHubLoader: GitHubModuleLoader
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TojiViewModel(repository, localStorage, safStorage, networkMonitor, gitHubLoader) as T
        }
    }
}
