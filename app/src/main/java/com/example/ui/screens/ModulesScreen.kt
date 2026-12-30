package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.modules.ModuleCategory
import com.example.core.modules.RegisteredModuleState
import com.example.data.local.ModuleSourceEntity
import com.example.ui.components.SectionHeader
import com.example.ui.components.TojiBadgeChip
import com.example.ui.components.iconForModule

@Composable
fun ModulesScreen(
    isOnline: Boolean,
    moduleStates: List<RegisteredModuleState>,
    savedSources: List<ModuleSourceEntity>,
    onInstallModule: (String) -> Unit,
    onUninstallModule: (String) -> Unit,
    onOpenGitHubLoader: (prefillUrl: String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onResetToBarebone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val installed = moduleStates.filter { it.isInstalled }
    val available = moduleStates.filter { !it.isInstalled }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.modules_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${installed.size} installed • ${if (isOnline) "Online" else "Offline"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = if (isOnline) "Connected" else "Offline",
                    tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Visual Hero Card with GitHub Loader action
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_toji_modules_banner_1798597904367)
            } else null

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.2f)
                ) {
                    AsyncImage(
                        model = R.drawable.img_toji_modules_banner_1798597904367,
                        contentDescription = stringResource(R.string.cd_modules_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    0.6f to MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(0.68f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TojiBadgeChip(text = "${installed.size} / ${moduleStates.size} Installed")
                        Text(
                            text = "Extend Toji",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Button(
                            onClick = { onOpenGitHubLoader("") },
                            enabled = isOnline,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("modules_load_github_btn")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load GitHub Repo", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Saved GitHub Sources
        if (savedSources.isNotEmpty()) {
            item {
                SectionHeader(title = "GitHub Sources")
            }
            items(savedSources, key = { it.normalizedUrl }) { source ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isOnline) { onOpenGitHubLoader(source.normalizedUrl) }
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(source.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${source.author} • ${source.moduleCount} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveSource(source.normalizedUrl) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove source",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Installed Modules
        if (installed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Installed",
                    trailingText = "Remove all",
                    onTrailingClick = onResetToBarebone
                )
            }
            items(installed, key = { "inst_${it.module.id}" }) { state ->
                ModuleItemRow(
                    state = state,
                    isOnline = isOnline,
                    onInstall = {},
                    onUninstall = { onUninstallModule(state.module.id) }
                )
            }
        }

        // Available Modules (Online)
        if (available.isNotEmpty()) {
            item {
                SectionHeader(title = "Available Online")
            }
            items(available, key = { "avail_${it.module.id}" }) { state ->
                ModuleItemRow(
                    state = state,
                    isOnline = isOnline,
                    onInstall = { onInstallModule(state.module.id) },
                    onUninstall = {}
                )
            }
        }

        if (installed.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = onResetToBarebone,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reset_barebone_btn")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uninstall All & Return to Barebone")
                }
            }
        }
    }
}

@Composable
private fun ModuleItemRow(
    state: RegisteredModuleState,
    isOnline: Boolean,
    onInstall: () -> Unit,
    onUninstall: () -> Unit
) {
    val module = state.module
    val accentBg = when (module.category) {
        ModuleCategory.ACCESS -> MaterialTheme.colorScheme.primaryContainer
        ModuleCategory.EDIT -> MaterialTheme.colorScheme.tertiaryContainer
        ModuleCategory.STANDARD -> MaterialTheme.colorScheme.secondaryContainer
    }
    val accentTint = when (module.category) {
        ModuleCategory.ACCESS -> MaterialTheme.colorScheme.onPrimaryContainer
        ModuleCategory.EDIT -> MaterialTheme.colorScheme.onTertiaryContainer
        ModuleCategory.STANDARD -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (state.isInstalled) accentBg else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForModule(module.iconKey),
                    contentDescription = null,
                    tint = if (state.isInstalled) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = module.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TojiBadgeChip(
                        text = module.category.label,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.sourceUrl != null) {
                        TojiBadgeChip(
                            text = "GitHub",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (state.isInstalled) {
                IconButton(
                    onClick = onUninstall,
                    modifier = Modifier.testTag("uninstall_${module.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Uninstall ${module.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isOnline) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = isOnline, onClick = onInstall)
                        .testTag("install_${module.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
