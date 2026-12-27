package com.lumo.store.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.math.abs

/**
 * Resolves single APKs and split APK bundles (.apks, .xapk, .apkm, .zip),
 * and extracts installed app APKs for backup or sharing.
 */
object ApkBundleHelper {
    private val DPI = listOf("ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240, "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640)
    private val DPI_NAMES = listOf("xxxhdpi", "xxhdpi", "xhdpi", "tvdpi", "nodpi", "anydpi", "hdpi", "mdpi", "ldpi")
    private val ABIS = listOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86-64", "x86")

    fun abiOf(name: String): String? {
        val n = name.lowercase().replace('_', '-')
        return ABIS.firstOrNull { Regex("(^|[^a-z0-9])${Regex.escape(it)}([^a-z0-9]|$)").containsMatchIn(n) }
    }

    fun dpiOf(name: String): String? {
        val n = name.lowercase()
        return DPI_NAMES.firstOrNull { Regex("(^|[^a-z])$it([^a-z]|$)").containsMatchIn(n) }
    }

    fun chooseMatchingSplits(names: List<String>, abis: List<String>, densityDpi: Int): List<String> {
        val wanted = abis.map { it.lowercase().replace('_', '-') }
        val abiOk = names.filter { n -> abiOf(n).let { it == null || it in wanted } }
        val densities = abiOk.mapNotNull { dpiOf(it) }.filter { it != "nodpi" && it != "anydpi" }.toSet()
        val closest = densities.minByOrNull { d ->
            abs((DPI.firstOrNull { it.first == d }?.second ?: densityDpi) - densityDpi)
        }
        val kept = if (closest == null) abiOk else abiOk.filter { n ->
            dpiOf(n).let { it == null || it == "nodpi" || it == "anydpi" || it == closest }
        }
        return kept.sortedBy { n ->
            val l = n.lowercase()
            when {
                l == "base.apk" -> 0
                "split" in l || "config." in l || "config_" in l -> 2
                else -> 1
            }
        }
    }

    fun resolveInstallableApks(ctx: Context, file: File): List<File> {
        if (isReadableApk(ctx, file)) return listOf(file)
        if (!isZip(file)) return emptyList()

        val names = zipEntryNames(file)
        val hasNestedApks = names.any { apkLeafName(it) != null }
        if (!hasNestedApks && names.any { it.substringAfterLast('/').substringAfterLast('\\').equals("AndroidManifest.xml", true) }) {
            val copy = File(file.parentFile, "${file.nameWithoutExtension}.apk")
            if (copy.absolutePath != file.absolutePath && (!copy.exists() || copy.length() != file.length())) {
                file.copyTo(copy, overwrite = true)
            }
            return if (isReadableApk(ctx, copy)) listOf(copy) else emptyList()
        }

        val parent = file.parentFile ?: return emptyList()
        val extractDir = File(parent, "splits-${file.nameWithoutExtension}-${file.length()}").apply { mkdirs() }
        val existing = extractDir.listFiles { f -> f.isFile && f.extension.equals("apk", true) }?.toList().orEmpty()
        val apks = if (existing.isNotEmpty()) existing else extractApks(file, extractDir)
        if (apks.isEmpty()) return emptyList()

        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val dpi = ctx.resources.displayMetrics.densityDpi
        val picked = chooseMatchingSplits(apks.map { it.name }, abis, dpi).toSet()
        return apks.filter { it.name in picked }.ifEmpty { apks }
            .sortedBy { if (it.name.equals("base.apk", true)) 0 else 1 }
    }

    fun getInstalledApkFile(ctx: Context, packageName: String): File? = runCatching {
        val source = ctx.packageManager.getApplicationInfo(packageName, 0).sourceDir
        File(source).takeIf { it.exists() && it.canRead() }
    }.getOrNull()

    fun exportInstalledApk(ctx: Context, appName: String, packageName: String): File? = runCatching {
        val source = getInstalledApkFile(ctx, packageName) ?: return null
        val safeName = appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outDir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
        val dest = File(outDir, "${safeName}_backup.apk")
        source.copyTo(dest, overwrite = true)
        dest
    }.getOrNull()

    fun shareApkFile(ctx: Context, file: File, appName: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share $appName APK").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun isReadableApk(ctx: Context, f: File): Boolean = runCatching {
        ctx.packageManager.getPackageArchiveInfo(f.absolutePath, 0)?.packageName
    }.getOrNull() != null

    private fun apkLeafName(entry: String): String? {
        if (entry.endsWith("/")) return null
        val leaf = entry.substringAfterLast('/').substringAfterLast('\\')
        return leaf.takeIf { it.endsWith(".apk", true) && ".." !in it && it.isNotBlank() }
    }

    private fun zipEntryNames(f: File): List<String> = runCatching {
        ZipFile(f).use { z -> z.entries().asSequence().map { it.name }.toList() }
    }.getOrElse {
        runCatching {
            ZipInputStream(f.inputStream().buffered()).use { zin ->
                buildList {
                    var e = zin.nextEntry
                    while (e != null) {
                        add(e.name)
                        zin.closeEntry()
                        e = zin.nextEntry
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun extractApks(f: File, dir: File): List<File> = runCatching {
        ZipFile(f).use { z ->
            z.entries().asSequence().mapNotNull { e ->
                if (e.isDirectory) return@mapNotNull null
                val leaf = apkLeafName(e.name) ?: return@mapNotNull null
                val out = File(dir, leaf)
                z.getInputStream(e).use { inp -> out.outputStream().use { inp.copyTo(it) } }
                out.takeIf { it.length() > 0 }
            }.toList()
        }
    }.getOrDefault(emptyList())

    private fun isZip(f: File): Boolean = runCatching {
        val h = ByteArray(4)
        f.inputStream().use { if (it.read(h) != 4) return false }
        h[0] == 0x50.toByte() && h[1] == 0x4B.toByte()
    }.getOrDefault(false)
}
