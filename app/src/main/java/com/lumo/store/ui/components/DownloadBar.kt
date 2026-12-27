package com.lumo.store.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus

/**
 * Slim, sleek animated progress track strictly driven by real download telemetry.
 */
@Composable
fun LumoAnimatedSeekProgress(
    progress: Float,
    isIndeterminate: Boolean,
    isPaused: Boolean = false,
    isError: Boolean = false,
    isCompleted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val animatedProgress by animateFloatAsState(
        targetValue = if (isCompleted) 1f else progress.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "seek_progress"
    )
    val shimmer = rememberInfiniteTransition(label = "seek_shimmer")
    val pulsePos by shimmer.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse_pos"
    )

    val trackBg = colors.surfaceContainerHighest.copy(alpha = 0.9f)
    val activeColors = when {
        isError -> listOf(colors.error, colors.error.copy(alpha = 0.78f))
        isCompleted -> listOf(colors.tertiary, colors.secondary)
        isPaused -> listOf(colors.secondary.copy(alpha = 0.75f), colors.outline)
        else -> listOf(colors.primary, colors.secondary)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val barH = 3.dp.toPx()
        val topY = (size.height - barH) / 2f
        val radius = CornerRadius(barH / 2f, barH / 2f)

        // Slim background track
        drawRoundRect(
            color = trackBg,
            topLeft = Offset(0f, topY),
            size = Size(size.width, barH),
            cornerRadius = radius
        )

        if (isIndeterminate && !isPaused && !isError && !isCompleted) {
            val segW = size.width * 0.28f
            val startX = (size.width + segW) * pulsePos - segW
            val clampedStart = startX.coerceIn(0f, size.width)
            val clampedEnd = (startX + segW).coerceIn(0f, size.width)
            val drawW = (clampedEnd - clampedStart).coerceAtLeast(0f)
            if (drawW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(activeColors),
                    topLeft = Offset(clampedStart, topY),
                    size = Size(drawW, barH),
                    cornerRadius = radius
                )
            }
        } else {
            val fillW = (size.width * animatedProgress).coerceIn(0f, size.width)
            if (fillW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(activeColors),
                    topLeft = Offset(0f, topY),
                    size = Size(fillW, barH),
                    cornerRadius = radius
                )
                if (!isCompleted && !isPaused && !isError && fillW > 4.dp.toPx()) {
                    // Delicate leading sheen on the slim track
                    drawCircle(
                        color = colors.secondary.copy(alpha = 0.35f),
                        radius = 3.5.dp.toPx(),
                        center = Offset(fillW.coerceAtMost(size.width - 2.dp.toPx()), size.height / 2f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 1.8.dp.toPx(),
                        center = Offset(fillW.coerceAtMost(size.width - 2.dp.toPx()), size.height / 2f)
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadBar(
    state: DownloadState,
    onInstall: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.app != null && state.status != DownloadStatus.Idle,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        val app = state.app ?: return@AnimatedVisibility
        val colors = MaterialTheme.colorScheme

        val isDownloading = state.status == DownloadStatus.Downloading || state.status == DownloadStatus.Queued
        val isPaused = state.status == DownloadStatus.Paused
        val isDone = state.status == DownloadStatus.Completed || state.status == DownloadStatus.Installing
        val isError = state.status == DownloadStatus.Failed
        val hasKnownTotal = state.totalBytes > 0L

        val queueSuffix = if (state.queuedCount > 0) " (+${state.queuedCount} queued)" else ""

        Surface(
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isError -> colors.error.copy(alpha = 0.45f)
                    isDone -> colors.tertiary.copy(alpha = 0.45f)
                    else -> colors.primary.copy(alpha = 0.3f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable { onOpenDownloads() }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconView(
                        iconUrl = app.icon,
                        appName = app.name,
                        size = 42.dp,
                        cornerRadius = 12.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${app.name}$queueSuffix",
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isError -> state.errorMessage ?: "Download failed"
                                isPaused -> "Paused · ${(state.progress * 100).toInt()}%"
                                state.status == DownloadStatus.Queued -> "Queued…"
                                isDownloading -> {
                                    val arch = state.variant?.arch?.let { " · $it" } ?: ""
                                    if (hasKnownTotal) "Downloading ${(state.progress * 100).toInt()}%$arch"
                                    else "Downloading$arch"
                                }
                                state.isInstalled -> "Installed"
                                state.status == DownloadStatus.Installing -> "Installing package…"
                                else -> "Ready to install"
                            },
                            color = if (isError) colors.error else colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    when {
                        isDownloading -> {
                            FilledTonalIconButton(onClick = onPause, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Pause, "Pause", modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalIconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Close, "Cancel", modifier = Modifier.size(17.dp))
                            }
                        }
                        isPaused -> {
                            FilledTonalIconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.PlayArrow, "Resume", modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalIconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Close, "Cancel", modifier = Modifier.size(17.dp))
                            }
                        }
                        isDone -> {
                            Button(
                                onClick = onInstall,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isInstalled) Icons.Default.CheckCircle else Icons.Default.InstallMobile,
                                    contentDescription = "Install",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (state.isInstalled) "Installed" else "Install",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        isError -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton(
                                    onClick = onRetry,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Close, "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (isDownloading || isPaused || isDone) {
                    Spacer(modifier = Modifier.height(10.dp))

                    LumoAnimatedSeekProgress(
                        progress = state.progress,
                        isIndeterminate = isDownloading && !hasKnownTotal,
                        isPaused = isPaused,
                        isCompleted = isDone
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sizeText = when {
                            hasKnownTotal -> "${FormatUtils.formatBytes(state.bytesDownloaded)} / ${FormatUtils.formatBytes(state.totalBytes)}"
                            state.bytesDownloaded > 0L -> "${FormatUtils.formatBytes(state.bytesDownloaded)} downloaded"
                            else -> "Connecting…"
                        }
                        Text(text = sizeText, color = colors.onSurfaceVariant, fontSize = 11.sp)
                        if (isDownloading && state.speedBytesPerSec > 0) {
                            val etaPart = if (hasKnownTotal && state.etaSeconds > 0) " · ${formatEta(state.etaSeconds)} left" else ""
                            Text(
                                text = "${FormatUtils.formatBytes(state.speedBytesPerSec)}/s$etaPart",
                                color = colors.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else if (isDone) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DownloadDone, null, tint = colors.tertiary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Verified", color = colors.tertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (isError) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ErrorOutline, null, tint = colors.error, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Tap Retry or open Downloads to inspect",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatEta(seconds: Int): String {
    if (seconds <= 0) return "—"
    return if (seconds < 60) "${seconds}s" else "${seconds / 60}m ${seconds % 60}s"
}
