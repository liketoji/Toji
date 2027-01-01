package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.FetchTargetKind
import com.example.data.remote.GitHubModuleLoader
import com.example.data.remote.IntegrityStatus
import com.example.data.remote.NetworkStatus
import com.example.data.remote.RemoteModuleManifest
import com.example.ui.CloudFetchPhase
import com.example.ui.CloudFetchUiState
import com.example.ui.components.TojiBadgeChip
import com.example.ui.feedback.CoreFeedbackEngine
import com.example.ui.theme.JetBrainsMono

/**
 * Barebone first-run screen shown when zero modules are installed.
 * Shows NO modules initially — waits for the user to tap Fetch to search GitHub cloud repos.
 */
@Composable
fun BareboneSetupScreen(
    networkStatus: NetworkStatus,
    fetchState: CloudFetchUiState,
    installedIds: Set<String>,
    onRepoTargetChange: (String) -> Unit,
    onFetch: () -> Unit,
    onInstallModule: (moduleId: String, sourceUrl: String) -> Unit,
    onInstallAll: (RemoteModuleManifest) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current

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
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barebone emblem
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = "Toji barebone shell",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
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
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tap Fetch to search your GitHub cloud repository and choose which modules to install.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Dynamic 1-second live connectivity widget
            DynamicConnectivityWidget(
                status = networkStatus,
                modifier = Modifier.testTag("live_connected_widget")
            )

            // GitHub repo, username, or direct custom HTTPS server URL
            RegistryTargetField(
                value = fetchState.repoTargetInput,
                targetKind = fetchState.targetKind,
                onValueChange = onRepoTargetChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_target_input")
            )

            // Medium-sized snappy Fetch button with haptic + synthesized sound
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
                    onFetch()
                },
                modifier = Modifier.testTag("fetch_modules_btn")
            )

            // Results area — hidden completely in IDLE state (no pre-fetched/auto-loaded modules)
            CloudFetchResultsSection(
                fetchState = fetchState,
                installedIds = installedIds,
                onRetry = {
                    CoreFeedbackEngine.performFetchStart(context, view)
                    onFetch()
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
}

/**
 * Shared registry input supporting blank public GitHub search, owner/repo shorthand,
 * or a direct custom HTTPS server URL (with instant warning for plain HTTP).
 */
@Composable
fun RegistryTargetField(
    value: String,
    targetKind: FetchTargetKind,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isInsecure = targetKind == FetchTargetKind.INSECURE_HTTP
    val helperText = when (targetKind) {
        FetchTargetKind.PUBLIC_SEARCH -> "Blank searches public GitHub repos tagged toji-modules"
        FetchTargetKind.GITHUB_REPO -> "GitHub repository • checks Pages & raw manifests"
        FetchTargetKind.CUSTOM_HTTPS -> "Custom HTTPS server • verifies companion checksums.json"
        FetchTargetKind.INSECURE_HTTP -> "HTTPS required — plain http:// URLs are blocked"
    }
    val helperColor = when (targetKind) {
        FetchTargetKind.INSECURE_HTTP -> MaterialTheme.colorScheme.error
        FetchTargetKind.CUSTOM_HTTPS -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("GitHub Repo or HTTPS Server URL") },
        placeholder = { Text("owner/toji-modules or https://...") },
        isError = isInsecure,
        singleLine = true,
        supportingText = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (targetKind == FetchTargetKind.CUSTOM_HTTPS) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = helperColor,
                        modifier = Modifier.size(13.dp)
                    )
                } else if (isInsecure) {
                    Icon(
                        imageVector = Icons.Rounded.GppBad,
                        contentDescription = null,
                        tint = helperColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.labelSmall,
                    color = helperColor
                )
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

/**
 * Dynamic connectivity pill refreshed every 1 second via NetworkMonitor.statusStream.
 */
@Composable
fun DynamicConnectivityWidget(
    status: NetworkStatus,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (status.isOnline) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "conn_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (status.isOnline) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "conn_fg"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    // Subtle 1-second heartbeat toggle driven by checkedAtMillis updates
    val isEvenSecond = ((status.checkedAtMillis / 1000L) % 2L) == 0L

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (status.isOnline) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .alpha(if (status.isOnline) pulseAlpha else 0.65f)
                    .background(
                        if (status.isOnline) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
            AnimatedContent(
                targetState = Pair(status.isOnline, status.transportLabel),
                transitionSpec = {
                    (fadeIn(tween(180)) togetherWith fadeOut(tween(140)))
                },
                label = "conn_label"
            ) { (online, transport) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (online) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (online) "Connected • $transport" else "Offline • Connect to fetch",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                }
            }
            // Live 1s heartbeat indicator dot
            Text(
                text = if (isEvenSecond) "•" else "◦",
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Medium-sized snappy Fetch button with spring press scale physics.
 */
@Composable
fun MediumFetchButton(
    isOnline: Boolean,
    isFetching: Boolean,
    hasFetchedBefore: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fetch_scale"
    )

    Button(
        onClick = onClick,
        enabled = !isFetching,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isOnline) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isOnline) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        modifier = modifier
            .scale(scale)
            .widthIn(min = 160.dp, max = 220.dp)
            .height(48.dp)
    ) {
        AnimatedContent(
            targetState = isFetching,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            label = "fetch_btn_content"
        ) { loading ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = "Searching...",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = if (hasFetchedBefore) Icons.Rounded.Refresh else Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = if (hasFetchedBefore) "Fetch Again" else "Fetch",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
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
    val context = LocalContext.current
    val view = LocalView.current
    var showGuide by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = fetchState.phase == CloudFetchPhase.LOADED && fetchState.manifests.isNotEmpty(),
        enter = fadeIn(tween(240)) + expandVertically(
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        ),
        exit = fadeOut(tween(160)) + shrinkVertically()
    ) {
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
                                        else -> Icons.Rounded.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isMismatch -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.primary
                                    },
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
                                        text = if (manifest.repoFullName.isNotEmpty()) {
                                            manifest.repoFullName
                                        } else {
                                            "by ${manifest.author}"
                                        },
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

                        // SHA-256 Integrity Row + Origin Pill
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
                                    text = "Hash Logged",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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
                                            CoreFeedbackEngine.performTap(context, view)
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
                                            contentDescription = "Copy full SHA-256 hash",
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
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "The fetched catalog does not match the server's published SHA-256 checksum. Installation is blocked for your safety.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        manifest.modules.forEach { remote ->
                            val isInstalled = remote.id in installedIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = remote.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TojiBadgeChip(text = "v${remote.version}")
                                    }
                                    Text(
                                        text = remote.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                when {
                                    isMismatch -> {
                                        TojiBadgeChip(
                                            text = "Blocked",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    !remote.isSupportedByApp -> {
                                        TojiBadgeChip(
                                            text = "Unsupported",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    isInstalled -> {
                                        Row(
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
                                    }
                                    else -> {
                                        Surface(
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
    }

    AnimatedVisibility(
        visible = fetchState.phase == CloudFetchPhase.EMPTY_NOT_FOUND || fetchState.phase == CloudFetchPhase.ERROR,
        enter = fadeIn(tween(220)) + expandVertically(
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
        ),
        exit = fadeOut(tween(150)) + shrinkVertically()
    ) {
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
                        text = if (fetchState.phase == CloudFetchPhase.EMPTY_NOT_FOUND) {
                            "GitHub Repo Not Live Yet"
                        } else {
                            "Fetch Paused"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = fetchState.statusMessage ?: "Publish a toji-modules.json file in your GitHub repo and tap Retry.",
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
                        onClick = {
                            CoreFeedbackEngine.performTap(context, view)
                            showGuide = !showGuide
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showGuide) "Hide JSON" else "Repo JSON")
                    }
                }

                AnimatedVisibility(visible = showGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Commit as toji-modules.json",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = {
                                    CoreFeedbackEngine.performTap(context, view)
                                    clipboard.setText(AnnotatedString(GitHubModuleLoader.SAMPLE_MANIFEST_JSON))
                                    onCopied("Copied toji-modules.json template")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy toji-modules.json template",
                                    modifier = Modifier.size(18.dp)
                                )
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
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
