package com.lumo.store.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ForgeSource {
    GITHUB,
    GITLAB,
    CODEBERG,
    GITWORKSHOP,
    DIRECT
}

@Serializable
data class TrackedRepo(
    val id: String,
    val name: String,
    val repoUrl: String,
    val forge: String = "GITHUB", // GITHUB, GITLAB, CODEBERG, GITWORKSHOP, DIRECT
    val ownerRepo: String,
    val domain: String = "",
    val packageName: String = "",
    val iconUrl: String = "",
    val description: String = "",
    val category: String = "Tracked",
    val author: String = "",
    val tagline: String = "",
    val downloadUrl: String = "",
    val websiteUrl: String = "",
    val license: String = "",
    val version: String = "",
    val screenshots: List<String> = emptyList(),
    val bannerUrl: String = "",
    val developerAvatarUrl: String = "",
    val promoImageUrl: String = "",
    val tags: List<String> = emptyList(),
    val donateUrl: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
data class LumoBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val favorites: List<String> = emptyList(),
    val ignoredUpdates: List<String> = emptyList(),
    val trackedRepos: List<TrackedRepo> = emptyList()
)

object TrackedReposManager {
    private const val PREF_NAME = "lumo_tracked_repos"
    private const val KEY_REPOS = "tracked_list"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    fun getTracked(context: Context): List<TrackedRepo> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_REPOS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<TrackedRepo>>(raw) }.getOrDefault(emptyList())
    }

    fun addOrUpdate(context: Context, repo: TrackedRepo): List<TrackedRepo> {
        val current = getTracked(context).filterNot {
            it.id == repo.id ||
                (repo.ownerRepo.isNotBlank() &&
                    it.forge.equals(repo.forge, ignoreCase = true) &&
                    it.ownerRepo.equals(repo.ownerRepo, ignoreCase = true))
        }
        val updated = listOf(repo) + current
        save(context, updated)
        return updated
    }

    fun remove(context: Context, id: String): List<TrackedRepo> {
        val updated = getTracked(context).filterNot { it.id == id }
        save(context, updated)
        return updated
    }

    private fun save(context: Context, list: List<TrackedRepo>) {
        val encoded = runCatching { json.encodeToString(list) }.getOrDefault("[]")
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_REPOS, encoded).apply()
    }

    fun exportBackupJson(context: Context): String {
        val payload = LumoBackupPayload(
            favorites = FavoritesManager.getFavorites(context).toList(),
            ignoredUpdates = StorePreferences.getIgnoredUpdates(context).toList(),
            trackedRepos = getTracked(context)
        )
        return json.encodeToString(payload)
    }

    fun importBackupJson(context: Context, rawJson: String): Result<LumoBackupPayload> = runCatching {
        val payload = json.decodeFromString<LumoBackupPayload>(rawJson.trim())
        payload.favorites.forEach { fav ->
            if (!FavoritesManager.isFavorite(context, fav)) {
                FavoritesManager.toggleFavorite(context, fav)
            }
        }
        payload.ignoredUpdates.forEach { id ->
            StorePreferences.setIgnoreUpdate(context, id, true)
        }
        payload.trackedRepos.forEach { repo ->
            addOrUpdate(context, repo)
        }
        payload
    }

    fun normalizeDomainHost(rawDomain: String, defaultHost: String = "gitlab.com"): String {
        val cleaned = rawDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .trim('/')
        return cleaned.ifBlank { defaultHost }
    }

    /**
     * Parses a GitLab URL or group/project path into `(domainHost, projectPath)`.
     * Supports gitlab.com as well as self-hosted GitLab instances (e.g. git.f-droid.org).
     */
    fun parseGitLabInput(rawInput: String, fallbackDomain: String = "gitlab.com"): Pair<String, String> {
        val trimmed = rawInput.trim().removeSuffix("/").removeSuffix(".git")
        val defaultHost = normalizeDomainHost(fallbackDomain, "gitlab.com")
        if (trimmed.isBlank()) return defaultHost to ""

        val noProto = if (trimmed.contains("://")) trimmed.substringAfter("://") else trimmed
        val hostPart = noProto.substringBefore("/")
        val looksLikeUrlWithHost = trimmed.contains("://") ||
            hostPart.contains("gitlab", ignoreCase = true) ||
            hostPart.contains(".")

        val (host, rawPath) = if (looksLikeUrlWithHost && noProto.contains("/")) {
            normalizeDomainHost(hostPart, defaultHost) to noProto.substringAfter("/")
        } else {
            defaultHost to noProto
        }

        val cleanPath = rawPath
            .substringBefore("/-/")
            .substringBefore("/releases")
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
        return host to cleanPath
    }

    /**
     * Normalizes Codeberg URLs or user/repo paths into `owner/repo`.
     */
    fun normalizeCodebergRepo(rawInput: String): String {
        val trimmed = rawInput.trim().removeSuffix("/").removeSuffix(".git")
        if (trimmed.isBlank()) return ""
        val afterDomain = when {
            trimmed.contains("codeberg.org/", ignoreCase = true) -> {
                val idx = trimmed.lowercase().indexOf("codeberg.org/")
                trimmed.substring(idx + "codeberg.org/".length)
            }
            trimmed.contains("://") -> trimmed.substringAfter("://").substringAfter("/", "")
            else -> trimmed
        }
        val parts = afterDomain
            .substringBefore("/releases")
            .substringBefore("/src/")
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
            .split("/")
            .filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else parts.joinToString("/")
    }

    /**
     * Detects which source chip matches a pasted URL or Nostr coordinate.
     */
    fun detectSourceType(rawInput: String): String? {
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase()
        return when {
            lower.contains("codeberg.org/") -> "Codeberg"
            lower.contains("gitlab.com/") || (trimmed.contains("://") && lower.substringAfter("://").substringBefore("/").contains("gitlab")) -> "GitLab"
            lower.contains("github.com/") -> "GitHub"
            trimmed.contains("://") && (lower.substringBefore("?").endsWith(".apk") || lower.substringBefore("?").endsWith(".apks")) -> "Website / APK"
            else -> null
        }
    }

    fun parseRepoUrl(input: String): Triple<ForgeSource, String, String>? {
        val trimmed = input.trim().removeSuffix("/").removeSuffix(".git")
        if (trimmed.isBlank()) return null

        val lower = trimmed.lowercase()
        return when {
            lower.contains("gitworkshop.dev/") || lower.startsWith("nostr://") || lower.startsWith("naddr1") -> {
                val ptr = GitWorkshopApi.parseTarget(trimmed)
                if (ptr != null) {
                    val repoId = ptr.canonicalPath.ifBlank { trimmed.substringAfterLast("/") }
                    Triple(ForgeSource.GITWORKSHOP, repoId, "https://gitworkshop.dev")
                } else null
            }
            lower.contains("codeberg.org/") -> {
                val ownerRepo = normalizeCodebergRepo(trimmed)
                if (ownerRepo.count { it == '/' } >= 1) {
                    Triple(ForgeSource.CODEBERG, ownerRepo, "https://codeberg.org")
                } else null
            }
            lower.contains("gitlab.com/") || (trimmed.contains("://") && lower.substringAfter("://").substringBefore("/").contains("gitlab")) -> {
                val (host, ownerRepo) = parseGitLabInput(trimmed)
                if (ownerRepo.count { it == '/' } >= 1) {
                    Triple(ForgeSource.GITLAB, ownerRepo, "https://$host")
                } else null
            }
            else -> {
                val clean = GitHubApi.normalizeGithubRepo(trimmed)
                val parts = clean.split("/").filter { it.isNotBlank() }
                if (parts.size >= 2) Triple(ForgeSource.GITHUB, "${parts[0]}/${parts[1]}", "https://github.com")
                else null
            }
        }
    }
}
