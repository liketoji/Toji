package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.ClipboardMode
import com.example.core.model.FileEntry
import com.example.core.model.FileKind
import com.example.core.model.ProviderType
import com.example.core.modules.ModuleIds
import com.example.ui.ActiveToolOverlay
import com.example.ui.AppTab
import com.example.ui.PendingAccessAction
import com.example.ui.TojiViewModel
import com.example.ui.components.AccessSafetyGuideSheet
import com.example.ui.components.AddItemBottomSheet
import com.example.ui.components.ArchiveInspectorSheet
import com.example.ui.components.BatchRenameDialog
import com.example.ui.components.FileContextActionSheet
import com.example.ui.components.InspectorChecksumSheet
import com.example.ui.components.KidSafeAccessNoticeSheet
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.BareboneSetupScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.ImageViewerScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.TextEditorScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.tools.DataStudioScreen
import com.example.ui.screens.tools.HexViewerScreen
import com.example.ui.screens.tools.HtmlSandboxScreen
import com.example.ui.screens.tools.ImageConverterScreen
import com.example.ui.screens.tools.MarkdownPreviewScreen
import com.example.ui.screens.tools.MediaPlayerScreen
import com.example.ui.screens.tools.PdfReaderScreen
import com.example.ui.screens.tools.RegexLabScreen
import com.example.ui.screens.tools.SqliteViewerScreen
import com.example.ui.screens.tools.TextDiffScreen
import com.example.ui.theme.AutoThemeEngine
import com.example.ui.theme.TojiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_LOCAL_MANIFEST_BYTES = 512 * 1024

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TojiApplication).container
        setContent {
            val viewModel: TojiViewModel = viewModel(
                factory = TojiViewModel.Factory(
                    repository = container.repository,
                    localStorage = container.localStorage,
                    safStorage = container.safStorage,
                    networkMonitor = container.networkMonitor,
                    gitHubLoader = container.gitHubModuleLoader
                )
            )
            // Silent automatic backend theme — no user-facing settings or toggle
            val autoDark by remember { AutoThemeEngine.observeIsDark(applicationContext) }
                .collectAsStateWithLifecycle(initialValue = AutoThemeEngine.resolveIsDark(applicationContext))

            TojiTheme(darkTheme = autoDark) {
                TojiApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun TojiApp(viewModel: TojiViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val hasLoadedModules by viewModel.hasLoadedModules.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val cloudFetchState by viewModel.cloudFetchState.collectAsStateWithLifecycle()
    val moduleStates by viewModel.moduleStates.collectAsStateWithLifecycle()
    val installedIds by viewModel.installedModuleIds.collectAsStateWithLifecycle()
    val savedSources by viewModel.savedSources.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val storageRoots by viewModel.storageRoots.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val imageViewerEntry by viewModel.imageViewerEntry.collectAsStateWithLifecycle()
    val archiveSheet by viewModel.archiveSheet.collectAsStateWithLifecycle()
    val inspectorSheet by viewModel.inspectorSheet.collectAsStateWithLifecycle()
    val batchRenameTargets by viewModel.batchRenameTargets.collectAsStateWithLifecycle()
    val showFetchSheet by viewModel.showFetchSheet.collectAsStateWithLifecycle()
    val showSafetyGuide by viewModel.showSafetyGuide.collectAsStateWithLifecycle()
    val pendingAccessAction by viewModel.pendingAccessAction.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var contextMenuEntry by remember { mutableStateOf<FileEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileEntry>?>(null) }
    var zipTargets by remember { mutableStateOf<List<FileEntry>?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val loadManifestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val displayName = queryDisplayName(context, uri) ?: "toji-modules.json"
                val bytesResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val buffer = stream.readBytesBounded(MAX_LOCAL_MANIFEST_BYTES + 1)
                            if (buffer.size > MAX_LOCAL_MANIFEST_BYTES) {
                                throw IllegalStateException("Manifest exceeds 512 KB safety limit")
                            }
                            buffer
                        } ?: throw IllegalStateException("Could not read selected file")
                    }
                }
                bytesResult
                    .onSuccess { bytes -> viewModel.loadManifestFromStorageBytes(bytes, displayName) }
                    .onFailure { err -> viewModel.emitMessage(err.message ?: "Failed to read manifest JSON") }
            }
        }
    }

    val launchManifestPicker: () -> Unit = {
        loadManifestLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    val mountFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.onFolderMounted(uri)
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_file"
            viewModel.importExternalUri(uri, name)
        }
    }

    val importPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "photo_${System.currentTimeMillis()}.jpg"
            viewModel.importExternalUri(uri, name)
        }
    }

    val shareEntry: (FileEntry) -> Unit = { entry ->
        scope.launch {
            val shareUri = viewModel.getShareUri(entry)
            if (shareUri != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = entry.mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share ${entry.name}"))
            } else {
                viewModel.emitMessage("Unable to share this item")
            }
        }
    }

    if (!hasLoadedModules) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    // FIRST RUN / ZERO MODULES INSTALLED:
    // Pure barebone shell — Fetch Modules, Load from Storage, and static connection dot only.
    if (installedIds.isEmpty()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            BareboneSetupScreen(
                networkStatus = networkStatus,
                fetchState = cloudFetchState,
                installedIds = installedIds,
                showFetchSheet = showFetchSheet,
                onOpenFetchSheet = viewModel::openFetchSheet,
                onDismissFetchSheet = viewModel::dismissFetchSheet,
                onRepoTargetChange = viewModel::updateRepoTarget,
                onFetch = { viewModel.fetchModulesFromGitHub() },
                onLoadFromStorage = launchManifestPicker,
                onInstallModule = { id, sourceUrl -> viewModel.installModule(id, sourceUrl) },
                onInstallAll = { manifest -> viewModel.installAllSupportedFromManifest(manifest) },
                onCopied = viewModel::emitMessage,
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    // Full-screen active module overlays (editor, image viewer, Gold / Pro / Industry tools)
    when {
        activeTool != null -> {
            when (val tool = activeTool!!) {
                is ActiveToolOverlay.PdfReader -> PdfReaderScreen(
                    entry = tool.entry,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.MediaPlayer -> MediaPlayerScreen(
                    entry = tool.entry,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.ImageConverter -> ImageConverterScreen(
                    entry = tool.entry,
                    outputDir = viewModel.localWorkspaceDir,
                    onSaved = { name ->
                        viewModel.emitMessage("Saved converted image: $name")
                        viewModel.refreshBrowser()
                    },
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.TextDiff -> TextDiffScreen(
                    initialLeft = tool.initialLeft,
                    initialRight = tool.initialRight,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.HexViewer -> HexViewerScreen(
                    entry = tool.entry,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.MarkdownPreview -> MarkdownPreviewScreen(
                    title = tool.title,
                    initialMarkdown = tool.initialMarkdown,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.SqliteViewer -> SqliteViewerScreen(
                    entry = tool.entry,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.RegexLab -> RegexLabScreen(
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.HtmlSandbox -> HtmlSandboxScreen(
                    title = tool.title,
                    initialHtml = tool.initialHtml,
                    onClose = viewModel::closeActiveTool
                )
                is ActiveToolOverlay.DataStudio -> DataStudioScreen(
                    initialInput = tool.initialInput,
                    onCopied = viewModel::emitMessage,
                    onClose = viewModel::closeActiveTool
                )
            }
            return
        }
        editorState != null -> {
            TextEditorScreen(
                state = editorState!!,
                onContentChange = viewModel::updateEditorContent,
                onUndo = viewModel::undoEditorChange,
                onToggleLineNumbers = viewModel::toggleEditorLineNumbers,
                onToggleSearch = viewModel::toggleEditorSearch,
                onSearchQueryChange = viewModel::updateEditorSearch,
                onSave = viewModel::saveEditorContent,
                onClose = viewModel::closeEditor
            )
            return
        }
        imageViewerEntry != null -> {
            val activeImage = imageViewerEntry!!
            ImageViewerScreen(
                entry = activeImage,
                onClose = viewModel::closeImageViewer,
                onShare = { shareEntry(activeImage) },
                onInspect = { viewModel.openInspector(activeImage) }
            )
            inspectorSheet?.let { sheet ->
                InspectorChecksumSheet(
                    state = sheet,
                    onDismiss = viewModel::closeInspector,
                    onCopied = viewModel::emitMessage
                )
            }
            return
        }
    }

    val hasStorageAccess = storageRoots.isNotEmpty()
    val visibleTabs = buildList {
        if (hasStorageAccess) add(AppTab.FILES)
        add(AppTab.TOOLS)
        add(AppTab.MODULES)
    }
    val effectiveTab = if (currentTab in visibleTabs) currentTab else AppTab.MODULES

    BackHandler(enabled = effectiveTab != AppTab.MODULES) {
        if (effectiveTab == AppTab.FILES) {
            val handled = viewModel.navigateUp()
            if (!handled) viewModel.selectTab(AppTab.MODULES)
        } else {
            viewModel.selectTab(if (hasStorageAccess) AppTab.FILES else AppTab.MODULES)
        }
    }

    val showStandardOps = ModuleIds.STANDARD_OPS in installedIds
    val showSafMount = ModuleIds.SAF_MOUNT in installedIds

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (!useRail && visibleTabs.size > 1) 80.dp else 0.dp)
                    )
                },
                floatingActionButton = {
                    if (effectiveTab == AppTab.FILES && !browserState.isSelectionMode && (showStandardOps || showSafMount)) {
                        ExtendedFloatingActionButton(
                            onClick = { showAddSheet = true },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text("New") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(bottom = if (!useRail && visibleTabs.size > 1) 76.dp else 0.dp)
                                .testTag("fab_add_item")
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && visibleTabs.size > 1) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            visibleTabs.forEach { tab ->
                                val selected = effectiveTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tabLabel(tab)
                                        )
                                    },
                                    label = { Text(tabLabel(tab)) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (useRail) 900.dp else 700.dp)

                        when (effectiveTab) {
                            AppTab.FILES -> {
                                FilesScreen(
                                    state = browserState,
                                    storageRoots = storageRoots,
                                    bookmarks = bookmarks,
                                    enabledModuleIds = installedIds,
                                    onSelectRoot = { root -> viewModel.openRoot(root) },
                                    onNavigateBreadcrumb = viewModel::navigateToPath,
                                    onNavigateUp = { viewModel.navigateUp() },
                                    onToggleGridView = viewModel::toggleGridView,
                                    onSetSort = viewModel::setSort,
                                    onSetFilter = viewModel::setFilter,
                                    onOpenSearch = viewModel::openSearch,
                                    onCloseSearch = viewModel::closeSearch,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onItemClick = viewModel::onFileTapped,
                                    onItemLongClick = viewModel::toggleSelection,
                                    onItemMenuClick = { contextMenuEntry = it },
                                    onSelectAll = viewModel::selectAllDisplayed,
                                    onClearSelection = viewModel::clearSelection,
                                    onCopySelected = {
                                        viewModel.setClipboard(ClipboardMode.COPY, browserState.selectedEntries)
                                    },
                                    onMoveSelected = {
                                        viewModel.setClipboard(ClipboardMode.MOVE, browserState.selectedEntries)
                                    },
                                    onZipSelected = { zipTargets = browserState.selectedEntries },
                                    onBatchRenameSelected = {
                                        viewModel.openBatchRename(browserState.selectedEntries)
                                    },
                                    onDeleteSelected = { deleteTargets = browserState.selectedEntries },
                                    onPasteClipboard = viewModel::pasteClipboardHere,
                                    onClearClipboard = viewModel::clearClipboard,
                                    onToggleCurrentFolderBookmark = {
                                        val folderEntry = FileEntry(
                                            id = browserState.currentPathOrUri,
                                            rootId = browserState.activeRoot.id,
                                            providerType = browserState.activeRoot.providerType,
                                            name = browserState.breadcrumbs.lastOrNull()?.label ?: browserState.activeRoot.label,
                                            pathOrUri = browserState.currentPathOrUri,
                                            parentPathOrUri = browserState.activeRoot.pathOrUri,
                                            isDirectory = true,
                                            sizeBytes = 0L,
                                            lastModifiedMillis = System.currentTimeMillis(),
                                            mimeType = "vnd.android.document/directory",
                                            kind = FileKind.FOLDER
                                        )
                                        viewModel.toggleBookmark(folderEntry)
                                    },
                                    onOpenAddSheet = { showAddSheet = true },
                                    modifier = contentModifier
                                )
                            }
                            AppTab.TOOLS -> {
                                ToolsScreen(
                                    installedIds = installedIds,
                                    onLaunchTool = viewModel::launchStandaloneTool,
                                    onGoToModules = { viewModel.selectTab(AppTab.MODULES) },
                                    modifier = contentModifier
                                )
                            }
                            AppTab.MODULES -> {
                                ModulesScreen(
                                    networkStatus = networkStatus,
                                    fetchState = cloudFetchState,
                                    moduleStates = moduleStates,
                                    savedSources = savedSources,
                                    showFetchSheet = showFetchSheet,
                                    onOpenFetchSheet = viewModel::openFetchSheet,
                                    onDismissFetchSheet = viewModel::dismissFetchSheet,
                                    onLoadFromStorage = launchManifestPicker,
                                    onRepoTargetChange = viewModel::updateRepoTarget,
                                    onFetch = { overrideTarget -> viewModel.fetchModulesFromGitHub(overrideTarget) },
                                    onInstallModule = { id, sourceUrl -> viewModel.installModule(id, sourceUrl) },
                                    onInstallAll = { manifest -> viewModel.installAllSupportedFromManifest(manifest) },
                                    onUninstallModule = viewModel::uninstallModule,
                                    onRemoveSource = viewModel::removeSavedSource,
                                    onOpenSafetyGuide = viewModel::openSafetyGuide,
                                    onResetToBarebone = viewModel::resetToBarebone,
                                    onCopied = viewModel::emitMessage,
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }

            // Elevated Floating Pill Navigation Dock (phones / compact width)
            if (!useRail && visibleTabs.size > 1) {
                FloatingPillNavigationDock(
                    tabs = visibleTabs,
                    selectedTab = effectiveTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                )
            }
        }
    }

    // Kid-Safe Access Notice shown BEFORE any external folder/file/photo picker
    pendingAccessAction?.let { action ->
        KidSafeAccessNoticeSheet(
            action = action,
            onCancel = viewModel::dismissAccessNotice,
            onContinue = {
                viewModel.dismissAccessNotice()
                when (action) {
                    PendingAccessAction.MOUNT_FOLDER -> mountFolderLauncher.launch(null)
                    PendingAccessAction.IMPORT_FILE -> importFileLauncher.launch(arrayOf("*/*"))
                    PendingAccessAction.IMPORT_PHOTO -> importPhotoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
        )
    }

    if (showSafetyGuide) {
        AccessSafetyGuideSheet(
            mountedRoots = storageRoots.filter { it.providerType == ProviderType.SAF },
            onUnmountRoot = viewModel::unmountRoot,
            onDismiss = viewModel::dismissSafetyGuide
        )
    }

    if (showAddSheet) {
        AddItemBottomSheet(
            safEnabled = showSafMount,
            onDismiss = { showAddSheet = false },
            onNewFolder = { showNewFolderDialog = true },
            onNewTextFile = { showNewFileDialog = true },
            onImportFile = { viewModel.requestAccessAction(PendingAccessAction.IMPORT_FILE) },
            onImportPhoto = { viewModel.requestAccessAction(PendingAccessAction.IMPORT_PHOTO) },
            onMountFolder = { viewModel.requestAccessAction(PendingAccessAction.MOUNT_FOLDER) }
        )
    }

    contextMenuEntry?.let { entry ->
        FileContextActionSheet(
            entry = entry,
            isPinned = bookmarks.any { it.pathOrUri == entry.pathOrUri },
            enabledModuleIds = installedIds,
            onDismiss = { contextMenuEntry = null },
            onOpen = { viewModel.onFileTapped(entry) },
            onRename = { renameTarget = entry },
            onCopy = { viewModel.setClipboard(ClipboardMode.COPY, listOf(entry)) },
            onMove = { viewModel.setClipboard(ClipboardMode.MOVE, listOf(entry)) },
            onToggleBookmark = { viewModel.toggleBookmark(entry) },
            onCompressZip = { zipTargets = listOf(entry) },
            onExtractZip = { viewModel.extractArchiveToSubfolder(entry) },
            onInspect = { viewModel.openInspector(entry) },
            onConvertImage = { viewModel.openImageConverter(entry) },
            onOpenHexViewer = { viewModel.openHexViewer(entry) },
            onOpenInDiff = { viewModel.openTextDiffWithFile(entry) },
            onShare = { shareEntry(entry) },
            onDelete = { deleteTargets = listOf(entry) }
        )
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_new_folder),
            label = "Folder name",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                viewModel.createFolder(name)
            }
        )
    }

    if (showNewFileDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_new_file),
            label = "File name (e.g. notes.md)",
            initialValue = "note.txt",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showNewFileDialog = false },
            onConfirm = { name ->
                showNewFileDialog = false
                viewModel.createTextFile(name)
            }
        )
    }

    renameTarget?.let { entry ->
        TextInputDialog(
            title = stringResource(R.string.action_rename),
            label = "New name",
            initialValue = entry.name,
            confirmLabel = stringResource(R.string.action_rename),
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                viewModel.renameEntry(entry, newName)
            }
        )
    }

    zipTargets?.let { targets ->
        val defaultName = if (targets.size == 1) {
            "${targets.first().name.substringBeforeLast('.')}.zip"
        } else {
            "archive.zip"
        }
        TextInputDialog(
            title = stringResource(R.string.action_compress_zip),
            label = "Archive name",
            initialValue = defaultName,
            confirmLabel = "Compress",
            onDismiss = { zipTargets = null },
            onConfirm = { zipName ->
                zipTargets = null
                viewModel.compressEntriesToZip(targets, zipName)
            }
        )
    }

    deleteTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteTargets = null },
            title = {
                Text(if (targets.size == 1) "Delete \"${targets.first().name}\"?" else "Delete ${targets.size} items?")
            },
            text = { Text("This permanently removes the selected items from storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTargets = null
                        viewModel.deleteEntries(targets)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargets = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    archiveSheet?.let { sheet ->
        ArchiveInspectorSheet(
            state = sheet,
            onDismiss = viewModel::closeArchiveInspector,
            onExtract = { viewModel.extractArchiveToSubfolder(sheet.entry) }
        )
    }

    inspectorSheet?.let { sheet ->
        InspectorChecksumSheet(
            state = sheet,
            onDismiss = viewModel::closeInspector,
            onCopied = viewModel::emitMessage
        )
    }

    batchRenameTargets?.let { targets ->
        BatchRenameDialog(
            entries = targets,
            onDismiss = viewModel::closeBatchRename,
            onApply = { rule -> viewModel.applyBatchRename(targets, rule) }
        )
    }
}

@Composable
private fun FloatingPillNavigationDock(
    tabs: List<AppTab>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth().widthIn(max = 420.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                val containerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(containerColor)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("nav_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tabIcon(tab, selected),
                            contentDescription = tabLabel(tab),
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.FILES -> stringResource(R.string.nav_files)
    AppTab.TOOLS -> stringResource(R.string.nav_tools)
    AppTab.MODULES -> stringResource(R.string.nav_modules)
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.FILES -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    AppTab.TOOLS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Build
    AppTab.MODULES -> if (selected) Icons.Rounded.Widgets else Icons.Outlined.Widgets
}

private fun java.io.InputStream.readBytesBounded(maxBytes: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (total < maxBytes) {
        val read = read(buf, 0, minOf(buf.size, maxBytes - total))
        if (read == -1) break
        out.write(buf, 0, read)
        total += read
    }
    return out.toByteArray()
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
