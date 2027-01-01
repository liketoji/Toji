package com.example.ui.screens.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.model.FileEntry
import com.example.core.model.FileKind
import com.example.core.model.ProviderType
import com.example.data.storage.FileFormatUtils
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private fun copyEntryToTempFile(context: Context, entry: FileEntry, suffix: String): File? = runCatching {
    if (entry.providerType == ProviderType.LOCAL) {
        val f = File(entry.pathOrUri)
        if (f.exists()) return f
    }
    val tmp = File(context.cacheDir, "toji_tool_${System.currentTimeMillis()}$suffix")
    val uri = Uri.parse(entry.pathOrUri)
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tmp).use { output -> input.copyTo(output) }
    } ?: return null
    tmp
}.getOrNull()

// --- GOLD 1: Offline PDF Reader (native PdfRenderer) ---

@Composable
fun PdfReaderScreen(
    entry: FileEntry,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var tempFile by remember { mutableStateOf<File?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(entry.pathOrUri) {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = copyEntryToTempFile(context, entry, ".pdf")
                    ?: throw IllegalStateException("Could not open PDF file")
                if (entry.providerType != ProviderType.LOCAL) tempFile = file
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdf = PdfRenderer(descriptor)
                pfd = descriptor
                renderer = pdf
                pageCount = pdf.pageCount
            }.onFailure { errorMsg = it.message ?: "Unable to render PDF" }
        }
    }

    LaunchedEffect(renderer, currentPage) {
        val pdf = renderer ?: return@LaunchedEffect
        if (currentPage !in 0 until pdf.pageCount) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            pdf.openPage(currentPage).use { page ->
                val bmp = Bitmap.createBitmap(
                    (page.width * 2).coerceAtMost(2048),
                    (page.height * 2).coerceAtMost(2800),
                    Bitmap.Config.ARGB_8888
                )
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap = bmp
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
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
            subtitle = if (pageCount > 0) "PDF • Page ${currentPage + 1} of $pageCount" else "PDF Reader",
            onClose = onClose
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 3.5f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
                bitmap == null -> CircularProgressIndicator()
                else -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "PDF page ${currentPage + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .graphicsLayer(scaleX = scale, scaleY = scale)
                )
            }
        }
        if (pageCount > 0) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        enabled = currentPage > 0,
                        onClick = { currentPage--; scale = 1f }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                        Text("Prev")
                    }
                    Text(
                        text = "${currentPage + 1} / $pageCount",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMono
                    )
                    OutlinedButton(
                        enabled = currentPage < pageCount - 1,
                        onClick = { currentPage++; scale = 1f }
                    ) {
                        Text("Next")
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                    }
                }
            }
        }
    }
}

// --- GOLD 2: Offline Audio & Video Player ---

@Composable
fun MediaPlayerScreen(
    entry: FileEntry,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val isVideo = entry.kind == FileKind.VIDEO
    val mediaUri = remember(entry.pathOrUri) {
        if (entry.providerType == ProviderType.LOCAL) Uri.fromFile(File(entry.pathOrUri))
        else Uri.parse(entry.pathOrUri)
    }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isVideo, mediaUri) {
        if (!isVideo) {
            runCatching {
                val mp = MediaPlayer().apply {
                    setDataSource(context, mediaUri)
                    prepare()
                    durationMs = duration.coerceAtLeast(1)
                }
                mp.setOnCompletionListener { isPlaying = false; positionMs = 0 }
                audioPlayer = mp
            }.onFailure { errorMsg = it.message ?: "Unable to play audio" }
        }
    }

    LaunchedEffect(isPlaying, isVideo) {
        while (isPlaying) {
            val pos = if (isVideo) videoViewRef?.currentPosition ?: 0 else audioPlayer?.currentPosition ?: 0
            val dur = if (isVideo) videoViewRef?.duration ?: 1 else audioPlayer?.duration ?: 1
            positionMs = pos.coerceAtLeast(0)
            durationMs = dur.coerceAtLeast(1)
            delay(300)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { audioPlayer?.release() }
            runCatching { videoViewRef?.stopPlayback() }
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
            subtitle = if (isVideo) "Offline Video Player" else "Offline Audio Player",
            onClose = onClose
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (isVideo) Color.Black else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
                isVideo -> AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(mediaUri)
                            setOnPreparedListener { mp ->
                                durationMs = mp.duration.coerceAtLeast(1)
                                start()
                                isPlaying = true
                            }
                            setOnCompletionListener { isPlaying = false; positionMs = 0 }
                            setOnErrorListener { _, _, _ ->
                                errorMsg = "Unsupported video codec or unreadable file"
                                true
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Text(
                        text = FileFormatUtils.formatBytes(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                    onValueChange = { value ->
                        val target = value.toInt()
                        positionMs = target
                        if (isVideo) videoViewRef?.seekTo(target) else audioPlayer?.seekTo(target)
                    },
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(positionMs), fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                    Text(formatDuration(durationMs), fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    IconButton(
                        onClick = {
                            if (isVideo) {
                                val vv = videoViewRef ?: return@IconButton
                                if (vv.isPlaying) { vv.pause(); isPlaying = false }
                                else { vv.start(); isPlaying = true }
                            } else {
                                val mp = audioPlayer ?: return@IconButton
                                if (mp.isPlaying) { mp.pause(); isPlaying = false }
                                else { mp.start(); isPlaying = true }
                            }
                        },
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}

// --- GOLD 3: Offline Image Converter & Resizer ---

@Composable
fun ImageConverterScreen(
    entry: FileEntry?,
    outputDir: File,
    onSaved: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var targetFormat by remember { mutableStateOf("JPEG") }
    var quality by remember { mutableFloatStateOf(88f) }
    var maxSide by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(entry?.pathOrUri) {
        val target = entry ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val file = copyEntryToTempFile(context, target, ".img") ?: return@withContext
            previewBitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (target.providerType != ProviderType.LOCAL) file.delete()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = "Image Converter",
            subtitle = entry?.name ?: "Pick an image from Files to convert",
            onClose = onClose
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (entry == null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Transform, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Text("Open an image first", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "In Files, tap any photo's menu (⋮) and choose Convert Image to export PNG, JPEG, or WebP offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                previewBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = entry.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(200.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${bmp.width} × ${bmp.height} px • ${FileFormatUtils.formatBytes(entry.sizeBytes)}",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text("Output Format", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("JPEG", "PNG", "WEBP").forEach { fmt ->
                        FilterChip(
                            selected = targetFormat == fmt,
                            onClick = { targetFormat = fmt },
                            label = { Text(fmt) }
                        )
                    }
                }

                if (targetFormat != "PNG") {
                    Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)
                }

                Text("Max Dimension", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Original", 1920 to "1920px", 1280 to "1280px", 720 to "720px").forEach { (dim, label) ->
                        FilterChip(
                            selected = maxSide == dim,
                            onClick = { maxSide = dim },
                            label = { Text(label) }
                        )
                    }
                }

                statusText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Button(
                    enabled = previewBitmap != null && !isWorking,
                    onClick = {
                        val source = previewBitmap ?: return@Button
                        scope.launch {
                            isWorking = true
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val scaled = if (maxSide > 0 && maxOf(source.width, source.height) > maxSide) {
                                        val ratio = maxSide.toFloat() / maxOf(source.width, source.height).toFloat()
                                        Bitmap.createScaledBitmap(
                                            source,
                                            (source.width * ratio).toInt().coerceAtLeast(1),
                                            (source.height * ratio).toInt().coerceAtLeast(1),
                                            true
                                        )
                                    } else source
                                    val ext = when (targetFormat) {
                                        "PNG" -> "png"
                                        "WEBP" -> "webp"
                                        else -> "jpg"
                                    }
                                    val compressFmt = when (targetFormat) {
                                        "PNG" -> Bitmap.CompressFormat.PNG
                                        "WEBP" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            Bitmap.CompressFormat.WEBP_LOSSY
                                        } else {
                                            @Suppress("DEPRECATION")
                                            Bitmap.CompressFormat.WEBP
                                        }
                                        else -> Bitmap.CompressFormat.JPEG
                                    }
                                    val base = entry.name.substringBeforeLast('.').ifBlank { "image" }
                                    val outFile = File(outputDir, "${base}_converted.$ext")
                                    FileOutputStream(outFile).use { fos ->
                                        scaled.compress(compressFmt, quality.toInt(), fos)
                                    }
                                    outFile
                                }
                            }
                            isWorking = false
                            result.onSuccess { out ->
                                statusText = "Saved ${out.name} (${FileFormatUtils.formatBytes(out.length())})"
                                onSaved("Converted to ${out.name}")
                            }.onFailure { err ->
                                statusText = err.message ?: "Conversion failed"
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isWorking) "Converting..." else "Convert & Save to Workspace")
                }
            }
        }
    }
}

// --- GOLD 4: Offline Text & File Diff ---

@Composable
fun TextDiffScreen(
    initialLeft: String = "",
    initialRight: String = "",
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var leftText by remember(initialLeft) { mutableStateOf(initialLeft) }
    var rightText by remember(initialRight) { mutableStateOf(initialRight) }

    val diffLines = remember(leftText, rightText) {
        val a = leftText.lines()
        val b = rightText.lines()
        val max = maxOf(a.size, b.size)
        buildList {
            for (i in 0 until max) {
                val la = a.getOrNull(i)
                val lb = b.getOrNull(i)
                when {
                    la == lb && la != null -> add(DiffLine("=", i + 1, la))
                    la != null && lb == null -> add(DiffLine("-", i + 1, la))
                    la == null && lb != null -> add(DiffLine("+", i + 1, lb))
                    else -> {
                        if (la != null) add(DiffLine("-", i + 1, la))
                        if (lb != null) add(DiffLine("+", i + 1, lb))
                    }
                }
            }
        }
    }
    val added = diffLines.count { it.prefix == "+" }
    val removed = diffLines.count { it.prefix == "-" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ToolTopBar(
            title = "Text & File Diff",
            subtitle = "+$added added  •  -$removed removed",
            onClose = onClose
        )
        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }
            item {
                OutlinedTextField(
                    value = leftText,
                    onValueChange = { leftText = it },
                    label = { Text("Original (Left)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = rightText,
                    onValueChange = { rightText = it },
                    label = { Text("Modified (Right)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                HorizontalDivider()
                Spacer(modifier = Modifier.height(4.dp))
                Text("Line Diff Output", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            items(diffLines) { line ->
                val bg = when (line.prefix) {
                    "+" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    "-" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    else -> Color.Transparent
                }
                val fg = when (line.prefix) {
                    "+" -> MaterialTheme.colorScheme.onPrimaryContainer
                    "-" -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = "${line.prefix} ${line.lineNumber.toString().padStart(3)} | ${line.text}",
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

private data class DiffLine(val prefix: String, val lineNumber: Int, val text: String)

@Composable
fun ToolTopBar(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            actions()
        }
    }
}
