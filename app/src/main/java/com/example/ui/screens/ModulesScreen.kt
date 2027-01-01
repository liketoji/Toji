package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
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
import com.example.data.remote.NetworkStatus
import com.example.data.remote.RemoteModuleManifest
import com.example.ui.CloudFetchPhase
import com.example.ui.CloudFetchUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.TojiBadgeChip
import com.example.ui.components.iconForModule
import com.example.ui.feedback.CoreFeedbackEngine
import com.example.ui.theme.JetBrainsMono

@Composable
fun ModulesScreen(
    networkStatus: NetworkStatus,
    fetchState: CloudFetchUiState,
    moduleStates: List<RegisteredModuleState>,
    savedSources: List<ModuleSourceEntity>,
    onRepoTargetChange: (String) -> Unit,
    onFetch: (overrideTarget: String?) -> Unit,
    onInstallModule: (String, String?) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onUninstallModule: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onResetToBarebone: () -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val installed = moduleStates.filter { it.isInstalled }
    val installedIds = installed.map { it.module.id }.toSet()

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
                        text = "${installed.size} installed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DynamicConnectivityWidget(status = networkStatus)
            }
        }

        // Visual Hero Card (without Load from GitHub button)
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
                        .aspectRatio(16f / 6.5f)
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TojiBadgeChip(text = "${installed.size} Active")
                        Text(
                            text = "Cloud Modules",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Fetch more functions from GitHub anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Cloud Fetch Bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RegistryTargetField(
                        value = fetchState.repoTargetInput,
                        targetKind = fetchState.targetKind,
                        onValueChange = onRepoTargetChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                    MediumFetchButton(
                        isOnline = networkStatus.isOnline,
                        isFetching = fetchState.phase == CloudFetchPhase.FETCHING,
                        hasFetchedBefore = fetchState.phase != CloudFetchPhase.IDLE,
                        onClick = {
                            if (networkStatus.isOnline) {
                                CoreFeedbackEngine.performFetchStart(context, view)
                            } else {
                                CoreFeedbackEngine.performSoftWarning(context, view)
                            }
                            onFetch(null)
                        },
                        modifier = Modifier.testTag("modules_fetch_btn")
                    )
                }
            }
        }

        // Explicit Fetched Results (only shown after user taps Fetch)
        if (fetchState.phase != CloudFetchPhase.IDLE) {
            item {
                CloudFetchResultsSection(
                    fetchState = fetchState,
                    installedIds = installedIds,
                    onRetry = {
                        CoreFeedbackEngine.performFetchStart(context, view)
                        onFetch(null)
                    },
                    onInstallModule = { id, url ->
                        CoreFeedbackEngine.performTap(context, view)
                        onInstallModule(id, url)
                    },
                    onInstallAll = { manifest ->
                        CoreFeedbackEngine.performTap(context, view)
                        onInstallAll(manifest)
                    },
                    onCopied = onCopied
                )
            }
        }

        // Saved GitHub Sources
        if (savedSources.isNotEmpty()) {
            item {
                SectionHeader(title = "Saved GitHub Sources")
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    TojiBadgeChip(
                                        text = "Verified",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (source.isCustomServer) {
                                    TojiBadgeChip(
                                        text = "Custom HTTPS",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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
                        IconButton(
                            onClick = {
                                CoreFeedbackEngine.performFetchStart(context, view)
                                onFetch(source.normalizedUrl)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = "Fetch from ${source.displayName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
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
                InstalledModuleRow(
                    state = state,
                    onUninstall = {
                        CoreFeedbackEngine.performTap(context, view)
                        onUninstallModule(state.module.id)
                    }
                )
            }

            item {
                OutlinedButton(
                    onClick = {
                        CoreFeedbackEngine.performTap(context, view)
                        onResetToBarebone()
                    },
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
private fun InstalledModuleRow(
    state: RegisteredModuleState,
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
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForModule(module.iconKey),
                    contentDescription = null,
                    tint = accentTint,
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
        }
    }
}
