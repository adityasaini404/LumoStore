package com.lumo.store.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class LumoStateKind {
    NO_DOWNLOADS,
    NO_RESULTS,
    NO_FAVORITES,
    NO_INTERNET,
    EMPTY_COLLECTION,
    DOWNLOAD_FAILED
}

/**
 * Custom Lumo-branded state illustration card for empty, offline, and error states.
 */
@Composable
fun LumoStateView(
    kind: LumoStateKind,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val (icon, tint, accentBg) = when (kind) {
        LumoStateKind.NO_DOWNLOADS -> Triple(Icons.Outlined.DownloadForOffline, colors.primary, colors.primaryContainer)
        LumoStateKind.NO_RESULTS -> Triple(Icons.Outlined.SearchOff, colors.secondary, colors.secondaryContainer)
        LumoStateKind.NO_FAVORITES -> Triple(Icons.Outlined.FavoriteBorder, Color(0xFFFB7185), Color(0xFFFB7185).copy(alpha = 0.16f))
        LumoStateKind.NO_INTERNET -> Triple(Icons.Outlined.CloudOff, colors.tertiary, colors.tertiaryContainer)
        LumoStateKind.EMPTY_COLLECTION -> Triple(Icons.Outlined.CollectionsBookmark, colors.primary, colors.primaryContainer)
        LumoStateKind.DOWNLOAD_FAILED -> Triple(Icons.Outlined.ErrorOutline, colors.error, colors.errorContainer)
    }

    val pulse = rememberInfiniteTransition(label = "lumo_state_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "state_ring"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().scale(ringScale)) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(tint.copy(alpha = 0.22f), Color.Transparent)),
                    radius = size.minDimension / 2f
                )
                drawCircle(
                    color = tint.copy(alpha = 0.18f),
                    radius = size.minDimension * 0.42f,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = tint.copy(alpha = 0.55f),
                    radius = 3.dp.toPx(),
                    center = Offset(size.width * 0.82f, size.height * 0.22f)
                )
            }
            Surface(
                shape = CircleShape,
                color = accentBg,
                modifier = Modifier.size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            color = colors.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = colors.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            FilledTonalButton(onClick = onAction, shape = CircleShape) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
