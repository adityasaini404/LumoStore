package com.lumo.store.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.toBitmap
import com.lumo.store.data.AppInfo
import com.lumo.store.ui.theme.LocalLumoVisualConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object FormatUtils {
    fun formatDownloads(count: Long): String = when {
        count <= 0L -> ""
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB/s", mb) else "${bytesPerSec / 1024} KB/s"
    }

    fun formatEta(seconds: Int): String = when {
        seconds <= 0 -> ""
        seconds < 60 -> "${seconds}s"
        else -> "${seconds / 60}m ${seconds % 60}s"
    }

    fun formatVersion(version: String): String {
        if (version.isBlank() || version == "N/A") return "—"
        return if (version.startsWith("v", ignoreCase = true)) version else "v$version"
    }

    fun computeDisplayRating(stars: Int, downloads: Long): String? {
        if (stars <= 0 && downloads <= 0L) return null
        val score = when {
            stars >= 10_000 -> 4.9
            stars >= 2_500 -> 4.8
            stars >= 800 -> 4.7
            stars >= 250 -> 4.6
            stars >= 60 -> 4.5
            stars >= 15 -> 4.3
            downloads >= 10_000 -> 4.6
            downloads >= 1_000 -> 4.4
            else -> 4.2
        }
        return String.format(Locale.US, "%.1f", score)
    }
}

fun segmentedCardShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(22.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        count - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
        else -> RoundedCornerShape(8.dp)
    }
}

fun categoryIconFor(name: String): ImageVector = when (name.lowercase()) {
    "all", "home" -> Icons.Default.Explore
    "installed" -> Icons.Default.DownloadDone
    "updates" -> Icons.Default.SystemUpdate
    "favorites" -> Icons.Default.Favorite
    "educational", "education", "learning" -> Icons.Default.School
    "games", "game" -> Icons.Default.SportsEsports
    "tools", "utility", "utilities" -> Icons.Default.Build
    "social" -> Icons.Default.Forum
    "media", "music", "video" -> Icons.Default.PlayCircle
    "developer" -> Icons.Default.Terminal
    "productivity" -> Icons.Default.CheckCircle
    "art" -> Icons.Default.Palette
    else -> Icons.Default.Apps
}

private val iconColorCache = LruCache<String, Color>(180)

/**
 * Extracts a clean dominant hue from an app icon for subtle Lumo card lighting.
 */
@Composable
fun rememberIconDominantColor(iconUrl: String): Color? {
    val ctx = LocalContext.current
    val color by produceState(initialValue = if (iconUrl.isNotBlank()) iconColorCache.get(iconUrl) else null, iconUrl) {
        if (value != null || iconUrl.isBlank()) return@produceState
        val res = runCatching {
            ctx.imageLoader.execute(
                ImageRequest.Builder(ctx)
                    .data(iconUrl)
                    .size(48, 48)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .build()
            )
        }.getOrNull()
        val bmp = (res as? SuccessResult)?.image?.toBitmap() ?: return@produceState
        value = withContext(Dispatchers.Default) { sampleDominantHue(bmp) }?.also {
            iconColorCache.put(iconUrl, it)
        }
    }
    return color
}

private fun sampleDominantHue(src: Bitmap): Color? {
    val soft = if (Build.VERSION.SDK_INT >= 26 && src.config == Bitmap.Config.HARDWARE) {
        src.copy(Bitmap.Config.ARGB_8888, false)
    } else src
    val scaled = if (soft.width <= 28 && soft.height <= 28) soft else Bitmap.createScaledBitmap(soft, 24, 24, true)
    val pixels = IntArray(scaled.width * scaled.height)
    scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
    if (scaled !== soft && scaled !== src) scaled.recycle()
    if (soft !== src) soft.recycle()

    val weights = FloatArray(12)
    val rgb = Array(12) { FloatArray(3) }
    val hsv = FloatArray(3)
    for (px in pixels) {
        if (android.graphics.Color.alpha(px) < 160) continue
        android.graphics.Color.colorToHSV(px, hsv)
        val weight = hsv[1] * hsv[2]
        if (weight < 0.16f) continue
        val bucket = (hsv[0] / 30f).toInt().coerceIn(0, 11)
        weights[bucket] += weight
        rgb[bucket][0] += android.graphics.Color.red(px) * weight
        rgb[bucket][1] += android.graphics.Color.green(px) * weight
        rgb[bucket][2] += android.graphics.Color.blue(px) * weight
    }
    val best = weights.indices.maxByOrNull { weights[it] } ?: return null
    if (weights[best] < 3f) return null
    return Color(
        red = (rgb[best][0] / weights[best] / 255f).coerceIn(0f, 1f),
        green = (rgb[best][1] / weights[best] / 255f).coerceIn(0f, 1f),
        blue = (rgb[best][2] / weights[best] / 255f).coerceIn(0f, 1f)
    )
}

fun categoryAccentColor(name: String): Color = when (name.lowercase()) {
    "tools", "utility", "utilities" -> Color(0xFF8B7BFF)
    "media", "music", "video" -> Color(0xFFE879F9)
    "developer" -> Color(0xFF2DD4BF)
    "productivity" -> Color(0xFF38BDF8)
    "games", "game" -> Color(0xFFFBBF24)
    "educational", "education", "learning" -> Color(0xFFA78BFA)
    "social" -> Color(0xFF60A5FA)
    "art" -> Color(0xFFFB7185)
    else -> Color(0xFF7C5CFF)
}

/**
 * Lumo signature Nocturne Prism ambient canvas with subtle directional aura.
 */
@Composable
fun LumoAmbientBackground(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val primaryGlow = colors.primary.copy(alpha = if (visual.isDark) 0.14f else 0.08f)
    val secondaryGlow = colors.secondary.copy(alpha = if (visual.isDark) 0.09f else 0.05f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.05f),
                        radius = size.width * 0.95f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.24f),
                        radius = size.width * 0.72f
                    )
                )
            }
    )
}

/**
 * Signature Lumo Luminous Glass / Editorial Surface Card respecting user's Card Style setting.
 */
@Composable
fun LumoSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val effectiveRadius = if (visual.cardStyle == "Compact") (cornerRadius - 4.dp).coerceAtLeast(14.dp) else cornerRadius
    val shape = RoundedCornerShape(effectiveRadius)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !visual.reduceMotion) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lumo_card_scale"
    )

    val tintMix = when (visual.cardStyle) {
        "Editorial" -> if (visual.isDark) 0.06f else 0.04f
        "Compact" -> if (visual.isDark) 0.08f else 0.05f
        else -> if (visual.isDark) 0.14f else 0.08f
    }

    val containerColor = if (accentGlow != null) {
        lerp(colors.surfaceContainer, accentGlow, tintMix)
    } else {
        when (visual.cardStyle) {
            "Editorial" -> colors.surfaceContainerLow
            else -> colors.surfaceContainer
        }
    }

    val rimColor = accentGlow ?: visual.rimGlowColor
    val borderStroke = when {
        accentGlow != null -> BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(rimColor.copy(alpha = 0.42f), rimColor.copy(alpha = 0.12f))
            )
        )
        visual.cardStyle == "Luminous" -> BorderStroke(
            width = 0.8.dp,
            brush = Brush.linearGradient(
                listOf(
                    colors.onSurface.copy(alpha = if (visual.isDark) 0.12f else 0.08f),
                    Color.Transparent
                )
            )
        )
        else -> BorderStroke(0.6.dp, colors.outlineVariant)
    }

    Surface(
        modifier = modifier.scale(scale),
        shape = shape,
        color = containerColor,
        border = borderStroke,
        tonalElevation = if (visual.cardStyle == "Luminous") 2.dp else 0.dp
    ) {
        val clickMod = if (onClick != null) {
            Modifier.clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
        } else Modifier
        Box(modifier = clickMod, content = content)
    }
}

/**
 * Lumo Morphing Action Control:
 * Smoothly transitions between Download, Circular Progress Ring, Paused, Update, Open, and Retry.
 */
@Composable
fun LumoMorphActionButton(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isQueued: Boolean = false,
    isCompleted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !visual.reduceMotion) 0.92f else 1f,
        label = "lumo_action_scale"
    )

    val isActiveTransfer = isDownloading || isQueued
    val pulseTransition = rememberInfiniteTransition(label = "btn_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.58f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "btn_pulse_alpha"
    )

    val stateKey = when {
        isActiveTransfer -> "dl"
        isCompleted && !app.isInstalled -> "install"
        isPaused -> "paused"
        isFailed -> "failed"
        app.isUpdateAvailable -> "update"
        app.isInstalled -> "open"
        else -> "get"
    }

    val (bg, fg, icon) = when (stateKey) {
        "install" -> Triple(Color(0xFF10B981).copy(alpha = 0.18f), Color(0xFF10B981), Icons.Default.InstallMobile)
        "paused" -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, Icons.Default.PlayArrow)
        "failed" -> Triple(colors.errorContainer, colors.onErrorContainer, Icons.Default.Refresh)
        "update" -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, Icons.Default.ArrowUpward)
        "open" -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, Icons.Default.Check)
        else -> Triple(colors.primaryContainer, colors.onPrimaryContainer, Icons.Default.Download)
    }

    val animBg by animateColorAsState(bg, tween(200), label = "act_bg")

    Box(
        modifier = modifier
            .size(44.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isActiveTransfer,
            transitionSpec = { (fadeIn(tween(180)) + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.85f)) },
            label = "action_morph"
        ) { activeDl ->
            if (activeDl) {
                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    if (!visual.reduceMotion) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = pulseAlpha * 0.3f))
                        )
                    }
                    if (!isQueued && downloadProgress > 0f) {
                        CircularProgressIndicator(
                            progress = { downloadProgress.coerceIn(0.04f, 1f) },
                            modifier = Modifier.size(38.dp),
                            strokeWidth = 3.dp,
                            color = colors.primary,
                            trackColor = colors.surfaceContainerHighest
                        )
                        Text(
                            text = "${(downloadProgress * 100).toInt()}%",
                            color = colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp,
                            color = colors.primary,
                            trackColor = colors.surfaceContainerHighest
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = animBg,
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = stateKey,
                            tint = fg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated inline download telemetry + wave bar embedded directly inside app cards & rows.
 */
@Composable
fun LumoInlineDownloadStrip(
    visible: Boolean,
    progress: Float,
    isDownloading: Boolean,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    bytesDownloaded: Long = 0L,
    totalBytes: Long = 0L,
    speedBytesPerSec: Long = 0L,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val infiniteTransition = rememberInfiniteTransition(label = "inline_dot_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "inline_dot_alpha"
    )

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        val statusColor = when {
            isFailed -> colors.error
            isCompleted -> Color(0xFF10B981)
            isPaused -> colors.secondary
            else -> colors.primary
        }
        val pct = (progress * 100).toInt().coerceIn(0, 100)
        val statusText = when {
            isFailed -> "Failed — tap retry"
            isCompleted -> "Ready to install"
            isPaused -> "Paused · $pct%"
            isQueued -> "Queued…"
            progress > 0.01f -> "Downloading · $pct%"
            else -> "Starting…"
        }
        val rightText = buildString {
            if (isCompleted) {
                if (totalBytes > 0L) append(FormatUtils.formatBytes(totalBytes))
            } else {
                if (totalBytes > 0L) {
                    append("${FormatUtils.formatBytes(bytesDownloaded)} / ${FormatUtils.formatBytes(totalBytes)}")
                } else if (bytesDownloaded > 0L) {
                    append(FormatUtils.formatBytes(bytesDownloaded))
                }
                val sp = FormatUtils.formatSpeed(speedBytesPerSec)
                if (isDownloading && sp.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(sp)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                statusColor.copy(
                                    alpha = if ((isDownloading || isQueued) && !visual.reduceMotion) dotAlpha else 1f
                                )
                            )
                    )
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                if (rightText.isNotBlank()) {
                    Text(
                        text = rightText,
                        color = colors.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
            LumoAnimatedSeekProgress(
                progress = progress,
                isIndeterminate = isQueued || (isDownloading && progress <= 0.01f),
                isPaused = isPaused,
                isError = isFailed,
                isCompleted = isCompleted
            )
        }
    }
}

@Composable
fun ExpressiveStateBlob(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LumoMorphActionButton(
        app = app,
        isDownloading = isDownloading,
        downloadProgress = downloadProgress,
        onClick = onClick,
        modifier = modifier
    )
}

/**
 * Consistent squircle app icon with Coil crossfade, monogram fallback, and live status badge.
 */
@Composable
fun AppIconView(
    iconUrl: String,
    appName: String,
    size: Dp = 56.dp,
    cornerRadius: Dp = 16.dp,
    showUpdateBadge: Boolean = false,
    showInstalledBadge: Boolean = false,
    isDownloading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val pulse = rememberInfiniteTransition(label = "icon_dl_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "icon_ring_scale"
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "icon_ring_alpha"
    )
    Box(modifier = modifier.size(size)) {
        if (isDownloading && !visual.reduceMotion) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(ringScale)
                    .border(2.dp, colors.primary.copy(alpha = ringAlpha), RoundedCornerShape(cornerRadius + 3.dp))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(colors.surfaceContainerHigh)
                .border(
                    width = if (isDownloading) 1.5.dp else 0.75.dp,
                    color = if (isDownloading) colors.primary.copy(alpha = 0.85f) else colors.outlineVariant,
                    shape = RoundedCornerShape(cornerRadius)
                )
        ) {
            if (iconUrl.isNotBlank()) {
                val model = remember(iconUrl) {
                    ImageRequest.Builder(ctx)
                        .data(iconUrl)
                        .crossfade(220)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = model,
                    contentDescription = appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        MonogramFallback(appName, colors.primary, colors.secondary)
                    },
                    error = {
                        MonogramFallback(appName, colors.primary, colors.secondary)
                    }
                )
            } else {
                MonogramFallback(appName, colors.primary, colors.secondary)
            }
        }

        if (showUpdateBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(colors.tertiary)
                    .border(2.dp, colors.surface, CircleShape)
            )
        } else if (showInstalledBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 3.dp, y = 3.dp)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(colors.secondaryContainer)
                    .border(2.dp, colors.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun MonogramFallback(appName: String, primary: Color, secondary: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(primary.copy(alpha = 0.25f), secondary.copy(alpha = 0.18f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = appName.firstOrNull()?.uppercase() ?: "L",
            color = primary,
            fontWeight = FontWeight.Black,
            fontSize = 20.sp
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurface,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (actionText != null && onActionClick != null) {
            Surface(
                shape = CircleShape,
                color = colors.secondaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onActionClick() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = actionText,
                        color = colors.onSecondaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LumoActionPill(
    app: AppInfo,
    isDownloadingThisApp: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "pill_scale")

    val isOpen = app.isInstalled && !app.isUpdateAvailable
    val label = when {
        isQueued -> "Queued"
        isDownloadingThisApp -> if (downloadProgress > 0f) "${(downloadProgress * 100).toInt()}%" else "…"
        isPaused -> "Resume"
        isFailed -> "Retry"
        isCompleted && !app.isInstalled -> "Install"
        app.isUpdateAvailable -> "Update"
        app.isInstalled -> "Open"
        else -> "Get"
    }

    val bgColor = when {
        isFailed -> colors.errorContainer
        isCompleted && !app.isInstalled -> Color(0xFF10B981).copy(alpha = 0.22f)
        isDownloadingThisApp || isQueued -> colors.primaryContainer
        isPaused -> colors.secondaryContainer
        app.isUpdateAvailable -> colors.tertiaryContainer
        isOpen -> colors.secondaryContainer
        else -> colors.primary
    }

    val textColor = when {
        isFailed -> colors.onErrorContainer
        isCompleted && !app.isInstalled -> Color(0xFF10B981)
        isDownloadingThisApp || isQueued -> colors.onPrimaryContainer
        isPaused -> colors.onSecondaryContainer
        app.isUpdateAvailable -> colors.onTertiaryContainer
        isOpen -> colors.onSecondaryContainer
        else -> colors.onPrimary
    }

    Surface(
        modifier = modifier.scale(scale),
        shape = CircleShape,
        color = bgColor
    ) {
        Box(
            modifier = Modifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}
