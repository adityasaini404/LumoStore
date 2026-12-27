package com.lumo.store.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SentinelAppResult(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val trackers: List<Pair<String, String>>,
    val dangerousPermCount: Int,
    val debugSigned: Boolean,
    val debuggable: Boolean,
    val page16kReady: Boolean?,
    val frameworks: List<String>,
    val riskScore: Int
)

data class SentinelReport(
    val scannedCount: Int,
    val cleanCount: Int,
    val trackerAppsCount: Int,
    val debugRiskCount: Int,
    val results: List<SentinelAppResult>
)

/**
 * Lumo Sentinel: On-device offline security & tracker scanner across installed user apps.
 */
object SentinelScanner {
    suspend fun scanInstalledUserApps(
        ctx: Context,
        maxApps: Int = 36,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): SentinelReport = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != ctx.packageName }
            .sortedBy { runCatching { pm.getApplicationLabel(it).toString().lowercase() }.getOrDefault("") }
            .take(maxApps)

        val results = mutableListOf<SentinelAppResult>()
        val total = installed.size

        installed.forEachIndexed { idx, ai ->
            onProgress(idx + 1, total)
            val apkFile = runCatching { File(ai.sourceDir) }.getOrNull()?.takeIf { it.exists() && it.canRead() }
            if (apkFile != null) {
                val report = ApkInspector.inspect(ctx, apkFile)
                if (report != null) {
                    val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
                    val score = (report.trackers.size * 12) +
                            (if (report.debugSigned || report.debuggable) 35 else 0) +
                            (report.dangerousPermissions.size * 2)

                    results += SentinelAppResult(
                        appName = label,
                        packageName = ai.packageName,
                        versionName = report.versionName.ifBlank { "?" },
                        trackers = report.trackers,
                        dangerousPermCount = report.dangerousPermissions.size,
                        debugSigned = report.debugSigned,
                        debuggable = report.debuggable,
                        page16kReady = report.page16kReady,
                        frameworks = report.frameworks,
                        riskScore = score
                    )
                }
            }
        }

        val sorted = results.sortedByDescending { it.riskScore }
        SentinelReport(
            scannedCount = sorted.size,
            cleanCount = sorted.count { it.trackers.isEmpty() && !it.debugSigned && !it.debuggable },
            trackerAppsCount = sorted.count { it.trackers.isNotEmpty() },
            debugRiskCount = sorted.count { it.debugSigned || it.debuggable },
            results = sorted
        )
    }
}
