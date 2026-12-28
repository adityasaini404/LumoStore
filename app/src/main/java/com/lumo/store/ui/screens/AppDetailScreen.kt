package com.lumo.store.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import com.lumo.store.data.ApkVariant
import com.lumo.store.data.AppInfo
import com.lumo.store.data.GitHubApi
import com.lumo.store.data.GitHubRelease
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.selectBestVariant
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.ApkInspectSheet
import com.lumo.store.ui.components.AppIconView
import com.lumo.store.ui.components.FormatUtils
import com.lumo.store.ui.components.LumoAmbientBackground
import com.lumo.store.ui.components.LumoAnimatedSeekProgress
import com.lumo.store.ui.components.LumoDeveloperBadgeStudio
import com.lumo.store.ui.components.LumoSurfaceCard
import com.lumo.store.ui.components.rememberIconDominantColor
import com.lumo.store.ui.components.segmentedCardShape
import com.lumo.store.ui.theme.LocalLumoVisualConfig
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import dev.jeziellago.compose.markdowntext.MarkdownText
import kotlinx.coroutines.launch
import java.io.File

private val GitHubIcon: ImageVector by lazy {
    val nodes = PathParser().parsePathString(
        "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 " +
                "0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7" +
                "c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998" +
                ".108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22" +
                "-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405" +
                " 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22" +
                " 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286" +
                " 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"
    ).toNodes()
    ImageVector.Builder(
        name = "GitHub",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(pathData = nodes, fill = SolidColor(Color.Black))
    }.build()
}

private fun archIconFor(arch: String): ImageVector = when (arch) {
    "arm64-v8a", "armeabi-v7a" -> Icons.Default.Memory
    "x86_64", "x86" -> Icons.Default.Computer
    else -> Icons.Default.Android
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: AppInfo,
    relatedApps: List<AppInfo> = emptyList(),
    releaseHistory: List<GitHubRelease> = emptyList(),
    releaseHistoryLoading: Boolean = false,
    isFavorite: Boolean = false,
    isResolvingRelease: Boolean = false,
    downloadState: DownloadState = DownloadState(),
    appTask: DownloadTaskItem? = null,
    localDownloadedFile: File? = null,
    onToggleFavorite: () -> Unit = {},
    onToggleIgnoreUpdate: () -> Unit = {},
    onLoadReleaseHistory: () -> Unit = {},
    onResolveRelease: () -> Unit = {},
    onOpenDeveloper: (String) -> Unit = {},
    onBack: () -> Unit,
    onRelatedAppClick: (AppInfo) -> Unit = {},
    onDownloadClick: (AppInfo, ApkVariant?) -> Unit = { _, _ -> },
    onPauseTask: (String) -> Unit = {},
    onResumeTask: (String) -> Unit = {},
    onRetryTask: (String) -> Unit = {},
    onCancelTask: (String) -> Unit = {},
    onOpenDownloadDialog: (String) -> Unit = {},
    onInstallDownloaded: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onUninstallClick: (AppInfo) -> Unit = {},
    onExportApkClick: (AppInfo) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val deviceAbis = remember { Build.SUPPORTED_ABIS?.toList() ?: listOf("arm64-v8a") }
    val lockedArch = remember(app.id) { StorePreferences.getPreferredArch(context, app.id) }
    val recommendedVariant = remember(app.id, app.variants, lockedArch) {
        selectBestVariant(app.variants, deviceAbis, lockedArch)
    }

    var selectedVariant by remember(app.id) { mutableStateOf<ApkVariant?>(null) }
    LaunchedEffect(app.id, app.variants) {
        if (selectedVariant == null && app.variants.isNotEmpty()) {
            selectedVariant = recommendedVariant ?: app.variants.first()
        }
    }

    LaunchedEffect(app.id) {
        val hasForge = app.githubRepo.contains("/") || app.gitlabRepo.contains("/") || app.codebergRepo.contains("/")
        if (app.downloadUrl.isBlank() ||
            app.size.isBlank() ||
            (app.variants.isEmpty() && hasForge) ||
            (app.downloadCount == 0L && (app.githubRepo.contains("/") || app.codebergRepo.contains("/")))
        ) {
            onResolveRelease()
        }
    }

    var isDescriptionExpanded by remember(app.id) { mutableStateOf(false) }
    var isReleaseNotesExpanded by remember(app.id) { mutableStateOf(false) }
    var isHistoryExpanded by remember(app.id) { mutableStateOf(false) }
    var isSpecsExpanded by remember(app.id) { mutableStateOf(false) }
    var isBadgeExpanded by remember(app.id) { mutableStateOf(false) }
    var selectedImageIndex by remember(app.id) { mutableStateOf<Int?>(null) }
    var showDownloadDialog by remember(app.id) { mutableStateOf(false) }
    var showInspectSheet by remember(app.id) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val showStickyHeader by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex >= 1 || listState.firstVisibleItemScrollOffset > 300
        }
    }
    val visual = LocalLumoVisualConfig.current
    var startAnim by remember { mutableStateOf(false) }
    val headerScale by animateFloatAsState(
        targetValue = if (startAnim || visual.reduceMotion) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "header_scale"
    )
    val headerAlpha by animateFloatAsState(
        targetValue = if (startAnim || visual.reduceMotion) 1f else 0f,
        animationSpec = tween(320),
        label = "header_alpha"
    )
    LaunchedEffect(Unit) { startAnim = true }

    val effectiveStatus = appTask?.status ?: if (downloadState.app?.id == app.id) downloadState.status else DownloadStatus.Idle
    val isQueuedThisApp = effectiveStatus == DownloadStatus.Queued
    val isDownloadingThisApp = effectiveStatus == DownloadStatus.Downloading || isQueuedThisApp
    val isPausedThisApp = effectiveStatus == DownloadStatus.Paused
    val isOpen = app.isInstalled && !app.isUpdateAvailable
    val isReadyToInstallThisApp = !isOpen && (
        (effectiveStatus == DownloadStatus.Completed && !(appTask?.isInstalled ?: false)) ||
            localDownloadedFile != null
        )
    val isErrorThisApp = effectiveStatus == DownloadStatus.Failed
    val activeProgress = appTask?.progress ?: if (downloadState.app?.id == app.id) downloadState.progress else 0f
    val activeBytes = appTask?.bytesDownloaded ?: if (downloadState.app?.id == app.id) downloadState.bytesDownloaded else 0L
    val activeTotal = appTask?.totalBytes ?: if (downloadState.app?.id == app.id) downloadState.totalBytes else 0L
    val activeSpeed = appTask?.speedBytesPerSec ?: if (downloadState.app?.id == app.id) downloadState.speedBytesPerSec else 0L
    val hasReleaseChecksum = remember(app.releaseNotes) {
        Regex("""\b[a-fA-F0-9]{64}\b""").containsMatchIn(app.releaseNotes)
    }
    val displayRating = remember(app.stars, app.downloadCount) { FormatUtils.computeDisplayRating(app.stars, app.downloadCount) }
    val githubOwner = remember(app.githubRepo, app.author) {
        app.githubRepo.substringBefore("/", "").ifBlank { app.author }
    }
    val dominantHue = rememberIconDominantColor(app.icon)
    val isLightTheme = colors.background.luminance() > 0.5f
    val heroAccent = dominantHue ?: colors.primary
    val galleryImages = remember(app.promoImageUrl, app.screenshots) {
        buildList {
            if (app.promoImageUrl.isNotBlank()) add(app.promoImageUrl)
            addAll(app.screenshots)
        }.distinct()
    }
    val heroCardBg = remember(dominantHue, isLightTheme, colors.surfaceContainerLow, colors.primaryContainer) {
        if (dominantHue != null) {
            if (isLightTheme) lerp(colors.surfaceContainerLowest, dominantHue, 0.14f)
            else lerp(colors.surfaceContainer, dominantHue, 0.22f)
        } else {
            colors.surfaceContainerHigh
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            // Expressive Material 3 Top App Bar + Hero Backdrop
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    heroAccent.copy(alpha = if (isLightTheme) 0.16f else 0.24f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = onBack,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            FilledTonalIconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier.size(40.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (isFavorite) Color(0xFFF43F5E).copy(alpha = 0.16f) else colors.surfaceContainerHigh,
                                    contentColor = if (isFavorite) Color(0xFFF43F5E) else colors.onSurface
                                )
                            ) {
                                Icon(
                                    if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (app.githubRepo.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                FilledTonalIconButton(
                                    onClick = { safeOpenUrl(context, "https://github.com/${app.githubRepo}/issues/new") },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Outlined.BugReport, "Issues", modifier = Modifier.size(19.dp))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalIconButton(
                                onClick = {
                                    val txt = buildString {
                                        append("Check out ${app.name}")
                                        if (app.version.isNotBlank() && app.version != "N/A") {
                                            append(" (${FormatUtils.formatVersion(app.version)})")
                                        }
                                        append(" on Lumo Store!")
                                        if (app.repoUrl.isNotBlank()) append("\n\n${app.repoUrl}")
                                    }
                                    val send = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, txt)
                                        type = "text/plain"
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(send, "Share ${app.name}")) }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Outlined.Share, "Share", modifier = Modifier.size(19.dp))
                            }
                        }

                        // Material 3 Tonal Hero Card
                        Surface(
                            color = heroCardBg,
                            shape = RoundedCornerShape(28.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, heroAccent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                                .scale(headerScale)
                                .alpha(headerAlpha)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                if (app.bannerUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = app.bannerUrl,
                                        contentDescription = "${app.name} Banner",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(126.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.dp, heroAccent.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                                        loading = { Box(Modifier.fillMaxSize().background(heroAccent.copy(alpha = 0.14f))) },
                                        error = {}
                                    )
                                    Spacer(Modifier.height(14.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIconView(
                                        iconUrl = app.icon,
                                        appName = app.name,
                                        size = 86.dp,
                                        cornerRadius = 24.dp,
                                        showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                                        showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                                        isDownloading = isDownloadingThisApp
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                app.name,
                                                color = colors.onSurface,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = heroAccent, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable(enabled = githubOwner.isNotBlank()) {
                                                onOpenDeveloper(githubOwner)
                                            }
                                        ) {
                                            if (app.developerAvatarUrl.isNotBlank()) {
                                                AppIconView(
                                                    iconUrl = app.developerAvatarUrl,
                                                    appName = app.author.ifBlank { githubOwner },
                                                    size = 20.dp,
                                                    cornerRadius = 10.dp
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                text = app.author.ifBlank { githubOwner.ifBlank { "Open Source Contributor" } },
                                                color = colors.primary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (githubOwner.isNotBlank()) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(Icons.Default.ChevronRight, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (displayRating != null) {
                                                item {
                                                    PillBadge(
                                                        text = "★ $displayRating",
                                                        bg = Color(0xFFFBBF24).copy(alpha = 0.18f),
                                                        fg = Color(0xFFF59E0B)
                                                    )
                                                }
                                            }
                                            item { PillBadge(text = app.category, bg = colors.surfaceContainerHighest, fg = colors.onSurfaceVariant) }
                                            item { PillBadge(text = app.forgeLabel, bg = colors.secondaryContainer, fg = colors.onSecondaryContainer) }
                                            if (app.updatedAt.isNotBlank()) {
                                                item { PillBadge(text = "Updated ${app.updatedAt.take(10)}", bg = colors.surfaceContainerHigh, fg = colors.onSurfaceVariant) }
                                            }
                                            if (app.license.isNotBlank()) {
                                                item { PillBadge(text = app.license, bg = colors.primaryContainer, fg = colors.onPrimaryContainer) }
                                            }
                                            if (app.isInstalled && app.installedVersion != null) {
                                                item {
                                                    PillBadge(
                                                        text = "Installed ${FormatUtils.formatVersion(app.installedVersion)}",
                                                        bg = Color(0xFF10B981).copy(alpha = 0.16f),
                                                        fg = Color(0xFF10B981)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (app.tagline.isNotBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(text = app.tagline, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                val actionStateKey = if (isDownloadingThisApp || isPausedThisApp || isErrorThisApp) "transfer" else "cta"
                                AnimatedContent(
                                    targetState = actionStateKey,
                                    transitionSpec = {
                                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith
                                            (fadeOut(tween(160)) + scaleOut(targetScale = 0.96f))
                                    },
                                    label = "detail_action_morph",
                                    modifier = Modifier.animateContentSize(
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                ) { dockMode ->
                                    if (dockMode == "transfer") {
                                        val transferPulse = rememberInfiniteTransition(label = "detail_dl_pulse")
                                        val dotAlpha by transferPulse.animateFloat(
                                            initialValue = 0.35f,
                                            targetValue = 1f,
                                            animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                                            label = "detail_dot_alpha"
                                        )
                                        LumoSurfaceCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            cornerRadius = 18.dp,
                                            accentGlow = if (isErrorThisApp) colors.error else heroAccent
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(
                                                                        (when {
                                                                            isErrorThisApp -> colors.error
                                                                            isPausedThisApp -> colors.secondary
                                                                            else -> heroAccent
                                                                        }).copy(alpha = if (isDownloadingThisApp && !visual.reduceMotion) dotAlpha else 1f)
                                                                    )
                                                            )
                                                            Text(
                                                                text = when {
                                                                    isErrorThisApp -> "Download failed"
                                                                    isPausedThisApp -> "Paused at ${(activeProgress * 100).toInt()}%"
                                                                    isQueuedThisApp -> "Queued for download…"
                                                                    activeTotal > 0L -> "Downloading ${(activeProgress * 100).toInt()}%"
                                                                    else -> "Downloading ${FormatUtils.formatBytes(activeBytes)}"
                                                                },
                                                                color = if (isErrorThisApp) colors.error else colors.onSurface,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        Spacer(Modifier.height(2.dp))
                                                        val speedStr = FormatUtils.formatSpeed(activeSpeed)
                                                        val meta = when {
                                                            isErrorThisApp -> appTask?.errorMessage ?: "Network connection interrupted"
                                                            activeTotal > 0L && speedStr.isNotBlank() ->
                                                                "${FormatUtils.formatBytes(activeBytes)} / ${FormatUtils.formatBytes(activeTotal)} · $speedStr"
                                                            speedStr.isNotBlank() ->
                                                                "${FormatUtils.formatBytes(activeBytes)} · $speedStr"
                                                            activeTotal > 0L ->
                                                                "${FormatUtils.formatBytes(activeBytes)} / ${FormatUtils.formatBytes(activeTotal)}"
                                                            else -> FormatUtils.formatBytes(activeBytes)
                                                        }
                                                        Text(
                                                            text = meta,
                                                            color = colors.onSurfaceVariant,
                                                            fontSize = 11.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        val tid = appTask?.taskId.orEmpty()
                                                        if (isDownloadingThisApp && tid.isNotBlank()) {
                                                            FilledTonalIconButton(onClick = { onPauseTask(tid) }, modifier = Modifier.size(34.dp)) {
                                                                Icon(Icons.Default.Pause, "Pause", modifier = Modifier.size(17.dp))
                                                            }
                                                        } else if (isPausedThisApp && tid.isNotBlank()) {
                                                            FilledTonalButton(
                                                                onClick = { onResumeTask(tid) },
                                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                                shape = CircleShape,
                                                                modifier = Modifier.height(34.dp)
                                                            ) {
                                                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                                                Spacer(Modifier.width(4.dp))
                                                                Text("Resume", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        } else if (isErrorThisApp) {
                                                            FilledTonalButton(
                                                                onClick = {
                                                                    if (tid.isNotBlank()) onRetryTask(tid) else showDownloadDialog = true
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                                shape = CircleShape,
                                                                modifier = Modifier.height(34.dp)
                                                            ) {
                                                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                                                                Spacer(Modifier.width(4.dp))
                                                                Text("Retry", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                        FilledTonalIconButton(
                                                            onClick = {
                                                                if (tid.isNotBlank()) onCancelTask(tid) else onCancelDownload()
                                                            },
                                                            modifier = Modifier.size(34.dp)
                                                        ) {
                                                            Icon(Icons.Default.Close, "Cancel", modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.height(10.dp))
                                                LumoAnimatedSeekProgress(
                                                    progress = activeProgress,
                                                    isIndeterminate = isQueuedThisApp || (isDownloadingThisApp && activeTotal <= 0L),
                                                    isPaused = isPausedThisApp,
                                                    isError = isErrorThisApp
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val btnText = when {
                                                isResolvingRelease -> "Fetching Release…"
                                                isReadyToInstallThisApp && !isOpen -> "Install APK"
                                                app.isUpdateAvailable -> "Update to ${FormatUtils.formatVersion(app.version)}"
                                                isOpen -> "Open App"
                                                else -> "Download"
                                            }

                                            Button(
                                                onClick = {
                                                    LumoHaptics.buttonTap(context)
                                                    when {
                                                        isResolvingRelease -> Unit
                                                        isReadyToInstallThisApp && !isOpen -> onInstallDownloaded()
                                                        isOpen -> {
                                                            if (app.packageName.isBlank()) {
                                                                Toast.makeText(context, "Package name not specified", Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                                                if (intent != null) {
                                                                    runCatching { context.startActivity(intent) }.onFailure {
                                                                        Toast.makeText(context, "Cannot launch app", Toast.LENGTH_SHORT).show()
                                                                    }
                                                                } else {
                                                                    Toast.makeText(context, "App has no launcher activity", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        }
                                                        app.downloadUrl.isBlank() && app.variants.isEmpty() -> {
                                                            onResolveRelease()
                                                            Toast.makeText(context, "Checking latest release…", Toast.LENGTH_SHORT).show()
                                                        }
                                                        app.variants.size <= 1 -> {
                                                            onDownloadClick(app, selectedVariant)
                                                        }
                                                        else -> showDownloadDialog = true
                                                    }
                                                },
                                                enabled = !isResolvingRelease,
                                                shape = RoundedCornerShape(18.dp),
                                                colors = if (isOpen) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(52.dp)
                                            ) {
                                                if (isResolvingRelease) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp,
                                                        color = colors.onPrimary
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = when {
                                                            isReadyToInstallThisApp && !isOpen -> Icons.Default.InstallMobile
                                                            app.isUpdateAvailable -> Icons.Default.SystemUpdate
                                                            isOpen -> Icons.AutoMirrored.Filled.OpenInNew
                                                            else -> Icons.Default.Download
                                                        },
                                                        contentDescription = null,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    btnText,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (app.isInstalled && app.packageName.isNotBlank()) {
                                                FilledTonalIconButton(
                                                    onClick = { onExportApkClick(app) },
                                                    modifier = Modifier.size(52.dp),
                                                    shape = RoundedCornerShape(18.dp)
                                                ) {
                                                    Icon(Icons.Outlined.FileUpload, contentDescription = "Extract APK", modifier = Modifier.size(21.dp))
                                                }
                                                FilledTonalIconButton(
                                                    onClick = { onUninstallClick(app) },
                                                    modifier = Modifier.size(52.dp),
                                                    shape = RoundedCornerShape(18.dp),
                                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                        containerColor = colors.errorContainer,
                                                        contentColor = colors.onErrorContainer
                                                    )
                                                ) {
                                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Uninstall", modifier = Modifier.size(21.dp))
                                                }
                                            }
                                        }
                                    }
                                }

                        if (app.isInstalled) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable { onToggleIgnoreUpdate() }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (app.isUpdateIgnored) Icons.Outlined.NotificationsOff else Icons.Outlined.NotificationsActive,
                                        null,
                                        tint = if (app.isUpdateIgnored) Color(0xFFF59E0B) else colors.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (app.isUpdateIgnored) "Updates ignored for this app (Tap to resume)"
                                        else "Notify me for new updates",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

            // APK X-Ray & Privacy Audit Callout
            item {
                LumoSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    cornerRadius = 20.dp,
                    accentGlow = Color(0xFF10B981),
                    onClick = { showInspectSheet = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Science, null, tint = Color(0xFF10B981), modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("APK X-Ray & Tracker Audit", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Inspect frameworks, 16 KB alignment, trackers & permissions offline",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF10B981))
                    }
                }
            }

            // Architecture Variants Selector (with Lock preference)
            if (app.variants.size > 1) {
                item {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)) {
                        Text(
                            text = "APK Architectures (Tap to select & remember)",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(app.variants) { variant ->
                                val isSelected = selectedVariant?.filename == variant.filename
                                val isRecommended = recommendedVariant?.filename == variant.filename
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isSelected) colors.primaryContainer else colors.surface)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) colors.primary else colors.outline,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            selectedVariant = variant
                                            StorePreferences.setPreferredArch(context, app.id, variant.arch)
                                            Toast.makeText(context, "Preferred ${variant.archShort} saved", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            archIconFor(variant.arch),
                                            contentDescription = null,
                                            tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    variant.archShort,
                                                    color = if (isSelected) colors.primary else colors.onSurface,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (isRecommended) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Best", color = Color(0xFF10B981), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                            Text(variant.sizeFormatted.ifBlank { "APK" }, color = colors.onSurfaceVariant, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Material 3 Tonal Metrics Strip
            item {
                Surface(
                    color = colors.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatItem(icon = Icons.Default.Tag, value = FormatUtils.formatVersion(app.version), label = "Version", color = heroAccent)
                        VerticalStatDivider()
                        StatItem(icon = Icons.Default.Storage, value = (selectedVariant?.sizeFormatted?.ifBlank { null } ?: app.size).ifBlank { "—" }, label = "Size", color = colors.secondary)
                        VerticalStatDivider()
                        StatItem(icon = Icons.Default.Download, value = if (app.downloadCount > 0) FormatUtils.formatDownloads(app.downloadCount) else "New", label = "Downloads", color = Color(0xFF10B981))
                        VerticalStatDivider()
                        StatItem(icon = archIconFor(selectedVariant?.arch ?: "universal"), value = selectedVariant?.archShort ?: "Universal", label = "ABI", color = colors.tertiary)
                    }
                }
            }

            // Screenshots & Promo Media
            if (galleryImages.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Screenshots & Preview", color = colors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("${galleryImages.size} images", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(galleryImages) { idx, url ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val pressed by interactionSource.collectIsPressedAsState()
                                val cardScale by animateFloatAsState(
                                    targetValue = if (pressed && !visual.reduceMotion) 0.96f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "shot_scale_$idx"
                                )
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = colors.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.24f)),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(width = 198.dp, height = 368.dp)
                                        .scale(cardScale)
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = androidx.compose.material3.ripple()
                                        ) {
                                            LumoHaptics.buttonTap(context)
                                            selectedImageIndex = idx
                                        }
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        SubcomposeAsyncImage(
                                            model = url,
                                            contentDescription = "Screenshot ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            loading = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(colors.surfaceContainerHighest),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(24.dp),
                                                        strokeWidth = 2.dp,
                                                        color = heroAccent
                                                    )
                                                }
                                            },
                                            error = {
                                                Box(
                                                    Modifier.fillMaxSize().background(colors.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = colors.onSurfaceVariant)
                                                }
                                            }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                                    )
                                                )
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.52f),
                                            shape = CircleShape,
                                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.22f)),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.ZoomOutMap, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                Text(
                                                    "${idx + 1}/${galleryImages.size}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mod Vault Details
            if (app.isMod) {
                item {
                    LumoSurfaceCard(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        cornerRadius = 22.dp,
                        accentGlow = colors.secondary
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoFixHigh, null, tint = colors.secondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Mod Vault Patches", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                                PillBadge(
                                    text = if (app.isLocalMod) "LOCAL VAULT" else "MOD APK",
                                    bg = colors.secondaryContainer,
                                    fg = colors.secondary
                                )
                            }
                            if (app.baseVersion.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Patched over base version ${app.baseVersion}",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (app.modFeatures.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    app.modFeatures.forEach { feat ->
                                        PillBadge(text = feat, bg = colors.primaryContainer, fg = colors.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // About
            item {
                LumoSurfaceCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 22.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Description, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("About this app", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (isDescriptionExpanded) "Less" else "Read more",
                                color = colors.primary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { isDescriptionExpanded = !isDescriptionExpanded }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = app.description.ifBlank { "No description provided." },
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.tags.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(app.tags) { tag ->
                                    PillBadge(text = "#$tag", bg = colors.surfaceVariant, fg = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // What's New
            if (app.releaseNotes.isNotBlank() && app.releaseNotes != "No release notes available.") {
                item {
                    LumoSurfaceCard(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isReleaseNotesExpanded = !isReleaseNotesExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(colors.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.History, null, tint = colors.primary, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("What's New", color = colors.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                        Text("Release ${FormatUtils.formatVersion(app.version)}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                    }
                                }
                                Icon(
                                    imageVector = if (isReleaseNotesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }

                            AnimatedVisibility(
                                visible = isReleaseNotesExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    HorizontalDivider(color = colors.outlineVariant)
                                    Spacer(Modifier.height(12.dp))
                                    MarkdownText(
                                        markdown = app.releaseNotes,
                                        style = TextStyle(
                                            color = colors.onSurface,
                                            fontSize = 13.5.sp,
                                            lineHeight = 20.sp
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Release History Browser (per-app across GitHub, GitLab & Codeberg)
            if (app.githubRepo.contains("/") || app.gitlabRepo.contains("/") || app.codebergRepo.contains("/")) {
                item {
                    LumoSurfaceCard(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isHistoryExpanded = !isHistoryExpanded
                                        if (isHistoryExpanded && releaseHistory.isEmpty() && !releaseHistoryLoading) {
                                            onLoadReleaseHistory()
                                        }
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(colors.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Layers, null, tint = colors.onSecondaryContainer, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("All Releases & Versions", color = colors.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                        Text("Install or downgrade (${app.forgeLabel})", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                    }
                                }
                                Icon(
                                    imageVector = if (isHistoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.secondary
                                )
                            }

                            AnimatedVisibility(visible = isHistoryExpanded) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    when {
                                        releaseHistoryLoading -> {
                                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                            }
                                        }
                                        releaseHistory.isEmpty() -> {
                                            Text("No additional releases found for ${app.name}.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                                        }
                                        else -> {
                                            releaseHistory.forEach { rel ->
                                                val apk = rel.assets.firstOrNull { GitHubApi.isInstallableAsset(it.name) }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text(
                                                            rel.tagName.ifBlank { rel.name },
                                                            color = colors.onSurface,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            rel.publishedAt.take(10).ifBlank { "${app.forgeLabel} Release" },
                                                            color = colors.onSurfaceVariant,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                    if (apk != null) {
                                                        FilledTonalButton(
                                                            onClick = {
                                                                onDownloadClick(
                                                                    app.copy(version = rel.tagName, downloadUrl = apk.downloadUrl),
                                                                    ApkVariant(filename = apk.name, size = apk.size, downloadUrl = apk.downloadUrl)
                                                                )
                                                            },
                                                            shape = CircleShape,
                                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                                                        ) {
                                                            Text("Get", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                                HorizontalDivider(color = colors.outlineVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Technical Specifications & Permissions
            item {
                LumoSurfaceCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isSpecsExpanded = !isSpecsExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PermDeviceInformation, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("App Specifications & Permissions", color = colors.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                    Text("Android compatibility, architectures, mirrors & audit", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                }
                            }
                            Icon(
                                imageVector = if (isSpecsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = colors.primary
                            )
                        }

                        AnimatedVisibility(
                            visible = isSpecsExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = colors.outlineVariant)
                                SpecDetailRow("Supported Android", "Android 7.0+ (API 24+)")
                                SpecDetailRow("Application Size", (selectedVariant?.sizeFormatted?.ifBlank { null } ?: app.size).ifBlank { "Depends on ABI" })
                                SpecDetailRow(
                                    "Architectures",
                                    app.variants.map { it.archShort }.distinct().joinToString(", ").ifBlank { "Universal APK" }
                                )
                                SpecDetailRow("License", app.license.ifBlank { "Open Source" })
                                SpecDetailRow("Source Hosting", app.forgeLabel)
                                if (app.updatedAt.isNotBlank()) {
                                    SpecDetailRow("Last Updated", app.updatedAt.take(10))
                                }
                                if (app.downloadUrl.isNotBlank()) {
                                    SpecDetailRow("Download Mirror", app.downloadUrl.substringAfter("://").substringBefore("/"))
                                }
                                TextButton(
                                    onClick = { showInspectSheet = true },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(Icons.Outlined.Science, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Inspect APK Permissions & Trackers →", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Security, Package & Source Links (Material 3 Segmented Group)
            item {
                val linkEntries = buildList {
                    if (app.packageName.isNotBlank()) {
                        add(LinkRowSpec(Icons.Outlined.Inventory2, colors.primary, colors.primaryContainer, "Package ID", app.packageName, Icons.Outlined.ContentCopy) {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Package Name", app.packageName))
                                Toast.makeText(context, "Copied ${app.packageName}", Toast.LENGTH_SHORT).show()
                            }
                        })
                    }
                    if (app.repoUrl.isNotBlank()) {
                        add(LinkRowSpec(GitHubIcon, colors.onSurface, colors.surfaceVariant, "Source Code (${app.forgeLabel})", app.githubRepo.ifBlank { app.repoUrl }) {
                            safeOpenUrl(context, app.repoUrl)
                        })
                    }
                    add(LinkRowSpec(Icons.Outlined.Security, Color(0xFF10B981), Color(0xFF10B981).copy(alpha = 0.14f), "VirusTotal URL Scan", "Verify release URL across 70+ engines") {
                        val urlToScan = selectedVariant?.downloadUrl ?: app.downloadUrl.ifBlank { app.repoUrl }
                        if (urlToScan.isNotBlank()) {
                            val encoded = android.util.Base64.encodeToString(
                                urlToScan.toByteArray(Charsets.UTF_8),
                                android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
                            )
                            safeOpenUrl(context, "https://www.virustotal.com/gui/url/$encoded")
                        }
                    })
                    if (app.websiteUrl.isNotBlank()) {
                        add(LinkRowSpec(Icons.Outlined.Language, colors.secondary, colors.secondaryContainer, "Official Website", app.websiteUrl) {
                            safeOpenUrl(context, app.websiteUrl)
                        })
                    }
                    val apkDirectUrl = selectedVariant?.downloadUrl ?: app.downloadUrl
                    if (apkDirectUrl.isNotBlank()) {
                        add(LinkRowSpec(Icons.Outlined.Link, colors.tertiary, colors.tertiaryContainer, "Copy Direct APK Link", apkDirectUrl, Icons.Outlined.ContentCopy) {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("APK Download URL", apkDirectUrl))
                                Toast.makeText(context, "Direct APK URL copied", Toast.LENGTH_SHORT).show()
                            }
                        })
                    }
                    if (hasReleaseChecksum) {
                        add(LinkRowSpec(Icons.Outlined.Verified, Color(0xFF10B981), Color(0xFF10B981).copy(alpha = 0.14f), "SHA-256 Digest Verified", "Checksums included in release notes — inspect in APK X-Ray", Icons.Outlined.Science) {
                            showInspectSheet = true
                        })
                    }
                    if (app.donateUrl.isNotBlank()) {
                        add(LinkRowSpec(Icons.Outlined.Favorite, Color(0xFFF43F5E), Color(0xFFF43F5E).copy(alpha = 0.14f), "Support the Developer", "Donate or sponsor project") {
                            safeOpenUrl(context, app.donateUrl)
                        })
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Transparency & Links",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    linkEntries.forEachIndexed { idx, spec ->
                        SegmentedLinkRow(
                            spec = spec,
                            index = idx,
                            totalCount = linkEntries.size
                        )
                    }
                    Spacer(Modifier.height(6.dp))

                    // Developer README Badge Studio
                    LumoSurfaceCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isBadgeExpanded = !isBadgeExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.WorkspacePremium, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Developer README Badge", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Icon(if (isBadgeExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = colors.onSurfaceVariant)
                            }
                            AnimatedVisibility(visible = isBadgeExpanded) {
                                LumoDeveloperBadgeStudio(
                                    appName = app.name,
                                    targetUrl = app.repoUrl.ifBlank { app.websiteUrl.ifBlank { "https://adityasaini404.github.io/LumoStore/" } },
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Related Apps
            if (relatedApps.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "More in ${app.category}",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(relatedApps) { related ->
                            LumoSurfaceCard(
                                modifier = Modifier.width(142.dp),
                                cornerRadius = 18.dp,
                                onClick = { onRelatedAppClick(related) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    AppIconView(iconUrl = related.icon, appName = related.name, size = 48.dp, cornerRadius = 14.dp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(related.name, color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(related.size.ifBlank { FormatUtils.formatVersion(related.version) }, color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Collapsing Sticky Header Bar when scrolled past hero
        AnimatedVisibility(
            visible = showStickyHeader,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { -it / 2 }),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = colors.surfaceContainerHigh.copy(alpha = 0.96f),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        AppIconView(
                            iconUrl = app.icon,
                            appName = app.name,
                            size = 36.dp,
                            cornerRadius = 10.dp,
                            isDownloading = isDownloadingThisApp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = app.name,
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isDownloadingThisApp -> "Downloading ${(activeProgress * 100).toInt()}%"
                                    isPausedThisApp -> "Paused · ${(activeProgress * 100).toInt()}%"
                                    isReadyToInstallThisApp && !isOpen -> "Ready to install"
                                    else -> FormatUtils.formatVersion(app.version)
                                },
                                color = if (isDownloadingThisApp) colors.primary else colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val stickyLabel = when {
                            isDownloadingThisApp -> "${(activeProgress * 100).toInt()}%"
                            isPausedThisApp -> "Resume"
                            isReadyToInstallThisApp && !isOpen -> "Install"
                            app.isUpdateAvailable -> "Update"
                            isOpen -> "Open"
                            else -> "Get"
                        }
                        FilledTonalButton(
                            onClick = {
                                val tid = appTask?.taskId.orEmpty()
                                when {
                                    isDownloadingThisApp && tid.isNotBlank() -> onPauseTask(tid)
                                    isPausedThisApp && tid.isNotBlank() -> onResumeTask(tid)
                                    isReadyToInstallThisApp && !isOpen -> onInstallDownloaded()
                                    isOpen && app.packageName.isNotBlank() -> {
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                                            runCatching { context.startActivity(it) }
                                        }
                                    }
                                    app.downloadUrl.isBlank() && app.variants.isEmpty() -> onResolveRelease()
                                    app.variants.size <= 1 -> onDownloadClick(app, selectedVariant)
                                    else -> showDownloadDialog = true
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isOpen) colors.secondaryContainer else colors.primary,
                                contentColor = if (isOpen) colors.onSecondaryContainer else colors.onPrimary
                            )
                        ) {
                            Text(stickyLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isDownloadingThisApp || isPausedThisApp) {
                        LumoAnimatedSeekProgress(
                            progress = activeProgress,
                            isIndeterminate = isQueuedThisApp || (isDownloadingThisApp && activeTotal <= 0L),
                            isPaused = isPausedThisApp,
                            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp)
                        )
                    } else {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // Fullscreen Swipeable Screenshot Lightbox (Pinch + Double-tap Zoom + Filmstrip)
        val currentImageIdx = selectedImageIndex
        if (currentImageIdx != null && galleryImages.isNotEmpty()) {
            val scope = rememberCoroutineScope()
            val pagerState = rememberPagerState(
                initialPage = currentImageIdx.coerceIn(0, galleryImages.lastIndex),
                pageCount = { galleryImages.size }
            )
            val filmstripState = rememberLazyListState()
            var viewerEntered by remember(currentImageIdx) { mutableStateOf(false) }
            var showHud by remember(currentImageIdx) { mutableStateOf(true) }
            val currentZoomMap = remember(currentImageIdx) { mutableStateMapOf<Int, Float>() }
            val backdropAlpha by animateFloatAsState(
                targetValue = if (viewerEntered || visual.reduceMotion) 0.96f else 0f,
                animationSpec = tween(220),
                label = "lightbox_alpha"
            )
            val viewerScale by animateFloatAsState(
                targetValue = if (viewerEntered || visual.reduceMotion) 1f else 0.92f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                label = "lightbox_scale"
            )

            LaunchedEffect(currentImageIdx) { viewerEntered = true }
            LaunchedEffect(pagerState.currentPage) {
                filmstripState.animateScrollToItem(pagerState.currentPage)
            }

            Dialog(
                onDismissRequest = { selectedImageIndex = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = backdropAlpha))
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = viewerScale
                                scaleY = viewerScale
                            }
                    ) { page ->
                        var targetZoom by remember(page) { mutableFloatStateOf(1f) }
                        var panOffset by remember(page) { mutableStateOf(Offset.Zero) }
                        val animatedZoom by animateFloatAsState(
                            targetValue = targetZoom,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                            label = "zoom_$page"
                        )
                        LaunchedEffect(targetZoom) {
                            currentZoomMap[page] = targetZoom
                            if (targetZoom <= 1.02f) panOffset = Offset.Zero
                        }
                        val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
                            val nextScale = (targetZoom * zoomChange).coerceIn(1f, 3.5f)
                            targetZoom = nextScale
                            panOffset = if (nextScale > 1.04f) {
                                Offset(
                                    x = (panOffset.x + offsetChange.x).coerceIn(-480f, 480f),
                                    y = (panOffset.y + offsetChange.y).coerceIn(-700f, 700f)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(page) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (targetZoom > 1.3f) {
                                                targetZoom = 1f
                                                panOffset = Offset.Zero
                                            } else {
                                                targetZoom = 2.5f
                                            }
                                        },
                                        onTap = {
                                            showHud = !showHud
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            SubcomposeAsyncImage(
                                model = galleryImages[page],
                                contentDescription = "Screenshot ${page + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 72.dp)
                                    .graphicsLayer {
                                        scaleX = animatedZoom
                                        scaleY = animatedZoom
                                        translationX = panOffset.x
                                        translationY = panOffset.y
                                    }
                                    .transformable(state = transformState)
                                    .clip(RoundedCornerShape(18.dp)),
                                loading = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                                    }
                                }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showHud,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(160)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Top HUD
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = CircleShape,
                                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.2f))
                                    ) {
                                        Text(
                                            "${pagerState.currentPage + 1} / ${galleryImages.size}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    val activeZoom = currentZoomMap[pagerState.currentPage] ?: 1f
                                    if (activeZoom > 1.05f) {
                                        Surface(
                                            color = heroAccent.copy(alpha = 0.34f),
                                            shape = CircleShape,
                                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f))
                                        ) {
                                            Text(
                                                "${String.format("%.1f", activeZoom)}x",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedImageIndex = null }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            // Bottom Filmstrip + Gesture Hint
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                        )
                                    )
                                    .padding(bottom = 16.dp, top = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (galleryImages.size > 1) {
                                    LazyRow(
                                        state = filmstripState,
                                        contentPadding = PaddingValues(horizontal = 24.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsIndexed(galleryImages) { idx, thumbUrl ->
                                            val isCurrent = idx == pagerState.currentPage
                                            val thumbScale by animateFloatAsState(
                                                targetValue = if (isCurrent) 1.06f else 0.92f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                                label = "thumb_$idx"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 48.dp, height = 74.dp)
                                                    .scale(thumbScale)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(
                                                        width = if (isCurrent) 2.dp else 0.8.dp,
                                                        color = if (isCurrent) heroAccent else Color.White.copy(alpha = 0.25f),
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        LumoHaptics.buttonTap(context)
                                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                                    }
                                            ) {
                                                SubcomposeAsyncImage(
                                                    model = thumbUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .alpha(if (isCurrent) 1f else 0.55f)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Double-tap or pinch to zoom · Tap outside to toggle controls",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sleek Variant Selection & Pre-Download Dialog (morphs immediately into live LumoDownloadDialog on Download)
        if (showDownloadDialog) {
            Dialog(
                onDismissRequest = { showDownloadDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                LumoSurfaceCard(
                    modifier = Modifier.fillMaxWidth(0.90f).widthIn(max = 420.dp),
                    cornerRadius = 26.dp,
                    accentGlow = heroAccent
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AppIconView(iconUrl = app.icon, appName = app.name, size = 56.dp, cornerRadius = 16.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (app.isUpdateAvailable) "Update ${app.name}" else "Download ${app.name}",
                                    color = colors.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FormatUtils.formatVersion(app.version)} · ${app.author.ifBlank { "Open Source" }}",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { showDownloadDialog = false }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, "Close", tint = colors.onSurfaceVariant)
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.primaryContainer.copy(alpha = 0.7f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(archIconFor(selectedVariant?.arch ?: "universal"), contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(selectedVariant?.archLabel ?: "Universal APK", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(selectedVariant?.sizeFormatted?.ifBlank { null } ?: app.size.ifBlank { "APK Package" }, color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { showDownloadDialog = false },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    showDownloadDialog = false
                                    onDownloadClick(app, selectedVariant)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text("Download", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // APK X-Ray Inspector Bottom Sheet
        if (showInspectSheet) {
            ApkInspectSheet(
                app = app,
                selectedVariant = selectedVariant,
                localDownloadedFile = localDownloadedFile,
                onDismiss = { showInspectSheet = false }
            )
        }
    }
}

private data class LinkRowSpec(
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val title: String,
    val subtitle: String,
    val trailingIcon: ImageVector = Icons.AutoMirrored.Filled.OpenInNew,
    val onClick: () -> Unit
)

@Composable
private fun SegmentedLinkRow(
    spec: LinkRowSpec,
    index: Int,
    totalCount: Int
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = segmentedCardShape(index, totalCount),
        modifier = Modifier
            .fillMaxWidth()
            .clip(segmentedCardShape(index, totalCount))
            .clickable { spec.onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(spec.iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(spec.icon, null, tint = spec.iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(spec.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(spec.subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(spec.trailingIcon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun PillBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun StatItem(icon: ImageVector, value: String, label: String, color: Color) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = colors.onSurfaceVariant, fontSize = 10.5.sp)
    }
}

@Composable
private fun VerticalStatDivider() {
    Box(modifier = Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun SpecDetailRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
        Text(
            text = value,
            color = colors.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun safeOpenUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
    }
}
