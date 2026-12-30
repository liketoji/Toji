package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.ClipboardMode
import com.example.core.model.FileEntry
import com.example.core.model.FileFilter
import com.example.core.model.FileSortOption
import com.example.core.model.StorageRoot
import com.example.core.modules.ModuleIds
import com.example.data.local.BookmarkEntity
import com.example.data.storage.FileFormatUtils
import com.example.ui.BrowserUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileKindBadge

@Composable
fun FilesScreen(
    state: BrowserUiState,
    storageRoots: List<StorageRoot>,
    bookmarks: List<BookmarkEntity>,
    enabledModuleIds: Set<String>,
    onSelectRoot: (StorageRoot) -> Unit,
    onNavigateBreadcrumb: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onToggleGridView: () -> Unit,
    onSetSort: (FileSortOption) -> Unit,
    onSetFilter: (FileFilter) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onItemClick: (FileEntry) -> Unit,
    onItemLongClick: (FileEntry) -> Unit,
    onItemMenuClick: (FileEntry) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onZipSelected: () -> Unit,
    onBatchRenameSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onPasteClipboard: () -> Unit,
    onClearClipboard: () -> Unit,
    onToggleCurrentFolderBookmark: () -> Unit,
    onOpenAddSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val searchEnabled = ModuleIds.SEARCH_FILTER in enabledModuleIds
    val bookmarksEnabled = ModuleIds.BOOKMARKS_RECENTS in enabledModuleIds
    val zipEnabled = ModuleIds.ARCHIVE_ZIP in enabledModuleIds
    val batchRenameEnabled = ModuleIds.BATCH_RENAME in enabledModuleIds
    val isCurrentPinned = bookmarks.any { it.pathOrUri == state.currentPathOrUri }

    var showRootMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Browser Bar (switches cleanly between Normal, Search, and Selection modes)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    state.isSelectionMode -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.testTag("clear_selection_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_selection)
                                )
                            }
                            Text(
                                text = "${state.selectedIds.size} selected",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.testTag("select_all_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DoneAll,
                                    contentDescription = "Select all"
                                )
                            }
                        }
                    }
                    state.isSearchOpen -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = { Text("Search in ${state.activeRoot.label}...") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(onClick = onCloseSearch) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close search")
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("files_search_input")
                            )
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.breadcrumbs.size > 1) {
                                IconButton(
                                    onClick = onNavigateUp,
                                    modifier = Modifier.testTag("files_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            // Root Switcher Dropdown Pill
                            Box(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showRootMenu = true }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("root_switcher_button"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.breadcrumbs.lastOrNull()?.label ?: state.activeRoot.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = "Switch storage space",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRootMenu,
                                    onDismissRequest = { showRootMenu = false }
                                ) {
                                    storageRoots.forEach { root ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(root.label, fontWeight = FontWeight.Medium)
                                                    Text(
                                                        root.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                            },
                                            onClick = {
                                                showRootMenu = false
                                                onSelectRoot(root)
                                            }
                                        )
                                    }
                                }
                            }

                            if (searchEnabled) {
                                IconButton(
                                    onClick = onOpenSearch,
                                    modifier = Modifier.testTag("files_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = stringResource(R.string.action_search)
                                    )
                                }
                            }
                            if (bookmarksEnabled) {
                                IconButton(
                                    onClick = onToggleCurrentFolderBookmark,
                                    modifier = Modifier.testTag("bookmark_folder_button")
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentPinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = stringResource(
                                            if (isCurrentPinned) R.string.action_unbookmark else R.string.action_bookmark
                                        ),
                                        tint = if (isCurrentPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.testTag("sort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = stringResource(R.string.cd_sort_filter)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    FileSortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    fontWeight = if (option == state.sortOption) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (option == state.sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                showSortMenu = false
                                                onSetSort(option)
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onToggleGridView,
                                modifier = Modifier.testTag("view_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = stringResource(R.string.cd_toggle_view)
                                )
                            }
                        }
                    }
                }

                // Breadcrumb Path Strip
                if (state.breadcrumbs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.breadcrumbs.forEachIndexed { idx, segment ->
                            val isLast = idx == state.breadcrumbs.lastIndex
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isLast) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .clickable(enabled = !isLast) { onNavigateBreadcrumb(segment.pathOrUri) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = segment.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Filter Chips (if Search & Smart Filter module active)
                if (searchEnabled) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(FileFilter.entries, key = { it.name }) { filter ->
                            val selected = state.activeFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSetFilter(filter) },
                                label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }

        // Clipboard Banner (Copy / Move Paste Bar)
        AnimatedVisibility(visible = state.clipboard != null) {
            state.clipboard?.let { clip ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (clip.mode == ClipboardMode.COPY) Icons.Rounded.ContentCopy else Icons.AutoMirrored.Rounded.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${clip.items.size} item${if (clip.items.size == 1) "" else "s"} to ${if (clip.mode == ClipboardMode.COPY) "copy" else "move"}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onPasteClipboard)
                                .testTag("paste_here_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_paste), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = onClearClipboard) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    }
                }
            }
        }

        // Main File List / Grid
        Box(modifier = Modifier.weight(1f)) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.errorMessage != null -> {
                    EmptyStateCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Couldn't open folder",
                        subtitle = state.errorMessage,
                        modifier = Modifier.padding(20.dp)
                    )
                }
                state.displayedEntries.isEmpty() -> {
                    val isSearchingOrFiltered = state.searchQuery.isNotBlank() || state.activeFilter != FileFilter.ALL
                    EmptyStateCard(
                        icon = if (isSearchingOrFiltered) Icons.Rounded.Search else Icons.Rounded.FolderOpen,
                        title = stringResource(
                            if (isSearchingOrFiltered) R.string.empty_search_title else R.string.empty_folder_title
                        ),
                        subtitle = stringResource(
                            if (isSearchingOrFiltered) R.string.empty_search_subtitle else R.string.empty_folder_subtitle
                        ),
                        actionLabel = if (isSearchingOrFiltered) "Clear Filter" else "Add or Import",
                        onAction = {
                            if (isSearchingOrFiltered) {
                                onSetFilter(FileFilter.ALL)
                                if (state.searchQuery.isNotBlank()) onCloseSearch()
                            } else {
                                onOpenAddSheet()
                            }
                        },
                        modifier = Modifier.padding(20.dp)
                    )
                }
                state.isGridView -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 136.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.displayedEntries, key = { it.id }) { entry ->
                            FileGridCard(
                                entry = entry,
                                isSelected = entry.id in state.selectedIds,
                                onClick = { onItemClick(entry) },
                                onLongClick = { onItemLongClick(entry) },
                                onMenuClick = { onItemMenuClick(entry) }
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.displayedEntries, key = { it.id }) { entry ->
                            FileListRow(
                                entry = entry,
                                isSelected = entry.id in state.selectedIds,
                                selectionMode = state.isSelectionMode,
                                onClick = { onItemClick(entry) },
                                onLongClick = { onItemLongClick(entry) },
                                onMenuClick = { onItemMenuClick(entry) }
                            )
                        }
                    }
                }
            }
        }

        // Contextual Batch Action Bar when items are selected
        AnimatedVisibility(visible = state.isSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val opsEnabled = ModuleIds.STANDARD_OPS in enabledModuleIds
                    if (opsEnabled) {
                        BatchActionPill(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy",
                            onClick = onCopySelected,
                            testTag = "batch_copy_btn"
                        )
                        BatchActionPill(
                            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                            label = "Move",
                            onClick = onMoveSelected,
                            testTag = "batch_move_btn"
                        )
                    }
                    if (zipEnabled) {
                        BatchActionPill(
                            icon = Icons.Rounded.Archive,
                            label = "ZIP",
                            onClick = onZipSelected,
                            testTag = "batch_zip_btn"
                        )
                    }
                    if (batchRenameEnabled) {
                        BatchActionPill(
                            icon = Icons.Rounded.DriveFileRenameOutline,
                            label = "Rename",
                            onClick = onBatchRenameSelected,
                            testTag = "batch_rename_btn"
                        )
                    }
                    if (opsEnabled) {
                        BatchActionPill(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Delete",
                            isDanger = true,
                            onClick = onDeleteSelected,
                            testTag = "batch_delete_btn"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    entry: FileEntry,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val container = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("file_row_${entry.name}"),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                FileKindBadge(kind = entry.kind, size = 44.dp, iconSize = 22.dp)
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val metaText = if (entry.isDirectory) {
                    val count = if (entry.childCount > 0) "${entry.childCount} items • " else "Folder • "
                    "$count${FileFormatUtils.formatDate(entry.lastModifiedMillis)}"
                } else {
                    "${FileFormatUtils.formatBytes(entry.sizeBytes)} • ${FileFormatUtils.formatDate(entry.lastModifiedMillis)}"
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (!selectionMode) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("file_menu_${entry.name}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    entry: FileEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FileKindBadge(kind = entry.kind, size = 46.dp, iconSize = 24.dp)
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (entry.isDirectory) "Folder" else FileFormatUtils.formatBytes(entry.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BatchActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
