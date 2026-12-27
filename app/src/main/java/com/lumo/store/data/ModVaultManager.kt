package com.lumo.store.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ModEntry(
    val id: String = "",
    val name: String,
    val tagline: String = "",
    val description: String = "",
    val version: String = "1.0",
    val baseVersion: String = "",
    val author: String = "Lumo Modder",
    val category: String = "Mods",
    val packageName: String = "",
    val icon: String = "",
    val downloadUrl: String = "",
    val repoUrl: String = "",
    val size: String = "",
    val modFeatures: List<String> = emptyList(),
    val screenshots: List<String> = emptyList(),
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toCatalogItem(): CatalogItem = CatalogItem(
        name = name,
        id = id.ifBlank { "mod_${name.lowercase().replace(Regex("[^a-z0-9]"), "")}" },
        tagline = tagline.ifBlank { modFeatures.joinToString(" · ") },
        description = description.ifBlank {
            if (modFeatures.isNotEmpty()) "Modded features: ${modFeatures.joinToString(", ")}" else "Custom Mod APK"
        },
        icon = icon,
        repoUrl = repoUrl,
        category = category.ifBlank { "Mods" },
        author = author.ifBlank { "Community Mod" },
        packageName = packageName,
        screenshots = screenshots,
        downloadUrl = downloadUrl,
        isMod = true,
        section = "mod",
        modFeatures = modFeatures,
        baseVersion = baseVersion,
        version = version,
        size = size
    )
}

object ModVaultManager {
    private const val PREF_NAME = "lumo_mod_vault"
    private const val KEY_MODS = "custom_mods_json"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    fun getLocalMods(context: Context): List<ModEntry> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ModEntry>>(raw) }.getOrDefault(emptyList())
    }

    fun addOrUpdateMod(context: Context, entry: ModEntry): List<ModEntry> {
        val cleanId = entry.id.ifBlank {
            "mod_${entry.name.lowercase().replace(Regex("[^a-z0-9]"), "")}_${System.currentTimeMillis() % 10000}"
        }
        val normalized = entry.copy(
            id = cleanId,
            icon = GitHubApi.normalizeImageUrl(entry.icon),
            screenshots = entry.screenshots.map { GitHubApi.normalizeImageUrl(it) }
        )
        val current = getLocalMods(context).filterNot { it.id == cleanId }
        val updated = listOf(normalized) + current
        save(context, updated)
        return updated
    }

    fun removeMod(context: Context, id: String): List<ModEntry> {
        val updated = getLocalMods(context).filterNot { it.id == id }
        save(context, updated)
        return updated
    }

    fun exportModsJson(context: Context, remoteMods: List<AppInfo> = emptyList()): String {
        val local = getLocalMods(context).map { it.toCatalogItem() }
        val remote = remoteMods.map { app ->
            CatalogItem(
                name = app.name,
                id = app.id,
                tagline = app.tagline,
                description = app.description,
                icon = app.icon,
                repoUrl = app.repoUrl,
                category = app.category,
                author = app.author,
                packageName = app.packageName,
                screenshots = app.screenshots,
                downloadUrl = app.downloadUrl,
                isMod = true,
                section = "mod",
                modFeatures = app.modFeatures,
                baseVersion = app.baseVersion,
                version = app.version,
                size = app.size
            )
        }
        val combined = (local + remote).distinctBy { it.id }
        return json.encodeToString(combined)
    }

    fun importModsJson(context: Context, rawJson: String): Result<Int> = runCatching {
        val parsed = json.decodeFromString<List<ModEntry>>(rawJson.trim())
        var count = 0
        parsed.forEach { entry ->
            addOrUpdateMod(context, entry)
            count++
        }
        count
    }

    private fun save(context: Context, list: List<ModEntry>) {
        val encoded = runCatching { json.encodeToString(list) }.getOrDefault("[]")
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODS, encoded).apply()
    }
}
