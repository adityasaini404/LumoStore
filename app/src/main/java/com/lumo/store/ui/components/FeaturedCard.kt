package com.lumo.store.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumo.store.data.AppInfo
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.theme.LocalLumoVisualConfig

/**
 * Lumo Showcase Spotlight Card: angled prism card with screenshot/banner backdrop,
 * icon dominant aura, developer pill, rating & downloads badges.
 */
@Composable
fun FeaturedCard(
    app: AppInfo,
    onClick: () -> Unit,
    onActionClick: (() -> Unit)? = null,
    isDownloading: Boolean = false,
    downloadProgress: Float = 0f,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val sampled = rememberIconDominantColor(app.icon)
    val accent = sampled ?: categoryAccentColor(app.category)
    val showLiveBar = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)

    val bgStart = if (visual.isDark) lerp(colors.surfaceContainerHigh, accent, 0.34f)
    else lerp(Color.White, accent, 0.22f)
    val bgEnd = if (visual.isDark) lerp(colors.surfaceContainerLowest, accent, 0.14f)
    else lerp(colors.primaryContainer, accent, 0.16f)

    val rating = FormatUtils.computeDisplayRating(app.stars, app.downloadCount)
    val downloads = FormatUtils.formatDownloads(app.downloadCount)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable {
                LumoHaptics.appOpen(context)
                onClick()
            },
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.12f)))
        ),
        shadowElevation = if (visual.isDark) 8.dp else 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
        ) {
            // Right angled screenshot / promo peek
            val backdrop = app.screenshots.firstOrNull().orEmpty()
            if (backdrop.isNotBlank()) {
                val model = ImageRequest.Builder(context).data(backdrop).crossfade(240).build()
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 12.dp, y = 14.dp)
                        .size(width = 112.dp, height = 186.dp)
                        .graphicsLayer { rotationZ = 6f }
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, colors.onSurface.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                )
            } else {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 146.dp,
                    cornerRadius = 32.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 16.dp, y = 20.dp)
                        .graphicsLayer { rotationZ = -10f; alpha = 0.32f }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.68f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.22f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (app.featured) "SPOTLIGHT" else app.category.uppercase(),
                            color = if (visual.isDark) lerp(accent, Color.White, 0.72f) else lerp(accent, Color.Black, 0.45f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    if (rating != null) {
                        Surface(
                            color = colors.surfaceContainerHighest.copy(alpha = 0.75f),
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Star, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(11.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(rating, color = colors.onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconView(
                        iconUrl = app.icon,
                        appName = app.name,
                        size = 54.dp,
                        cornerRadius = 16.dp,
                        isDownloading = isDownloading || isQueued
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = app.name,
                                color = colors.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.Verified, null, tint = accent, modifier = Modifier.size(15.dp))
                        }
                        Text(
                            text = app.author.ifBlank { app.forgeLabel },
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = app.tagline.ifBlank { app.description },
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onActionClick != null) {
                        LumoActionPill(
                            app = app,
                            isDownloadingThisApp = isDownloading,
                            downloadProgress = downloadProgress,
                            isQueued = isQueued,
                            isPaused = isPaused,
                            isFailed = isFailed,
                            isCompleted = isCompleted,
                            onClick = {
                                LumoHaptics.buttonTap(context)
                                onActionClick()
                            }
                        )
                    }
                    val metaStats = listOfNotNull(
                        downloads.takeIf { it.isNotBlank() },
                        app.size.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (metaStats.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (downloads.isNotBlank()) {
                                Icon(Icons.Default.Download, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = metaStats,
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (showLiveBar) {
                LumoAnimatedSeekProgress(
                    progress = downloadProgress,
                    isIndeterminate = isQueued || (isDownloading && downloadProgress <= 0.01f),
                    isPaused = isPaused,
                    isError = isFailed,
                    isCompleted = isCompleted && !app.isInstalled,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
        }
    }
}
