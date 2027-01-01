package com.example.ui.screens.tools

import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.FileEntry
import com.example.core.model.ProviderType
import com.example.data.storage.FileFormatUtils
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

// --- PRO 1: Hex & Binary Inspector ---

@Composable
fun HexViewerScreen(
    entry: FileEntry,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val chunkSize = 1024
    var offset by remember { mutableIntStateOf(0) }
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }
    var totalRead by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entry.pathOrUri, offset) {
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = if (entry.providerType == ProviderType.LOCAL) {
                    File(entry.pathOrUri).inputStream()
                } else {
                    context.contentResolver.openInputStream(Uri.parse(entry.pathOrUri))
                } ?: throw IllegalStateException("Cannot open file stream")

                val buf = ByteArray(chunkSize)
                val read = stream.use { s ->
                    if (offset > 0) s.skip(offset.toLong())
                    s.read(buf)
                }
                if (read <= 0) {
                    totalRead = 0
                    lines = emptyList()
                } else {
                    totalRead = read
                    lines = buildList {
                        var i = 0
                        while (i < read) {
                            val end = minOf(i + 8, read)
                            val addr = (offset + i).toString(16).padStart(6, '0').uppercase()
                            val hex = (i until end).joinToString(" ") { idx ->
                                "%02X".format(buf[idx].toInt() and 0xFF)
                            }.padEnd(23)
                            val ascii = (i until end).map { idx ->
                                val c = buf[idx].toInt() and 0xFF
                                if (c in 32..126) c.toChar() else '.'
                            }.joinToString("")
                            add("$addr  $hex  |$ascii|")
                            i += 8
                        }
                    }
                }
            }.onFailure { errorMsg = it.message ?: "Failed to read binary bytes" }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = entry.name,
            subtitle = "Hex Dump • ${FileFormatUtils.formatBytes(entry.sizeBytes)} • Offset 0x${offset.toString(16).uppercase()}",
            onClose = onClose
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(lines) { row ->
                        Text(
                            text = row,
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(enabled = offset > 0, onClick = { offset = (offset - chunkSize).coerceAtLeast(0) }) {
                    Text("Prev 1 KB")
                }
                Text("${totalRead} B shown", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                OutlinedButton(
                    enabled = (offset + chunkSize).toLong() < entry.sizeBytes,
                    onClick = { offset += chunkSize }
                ) {
                    Text("Next 1 KB")
                }
            }
        }
    }
}

// --- PRO 2: Offline Markdown Live Preview ---

@Composable
fun MarkdownPreviewScreen(
    title: String,
    initialMarkdown: String,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var source by remember(initialMarkdown) { mutableStateOf(initialMarkdown) }
    var editMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = title,
            subtitle = "Markdown Live Preview • Offline",
            onClose = onClose,
            actions = {
                FilterChip(
                    selected = editMode,
                    onClick = { editMode = !editMode },
                    label = { Text(if (editMode) "Preview" else "Edit") },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        )
        if (editMode) {
            OutlinedTextField(
                value = source,
                onValueChange = { source = it },
                label = { Text("Markdown source") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        } else {
            val blocks = remember(source) { parseMarkdownBlocks(source) }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(blocks) { block ->
                    when (block) {
                        is MdBlock.Heading -> Text(
                            text = block.text,
                            style = when (block.level) {
                                1 -> MaterialTheme.typography.headlineMedium
                                2 -> MaterialTheme.typography.titleLarge
                                else -> MaterialTheme.typography.titleMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        is MdBlock.Code -> Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = block.content,
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        is MdBlock.Quote -> Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = block.text,
                                fontStyle = FontStyle.Italic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                        is MdBlock.Task -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (block.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(block.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        is MdBlock.Bullet -> Text("•  ${block.text}", style = MaterialTheme.typography.bodyMedium)
                        MdBlock.Rule -> HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        is MdBlock.Paragraph -> Text(
                            text = block.text.replace("**", "").replace("`", ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Code(val content: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Task(val checked: Boolean, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data object Rule : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val lines = raw.lines()
    var inCode = false
    val codeBuf = StringBuilder()
    for (line in lines) {
        if (line.trimStart().startsWith("```")) {
            if (inCode) {
                result.add(MdBlock.Code(codeBuf.toString().trimEnd()))
                codeBuf.clear()
                inCode = false
            } else {
                inCode = true
            }
            continue
        }
        if (inCode) {
            codeBuf.appendLine(line)
            continue
        }
        val t = line.trim()
        when {
            t.isEmpty() -> Unit
            t == "---" || t == "***" -> result.add(MdBlock.Rule)
            t.startsWith("### ") -> result.add(MdBlock.Heading(3, t.removePrefix("### ")))
            t.startsWith("## ") -> result.add(MdBlock.Heading(2, t.removePrefix("## ")))
            t.startsWith("# ") -> result.add(MdBlock.Heading(1, t.removePrefix("# ")))
            t.startsWith("> ") -> result.add(MdBlock.Quote(t.removePrefix("> ")))
            t.startsWith("- [x] ", ignoreCase = true) -> result.add(MdBlock.Task(true, t.drop(6)))
            t.startsWith("- [ ] ") -> result.add(MdBlock.Task(false, t.drop(6)))
            t.startsWith("- ") || t.startsWith("* ") -> result.add(MdBlock.Bullet(t.drop(2)))
            else -> result.add(MdBlock.Paragraph(t))
        }
    }
    if (inCode && codeBuf.isNotEmpty()) result.add(MdBlock.Code(codeBuf.toString().trimEnd()))
    return result
}

// --- PRO 3: Offline SQLite Read-Only Table Viewer ---

@Composable
fun SqliteViewerScreen(
    entry: FileEntry,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var tempFile by remember { mutableStateOf<File?>(null) }
    var db by remember { mutableStateOf<SQLiteDatabase?>(null) }
    var tables by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeTable by remember { mutableStateOf<String?>(null) }
    var columns by remember { mutableStateOf<List<String>>(emptyList()) }
    var rows by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entry.pathOrUri) {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = if (entry.providerType == ProviderType.LOCAL) {
                    File(entry.pathOrUri)
                } else {
                    val tmp = File(context.cacheDir, "toji_db_${System.currentTimeMillis()}.db")
                    context.contentResolver.openInputStream(Uri.parse(entry.pathOrUri))?.use { input ->
                        FileOutputStream(tmp).use { output -> input.copyTo(output) }
                    }
                    tempFile = tmp
                    tmp
                }
                val database = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                db = database
                val list = mutableListOf<String>()
                database.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { c ->
                    while (c.moveToNext()) list.add(c.getString(0))
                }
                tables = list
                activeTable = list.firstOrNull()
            }.onFailure { errorMsg = it.message ?: "Not a valid SQLite database" }
        }
    }

    LaunchedEffect(db, activeTable) {
        val database = db ?: return@LaunchedEffect
        val table = activeTable ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = table.replace("\"", "\"\"")
                database.rawQuery("SELECT * FROM \"$safeTable\" LIMIT 100", null).use { cursor ->
                    columns = cursor.columnNames.toList()
                    val data = mutableListOf<List<String>>()
                    while (cursor.moveToNext()) {
                        data.add((0 until cursor.columnCount).map { idx ->
                            runCatching { cursor.getString(idx) ?: "NULL" }.getOrDefault("<blob>")
                        })
                    }
                    rows = data
                }
            }.onFailure { errorMsg = it.message }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { db?.close() }
            tempFile?.delete()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = entry.name,
            subtitle = "SQLite Read-Only • ${tables.size} table(s)",
            onClose = onClose
        )
        when {
            errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
            db == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            tables.isEmpty() -> Text("No user tables found in this database.", modifier = Modifier.padding(20.dp))
            else -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tables) { table ->
                        FilterChip(
                            selected = table == activeTable,
                            onClick = { activeTable = table },
                            label = { Text(table) }
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(modifier = Modifier.padding(8.dp)) {
                            columns.forEach { col ->
                                Text(
                                    text = col,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(120.dp).padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                    rows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .background(
                                    if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .padding(8.dp)
                        ) {
                            row.forEach { cell ->
                                Text(
                                    text = cell,
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(120.dp).padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- PRO 4: Offline Regex & Text Lab ---

@Composable
fun RegexLabScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var pattern by remember { mutableStateOf("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b") }
    var replaceWith by remember { mutableStateOf("[email]") }
    var sample by remember { mutableStateOf("Contact team@example.org or support@toji.local for offline module help.") }
    var ignoreCase by remember { mutableStateOf(true) }

    val regexOutcome = remember(pattern, ignoreCase, sample, replaceWith) {
        runCatching {
            val opts = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
            val rx = Regex(pattern, opts)
            val matches = rx.findAll(sample).map { it.value }.toList()
            val replaced = rx.replace(sample, replaceWith)
            Triple(matches, replaced, null as String?)
        }.getOrElse { Triple(emptyList(), sample, it.message ?: "Invalid regex pattern") }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = "Regex & Text Lab",
            subtitle = "${regexOutcome.first.size} match(es) • Offline",
            onClose = onClose
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = pattern,
                onValueChange = { pattern = it },
                label = { Text("Regex pattern") },
                isError = regexOutcome.third != null,
                supportingText = regexOutcome.third?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = replaceWith,
                onValueChange = { replaceWith = it },
                label = { Text("Replace with") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
                Text("Case-insensitive", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = sample,
                onValueChange = { sample = it },
                label = { Text("Sample text") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Matched Tokens (${regexOutcome.first.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (regexOutcome.first.isEmpty()) "No matches" else regexOutcome.first.joinToString("\n"),
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Text("Replace Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = regexOutcome.second,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
