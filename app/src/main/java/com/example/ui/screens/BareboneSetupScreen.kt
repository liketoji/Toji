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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.modules.ModuleTier
import com.example.data.remote.FetchTargetKind
import com.example.data.remote.GitHubModuleLoader
import com.example.data.remote.IntegrityStatus
import com.example.data.remote.NetworkStatus
import com.example.data.remote.RemoteModuleManifest
import com.example.ui.CloudFetchPhase
import com.example.ui.CloudFetchUiState
import com.example.ui.components.TierBadgeChip
import com.example.ui.components.TojiBadgeChip
import com.example.ui.theme.JetBrainsMono

/**
 * Pure barebone first-run shell shown when zero modules are installed.
 * Intentionally contains ONLY:
 *   - live connection dot (static, updated every 1 second)
 *   - Fetch Modules button (opens modal fetch sheet)
 *   - Load from Storage button (offline JSON import for power users)
 * Zero sounds, zero animations, zero pre-installed modules, zero color settings.
 */
@Composable
fun BareboneSetupScreen(
    networkStatus: NetworkStatus,
    fetchState: CloudFetchUiState,
    installedIds: Set<String>,
    showFetchSheet: Boolean,
    onOpenFetchSheet: () -> Unit,
    onDismissFetchSheet: () -> Unit,
    onRepoTargetChange: (String) -> Unit,
    onFetch: () -> Unit,
    onLoadFromStorage: () -> Unit,
    onInstallModule: (moduleId: String, sourceUrl: String) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = "Toji",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Toji",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "No modules installed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Static live connection dot (no bounce/pulse animations, updates every 1s)
            StaticConnectionDot(
                status = networkStatus,
                modifier = Modifier.testTag("live_connected_widget")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onOpenFetchSheet,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("fetch_modules_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Fetch Modules",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onLoadFromStorage,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("load_from_storage_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Load from Storage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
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
            onFetch = onFetch,
            onInstallModule = onInstallModule,
            onInstallAll = onInstallAll,
            onCopied = onCopied
        )
    }
}

/**
 * Plain, non-animated live connectivity indicator driven by NetworkMonitor (1s interval).
 */
@Composable
fun StaticConnectionDot(
    status: NetworkStatus,
    modifier: Modifier = Modifier
) {
    val dotColor = if (status.isOnline) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }
    val textColor = if (status.isOnline) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val bgColor = if (status.isOnline) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = if (status.isOnline) "Online • ${status.transportLabel}" else "Offline",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = textColor
            )
        }
    }
}

/**
 * Modal bottom sheet opened when tapping "Fetch Modules" or after "Load from Storage".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleFetchModalSheet(
    networkStatus: NetworkStatus,
    fetchState: CloudFetchUiState,
    installedIds: Set<String>,
    onDismiss: () -> Unit,
    onRepoTargetChange: (String) -> Unit,
    onFetch: () -> Unit,
    onInstallModule: (moduleId: String, sourceUrl: String) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onCopied: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Module Catalog",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StaticConnectionDot(status = networkStatus)
            }

            RegistryTargetField(
                value = fetchState.repoTargetInput,
                targetKind = fetchState.targetKind,
                onValueChange = onRepoTargetChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_target_input")
            )

            Button(
                onClick = onFetch,
                enabled = fetchState.phase != CloudFetchPhase.FETCHING,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("modal_fetch_btn")
            ) {
                if (fetchState.phase == CloudFetchPhase.FETCHING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Searching...")
                } else {
                    Icon(
                        imageVector = if (fetchState.phase == CloudFetchPhase.IDLE) Icons.Rounded.Search else Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (fetchState.phase == CloudFetchPhase.IDLE) "Fetch" else "Fetch Again")
                }
            }

            CloudFetchResultsSection(
                fetchState = fetchState,
                installedIds = installedIds,
                onRetry = onFetch,
                onInstallModule = onInstallModule,
                onInstallAll = onInstallAll,
                onCopied = onCopied
            )
        }
    }
}

@Composable
fun RegistryTargetField(
    value: String,
    targetKind: FetchTargetKind,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isInsecure = targetKind == FetchTargetKind.INSECURE_HTTP
    val helperText = when (targetKind) {
        FetchTargetKind.PUBLIC_SEARCH -> "Leave blank to search public toji-modules repos"
        FetchTargetKind.GITHUB_REPO -> "GitHub repo • checks Pages & raw JSON"
        FetchTargetKind.CUSTOM_HTTPS -> "Custom HTTPS server • verifies checksums.json"
        FetchTargetKind.INSECURE_HTTP -> "HTTPS required — plain http:// is blocked"
    }
    val helperColor = when (targetKind) {
        FetchTargetKind.INSECURE_HTTP -> MaterialTheme.colorScheme.error
        FetchTargetKind.CUSTOM_HTTPS -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("GitHub Repo or HTTPS URL") },
        placeholder = { Text("liketoji/Toji-Modules or https://...") },
        isError = isInsecure,
        singleLine = true,
        supportingText = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (targetKind == FetchTargetKind.CUSTOM_HTTPS) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = helperColor, modifier = Modifier.size(13.dp))
                } else if (isInsecure) {
                    Icon(Icons.Rounded.GppBad, contentDescription = null, tint = helperColor, modifier = Modifier.size(13.dp))
                }
                Text(text = helperText, style = MaterialTheme.typography.labelSmall, color = helperColor)
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            errorBorderColor = MaterialTheme.colorScheme.error
        ),
        modifier = modifier
    )
}

@Composable
fun CloudFetchResultsSection(
    fetchState: CloudFetchUiState,
    installedIds: Set<String>,
    onRetry: () -> Unit,
    onInstallModule: (moduleId: String, sourceUrl: String) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onCopied: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showGuide by remember { mutableStateOf(false) }

    if (fetchState.phase == CloudFetchPhase.LOADED && fetchState.manifests.isNotEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            fetchState.manifests.forEach { manifest ->
                val isMismatch = manifest.integrityStatus == IntegrityStatus.MISMATCH
                val isVerified = manifest.integrityStatus == IntegrityStatus.VERIFIED
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isMismatch) MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isMismatch -> Icons.Rounded.GppBad
                                        isVerified -> Icons.Rounded.VerifiedUser
                                        manifest.isLocalImport -> Icons.Rounded.FolderOpen
                                        else -> Icons.Rounded.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = if (isMismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = manifest.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = manifest.repoFullName.ifBlank { "by ${manifest.author}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isMismatch && manifest.modules.any { it.isSupportedByApp && it.id !in installedIds }) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onInstallAll(manifest) }
                                ) {
                                    Text(
                                        text = "Add All",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (manifest.integrityStatus) {
                                IntegrityStatus.VERIFIED -> TojiBadgeChip(
                                    text = "Verified SHA-256",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                IntegrityStatus.HASH_LOGGED -> TojiBadgeChip(
                                    text = if (manifest.isLocalImport) "Local Storage" else "Hash Logged",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                IntegrityStatus.MISMATCH -> TojiBadgeChip(
                                    text = "Digest Mismatch",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (manifest.isCustomServer) {
                                TojiBadgeChip(
                                    text = "Custom HTTPS",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (manifest.contentSha256.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            clipboard.setText(AnnotatedString(manifest.contentSha256))
                                            onCopied("Copied full SHA-256 digest")
                                        }
                                        .testTag("copy_sha256_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Fingerprint,
                                            contentDescription = "Copy SHA-256",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = manifest.shortSha256,
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (isMismatch) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Catalog does not match the server's published SHA-256 checksum. Installation is blocked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        manifest.modules.forEach { remote ->
                            val isInstalled = remote.id in installedIds
                            val tierEnum = runCatching { ModuleTier.valueOf(remote.tier.uppercase()) }.getOrNull()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = remote.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (tierEnum != null) TierBadgeChip(tier = tierEnum)
                                    }
                                    Text(
                                        text = remote.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                when {
                                    isMismatch -> TojiBadgeChip(
                                        text = "Blocked",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    !remote.isSupportedByApp -> TojiBadgeChip(
                                        text = "Unsupported",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    isInstalled -> Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Installed",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Added",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    else -> Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onInstallModule(remote.id, manifest.sourceUrl) }
                                            .testTag("cloud_install_${remote.id}")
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
                }
            }
        }
    }

    if (fetchState.phase == CloudFetchPhase.EMPTY_NOT_FOUND || fetchState.phase == CloudFetchPhase.ERROR) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (fetchState.phase == CloudFetchPhase.EMPTY_NOT_FOUND) "No Catalog Found" else "Fetch Paused",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = fetchState.statusMessage ?: "Publish toji-modules.json in your repo and tap Retry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                    OutlinedButton(
                        onClick = { showGuide = !showGuide },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showGuide) "Hide JSON" else "Sample JSON")
                    }
                }
                if (showGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("toji-modules.json", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(GitHubModuleLoader.SAMPLE_MANIFEST_JSON))
                                    onCopied("Copied sample JSON")
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy JSON", modifier = Modifier.size(18.dp))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = GitHubModuleLoader.SAMPLE_MANIFEST_JSON,
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
