package com.lumo.store.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.data.ApkVariant
import com.lumo.store.data.AppInfo
import com.lumo.store.platform.ApkBundleHelper
import com.lumo.store.platform.ApkInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkInspectSheet(
    app: AppInfo,
    selectedVariant: ApkVariant?,
    localDownloadedFile: File?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    val installedFile = remember(app.packageName, app.isInstalled) {
        if (app.isInstalled && !app.isUpdateAvailable && app.packageName.isNotBlank()) {
            ApkBundleHelper.getInstalledApkFile(context, app.packageName)
        } else null
    }

    val existingFile = localDownloadedFile ?: installedFile
    val remoteUrl = (selectedVariant?.downloadUrl ?: app.downloadUrl).ifBlank { null }

    var phase by remember { mutableStateOf(if (existingFile != null) "inspecting" else "ready") }
    var progress by remember { mutableFloatStateOf(0f) }
    var report by remember { mutableStateOf<ApkInspector.Report?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var triggerCount by remember { mutableIntStateOf(if (existingFile != null) 1 else 0) }

    LaunchedEffect(triggerCount) {
        if (triggerCount == 0) return@LaunchedEffect
        errorMsg = null
        try {
            val targetFile = existingFile ?: run {
                val url = remoteUrl ?: throw Exception("No downloadable APK URL available")
                phase = "downloading"
                val cacheFile = File(context.cacheDir, "inspect_${app.id.filter(Char::isLetterOrDigit)}.apk")
                withContext(Dispatchers.IO) {
                    downloadToTemp(url, cacheFile) { p -> progress = p }
                }
                cacheFile
            }

            phase = "inspecting"
            val parsed = withContext(Dispatchers.IO) {
                val parts = ApkBundleHelper.resolveInstallableApks(context, targetFile)
                ApkInspector.inspect(context, parts.firstOrNull() ?: targetFile)
            } ?: throw Exception("Could not parse APK manifest or DEX entries")

            report = parsed
            phase = "done"
        } catch (e: Exception) {
            errorMsg = e.message ?: "Inspection failed"
            phase = "error"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            // Sheet Title
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Science, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("APK X-Ray & Privacy Audit", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = when {
                            localDownloadedFile != null -> "Inspecting downloaded APK"
                            installedFile != null -> "Inspecting installed package"
                            else -> "On-device offline DEX & Manifest analyzer"
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when (phase) {
                "ready" -> {
                    LumoSurfaceCard(cornerRadius = 20.dp, accentGlow = colors.primary) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.Security, null, tint = colors.primary, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Inspect ${app.name} before installing",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Scans DEX bytecode for 35+ trackers, checks 16 KB page alignment, verifies signing certificate, and flags new permissions. Everything runs locally on your phone.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (remoteUrl != null) Brush.horizontalGradient(listOf(colors.primary, colors.secondary))
                                        else androidx.compose.ui.graphics.SolidColor(colors.surfaceVariant)
                                    )
                                    .clickable(enabled = remoteUrl != null) { triggerCount++ }
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (remoteUrl != null) "Fetch & Run X-Ray" else "No APK URL available",
                                    color = if (remoteUrl != null) Color.White else colors.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                "downloading", "inspecting" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (phase == "downloading" && progress > 0f) {
                            CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(14.dp))
                            Text("Fetching APK (${(progress * 100).toInt()}%)…", fontWeight = FontWeight.Bold)
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(14.dp))
                            Text("Scanning DEX, libraries & permissions…", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                "error" -> {
                    LumoSurfaceCard(cornerRadius = 18.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, null, tint = Color(0xFFEF4444), modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Could not inspect APK", fontWeight = FontWeight.Bold)
                            Text(errorMsg ?: "", color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = { triggerCount++ }) { Text("Try Again") }
                        }
                    }
                }

                "done" -> report?.let { r ->
                    // 1. Privacy / Trackers Card
                    val isClean = r.trackers.isEmpty()
                    val trackerAccent = if (isClean) Color(0xFF10B981) else Color(0xFFF59E0B)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(trackerAccent.copy(alpha = 0.12f))
                            .border(1.dp, trackerAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (isClean) Icons.Default.VerifiedUser else Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = trackerAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = if (isClean) "Zero Known Trackers Detected"
                                        else "${r.trackers.size} Tracker SDK${if (r.trackers.size > 1) "s" else ""} Found",
                                        color = colors.onSurface,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${r.dexCount} DEX · ${r.classCount} classes scanned offline",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            if (!isClean) {
                                Spacer(Modifier.height(10.dp))
                                r.trackers.forEach { (name, cat) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text(cat, color = trackerAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 2. Compatibility & SDK Overview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InspectMiniStat(
                            label = "Min SDK",
                            value = "Android ${ApkInspector.androidVersionName(r.minSdk)}",
                            modifier = Modifier.weight(1f)
                        )
                        InspectMiniStat(
                            label = "Target",
                            value = "Android ${ApkInspector.androidVersionName(r.targetSdk)}",
                            modifier = Modifier.weight(1f)
                        )
                        InspectMiniStat(
                            label = "16 KB Page",
                            value = when (r.page16kReady) {
                                null -> "N/A"
                                true -> "Ready ✓"
                                false -> "4 KB only"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 3. Frameworks
                    if (r.frameworks.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Built With", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(r.frameworks) { fw ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.primaryContainer)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(fw, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // 4. Size Breakdown
                    if (r.sizeBreakdown.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("APK Composition", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        val total = r.sizeBreakdown.sumOf { it.second }.coerceAtLeast(1L)
                        LumoSurfaceCard(cornerRadius = 16.dp) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                r.sizeBreakdown.forEach { (part, bytes) ->
                                    val pct = (bytes.toFloat() / total).coerceIn(0f, 1f)
                                    Column {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(part, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text("${FormatUtils.formatBytes(bytes)} (${(pct * 100).toInt()}%)", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(colors.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(pct)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary)))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. APK File & Signing Certificate SHA-256
                    if (r.fileSha256.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        val matchedRelease = remember(r.fileSha256, app.releaseNotes) {
                            ApkInspector.matchesReleaseChecksum(r.fileSha256, app.releaseNotes)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("APK File SHA-256", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            if (matchedRelease) {
                                Surface(color = Color(0xFF10B981).copy(alpha = 0.16f), shape = CircleShape) {
                                    Text(
                                        "Release Checksum Matched ✓",
                                        color = Color(0xFF10B981),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceVariant)
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("APK SHA-256", r.fileSha256))
                                    Toast.makeText(context, "Copied APK SHA-256", Toast.LENGTH_SHORT).show()
                                }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = r.fileSha256,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    if (!r.signerSha256.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Signing Certificate (SHA-256)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            if (r.debugSigned || r.debuggable) {
                                Text("DEBUG BUILD", color = Color(0xFFEF4444), fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceVariant)
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("SHA-256", r.signerSha256))
                                    Toast.makeText(context, "Copied SHA-256 fingerprint", Toast.LENGTH_SHORT).show()
                                }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = r.signerSha256,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    // 6. Permissions
                    if (r.permissions.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Permissions (${r.permissions.size}) · ${r.dangerousPermissions.size} sensitive",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LumoSurfaceCard(cornerRadius = 16.dp) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                r.permissions.take(18).forEach { perm ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        perm.isNew -> Color(0xFFF59E0B)
                                                        perm.dangerous -> Color(0xFFEF4444)
                                                        else -> colors.primary.copy(alpha = 0.5f)
                                                    }
                                                )
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    perm.label,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (perm.dangerous || perm.isNew) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (perm.isNew) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("NEW", color = Color(0xFFF59E0B), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                            Text(
                                                perm.name,
                                                color = colors.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (r.permissions.size > 18) {
                                    Text(
                                        "+${r.permissions.size - 18} more permissions",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp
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

@Composable
private fun InspectMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = colors.onSurface, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = colors.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

private fun downloadToTemp(initialUrl: String, dest: File, onProgress: (Float) -> Unit) {
    var current = initialUrl
    var conn: HttpURLConnection? = null
    repeat(5) {
        val c = (URL(current).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "LumoStore-App")
        }
        c.connect()
        val code = c.responseCode
        if (code in listOf(301, 302, 303, 307, 308)) {
            val loc = c.getHeaderField("Location")
            c.disconnect()
            if (loc.isNullOrBlank()) throw Exception("Redirect missing location")
            current = URL(URL(current), loc).toString()
        } else if (code in 200..299) {
            conn = c
            return@repeat
        } else {
            c.disconnect()
            throw Exception("HTTP $code")
        }
    }
    val active = conn ?: throw Exception("Too many redirects")
    val total = active.contentLengthLong
    active.inputStream.use { inp ->
        FileOutputStream(dest).use { out ->
            val buf = ByteArray(16 * 1024)
            var got = 0L
            while (true) {
                val n = inp.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                got += n
                if (total > 0) onProgress((got.toFloat() / total).coerceIn(0f, 1f))
            }
        }
    }
    active.disconnect()
}
