package com.example.ui.screens.tools

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.JetBrainsMono
import org.json.JSONArray
import org.json.JSONObject

// --- INDUSTRY 1: Offline, Network-Isolated HTML & JS Live Runner ---

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlSandboxScreen(
    title: String,
    initialHtml: String,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var code by remember(initialHtml) {
        mutableStateOf(
            initialHtml.ifBlank {
                """
                <!doctype html>
                <html>
                <body style="font-family:sans-serif;padding:24px;">
                  <h2>Toji Offline Sandbox</h2>
                  <p id="out">Tap the button to test local JS.</p>
                  <button onclick="document.getElementById('out').innerText='Ran offline at ' + new Date().toLocaleTimeString()">Run Script</button>
                </body>
                </html>
                """.trimIndent()
            }
        )
    }
    var showSource by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = title,
            subtitle = "Network-isolated offline runner",
            onClose = onClose,
            actions = {
                FilterChip(
                    selected = showSource,
                    onClick = { showSource = !showSource },
                    label = { Text(if (showSource) "Run" else "Code") },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        )
        if (showSource) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("HTML / CSS / JS source") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        loadDataWithBaseURL(null, code, "text/html", "UTF-8", null)
                    }
                },
                update = { webView ->
                    webView.loadDataWithBaseURL(null, code, "text/html", "UTF-8", null)
                },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

// --- INDUSTRY 2: Offline JSON / CSV Data Studio ---

@Composable
fun DataStudioScreen(
    initialInput: String = "",
    onCopied: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val clipboard = LocalClipboardManager.current
    var input by remember(initialInput) {
        mutableStateOf(
            initialInput.ifBlank {
                """[{"id":1,"name":"Local Workspace","tier":"CORE"},{"id":2,"name":"PDF Reader","tier":"GOLD"}]"""
            }
        )
    }
    var output by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ready — works 100% offline") }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = "JSON / CSV Studio",
            subtitle = "Format, minify, validate & convert offline",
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
                value = input,
                onValueChange = { input = it },
                label = { Text("Input JSON or CSV") },
                minLines = 5,
                maxLines = 9,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = {
                    runCatching { formatJson(input, indent = 2) }
                        .onSuccess { output = it; status = "Formatted JSON (valid)"; isError = false }
                        .onFailure { status = it.message ?: "Invalid JSON"; isError = true }
                }) { Text("Format JSON") }
                OutlinedButton(onClick = {
                    runCatching { formatJson(input, indent = 0) }
                        .onSuccess { output = it; status = "Minified JSON (${it.length} chars)"; isError = false }
                        .onFailure { status = it.message ?: "Invalid JSON"; isError = true }
                }) { Text("Minify") }
                OutlinedButton(onClick = {
                    runCatching { jsonArrayToCsv(input) }
                        .onSuccess { output = it; status = "Converted JSON → CSV"; isError = false }
                        .onFailure { status = it.message ?: "Need a JSON array of objects"; isError = true }
                }) { Text("JSON → CSV") }
                OutlinedButton(onClick = {
                    runCatching { csvToJsonArray(input) }
                        .onSuccess { output = it; status = "Converted CSV → JSON"; isError = false }
                        .onFailure { status = it.message ?: "Invalid CSV"; isError = true }
                }) { Text("CSV → JSON") }
            }

            Text(
                text = status,
                style = MaterialTheme.typography.labelLarge,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )

            if (output.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Output", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(output))
                                onCopied("Copied output")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output")
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = output,
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}

private fun formatJson(raw: String, indent: Int): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("[")) {
        val arr = JSONArray(trimmed)
        if (indent > 0) arr.toString(indent) else arr.toString()
    } else {
        val obj = JSONObject(trimmed)
        if (indent > 0) obj.toString(indent) else obj.toString()
    }
}

private fun jsonArrayToCsv(raw: String): String {
    val arr = JSONArray(raw.trim())
    if (arr.length() == 0) return ""
    val headers = linkedSetOf<String>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        obj.keys().forEach { headers.add(it) }
    }
    val headerList = headers.toList()
    return buildString {
        appendLine(headerList.joinToString(",") { escapeCsv(it) })
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            appendLine(headerList.joinToString(",") { key -> escapeCsv(obj.optString(key, "")) })
        }
    }.trimEnd()
}

private fun csvToJsonArray(raw: String): String {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size < 2) throw IllegalArgumentException("CSV needs a header line and at least 1 data row")
    val headers = splitCsvLine(lines.first())
    val arr = JSONArray()
    for (line in lines.drop(1)) {
        val values = splitCsvLine(line)
        val obj = JSONObject()
        headers.forEachIndexed { idx, h -> obj.put(h, values.getOrElse(idx) { "" }) }
        arr.put(obj)
    }
    return arr.toString(2)
}

private fun escapeCsv(value: String): String =
    if (value.contains(',') || value.contains('"') || value.contains('\n')) {
        "\"${value.replace("\"", "\"\"")}\""
    } else value

private fun splitCsvLine(line: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when {
            ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                cur.append('"'); i++
            }
            ch == '"' -> inQuotes = !inQuotes
            ch == ',' && !inQuotes -> { out.add(cur.toString().trim()); cur.clear() }
            else -> cur.append(ch)
        }
        i++
    }
    out.add(cur.toString().trim())
    return out
}
