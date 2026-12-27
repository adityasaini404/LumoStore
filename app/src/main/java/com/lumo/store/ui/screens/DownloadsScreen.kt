package com.lumo.store.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.data.AppInfo
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.*
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import com.lumo.store.viewmodel.DownloadViewModel

@Composable
fun DownloadsScreen(
    downloadViewModel: DownloadViewModel,
    onAppClick: (AppInfo) -> Unit,
    onBrowseStoreClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tasks by downloadViewModel.downloadTasks.collectAsState()

    val downloadingList = remember(tasks) {
        tasks.filter {
            it.status == DownloadStatus.Downloading ||
                it.status == DownloadStatus.Queued ||
                it.status == DownloadStatus.Installing
        }
    }
    val pausedList = remember(tasks) { tasks.filter { it.status == DownloadStatus.Paused } }
    val completedList = remember(tasks) {
        tasks.filter { it.status == DownloadStatus.Completed }
    }
    val failedList = remember(tasks) { tasks.filter { it.status == DownloadStatus.Failed } }

    var activeFilter by remember { mutableStateOf("All") }

    val filterTabs = listOf(
        "All" to tasks.size,
        "Downloading" to downloadingList.size,
        "Paused" to pausedList.size,
        "Completed" to completedList.size,
        "Failed" to failedList.size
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
                        text = "Downloads",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (tasks.isEmpty()) "No active or recent transfers"
                        else "${downloadingList.size} active · ${pausedList.size} paused · ${completedList.size} ready",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (completedList.isNotEmpty()) {
                    FilledTonalIconButton(
                        onClick = {
                            LumoHaptics.buttonTap(context)
                            downloadViewModel.clearCompleted()
                        }
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear Completed", modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Bulk Action Controls
            AnimatedVisibility(
                visible = downloadingList.isNotEmpty() || pausedList.isNotEmpty() || failedList.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (downloadingList.isNotEmpty()) {
                        item {
                            FilledTonalButton(
                                onClick = { downloadViewModel.pauseAll(context) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Pause, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pause All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (pausedList.isNotEmpty()) {
                        item {
                            Button(
                                onClick = { downloadViewModel.resumeAll(context) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Resume All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (failedList.isNotEmpty()) {
                        item {
                            FilledTonalButton(
                                onClick = { downloadViewModel.retryAllFailed(context) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry Failed (${failedList.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Bucket Filter Rail
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filterTabs, key = { it.first }) { (label, count) ->
                    val selected = activeFilter == label
                    FilterChip(
                        selected = selected,
                        onClick = {
                            LumoHaptics.tabSwitch(context)
                            activeFilter = label
                        },
                        label = {
                            Text(
                                text = if (count > 0) "$label · $count" else label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = CircleShape
                    )
                }
            }

            if (tasks.isEmpty()) {
                LumoStateView(
                    kind = LumoStateKind.NO_DOWNLOADS,
                    title = "No downloads yet",
                    subtitle = "Apps you download or update appear here with live speeds, pause/resume controls, and verification status.",
                    actionLabel = "Explore Store",
                    onAction = onBrowseStoreClick
                )
            } else {
                val sections = listOf(
                    Triple("Downloading", downloadingList, colors.primary),
                    Triple("Paused", pausedList, colors.secondary),
                    Triple("Completed", completedList, colors.tertiary),
                    Triple("Failed", failedList, colors.error)
                ).filter { (title, list, _) ->
                    list.isNotEmpty() && (activeFilter == "All" || activeFilter == title)
                }

                if (sections.isEmpty()) {
                    LumoStateView(
                        kind = LumoStateKind.EMPTY_COLLECTION,
                        title = "Nothing in $activeFilter",
                        subtitle = "Switch tabs above to view other download states.",
                        actionLabel = "Show All",
                        onAction = { activeFilter = "All" }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 124.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        sections.forEach { (sectionTitle, list, sectionColor) ->
                            item(key = "hdr_$sectionTitle") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 2.dp)
                                ) {
                                    Surface(color = sectionColor.copy(alpha = 0.18f), shape = CircleShape) {
                                        Text(
                                            text = sectionTitle.uppercase(),
                                            color = sectionColor,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${list.size} item${if (list.size == 1) "" else "s"}",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            items(items = list, key = { it.taskId }) { task ->
                                DownloadTaskCard(
                                    task = task,
                                    onAppClick = { onAppClick(task.app) },
                                    onPause = { downloadViewModel.pauseDownload(context, task.taskId) },
                                    onResume = { downloadViewModel.resumeDownload(context, task.taskId) },
                                    onRetry = { downloadViewModel.retryTask(context, task.taskId) },
                                    onCancel = { downloadViewModel.cancelTask(context, task.taskId) },
                                    onInstall = { downloadViewModel.installTaskApk(context, task.taskId) },
                                    onOpenApp = { downloadViewModel.openApp(context, task.app) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTaskItem,
    onAppClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onOpenApp: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDownloading = task.status == DownloadStatus.Downloading
    val isQueued = task.status == DownloadStatus.Queued
    val isPaused = task.status == DownloadStatus.Paused
    val isDone = task.status == DownloadStatus.Installing || task.status == DownloadStatus.Completed
    val isFailed = task.status == DownloadStatus.Failed
    val isCancelled = task.status == DownloadStatus.Cancelled
    val hasKnownTotal = task.totalBytes > 0L

    val accent = when {
        isFailed -> colors.error
        isDone -> colors.tertiary
        isPaused -> colors.secondary
        else -> colors.primary
    }

    LumoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        cornerRadius = 22.dp,
        accentGlow = accent,
        onClick = onAppClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    iconUrl = task.app.icon,
                    appName = task.app.name,
                    size = 50.dp,
                    cornerRadius = 15.dp,
                    isDownloading = isDownloading || isQueued
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = task.app.name,
                        color = colors.onSurface,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = FormatUtils.formatVersion(task.app.version),
                            color = colors.primary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("· ${task.app.forgeLabel}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                        task.variant?.archShort?.let { arch ->
                            Text("· $arch", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                        }
                    }
                }

                Surface(color = accent.copy(alpha = 0.16f), shape = CircleShape) {
                    Text(
                        text = when (task.status) {
                            DownloadStatus.Downloading -> if (hasKnownTotal) "${(task.progress * 100).toInt()}%" else "Active"
                            DownloadStatus.Queued -> "Queued"
                            DownloadStatus.Paused -> "Paused"
                            DownloadStatus.Completed -> if (task.isInstalled) "Installed" else "Ready"
                            DownloadStatus.Installing -> "Installing"
                            DownloadStatus.Failed -> "Failed"
                            DownloadStatus.Cancelled -> "Cancelled"
                            DownloadStatus.Idle -> "Idle"
                        },
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LumoAnimatedSeekProgress(
                progress = task.progress,
                isIndeterminate = (isDownloading || isQueued) && !hasKnownTotal,
                isPaused = isPaused,
                isError = isFailed,
                isCompleted = isDone
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sizeLabel = when {
                    hasKnownTotal -> "${FormatUtils.formatBytes(task.bytesDownloaded)} / ${FormatUtils.formatBytes(task.totalBytes)}"
                    task.bytesDownloaded > 0L -> "${FormatUtils.formatBytes(task.bytesDownloaded)} downloaded"
                    isFailed -> task.errorMessage ?: "Transfer failed"
                    else -> "Preparing download…"
                }
                Text(
                    text = sizeLabel,
                    color = if (isFailed) colors.error else colors.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isDownloading && task.speedBytesPerSec > 0) {
                    val eta = if (hasKnownTotal && task.etaSeconds > 0) " · ${task.etaSeconds}s" else ""
                    Text(
                        text = "${FormatUtils.formatBytes(task.speedBytesPerSec)}/s$eta",
                        color = colors.primary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isDownloading || isQueued -> {
                        FilledTonalButton(
                            onClick = onPause,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.Pause, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pause", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", fontSize = 12.5.sp)
                        }
                    }
                    isPaused -> {
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (task.supportsRange) "Resume" else "Restart",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Cancel", fontSize = 12.5.sp)
                        }
                    }
                    isFailed -> {
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Download", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Remove", fontSize = 12.5.sp)
                        }
                    }
                    isCancelled -> {
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download Again", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Remove", fontSize = 12.5.sp)
                        }
                    }
                    isDone -> {
                        if (task.isInstalled && task.app.isLaunchable) {
                            Button(
                                onClick = onOpenApp,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open App", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onInstall,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.InstallMobile, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (task.status == DownloadStatus.Installing) "Installing…" else "Install APK",
                                    fontSize = 12.5.sp,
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
