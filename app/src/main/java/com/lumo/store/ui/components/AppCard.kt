package com.lumo.store.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.data.AppInfo
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.theme.LocalLumoVisualConfig

/**
 * Architectural Lumo App Row displaying icon, name, tagline, developer,
 * rating, download count, and morphing download/install control.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCard(
    app: AppInfo,
    isFavorite: Boolean,
    isDownloading: Boolean = false,
    downloadProgress: Float = 0f,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isQueued: Boolean = false,
    isCompleted: Boolean = false,
    speedBytesPerSec: Long = 0L,
    bytesDownloaded: Long = 0L,
    totalBytes: Long = 0L,
    onFavoriteToggle: () -> Unit,
    onActionClick: () -> Unit = {},
    onClick: () -> Unit = {},
    index: Int = 0,
    totalCount: Int = 1,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val isCompact = visual.cardStyle == "Compact"

    val rating = FormatUtils.computeDisplayRating(app.stars, app.downloadCount)
    val downloads = FormatUtils.formatDownloads(app.downloadCount)
    val showLiveStrip = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)
    val accentGlow = when {
        isFailed -> colors.error
        isCompleted && !app.isInstalled -> Color(0xFF10B981)
        isDownloading || isQueued -> colors.primary
        isPaused -> colors.secondary
        else -> null
    }

    LumoSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = if (isCompact) 16.dp else 20.dp,
        accentGlow = accentGlow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        LumoHaptics.appOpen(context)
                        onClick()
                    },
                    onLongClick = {
                        LumoHaptics.longPress(context)
                        onFavoriteToggle()
                    }
                )
                .padding(horizontal = 14.dp, vertical = if (isCompact) 10.dp else 13.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = if (isCompact) 48.dp else 56.dp,
                    cornerRadius = if (isCompact) 14.dp else 16.dp,
                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                    showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                    isDownloading = isDownloading || isQueued
                )

                Spacer(modifier = Modifier.width(13.dp))

                Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.name,
                        color = colors.onSurface,
                        fontSize = if (isCompact) 15.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFavorite) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorite",
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                val summary = app.tagline.ifBlank { app.description }
                if (!isCompact && summary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val devLabel = app.author.ifBlank { app.category }
                    Text(
                        text = devLabel,
                        color = colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (rating != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = rating,
                                color = colors.onSurfaceVariant,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (downloads.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                tint = colors.secondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = downloads,
                                color = colors.onSurfaceVariant,
                                fontSize = 10.5.sp
                            )
                        }
                    }

                    if (app.size.isNotBlank()) {
                        Text(
                            text = "• ${app.size}",
                            color = colors.onSurfaceVariant,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    } else if (app.isUpdateAvailable && downloads.isBlank()) {
                        Surface(
                            color = colors.tertiaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Update",
                                color = colors.onTertiaryContainer,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            LumoMorphActionButton(
                app = app,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                isPaused = isPaused,
                isFailed = isFailed,
                isQueued = isQueued,
                isCompleted = isCompleted,
                onClick = {
                    LumoHaptics.buttonTap(context)
                    onActionClick()
                }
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
