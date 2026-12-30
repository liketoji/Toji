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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.ClipboardMode
import com.example.core.model.FileEntry
import com.example.core.model.FileKind
import com.example.core.modules.ModuleIds
import com.example.ui.AppTab
import com.example.ui.TojiViewModel
import com.example.ui.components.AddItemBottomSheet
import com.example.ui.components.ArchiveInspectorSheet
import com.example.ui.components.BatchRenameDialog
import com.example.ui.components.FileContextActionSheet
import com.example.ui.components.InspectorChecksumSheet
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.BareboneSetupScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.GitHubModuleLoaderSheet
import com.example.ui.screens.ImageViewerScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.TextEditorScreen
import com.example.ui.theme.AutoThemeEngine
import com.example.ui.theme.TojiTheme
import kotlinx.coroutines.launch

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
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val moduleStates by viewModel.moduleStates.collectAsStateWithLifecycle()
    val installedIds by viewModel.installedModuleIds.collectAsStateWithLifecycle()
    val savedSources by viewModel.savedSources.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val storageRoots by viewModel.storageRoots.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val gitHubState by viewModel.gitHubState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val imageViewerEntry by viewModel.imageViewerEntry.collectAsStateWithLifecycle()
    val archiveSheet by viewModel.archiveSheet.collectAsStateWithLifecycle()
    val inspectorSheet by viewModel.inspectorSheet.collectAsStateWithLifecycle()
    val batchRenameTargets by viewModel.batchRenameTargets.collectAsStateWithLifecycle()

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

    // Avoid flashing barebone screen before Room emits first row
    if (!hasLoadedModules) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    // FIRST RUN / ZERO MODULES INSTALLED:
    // Show ONLY the barebone Install Modules page — zero tabs, zero nav bars, zero features.
    if (installedIds.isEmpty()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            BareboneSetupScreen(
                isOnline = isOnline,
                availableModules = moduleStates,
                onOpenGitHubLoader = { viewModel.openGitHubLoader() },
                onInstallModule = { id -> viewModel.installModule(id) },
                modifier = Modifier.padding(innerPadding)
            )
        }
        if (gitHubState.isVisible) {
            GitHubModuleLoaderSheet(
                state = gitHubState,
                installedIds = installedIds,
                onUrlChange = viewModel::updateGitHubUrl,
                onFetch = viewModel::fetchGitHubManifest,
                onInstallOne = { id, sourceUrl -> viewModel.installModule(id, sourceUrl) },
                onInstallAll = { gitHubState.loadedManifest?.let(viewModel::installAllSupportedFromManifest) },
                onCopied = viewModel::emitMessage,
                onDismiss = viewModel::closeGitHubLoader
            )
        }
        return
    }

    // Full-screen active module overlays
    when {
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
        add(AppTab.MODULES)
    }
    val effectiveTab = if (currentTab in visibleTabs) currentTab else AppTab.MODULES

    BackHandler(enabled = effectiveTab == AppTab.FILES) {
        val handled = viewModel.navigateUp()
        if (!handled) viewModel.selectTab(AppTab.MODULES)
    }

    val showStandardOps = ModuleIds.STANDARD_OPS in installedIds
    val showSafMount = ModuleIds.SAF_MOUNT in installedIds

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (effectiveTab == AppTab.FILES && !browserState.isSelectionMode && (showStandardOps || showSafMount)) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddSheet = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("New") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_item")
                    )
                }
            },
            bottomBar = {
                if (!useRail && visibleTabs.size > 1) {
                    NavigationBar {
                        visibleTabs.forEach { tab ->
                            val selected = effectiveTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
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
                        AppTab.MODULES -> {
                            ModulesScreen(
                                isOnline = isOnline,
                                moduleStates = moduleStates,
                                savedSources = savedSources,
                                onInstallModule = { id -> viewModel.installModule(id) },
                                onUninstallModule = viewModel::uninstallModule,
                                onOpenGitHubLoader = { url -> viewModel.openGitHubLoader(url) },
                                onRemoveSource = viewModel::removeSavedSource,
                                onResetToBarebone = viewModel::resetToBarebone,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (gitHubState.isVisible) {
        GitHubModuleLoaderSheet(
            state = gitHubState,
            installedIds = installedIds,
            onUrlChange = viewModel::updateGitHubUrl,
            onFetch = viewModel::fetchGitHubManifest,
            onInstallOne = { id, sourceUrl -> viewModel.installModule(id, sourceUrl) },
            onInstallAll = { gitHubState.loadedManifest?.let(viewModel::installAllSupportedFromManifest) },
            onCopied = viewModel::emitMessage,
            onDismiss = viewModel::closeGitHubLoader
        )
    }

    if (showAddSheet) {
        AddItemBottomSheet(
            safEnabled = showSafMount,
            onDismiss = { showAddSheet = false },
            onNewFolder = { showNewFolderDialog = true },
            onNewTextFile = { showNewFileDialog = true },
            onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
            onImportPhoto = {
                importPhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onMountFolder = { mountFolderLauncher.launch(null) }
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
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.FILES -> stringResource(R.string.nav_files)
    AppTab.MODULES -> stringResource(R.string.nav_modules)
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.FILES -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    AppTab.MODULES -> if (selected) Icons.Rounded.Widgets else Icons.Outlined.Widgets
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
