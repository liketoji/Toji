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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.modules.ModuleTier
import com.example.core.modules.RegisteredModuleState
import com.example.data.local.ModuleSourceEntity
import com.example.data.remote.NetworkStatus
import com.example.data.remote.RemoteModuleManifest
import com.example.ui.CloudFetchUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.TierBadgeChip
import com.example.ui.components.TojiBadgeChip
import com.example.ui.components.iconForModule
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTojiColors

private enum class ModuleTabFilter(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    CORE("Core"),
    UTILITY("Utility"),
    GOLD("Gold"),
    PRO("Pro"),
    INDUSTRY("Industry")
}

@Composable
fun ModulesScreen(
    networkStatus: NetworkStatus,
    fetchState: CloudFetchUiState,
    moduleStates: List<RegisteredModuleState>,
    savedSources: List<ModuleSourceEntity>,
    showFetchSheet: Boolean,
    onOpenFetchSheet: () -> Unit,
    onDismissFetchSheet: () -> Unit,
    onLoadFromStorage: () -> Unit,
    onRepoTargetChange: (String) -> Unit,
    onFetch: (overrideTarget: String?) -> Unit,
    onInstallModule: (String, String?) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onUninstallModule: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onOpenSafetyGuide: () -> Unit,
    onResetToBarebone: () -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(ModuleTabFilter.ALL) }
    val installedCount = moduleStates.count { it.isInstalled }
    val installedIds = remember(moduleStates) {
        moduleStates.filter { it.isInstalled }.map { it.module.id }.toSet()
    }

    val filteredModules = remember(moduleStates, activeFilter) {
        when (activeFilter) {
            ModuleTabFilter.ALL -> moduleStates
            ModuleTabFilter.INSTALLED -> moduleStates.filter { it.isInstalled }
            ModuleTabFilter.CORE -> moduleStates.filter { it.module.tier == ModuleTier.CORE }
            ModuleTabFilter.UTILITY -> moduleStates.filter { it.module.tier == ModuleTier.UTILITY }
            ModuleTabFilter.GOLD -> moduleStates.filter { it.module.tier == ModuleTier.GOLD }
            ModuleTabFilter.PRO -> moduleStates.filter { it.module.tier == ModuleTier.PRO }
            ModuleTabFilter.INDUSTRY -> moduleStates.filter { it.module.tier == ModuleTier.INDUSTRY }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 116.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + live connection dot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Modules",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$installedCount of ${moduleStates.size} active • works offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StaticConnectionDot(status = networkStatus)
            }
        }

        // Primary actions: Fetch Modules & Load from Storage
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenFetchSheet,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("modules_fetch_btn")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fetch", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onLoadFromStorage,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("modules_load_storage_btn")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load JSON", maxLines = 1)
                        }
                    }

                    // Kid-safe access & permissions guide entry
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSafetyGuide)
                            .testTag("open_safety_guide_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Access & Safety Guide", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "View or disconnect granted device folders",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tier Filter Chips (Core / Utility / Gold / Pro / Industry)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(ModuleTabFilter.entries, key = { it.name }) { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("tier_chip_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Module Cards
        items(filteredModules, key = { "mod_${it.module.id}" }) { state ->
            TieredModuleCard(
                state = state,
                onInstall = { onInstallModule(state.module.id, null) },
                onUninstall = { onUninstallModule(state.module.id) }
            )
        }

        // Saved Registry Sources
        if (savedSources.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(title = "Saved Sources")
            }
            items(savedSources, key = { it.normalizedUrl }) { source ->
                val isVerified = source.integrityStatus == "VERIFIED"
                val isMismatch = source.integrityStatus == "MISMATCH"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                isVerified -> Icons.Rounded.VerifiedUser
                                isMismatch -> Icons.Rounded.GppBad
                                else -> Icons.Rounded.Link
                            },
                            contentDescription = null,
                            tint = if (isMismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(source.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${source.author} • ${source.moduleCount} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isVerified) {
                                    TojiBadgeChip("Verified")
                                }
                                if (source.isCustomServer) {
                                    TojiBadgeChip(
                                        text = "Custom HTTPS",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (source.contentSha256.length >= 10) {
                                    Text(
                                        text = source.contentSha256.take(10),
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (!source.normalizedUrl.startsWith("local://")) {
                            IconButton(onClick = { onFetch(source.normalizedUrl); onOpenFetchSheet() }) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = "Re-fetch ${source.displayName}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { onRemoveSource(source.normalizedUrl) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove source", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (installedCount > 0) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onResetToBarebone,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_barebone_btn")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uninstall All & Return to Barebone")
                }
            }
        }
    }

    if (showFetchSheet) {
        ModuleFetchModalSheet(
            networkStatus = networkStatus,
            fetchState = fetchState,
            installedIds = installedIds,
            onDismiss = onDismissFetchSheet,
            onRepoTargetChange = onRepoTargetChange,
            onFetch = { onFetch(null) },
            onInstallModule = onInstallModule,
            onInstallAll = onInstallAll,
            onCopied = onCopied
        )
    }
}

@Composable
private fun TieredModuleCard(
    state: RegisteredModuleState,
    onInstall: () -> Unit,
    onUninstall: () -> Unit
) {
    val module = state.module
    val tierColors = LocalTojiColors.current.colorsForTier(module.tier)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (state.isInstalled) 1.dp else 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (state.isInstalled) tierColors.iconTint.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tierColors.container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForModule(module.iconKey),
                    contentDescription = null,
                    tint = tierColors.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = module.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TierBadgeChip(tier = module.tier)
                    if (state.isInstalled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (state.isInstalled) {
                IconButton(
                    onClick = onUninstall,
                    modifier = Modifier.testTag("uninstall_${module.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${module.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onInstall)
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
