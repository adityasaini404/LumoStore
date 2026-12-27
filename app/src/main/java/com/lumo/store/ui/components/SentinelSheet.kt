package com.lumo.store.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.platform.SentinelAppResult
import com.lumo.store.platform.SentinelReport

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SentinelSheet(
    report: SentinelReport?,
    isScanning: Boolean,
    progress: Pair<Int, Int>,
    onStartScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        if (report == null && !isScanning) {
            onStartScan()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 640.dp)
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Shield,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Lumo Sentinel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "On-device offline tracker & signature audit",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                FilledTonalButton(
                    onClick = onStartScan,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isScanning) "Scanning" else "Rescan", fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            if (isScanning) {
                val (done, total) = progress
                val fraction = if (total > 0) done.toFloat() / total.toFloat() else 0f
                LumoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            if (total > 0) "Auditing installed APKs ($done / $total)..."
                            else "Preparing on-device APK scan...",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (report != null && !isScanning) {
                LumoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SentinelStat("Scanned", report.scannedCount.toString(), colors.primary)
                        SentinelStat("Clean", report.cleanCount.toString(), Color(0xFF10B981))
                        SentinelStat("Trackers", report.trackerAppsCount.toString(), Color(0xFFF59E0B))
                        SentinelStat("Debug/Risk", report.debugRiskCount.toString(), colors.error)
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(report.results, key = { it.packageName }) { item ->
                        SentinelAppRow(
                            item = item,
                            onOpenAppSettings = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", item.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SentinelStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentinelAppRow(
    item: SentinelAppResult,
    onOpenAppSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isClean = item.trackers.isEmpty() && !item.debugSigned && !item.debuggable
    val statusColor = when {
        item.debugSigned || item.debuggable -> colors.error
        item.trackers.isNotEmpty() -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }

    LumoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenAppSettings
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isClean) Icons.Filled.VerifiedUser else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.appName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${item.packageName} · v${item.versionName}",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        when {
                            item.debugSigned || item.debuggable -> "Debug Risk"
                            item.trackers.isNotEmpty() -> "${item.trackers.size} Tracker(s)"
                            else -> "Clean"
                        },
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.dangerousPermCount > 0) {
                    SentinelTag("${item.dangerousPermCount} sensitive perms", colors.onSurfaceVariant)
                }
                item.page16kReady?.let { ready ->
                    SentinelTag(
                        if (ready) "16KB Ready" else "4KB Native",
                        if (ready) Color(0xFF10B981) else Color(0xFFF59E0B)
                    )
                }
                item.frameworks.take(2).forEach { fw ->
                    SentinelTag(fw, colors.primary)
                }
                item.trackers.take(3).forEach { (name, _) ->
                    SentinelTag(name, Color(0xFFF59E0B))
                }
            }
        }
    }
}

@Composable
private fun SentinelTag(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(text, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}
