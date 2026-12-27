package com.lumo.store.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class CachedRelease(
    val version: String = "",
    val releaseNotes: String = "",
    val sizeStr: String = "",
    val downloadUrl: String = "",
    val updatedAt: String = "",
    val downloadCount: Long = 0L,
    val variants: List<MirrorVariant> = emptyList(),
    val cachedAt: Long = 0L
)

object ReleaseCache {
    private const val CACHE_FILE = "release_cache.json"
    private const val TTL_MS = 6L * 60L * 60L * 1000L // 6 hours

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val memoryMap = ConcurrentHashMap<String, CachedRelease>()
    @Volatile
    private var loadedFromDisk = false

    private fun cacheFile(context: Context) = File(context.applicationContext.filesDir, CACHE_FILE)

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loadedFromDisk) return
        loadedFromDisk = true
        runCatching {
            val file = cacheFile(context)
            if (file.exists()) {
                val parsed: Map<String, CachedRelease> = json.decodeFromString(file.readText())
                memoryMap.putAll(parsed)
            }
        }
    }

    @Synchronized
    private fun persistToDisk(context: Context) {
        runCatching {
            val snapshot = HashMap(memoryMap)
            val text: String = json.encodeToString(snapshot)
            cacheFile(context).writeText(text)
        }
    }

    /** Returns cached release if younger than TTL and containing an actual download URL or variant. */
    fun get(context: Context, repo: String): CachedRelease? {
        if (repo.isBlank()) return null
        ensureLoaded(context)
        val cached = memoryMap[repo.lowercase()] ?: return null
        val age = System.currentTimeMillis() - cached.cachedAt
        if (age >= TTL_MS) return null
        if (cached.downloadUrl.isBlank() && cached.variants.isEmpty()) return null
        return cached
    }

    /** Returns stale cached release regardless of TTL when offline or fallback needed. */
    fun getStaleIfAvailable(context: Context, repo: String): CachedRelease? {
        if (repo.isBlank()) return null
        ensureLoaded(context)
        val cached = memoryMap[repo.lowercase()] ?: return null
        if (cached.downloadUrl.isBlank() && cached.variants.isEmpty()) return null
        return cached
    }

    fun put(context: Context, repo: String, release: CachedRelease, flushToDisk: Boolean = true) {
        if (repo.isBlank()) return
        if (release.downloadUrl.isBlank() && release.variants.isEmpty()) return
        ensureLoaded(context)
        memoryMap[repo.lowercase()] = release.copy(cachedAt = System.currentTimeMillis())
        if (flushToDisk) persistToDisk(context)
    }

    fun flush(context: Context) {
        ensureLoaded(context)
        persistToDisk(context)
    }

    @Synchronized
    fun clear(context: Context) {
        memoryMap.clear()
        loadedFromDisk = true
        runCatching { cacheFile(context).delete() }
    }
}
