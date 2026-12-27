package com.lumo.store.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem

/**
 * Custom-designed Lumo download interface featuring real transfer progress,
 * slim animated seekbar, compact telemetry, and smooth completion/failure animations.
 */
@Composable
fun LumoDownloadDialog(
    task: DownloadTaskItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onHideToBackground: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDownloading = task.status == DownloadStatus.Downloading
    val isQueued = task.status == DownloadStatus.Queued
    val isPaused = task.status == DownloadStatus.Paused
    val isCompleted = task.status == DownloadStatus.Completed
    val isFailed = task.status == DownloadStatus.Failed
    val isCancelled = task.status == DownloadStatus.Cancelled
    val isInstalling = task.status == DownloadStatus.Installing

    val hasKnownTotal = task.totalBytes > 0L
    val percentInt = (task.progress * 100f).toInt().coerceIn(0, 100)

    // Smooth entry/exit scale animation
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val cardScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.93f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "dl_dialog_scale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(200),
        label = "dl_dialog_alpha"
    )

    val statusTint = when {
        isFailed -> colors.error
        isCompleted -> Color(0xFF10B981)
        isPaused -> colors.secondary
        else -> colors.primary
    }

    Dialog(
        onDismissRequest = onHideToBackground,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 10.dp,
            shadowElevation = 24.dp,
            border = BorderStroke(1.dp, statusTint.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = cardAlpha
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                statusTint.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Header: Icon + Name + Version + Hide button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconView(
                            iconUrl = task.app.icon,
                            appName = task.app.name,
                            size = 56.dp,
                            cornerRadius = 16.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.app.name,
                                color = colors.onSurface,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            val ver = FormatUtils.formatVersion(task.app.version)
                            val sizePart = when {
                                task.totalBytes > 0L -> FormatUtils.formatBytes(task.totalBytes)
                                task.app.size.isNotBlank() -> task.app.size
                                else -> "APK Package"
                            }
                            val archPart = task.variant?.arch?.let { " · $it" } ?: ""
                            Text(
                                text = "$ver · $sizePart$archPart",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onHideToBackground,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "Minimize",
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }

                    // Status + Big Percentage Pill Row
                    AnimatedContent(
                        targetState = task.status,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180))) togetherWith
                                (fadeOut(tween(140)) + scaleOut(targetScale = 0.96f, animationSpec = tween(140)))
                        },
                        label = "dl_status_header"
                    ) { st ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = statusTint.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (st) {
                                                DownloadStatus.Queued -> Icons.Default.Schedule
                                                DownloadStatus.Downloading -> Icons.Default.Downloading
                                                DownloadStatus.Paused -> Icons.Default.PauseCircle
                                                DownloadStatus.Completed -> Icons.Default.CheckCircle
                                                DownloadStatus.Failed -> Icons.Default.ErrorOutline
                                                DownloadStatus.Cancelled -> Icons.Default.Cancel
                                                DownloadStatus.Installing -> Icons.Default.InstallMobile
                                                DownloadStatus.Idle -> Icons.Default.HourglassEmpty
                                            },
                                            contentDescription = null,
                                            tint = statusTint,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = when (st) {
                                                DownloadStatus.Queued -> "Queued"
                                                DownloadStatus.Downloading -> "Downloading"
                                                DownloadStatus.Paused -> "Paused"
                                                DownloadStatus.Completed -> "Verified & Ready"
                                                DownloadStatus.Failed -> "Download Failed"
                                                DownloadStatus.Cancelled -> "Cancelled"
                                                DownloadStatus.Installing -> "Preparing Installer"
                                                DownloadStatus.Idle -> "Ready"
                                            },
                                            color = statusTint,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Text(
                                text = when {
                                    isCompleted || isInstalling -> "100%"
                                    isFailed || isCancelled -> "—"
                                    hasKnownTotal -> "$percentInt%"
                                    isQueued -> "…"
                                    else -> "Active"
                                },
                                color = colors.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Slim Progress Seekbar + Balanced Compact Telemetry
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LumoAnimatedSeekProgress(
                            progress = task.progress,
                            isIndeterminate = (isDownloading || isQueued) && !hasKnownTotal,
                            isPaused = isPaused,
                            isError = isFailed,
                            isCompleted = isCompleted || isInstalling
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bytesLabel = when {
                                isFailed -> task.errorMessage ?: "Connection interrupted"
                                hasKnownTotal -> "${FormatUtils.formatBytes(task.bytesDownloaded)} / ${FormatUtils.formatBytes(task.totalBytes)}"
                                task.bytesDownloaded > 0L -> "${FormatUtils.formatBytes(task.bytesDownloaded)} received"
                                isQueued -> "Waiting for connection…"
                                else -> "Connecting to server…"
                            }
                            Text(
                                text = bytesLabel,
                                color = if (isFailed) colors.error else colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(Modifier.width(8.dp))

                            val speedEta = when {
                                isDownloading && task.speedBytesPerSec > 0L -> {
                                    val eta = if (hasKnownTotal && task.etaSeconds > 0) " · ${formatDialogEta(task.etaSeconds)} left" else ""
                                    "${FormatUtils.formatBytes(task.speedBytesPerSec)}/s$eta"
                                }
                                isCompleted -> "Opening installer…"
                                isPaused -> "Resumable"
                                else -> ""
                            }
                            if (speedEta.isNotBlank()) {
                                Text(
                                    text = speedEta,
                                    color = if (isCompleted) Color(0xFF10B981) else colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Aligned Controls
                    if (!isCompleted && !isInstalling) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onCancel,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }

                            when {
                                isDownloading || isQueued -> {
                                    FilledTonalButton(
                                        onClick = onPause,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.Pause, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pause", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                isPaused -> {
                                    Button(
                                        onClick = onResume,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Resume", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                isFailed -> {
                                    Button(
                                        onClick = onRetry,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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

private fun formatDialogEta(seconds: Int): String {
    if (seconds <= 0) return ""
    val mins = seconds / 60
    val secs = seconds % 60
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}
