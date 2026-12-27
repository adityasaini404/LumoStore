package com.lumo.store.data

import java.util.Locale

data class AppInfo(
    val name: String,
    val id: String = "",
    val tagline: String = "",
    val description: String,
    val icon: String = "",
    val repoUrl: String = "",
    val githubRepo: String = "",
    val gitlabRepo: String = "",
    val gitlabDomain: String = "",
    val codebergRepo: String = "",
    val nostrRepo: String = "",
    val releaseKeyword: String = "apk",
    val packageName: String = "",
    val category: String = "Utility",
    val author: String = "",
    val downloadUrl: String = "",
    val screenshots: List<String> = emptyList(),
    val bannerUrl: String = "",
    val developerAvatarUrl: String = "",
    val promoImageUrl: String = "",
    val featured: Boolean = false,
    val tags: List<String> = emptyList(),
    val license: String = "",
    val websiteUrl: String = "",
    val donateUrl: String = "",
    val isTrackedByUser: Boolean = false,
    val forgeLabel: String = "GitHub",

    // ---------- Mod Vault fields ----------
    val isMod: Boolean = false,
    val isLocalMod: Boolean = false,
    val modFeatures: List<String> = emptyList(),
    val baseVersion: String = "",

    // ---------- Runtime fields ----------
    val version: String = "",
    val installedVersion: String? = null,
    val size: String = "",
    val isInstalled: Boolean = false,
    val isLaunchable: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    val isUpdateIgnored: Boolean = false,
    val releaseNotes: String = "",
    val updatedAt: String = "",
    val stars: Int = 0,

    // ---------- Downloads + variants ----------
    val downloadCount: Long = 0L,
    val variants: List<ApkVariant> = emptyList()
)

data class ApkVariant(
    val filename: String = "",
    val arch: String = "universal",
    val size: Long = 0L,
    val downloadUrl: String = "",
    val downloadCount: Long = 0L
) {
    val sizeFormatted: String
        get() {
            if (size <= 0L) return ""
            val mb = size / (1024.0 * 1024.0)
            return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
            else "${size / 1024} KB"
        }

    val archLabel: String
        get() = when (arch) {
            "arm64-v8a" -> "ARM64 (64-bit)"
            "armeabi-v7a" -> "ARMv7 (32-bit)"
            "x86_64" -> "x86_64"
            "x86" -> "x86"
            "universal" -> "Universal"
            else -> arch
        }

    val archShort: String
        get() = when (arch) {
            "arm64-v8a" -> "ARM64"
            "armeabi-v7a" -> "ARMv7"
            "x86_64" -> "x86_64"
            "x86" -> "x86"
            "universal" -> "Universal"
            else -> arch
        }
}

fun selectBestVariant(
    variants: List<ApkVariant>,
    deviceAbis: List<String>,
    preferredArch: String? = null
): ApkVariant? {
    if (variants.isEmpty()) return null
    if (!preferredArch.isNullOrBlank()) {
        variants.firstOrNull { it.arch.equals(preferredArch, ignoreCase = true) }?.let { return it }
    }
    for (abi in deviceAbis) {
        val match = variants.firstOrNull { it.arch.equals(abi, ignoreCase = true) }
        if (match != null) return match
    }
    return variants.firstOrNull { it.arch == "universal" } ?: variants.first()
}
