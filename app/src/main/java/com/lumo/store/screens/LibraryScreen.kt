package com.lumo.store.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.data.AppInfo
import com.lumo.store.ui.components.*
import com.lumo.store.viewmodel.AppViewModel
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: AppViewModel,
    downloadState: DownloadState,
    downloadTasks: List<DownloadTaskItem> = emptyList(),
    initialTab: String = "Updates",
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit,
    onUpdateAllClick: (List<AppInfo>) -> Unit,
    onUninstallClick: (AppInfo) -> Unit,
    onExportApkClick: (AppInfo) -> Unit = {},
    onOpenSentinel: () -> Unit = {},
    onSubmitClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val apps by viewModel.apps.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val favorites by viewModel.favorites.collectAsState()

    val activeUpdates = remember(apps) { apps.filter { it.isUpdateAvailable && !it.isUpdateIgnored } }
    val ignoredUpdateApps = remember(apps) { apps.filter { it.isUpdateAvailable && it.isUpdateIgnored } }
    val installedApps = remember(apps) { apps.filter { it.isInstalled }.sortedBy { it.name.lowercase() } }
    val trackedApps = remember(apps) { apps.filter { it.isTrackedByUser } }
    val favoriteApps = remember(apps, favorites) { apps.filter { favorites.contains(it.id) } }
    val taskByAppId = remember(downloadTasks) {
        downloadTasks
            .filter { it.status != DownloadStatus.Cancelled }
            .associateBy { it.app.id }
    }

    var activeTab by remember(initialTab) {
        mutableStateOf(
            if (initialTab == "Updates" && activeUpdates.isEmpty() && installedApps.isNotEmpty()) "Installed"
            else initialTab
        )
    }

    var repoInput by remember { mutableStateOf("") }
    var isAddingRepo by remember { mutableStateOf(false) }

    val tabs = listOf(
        "Updates" to activeUpdates.size,
        "Installed" to installedApps.size,
        "Tracked" to trackedApps.size,
        "Favorites" to favoriteApps.size
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Apps",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${installedApps.size} installed · ${activeUpdates.size} update${if (activeUpdates.size == 1) "" else "s"} ready",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                FilledTonalIconButton(onClick = onOpenSentinel) {
                    Icon(Icons.Default.Shield, "Sentinel Security Scan", modifier = Modifier.size(19.dp))
                }

                Spacer(Modifier.width(4.dp))

                FilledTonalIconButton(onClick = { viewModel.refresh() }) {
                    Icon(Icons.Default.Refresh, "Refresh", modifier = Modifier.size(20.dp))
                }
            }

            // 4-Tab Material 3 Segmented Switcher
            Surface(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabs.forEach { (tabName, count) ->
                        val selected = activeTab == tabName
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tabName },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colors.primaryContainer else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = tabName,
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                if (count > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "$count",
                                        color = if (selected) colors.onPrimaryContainer else colors.primary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    when (activeTab) {
                        "Updates" -> {
                            if (activeUpdates.isEmpty() && ignoredUpdateApps.isEmpty()) {
                                item {
                                    LumoStateView(
                                        kind = LumoStateKind.EMPTY_COLLECTION,
                                        title = "All apps are up to date",
                                        subtitle = "Installed apps match the latest catalog releases.",
                                        actionLabel = "Check Now",
                                        onAction = { viewModel.refresh() }
                                    )
                                }
                            } else {
                                if (activeUpdates.isNotEmpty()) {
                                    item {
                                        LumoSurfaceCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp),
                                            cornerRadius = 20.dp,
                                            accentGlow = colors.primary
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
                                                        .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary))),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        "${activeUpdates.size} Update${if (activeUpdates.size > 1) "s" else ""} Ready",
                                                        color = colors.onSurface,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text("Download & queue all updates", color = colors.onSurfaceVariant, fontSize = 12.sp)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary)))
                                                        .clickable { onUpdateAllClick(activeUpdates) }
                                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                                ) {
                                                    Text("Update All", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                    }

                                    items(activeUpdates.indices.toList(), key = { idx -> "upd_${idx}_${activeUpdates[idx].id}" }) { idx ->
                                        val app = activeUpdates[idx]
                                        val task = taskByAppId[app.id]
                                        val isFallback = task == null && downloadState.app?.id == app.id
                                        UpdateAppRow(
                                            app = app,
                                            isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                                            downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                                            isQueued = task?.status == DownloadStatus.Queued,
                                            isPaused = task?.status == DownloadStatus.Paused,
                                            isFailed = task?.status == DownloadStatus.Failed,
                                            isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                            bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                            totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                            speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                            onClick = { onAppClick(app) },
                                            onUpdateClick = { onActionClick(app) },
                                            onToggleIgnore = { viewModel.toggleIgnoreUpdate(app.id) }
                                        )
                                    }
                                }

                                if (ignoredUpdateApps.isNotEmpty()) {
                                    item {
                                        Text(
                                            "Ignored Updates (${ignoredUpdateApps.size})",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                                        )
                                    }
                                    items(ignoredUpdateApps.indices.toList(), key = { idx -> "ign_${idx}_${ignoredUpdateApps[idx].id}" }) { idx ->
                                        val app = ignoredUpdateApps[idx]
                                        UpdateAppRow(
                                            app = app,
                                            isDownloading = false,
                                            downloadProgress = 0f,
                                            onClick = { onAppClick(app) },
                                            onUpdateClick = { onActionClick(app) },
                                            onToggleIgnore = { viewModel.toggleIgnoreUpdate(app.id) }
                                        )
                                    }
                                }
                            }
                        }

                        "Installed" -> {
                            if (installedApps.isEmpty()) {
                                item {
                                    LumoStateView(
                                        kind = LumoStateKind.EMPTY_COLLECTION,
                                        title = "No catalog apps installed",
                                        subtitle = "Apps you install from Lumo Store or track via URL will appear here."
                                    )
                                }
                            } else {
                                items(installedApps.indices.toList(), key = { idx -> "inst_${idx}_${installedApps[idx].id}" }) { idx ->
                                    val app = installedApps[idx]
                                    val task = taskByAppId[app.id]
                                    val isFallback = task == null && downloadState.app?.id == app.id
                                    InstalledAppRow(
                                        app = app,
                                        isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                                        downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                                        isQueued = task?.status == DownloadStatus.Queued,
                                        isPaused = task?.status == DownloadStatus.Paused,
                                        isFailed = task?.status == DownloadStatus.Failed,
                                        isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                        bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                        totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                        speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                        onClick = { onAppClick(app) },
                                        onPrimaryClick = { onActionClick(app) },
                                        onExportClick = { onExportApkClick(app) },
                                        onUninstallClick = { onUninstallClick(app) }
                                    )
                                }
                            }
                        }

                        "Tracked" -> {
                            item {
                                LumoSurfaceCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp),
                                    cornerRadius = 20.dp,
                                    accentGlow = colors.primary
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Tracked Repositories",
                                                color = colors.onSurface,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            FilledTonalButton(
                                                onClick = onSubmitClick,
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) {
                                                Icon(Icons.Default.Upload, null, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Submit App", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(
                                            "Paste a GitHub, GitLab, or Codeberg URL to install & track directly",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = repoInput,
                                                onValueChange = { repoInput = it },
                                                modifier = Modifier.weight(1f),
                                                placeholder = {
                                                    Text("github.com/owner/repo", fontSize = 12.sp)
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = colors.onSurface,
                                                    unfocusedTextColor = colors.onSurface,
                                                    focusedBorderColor = colors.primary,
                                                    unfocusedBorderColor = colors.outline,
                                                    focusedContainerColor = colors.background,
                                                    unfocusedContainerColor = colors.background
                                                )
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            FilledIconButton(
                                                onClick = {
                                                    if (repoInput.isNotBlank() && !isAddingRepo) {
                                                        isAddingRepo = true
                                                        scope.launch {
                                                            val res = viewModel.addTrackedRepoFromUrl(repoInput)
                                                            isAddingRepo = false
                                                            res.onSuccess {
                                                                repoInput = ""
                                                                Toast.makeText(context, "Added ${it.name}", Toast.LENGTH_SHORT).show()
                                                            }.onFailure { err ->
                                                                Toast.makeText(context, err.message ?: "Invalid repo URL", Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    }
                                                },
                                                enabled = repoInput.isNotBlank() && !isAddingRepo,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.size(50.dp)
                                            ) {
                                                if (isAddingRepo) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                                                } else {
                                                    Icon(Icons.Default.Add, "Track")
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }

                            if (trackedApps.isEmpty()) {
                                item {
                                    LumoStateView(
                                        kind = LumoStateKind.EMPTY_COLLECTION,
                                        title = "No custom repos tracked",
                                        subtitle = "Add any GitHub, GitLab, or Codeberg project above or track directly from Search."
                                    )
                                }
                            } else {
                                items(trackedApps.indices.toList(), key = { idx -> "tr_${idx}_${trackedApps[idx].id}" }) { idx ->
                                    val app = trackedApps[idx]
                                    val task = taskByAppId[app.id]
                                    val isFallback = task == null && downloadState.app?.id == app.id
                                    val isDl = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading)
                                    val isQ = task?.status == DownloadStatus.Queued
                                    val isP = task?.status == DownloadStatus.Paused
                                    val isF = task?.status == DownloadStatus.Failed
                                    val isC = task?.status == DownloadStatus.Completed && !task.isInstalled
                                    val prog = task?.progress ?: if (isFallback) downloadState.progress else 0f
                                    LumoSurfaceCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 5.dp),
                                        cornerRadius = 20.dp,
                                        accentGlow = if (isDl || isQ) colors.primary else null,
                                        onClick = { onAppClick(app) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AppIconView(
                                                    iconUrl = app.icon,
                                                    appName = app.name,
                                                    size = 50.dp,
                                                    cornerRadius = 14.dp,
                                                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                                                    showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                                                    isDownloading = isDl || isQ
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(app.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${app.forgeLabel} · ${FormatUtils.formatVersion(app.version)}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                                }
                                                IconButton(onClick = { viewModel.removeTrackedRepo(app.id) }) {
                                                    Icon(Icons.Outlined.DeleteOutline, "Untrack", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                                }
                                                LumoActionPill(
                                                    app = app,
                                                    isDownloadingThisApp = isDl,
                                                    downloadProgress = prog,
                                                    isQueued = isQ,
                                                    isPaused = isP,
                                                    isFailed = isF,
                                                    isCompleted = isC,
                                                    onClick = { onActionClick(app) }
                                                )
                                            }
                                            LumoInlineDownloadStrip(
                                                visible = isDl || isQ || isP || isF || (isC && !app.isInstalled),
                                                progress = prog,
                                                isDownloading = isDl,
                                                isQueued = isQ,
                                                isPaused = isP,
                                                isFailed = isF,
                                                isCompleted = isC && !app.isInstalled,
                                                bytesDownloaded = task?.bytesDownloaded ?: 0L,
                                                totalBytes = task?.totalBytes ?: 0L,
                                                speedBytesPerSec = task?.speedBytesPerSec ?: 0L,
                                                modifier = Modifier.padding(top = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "Favorites" -> {
                            if (favoriteApps.isEmpty()) {
                                item {
                                    LumoStateView(
                                        kind = LumoStateKind.NO_FAVORITES,
                                        title = "No saved favorites yet",
                                        subtitle = "Tap the heart on any app to save it here for quick access."
                                    )
                                }
                            } else {
                                items(favoriteApps.indices.toList(), key = { idx -> "fav_${idx}_${favoriteApps[idx].id}" }) { idx ->
                                    val app = favoriteApps[idx]
                                    val task = taskByAppId[app.id]
                                    val isFallback = task == null && downloadState.app?.id == app.id
                                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.5.dp)) {
                                        AppCard(
                                            app = app,
                                            isFavorite = true,
                                            isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                                            downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                                            isQueued = task?.status == DownloadStatus.Queued,
                                            isPaused = task?.status == DownloadStatus.Paused,
                                            isFailed = task?.status == DownloadStatus.Failed,
                                            isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                            bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                            totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                            speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                            onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                            onActionClick = { onActionClick(app) },
                                            onClick = { onAppClick(app) },
                                            index = idx,
                                            totalCount = favoriteApps.size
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
}

@Composable
private fun UpdateAppRow(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    bytesDownloaded: Long = 0L,
    totalBytes: Long = 0L,
    speedBytesPerSec: Long = 0L,
    onClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onToggleIgnore: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val showLiveStrip = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)
    LumoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp),
        cornerRadius = 20.dp,
        accentGlow = if (isDownloading || isQueued) colors.primary else null,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 52.dp,
                    cornerRadius = 15.dp,
                    showUpdateBadge = !app.isUpdateIgnored,
                    isDownloading = isDownloading || isQueued
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.name, color = colors.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(FormatUtils.formatVersion(app.installedVersion ?: "?"), color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.primary, modifier = Modifier.padding(horizontal = 4.dp).size(12.dp))
                        Text(FormatUtils.formatVersion(app.version), color = Color(0xFF10B981), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        if (app.size.isNotBlank()) Text(" · ${app.size}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                    }
                }
                IconButton(onClick = onToggleIgnore) {
                    Icon(
                        imageVector = if (app.isUpdateIgnored) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = if (app.isUpdateIgnored) "Restore update" else "Ignore update",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                LumoActionPill(
                    app = app,
                    isDownloadingThisApp = isDownloading,
                    downloadProgress = downloadProgress,
                    isQueued = isQueued,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    isCompleted = isCompleted,
                    onClick = onUpdateClick
                )
            }
            LumoInlineDownloadStrip(
                visible = showLiveStrip,
                progress = downloadProgress,
                isDownloading = isDownloading,
                isQueued = isQueued,
                isPaused = isPaused,
                isFailed = isFailed,
                isCompleted = isCompleted && !app.isInstalled,
                bytesDownloaded = bytesDownloaded,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    bytesDownloaded: Long = 0L,
    totalBytes: Long = 0L,
    speedBytesPerSec: Long = 0L,
    onClick: () -> Unit,
    onPrimaryClick: () -> Unit,
    onExportClick: () -> Unit,
    onUninstallClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val showLiveStrip = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)
    LumoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp),
        cornerRadius = 20.dp,
        accentGlow = if (isDownloading || isQueued) colors.primary else null,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 52.dp,
                    cornerRadius = 15.dp,
                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                    showInstalledBadge = !app.isUpdateAvailable,
                    isDownloading = isDownloading || isQueued
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Installed ${FormatUtils.formatVersion(app.installedVersion ?: app.version)} · ${app.category}",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = onExportClick,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "Extract & Share APK", modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(
                    onClick = onUninstallClick,
                    modifier = Modifier.size(34.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer
                    )
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Uninstall", modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                LumoActionPill(
                    app = app,
                    isDownloadingThisApp = isDownloading,
                    downloadProgress = downloadProgress,
                    isQueued = isQueued,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    isCompleted = isCompleted,
                    onClick = onPrimaryClick
                )
            }
            LumoInlineDownloadStrip(
                visible = showLiveStrip,
                progress = downloadProgress,
                isDownloading = isDownloading,
                isQueued = isQueued,
                isPaused = isPaused,
                isFailed = isFailed,
                isCompleted = isCompleted && !app.isInstalled,
                bytesDownloaded = bytesDownloaded,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}
