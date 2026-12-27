package com.lumo.store.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class LumoBadgeStyle(
    val label: String,
    val svgName: String,
    val pngName: String
) {
    DARK("Dark Pill", "get-it-on-lumo-store.svg", "get-it-on-lumo-store.png"),
    LIGHT("Light Pill", "get-it-on-lumo-store-light.svg", "get-it-on-lumo-store-light.png"),
    COMPACT("Compact", "available-on-lumo-store.svg", "available-on-lumo-store.png")
}

object LumoBadgeHelper {
    private const val BADGE_BASE_URL = "https://adityasaini404.github.io/LumoStore/badges"
    private const val DEFAULT_STORE_URL = "https://adityasaini404.github.io/LumoStore/"

    fun badgeImageUrl(style: LumoBadgeStyle, usePng: Boolean = false): String {
        val file = if (usePng) style.pngName else style.svgName
        return "$BADGE_BASE_URL/$file"
    }

    fun buildMarkdown(
        appName: String,
        targetUrl: String,
        style: LumoBadgeStyle = LumoBadgeStyle.DARK,
        usePng: Boolean = false
    ): String {
        val safeTarget = targetUrl.trim().ifBlank { DEFAULT_STORE_URL }
        val alt = if (style == LumoBadgeStyle.COMPACT) "Available on Lumo Store" else "Get $appName on Lumo Store"
        return "[![$alt](${badgeImageUrl(style, usePng)})]($safeTarget)"
    }

    fun buildHtml(
        appName: String,
        targetUrl: String,
        style: LumoBadgeStyle = LumoBadgeStyle.DARK,
        usePng: Boolean = false
    ): String {
        val safeTarget = targetUrl.trim().ifBlank { DEFAULT_STORE_URL }
        val height = if (style == LumoBadgeStyle.COMPACT) 44 else 68
        val alt = if (style == LumoBadgeStyle.COMPACT) "Available on Lumo Store" else "Get $appName on Lumo Store"
        return "<a href=\"$safeTarget\">\n  <img src=\"${badgeImageUrl(style, usePng)}\" alt=\"$alt\" height=\"$height\" />\n</a>"
    }
}

/**
 * Draws the unique Material 3 Expressive Lumo geometric mark inside Compose Canvas.
 */
@Composable
fun LumoPrismEmblemCanvas(
    modifier: Modifier = Modifier,
    startColor: Color = Color(0xFF7476FC),
    midColor: Color = Color(0xFF6360F4),
    endColor: Color = Color(0xFF524CE2),
    cornerRadius: Dp = 14.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(startColor, midColor, endColor)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val scale = w / 108f

            // App Bento Squircles (Top-Left, Bottom-Left, Bottom-Right)
            val tileSize = Size(24f * scale, 24f * scale)
            val tileRadius = CornerRadius(8f * scale, 8f * scale)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(27f * scale, 27f * scale),
                size = tileSize,
                cornerRadius = tileRadius
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(27f * scale, 57f * scale),
                size = tileSize,
                cornerRadius = tileRadius
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(57f * scale, 57f * scale),
                size = tileSize,
                cornerRadius = tileRadius
            )

            // Top-right 4-point luminous M3 star
            val cx = 69f * scale
            val cy = 39f * scale
            val r = 13.5f * scale
            val h = 6.78f * scale
            val h2 = 1.73f * scale
            val sparkPath = Path().apply {
                moveTo(cx, cy - r)
                cubicTo(cx + h2, cy - h, cx + h, cy - h2, cx + r, cy)
                cubicTo(cx + h, cy + h2, cx + h2, cy + h, cx, cy + r)
                cubicTo(cx - h2, cy + h, cx - h, cy + h2, cx - r, cy)
                cubicTo(cx - h, cy - h2, cx - h2, cy - h, cx, cy - r)
                close()
            }
            drawPath(path = sparkPath, color = Color.White)
        }
    }
}

@Composable
fun LumoStoreBadgePreview(
    style: LumoBadgeStyle,
    modifier: Modifier = Modifier
) {
    val isLight = style == LumoBadgeStyle.LIGHT
    val isCompact = style == LumoBadgeStyle.COMPACT
    val bgBrush = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF090C18), Color(0xFF131932)))
    }
    val borderBrush = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF06B6D4)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF4F46E5), Color(0xFF06B6D4)))
    }
    val subColor = if (isLight) Color(0xFF475569) else Color(0xFF94A3B8)
    val titleColor = if (isLight) Color(0xFF0F172A) else Color.White

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isCompact) 12.dp else 15.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, borderBrush)
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .padding(
                    horizontal = if (isCompact) 10.dp else 14.dp,
                    vertical = if (isCompact) 7.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumoPrismEmblemCanvas(
                modifier = Modifier.size(if (isCompact) 28.dp else 40.dp),
                cornerRadius = if (isCompact) 8.dp else 11.dp
            )
            Spacer(Modifier.width(if (isCompact) 9.dp else 12.dp))
            Column {
                Text(
                    text = if (isCompact) "AVAILABLE ON" else "GET IT ON",
                    color = subColor,
                    fontSize = if (isCompact) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "Lumo Store",
                    color = titleColor,
                    fontSize = if (isCompact) 14.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp
                )
            }
            if (!isCompact) {
                Spacer(Modifier.width(14.dp))
                Canvas(modifier = Modifier.size(10.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f
                    val ir = r * 0.28f
                    val p = Path().apply {
                        moveTo(cx, cy - r)
                        quadraticTo(cx + ir, cy - ir, cx + r, cy)
                        quadraticTo(cx + ir, cy + ir, cx, cy + r)
                        quadraticTo(cx - ir, cy + ir, cx - r, cy)
                        quadraticTo(cx - ir, cy - ir, cx, cy - r)
                        close()
                    }
                    drawPath(p, if (isLight) Color(0xFF4F46E5) else Color(0xFF38BDF8))
                }
            }
        }
    }
}

@Composable
fun LumoDeveloperBadgeStudio(
    appName: String,
    targetUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selectedStyle by remember { mutableStateOf(LumoBadgeStyle.DARK) }
    var usePng by remember { mutableStateOf(false) }
    var copiedKind by remember { mutableStateOf<String?>(null) }

    val markdown = remember(appName, targetUrl, selectedStyle, usePng) {
        LumoBadgeHelper.buildMarkdown(appName.ifBlank { "My App" }, targetUrl, selectedStyle, usePng)
    }
    val html = remember(appName, targetUrl, selectedStyle, usePng) {
        LumoBadgeHelper.buildHtml(appName.ifBlank { "My App" }, targetUrl, selectedStyle, usePng)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Add this official badge to your GitHub README or website so users can download your app on Lumo Store:",
            color = colors.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumoBadgeStyle.entries.forEach { st ->
                FilterChip(
                    selected = selectedStyle == st,
                    onClick = {
                        selectedStyle = st
                        copiedKind = null
                    },
                    label = {
                        Text(
                            st.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    shape = CircleShape
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceContainerHighest.copy(alpha = 0.7f))
                .padding(vertical = 14.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            LumoStoreBadgePreview(style = selectedStyle)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (usePng) "High-DPI PNG (universal)" else "Crisp Vector SVG (recommended)",
                color = colors.onSurfaceVariant,
                fontSize = 11.sp
            )
            TextButton(
                onClick = { usePng = !usePng },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(if (usePng) "Switch to SVG" else "Switch to PNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Surface(
            color = colors.surfaceContainerHighest,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = markdown,
                color = colors.onSurface,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    runCatching {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lumo Store Badge Markdown", markdown))
                        copiedKind = "md"
                        Toast.makeText(context, "Copied Markdown badge!", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Icon(
                    if (copiedKind == "md") Icons.Default.Check else Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (copiedKind == "md") "Copied!" else "Copy Markdown",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = {
                    runCatching {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lumo Store Badge HTML", html))
                        copiedKind = "html"
                        Toast.makeText(context, "Copied HTML badge!", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Icon(
                    if (copiedKind == "html") Icons.Default.Check else Icons.Outlined.Code,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (copiedKind == "html") "Copied!" else "Copy HTML",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
