package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.BatchRenameRule
import com.example.core.model.FileEntry
import com.example.core.model.FileKind
import com.example.core.modules.ModuleIds
import com.example.data.storage.BatchRenameEngine
import com.example.data.storage.FileFormatUtils
import com.example.ui.ArchiveSheetState
import com.example.ui.InspectorSheetState
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemBottomSheet(
    safEnabled: Boolean,
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onNewTextFile: () -> Unit,
    onImportFile: () -> Unit,
    onImportPhoto: () -> Unit,
    onMountFolder: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Add to this folder",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            SheetActionRow(
                icon = Icons.Rounded.CreateNewFolder,
                label = stringResource(R.string.action_new_folder),
                subtitle = "Organize files inside a new directory",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                onClick = { onDismiss(); onNewFolder() },
                modifier = Modifier.testTag("add_new_folder")
            )
            SheetActionRow(
                icon = Icons.Rounded.NoteAdd,
                label = stringResource(R.string.action_new_file),
                subtitle = "Create a .txt, .md, or .json file and open editor",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                onClick = { onDismiss(); onNewTextFile() },
                modifier = Modifier.testTag("add_new_file")
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            SheetActionRow(
                icon = Icons.Rounded.UploadFile,
                label = stringResource(R.string.action_import_file),
                subtitle = "Copy any document from your device",
                onClick = { onDismiss(); onImportFile() }
            )
            SheetActionRow(
                icon = Icons.Rounded.Image,
                label = stringResource(R.string.action_import_photo),
                subtitle = "Use Android Photo Picker (zero extra permissions)",
                onClick = { onDismiss(); onImportPhoto() }
            )
            if (safEnabled) {
                SheetActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    label = stringResource(R.string.action_mount_folder),
                    subtitle = "Connect a real device folder persistently",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    containerTint = MaterialTheme.colorScheme.tertiaryContainer,
                    onClick = { onDismiss(); onMountFolder() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileContextActionSheet(
    entry: FileEntry,
    isPinned: Boolean,
    enabledModuleIds: Set<String>,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCompressZip: () -> Unit,
    onExtractZip: () -> Unit,
    onInspect: () -> Unit,
    onConvertImage: (() -> Unit)? = null,
    onOpenHexViewer: (() -> Unit)? = null,
    onOpenInDiff: (() -> Unit)? = null,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FileKindBadge(kind = entry.kind, size = 44.dp, iconSize = 22.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (entry.isDirectory) "Folder" else FileFormatUtils.formatBytes(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))

            SheetActionRow(
                icon = Icons.Rounded.FolderOpen,
                label = if (entry.isDirectory) "Open folder" else "Open",
                onClick = { onDismiss(); onOpen() }
            )
            if (ModuleIds.STANDARD_OPS in enabledModuleIds) {
                SheetActionRow(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = stringResource(R.string.action_rename),
                    onClick = { onDismiss(); onRename() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = stringResource(R.string.action_copy),
                    onClick = { onDismiss(); onCopy() }
                )
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                    label = stringResource(R.string.action_move),
                    onClick = { onDismiss(); onMove() }
                )
            }
            if (entry.isDirectory && ModuleIds.BOOKMARKS_RECENTS in enabledModuleIds) {
                SheetActionRow(
                    icon = if (isPinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = stringResource(if (isPinned) R.string.action_unbookmark else R.string.action_bookmark),
                    onClick = { onDismiss(); onToggleBookmark() }
                )
            }
            if (ModuleIds.ARCHIVE_ZIP in enabledModuleIds) {
                if (entry.kind == FileKind.ARCHIVE) {
                    SheetActionRow(
                        icon = Icons.Rounded.Unarchive,
                        label = stringResource(R.string.action_extract_zip),
                        onClick = { onDismiss(); onExtractZip() }
                    )
                } else {
                    SheetActionRow(
                        icon = Icons.Rounded.Archive,
                        label = stringResource(R.string.action_compress_zip),
                        onClick = { onDismiss(); onCompressZip() }
                    )
                }
            }
            if (ModuleIds.INSPECTOR_HASH in enabledModuleIds) {
                SheetActionRow(
                    icon = Icons.Rounded.Info,
                    label = stringResource(R.string.action_inspect),
                    onClick = { onDismiss(); onInspect() }
                )
            }
            if (!entry.isDirectory && entry.kind == FileKind.IMAGE &&
                ModuleIds.IMAGE_CONVERTER in enabledModuleIds && onConvertImage != null
            ) {
                SheetActionRow(
                    icon = Icons.Rounded.Transform,
                    label = "Convert Image",
                    onClick = { onDismiss(); onConvertImage() }
                )
            }
            if (!entry.isDirectory && entry.kind == FileKind.TEXT &&
                ModuleIds.TEXT_DIFF in enabledModuleIds && onOpenInDiff != null
            ) {
                SheetActionRow(
                    icon = Icons.Rounded.Difference,
                    label = "Compare in Diff",
                    onClick = { onDismiss(); onOpenInDiff() }
                )
            }
            if (!entry.isDirectory && ModuleIds.HEX_VIEWER in enabledModuleIds && onOpenHexViewer != null) {
                SheetActionRow(
                    icon = Icons.Rounded.DataObject,
                    label = "Open in Hex Viewer",
                    onClick = { onDismiss(); onOpenHexViewer() }
                )
            }
            if (!entry.isDirectory && ModuleIds.STANDARD_OPS in enabledModuleIds) {
                SheetActionRow(
                    icon = Icons.Rounded.Share,
                    label = stringResource(R.string.action_share),
                    onClick = { onDismiss(); onShare() }
                )
            }
            if (ModuleIds.STANDARD_OPS in enabledModuleIds) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                    containerTint = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    onClick = { onDismiss(); onDelete() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveInspectorSheet(
    state: ArchiveSheetState,
    onDismiss: () -> Unit,
    onExtract: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileKindBadge(kind = FileKind.ARCHIVE, size = 44.dp, iconSize = 22.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.entries.size} entries inside • ${FileFormatUtils.formatBytes(state.entry.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                        ) {
                            items(state.entries) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = item.entryPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!item.isDirectory) {
                                        Text(
                                            text = FileFormatUtils.formatBytes(item.sizeBytes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_close))
                }
                Button(
                    onClick = onExtract,
                    enabled = !state.isLoading && state.error == null,
                    modifier = Modifier.weight(1f).testTag("extract_zip_button")
                ) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extract Here")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorChecksumSheet(
    state: InspectorSheetState,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileKindBadge(kind = state.entry.kind, size = 46.dp, iconSize = 24.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.entry.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Inspector & Checksum",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                }
                state.inspection != null -> {
                    val info = state.inspection
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            InspectorRow("Location", info.readablePath, monospace = true)
                            InspectorRow("Type / MIME", info.entry.mimeType)
                            InspectorRow("Extension", info.extension)
                            InspectorRow(
                                "Size",
                                if (info.entry.isDirectory) "${info.itemCountInside ?: 0} items inside"
                                else "${FileFormatUtils.formatBytes(info.entry.sizeBytes)} (${info.entry.sizeBytes} bytes)"
                            )
                            InspectorRow("Permissions", info.permissions, monospace = true)
                            InspectorRow("Modified", FileFormatUtils.formatFullDate(info.entry.lastModifiedMillis))
                        }
                    }

                    if (!info.entry.isDirectory) {
                        HashCopyCard("MD5", info.md5) {
                            clipboardManager.setText(AnnotatedString(info.md5))
                            onCopied("Copied MD5 hash")
                        }
                        HashCopyCard("SHA-256", info.sha256) {
                            clipboardManager.setText(AnnotatedString(info.sha256))
                            onCopied("Copied SHA-256 hash")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String, monospace: Boolean = false) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (monospace) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) JetBrainsMono else null,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HashCopyCard(label: String, hash: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = hash,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun BatchRenameDialog(
    entries: List<FileEntry>,
    onDismiss: () -> Unit,
    onApply: (BatchRenameRule) -> Unit
) {
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var addNumbering by remember { mutableStateOf(false) }

    val rule = remember(prefix, suffix, findText, replaceText, addNumbering) {
        BatchRenameRule(
            prefix = prefix,
            suffix = suffix,
            findText = findText,
            replaceText = replaceText,
            addNumbering = addNumbering
        )
    }
    val previews = remember(entries, rule) { BatchRenameEngine.buildPreviews(entries, rule) }
    val changedCount = previews.count { it.hasChanged && it.isValid }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Rename (${entries.size})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it },
                    label = { Text("Prefix") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = suffix,
                    onValueChange = { suffix = it },
                    label = { Text("Suffix") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text("Find") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text("Replace") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { addNumbering = !addNumbering }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = addNumbering, onCheckedChange = { addNumbering = it })
                    Text("Append sequence numbers (_01, _02...)", style = MaterialTheme.typography.bodySmall)
                }
                Text("Live Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        previews.take(4).forEach { p ->
                            Text(
                                text = "${p.entry.name} → ${p.proposedName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (p.hasChanged) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (previews.size > 4) {
                            Text(
                                text = "+${previews.size - 4} more...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(rule) },
                enabled = changedCount > 0,
                modifier = Modifier.testTag("batch_rename_confirm")
            ) {
                Text("Rename ($changedCount)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("text_dialog_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = value.trim().isNotEmpty(),
                modifier = Modifier.testTag("text_dialog_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
