package com.lumo.store.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class CatalogItem(
    val name: String,
    val id: String = "",
    val tagline: String = "",
    val description: String = "",
    val icon: String = "",
    val repoUrl: String = "",
    val githubRepo: String = "",
    val gitlabRepo: String = "",
    val gitlabDomain: String = "",
    val codebergRepo: String = "",
    val nostrRepo: String = "",
    val releaseKeyword: String = "apk",
    val category: String = "Utility",
    val author: String = "",
    val packageName: String = "",
    val screenshots: List<String> = emptyList(),
    val bannerUrl: String = "",
    val developerAvatarUrl: String = "",
    val promoImageUrl: String = "",
    val downloadUrl: String = "",
    val featured: Boolean = false,
    val tags: List<String> = emptyList(),
    val license: String = "",
    val websiteUrl: String = "",
    val donateUrl: String = "",
    val isMod: Boolean = false,
    val section: String = "",
    val modFeatures: List<String> = emptyList(),
    val baseVersion: String = "",
    val version: String = "",
    val size: String = ""
)

@Serializable
data class MirrorEntry(
    val version: String = "",
    val releaseNotes: String = "",
    val size: Long = 0L,
    val downloadUrl: String = "",
    val downloadCount: Long = 0L,
    val latestDownloadCount: Long = 0L,
    val releaseCount: Int = 0,
    val updatedAt: String = "",
    val stars: Int = 0,
    val variants: List<MirrorVariant> = emptyList()
)

@Serializable
data class MirrorVariant(
    val filename: String = "",
    val arch: String = "universal",
    val size: Long = 0L,
    val downloadUrl: String = "",
    val downloadCount: Long = 0L
)

enum class GitHubFeedMode(val label: String) {
    TRENDING("Trending"),
    RECENTLY_UPDATED("Recently Updated"),
    NEW_RELEASES("New Android")
}

@Serializable
data class GitHubRepoSummary(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("stargazers_count") val stargazersCount: Int = 0,
    @SerialName("forks_count") val forksCount: Int = 0,
    val language: String? = null,
    @SerialName("updated_at") val updatedAt: String = "",
    val topics: List<String> = emptyList(),
    val owner: RepoOwnerSummary = RepoOwnerSummary()
)

@Serializable
data class RepoOwnerSummary(
    val login: String = "",
    @SerialName("avatar_url") val avatarUrl: String = ""
)

@Serializable
data class GitHubUserProfile(
    val login: String = "",
    val name: String? = null,
    val bio: String? = null,
    val location: String? = null,
    val blog: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val followers: Int = 0,
    @SerialName("public_repos") val publicRepos: Int = 0
)

data class DeveloperProfileData(
    val user: GitHubUserProfile,
    val repos: List<GitHubRepoSummary>
)

@Serializable
private data class GitHubSearchResponse(
    val items: List<GitHubRepoSummary> = emptyList()
)

@Serializable
private data class GitLabReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val description: String = "",
    @SerialName("released_at") val releasedAt: String = "",
    val assets: GitLabAssetsDto = GitLabAssetsDto()
)

@Serializable
private data class GitLabAssetsDto(
    val links: List<GitLabLinkDto> = emptyList()
)

@Serializable
private data class GitLabLinkDto(
    val name: String = "",
    val url: String = "",
    @SerialName("direct_asset_url") val directAssetUrl: String = ""
)

@Serializable
private data class CodebergReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<CodebergAssetDto> = emptyList()
)

@Serializable
private data class CodebergAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("download_count") val downloadCount: Long = 0L
)

object GitHubApi {

    @Volatile
    private var unauthRateLimitedUntilMs: Long = 0L

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; isLenient = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000L
            connectTimeoutMillis = 10_000L
            socketTimeoutMillis = 15_000L
        }
    }

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
    private val prettyJson = Json { prettyPrint = true; encodeDefaults = false }

    // ---------- URL NORMALIZERS ----------

    fun normalizeImageUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        var u = url.trim()
        u = u.substringBefore("?")

        u = u.replace(
            Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/blob/(.+)$"""),
            "https://raw.githubusercontent.com/$1/$2/$3"
        )

        u = u.replace(
            Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/raw/(.+)$"""),
            "https://raw.githubusercontent.com/$1/$2/$3"
        )

        return u
    }

    fun normalizeGithubRepo(repo: String?): String {
        if (repo.isNullOrBlank()) return ""
        var r = repo.trim()

        while (r.contains("github.com/github.com/")) {
            r = r.replace("github.com/github.com/", "github.com/")
        }
        while (r.contains("github.com/https://github.com/")) {
            r = r.replace("github.com/https://github.com/", "github.com/")
        }
        while (r.contains("github.com/http://github.com/")) {
            r = r.replace("github.com/http://github.com/", "github.com/")
        }

        r = r.removePrefix("https://github.com/")
        r = r.removePrefix("http://github.com/")
        r = r.removePrefix("https://www.github.com/")
        r = r.removePrefix("http://www.github.com/")
        r = r.removePrefix("www.github.com/")
        r = r.removePrefix("github.com/")

        r = r.substringBefore("/blob/")
        r = r.substringBefore("/tree/")
        r = r.substringBefore("/releases/")
        r = r.substringBefore("/raw/")
        r = r.removeSuffix(".git")
        r = r.removeSuffix("/")

        return r
    }

    fun normalizeRepoUrl(url: String?, githubRepo: String?): String {
        if (!url.isNullOrBlank()
            && !url.contains("github.com/https")
            && !url.contains("github.com/http")
            && !url.contains("github.com/github.com")
        ) {
            return url.trim().substringBefore("?").removeSuffix("/")
        }
        val cleanRepo = normalizeGithubRepo(githubRepo)
        return if (cleanRepo.isNotBlank()) "https://github.com/$cleanRepo" else ""
    }

    fun isInstallableAsset(filename: String): Boolean {
        val lower = filename.lowercase()
        return lower.endsWith(".apk") ||
                lower.endsWith(".apks") ||
                lower.endsWith(".xapk") ||
                lower.endsWith(".apkm")
    }

    fun sumInstallableDownloads(releases: List<GitHubRelease>): Long =
        releases
            .filterNot { it.draft }
            .sumOf { rel -> rel.assets.filter { isInstallableAsset(it.name) }.sumOf { it.downloadCount } }

    fun pickPrimaryRelease(releases: List<GitHubRelease>): GitHubRelease? {
        val clean = releases.filterNot { it.draft }
        return clean.firstOrNull { !it.prerelease && it.assets.any { asset -> isInstallableAsset(asset.name) } }
            ?: clean.firstOrNull { it.assets.any { asset -> isInstallableAsset(asset.name) } }
            ?: clean.firstOrNull { !it.prerelease }
            ?: clean.firstOrNull()
    }

    fun lookupMirrorEntry(
        mirror: Map<String, MirrorEntry>?,
        item: CatalogItem,
        repoCacheKey: String = ""
    ): MirrorEntry? {
        if (mirror.isNullOrEmpty()) return null
        val candidates = buildList {
            if (item.githubRepo.isNotBlank()) add(item.githubRepo.trim())
            if (repoCacheKey.isNotBlank()) add(repoCacheKey)
            if (item.gitlabRepo.isNotBlank() && item.id.isNotBlank()) {
                add("gl:${item.gitlabRepo.trim('/').lowercase()}#${item.id.trim()}")
            }
            if (item.codebergRepo.isNotBlank()) add("cb:${item.codebergRepo.trim('/').lowercase()}")
            if (item.id.isNotBlank()) add(item.id.trim())
        }
        for (candidate in candidates) {
            mirror[candidate]?.let { return it }
            mirror.entries.firstOrNull { it.key.equals(candidate, ignoreCase = true) }?.value?.let { return it }
        }
        return null
    }

    suspend fun probeRemoteFileSize(url: String): Long {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) return 0L

        val headSize = runCatching {
            val resp = client.head(cleanUrl) {
                header("User-Agent", "LumoStore-App")
            }
            if (resp.status.isOk()) {
                resp.headers["Content-Length"]?.trim()?.toLongOrNull() ?: 0L
            } else 0L
        }.getOrDefault(0L)
        if (headSize > 0L) return headSize

        return runCatching {
            val resp = client.get(cleanUrl) {
                header("User-Agent", "LumoStore-App")
                header("Range", "bytes=0-0")
            }
            val cr = resp.headers["Content-Range"].orEmpty()
            cr.substringAfterLast('/', "").trim().toLongOrNull()
                ?: resp.headers["Content-Length"]?.trim()?.toLongOrNull()?.takeIf { it > 1L }
                ?: 0L
        }.getOrDefault(0L)
    }

    // ---------- HTTP HEADERS ----------

    private fun HttpRequestBuilder.applyGitHubHeaders(token: String?) {
        header("Accept", "application/vnd.github+json")
        header("User-Agent", "LumoStore-App")
        if (!token.isNullOrBlank()) header("Authorization", "Bearer $token")
    }

    private fun HttpStatusCode.isOk(): Boolean = value in 200..299

    private suspend fun tryGet(url: String, token: String?): Pair<HttpResponse, Boolean> {
        val first = client.get(url) { applyGitHubHeaders(token) }
        if (first.status.value == 401 && token != null) {
            val anon = client.get(url) { applyGitHubHeaders(null) }
            return anon to true
        }
        return first to false
    }

    // ---------- CATALOG & RELEASES ----------

    suspend fun fetchMirror(mirrorUrl: String): Map<String, MirrorEntry>? {
        return try {
            val url = "$mirrorUrl?t=${System.currentTimeMillis()}"
            val text = client.get(url) {
                header("User-Agent", "LumoStore-App")
            }.bodyAsText()

            if (text.isBlank() || text.trimStart().startsWith("<")) return null

            val map: Map<String, MirrorEntry> = jsonParser.decodeFromString(text)
            if (map.isEmpty()) null else map
        } catch (e: Exception) {
            android.util.Log.w("LumoStore", "mirror fetch failed: ${e.message}")
            null
        }
    }

    suspend fun getLatestRelease(owner: String, repo: String, userToken: String? = null): GitHubRelease? {
        if (System.currentTimeMillis() >= unauthRateLimitedUntilMs) {
            val latestUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
            try {
                val (resp, _) = tryGet(latestUrl, null)
                checkRateLimitSilent(resp.status, resp.headers, null)
                if (resp.status.isOk()) {
                    val body = runCatching { resp.body<GitHubRelease>() }.getOrNull()
                    if (body != null && (body.assets.any { isInstallableAsset(it.name) } || body.tagName.isNotBlank())) {
                        return body
                    }
                }
                if (resp.status == HttpStatusCode.NotFound) {
                    val listUrl = "https://api.github.com/repos/$owner/$repo/releases"
                    val (listResp, _) = tryGet(listUrl, null)
                    checkRateLimitSilent(listResp.status, listResp.headers, null)
                    if (listResp.status.isOk()) {
                        val releases = runCatching { listResp.body<List<GitHubRelease>>() }.getOrNull()
                        val first = releases?.firstOrNull()
                        if (first != null) return first
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("LumoStore", "REST release failed for $owner/$repo: ${e.message}")
            }
        }
        return getLatestReleaseFromWeb(owner, repo)
    }

    /**
     * Zero-token GitHub release resolver using GitHub web endpoints (/releases/latest + expanded_assets + Atom).
     * Never consumes REST API quota or user tokens.
     */
    suspend fun getLatestReleaseFromWeb(owner: String, repo: String): GitHubRelease? {
        return runCatching {
            val resolvedTag = resolveLatestTagViaRedirect(owner, repo)
            val atomEntries = fetchAtomReleases(owner, repo)
            val tag = resolvedTag?.takeIf { it.isNotBlank() }
                ?: atomEntries.firstOrNull()?.tagName?.takeIf { it.isNotBlank() }
                ?: return@runCatching null

            val matchingMeta = atomEntries.firstOrNull { it.tagName.equals(tag, ignoreCase = true) }
                ?: atomEntries.firstOrNull()

            val assets = fetchExpandedAssetsFromWeb(owner, repo, tag)
            if (assets.isEmpty() && matchingMeta == null) return@runCatching null

            GitHubRelease(
                tagName = tag,
                name = matchingMeta?.name?.ifBlank { tag } ?: tag,
                body = matchingMeta?.body.orEmpty(),
                htmlUrl = "https://github.com/$owner/$repo/releases/tag/$tag",
                publishedAt = matchingMeta?.publishedAt.orEmpty(),
                assets = assets
            )
        }.onFailure {
            android.util.Log.w("LumoStore", "Web release fallback failed for $owner/$repo: ${it.message}")
        }.getOrNull()
    }

    suspend fun getReleasesFromWeb(owner: String, repo: String, perPage: Int = 8): List<GitHubRelease> {
        return runCatching {
            val entries = fetchAtomReleases(owner, repo).take(perPage)
            if (entries.isEmpty()) {
                val latest = getLatestReleaseFromWeb(owner, repo)
                return@runCatching if (latest != null) listOf(latest) else emptyList()
            }
            entries.mapIndexed { idx, entry ->
                val assets = if (idx < 3 && entry.tagName.isNotBlank()) {
                    fetchExpandedAssetsFromWeb(owner, repo, entry.tagName)
                } else emptyList()
                entry.copy(assets = assets)
            }
        }.getOrDefault(emptyList())
    }

    private fun resolveLatestTagViaRedirect(owner: String, repo: String): String? {
        return runCatching {
            var current = "https://github.com/$owner/$repo/releases/latest"
            repeat(5) {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "LumoStore-App")
                }
                conn.connect()
                val code = conn.responseCode
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (code in listOf(301, 302, 303, 307, 308) && !loc.isNullOrBlank()) {
                    current = URL(URL(current), loc).toString()
                    val marker = "/releases/tag/"
                    if (current.contains(marker)) {
                        return current.substringAfter(marker).substringBefore("?").substringBefore("#").trim('/')
                    }
                } else {
                    return@runCatching null
                }
            }
            null
        }.getOrNull()
    }

    private suspend fun fetchAtomReleases(owner: String, repo: String): List<GitHubRelease> {
        return runCatching {
            val xml = client.get("https://github.com/$owner/$repo/releases.atom") {
                header("User-Agent", "LumoStore-App")
            }.bodyAsText()
            if (xml.isBlank() || !xml.contains("<entry>")) return emptyList()
            val entryRegex = Regex("<entry>(.*?)</entry>", setOf(RegexOption.DOT_MATCHES_ALL))
            entryRegex.findAll(xml).mapNotNull { match ->
                val block = match.groupValues[1]
                val tag = Regex("""href="[^"]+/releases/tag/([^"?#"]+)"""")
                    .find(block)?.groupValues?.getOrNull(1)
                    ?.trim('/')
                    .orEmpty()
                if (tag.isBlank()) return@mapNotNull null
                val title = Regex("<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL))
                    .find(block)?.groupValues?.getOrNull(1)
                    ?.let(::unescapeHtml)
                    ?.trim()
                    .orEmpty()
                val updated = Regex("<updated>(.*?)</updated>")
                    .find(block)?.groupValues?.getOrNull(1)
                    ?.trim()
                    .orEmpty()
                val contentHtml = Regex("<content[^>]*>(.*?)</content>", setOf(RegexOption.DOT_MATCHES_ALL))
                    .find(block)?.groupValues?.getOrNull(1)
                    ?.let(::unescapeHtml)
                    ?.replace(Regex("<[^>]+>"), " ")
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    .orEmpty()
                GitHubRelease(
                    tagName = tag,
                    name = title.ifBlank { tag },
                    body = contentHtml,
                    htmlUrl = "https://github.com/$owner/$repo/releases/tag/$tag",
                    publishedAt = updated
                )
            }.toList()
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchExpandedAssetsFromWeb(owner: String, repo: String, tag: String): List<GitHubAsset> {
        return runCatching {
            val encodedTag = tag.encodeURLParameter()
            val url = "https://github.com/$owner/$repo/releases/expanded_assets/$encodedTag"
            val html = client.get(url) {
                header("User-Agent", "LumoStore-App")
                header("Accept", "text/html, */*")
            }.bodyAsText()
            if (html.isBlank()) return emptyList()

            val linkRegex = Regex("""href="(/[^"]+/releases/download/[^"]+)"""")
            val matches = linkRegex.findAll(html).toList()
            matches.mapNotNull { m ->
                val relPath = m.groupValues[1].replace("&amp;", "&")
                val fileName = relPath.substringAfterLast('/').substringBefore('?')
                if (!isInstallableAsset(fileName)) return@mapNotNull null

                // Inspect trailing window after href for approximate byte size (e.g. "20.2 MB", "850 KB")
                val tailWindow = html.substring(m.range.last, (m.range.last + 500).coerceAtMost(html.length))
                val sizeBytes = parseHumanSizeBytes(tailWindow)
                GitHubAsset(
                    name = fileName,
                    size = sizeBytes,
                    downloadUrl = "https://github.com$relPath"
                )
            }.distinctBy { it.downloadUrl }
        }.getOrDefault(emptyList())
    }

    private fun parseHumanSizeBytes(snippet: String): Long {
        val m = Regex("""([0-9]+(?:\.[0-9]+)?)\s*(Bytes|KB|MB|GB)\b""", RegexOption.IGNORE_CASE).find(snippet)
            ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        return when (m.groupValues[2].uppercase()) {
            "GB" -> (num * 1024 * 1024 * 1024).toLong()
            "MB" -> (num * 1024 * 1024).toLong()
            "KB" -> (num * 1024).toLong()
            else -> num.toLong()
        }
    }

    private fun unescapeHtml(raw: String): String = raw
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")

    suspend fun getReleases(
        owner: String,
        repo: String,
        userToken: String? = null,
        perPage: Int = 10
    ): List<GitHubRelease> {
        if (System.currentTimeMillis() >= unauthRateLimitedUntilMs) {
            try {
                val url = "https://api.github.com/repos/$owner/$repo/releases?per_page=$perPage"
                val (resp, _) = tryGet(url, null)
                checkRateLimitSilent(resp.status, resp.headers, null)
                if (resp.status.isOk()) {
                    val list = runCatching { resp.body<List<GitHubRelease>>() }.getOrNull()
                    if (!list.isNullOrEmpty()) return list
                }
            } catch (_: Exception) {
            }
        }
        return getReleasesFromWeb(owner, repo, perPage)
    }

    suspend fun getGitLabReleases(
        ownerRepo: String,
        domain: String = "https://gitlab.com",
        perPage: Int = 8
    ): List<GitHubRelease> {
        return runCatching {
            val rawHost = domain.trim().ifBlank { "https://gitlab.com" }
            val host = (if (rawHost.startsWith("http://") || rawHost.startsWith("https://")) rawHost else "https://$rawHost").trimEnd('/')
            val encodedProject = ownerRepo.trim('/').encodeURLParameter()
            val url = "$host/api/v4/projects/$encodedProject/releases?per_page=$perPage"
            val resp = client.get(url) { header("User-Agent", "LumoStore-App") }
            if (!resp.status.isOk()) return emptyList()
            val list: List<GitLabReleaseDto> = resp.body()
            list.map { rel ->
                val assets = rel.assets.links.map { link ->
                    val dl = link.directAssetUrl.ifBlank { link.url }
                    GitHubAsset(name = link.name.ifBlank { dl.substringAfterLast('/') }, downloadUrl = dl)
                }
                GitHubRelease(
                    tagName = rel.tagName,
                    name = rel.name,
                    body = rel.description,
                    publishedAt = rel.releasedAt,
                    assets = assets
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getGitLabLatestRelease(
        ownerRepo: String,
        domain: String = "https://gitlab.com"
    ): GitHubRelease? = getGitLabReleases(ownerRepo, domain, perPage = 1).firstOrNull()

    suspend fun getCodebergReleases(
        ownerRepo: String,
        limit: Int = 8
    ): List<GitHubRelease> {
        return runCatching {
            val parts = ownerRepo.trim('/').split("/")
            if (parts.size < 2) return emptyList()
            val url = "https://codeberg.org/api/v1/repos/${parts[0]}/${parts[1]}/releases?limit=$limit"
            val resp = client.get(url) { header("User-Agent", "LumoStore-App") }
            if (!resp.status.isOk()) return emptyList()
            val list: List<CodebergReleaseDto> = resp.body()
            list.map { rel ->
                GitHubRelease(
                    tagName = rel.tagName,
                    name = rel.name,
                    body = rel.body,
                    htmlUrl = rel.htmlUrl,
                    publishedAt = rel.publishedAt,
                    assets = rel.assets.map {
                        GitHubAsset(
                            name = it.name,
                            size = it.size,
                            downloadUrl = it.downloadUrl,
                            downloadCount = it.downloadCount
                        )
                    }
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getCodebergLatestRelease(ownerRepo: String): GitHubRelease? =
        getCodebergReleases(ownerRepo, limit = 1).firstOrNull()

    suspend fun fetchCatalogRaw(url: String): String? {
        val timestamp = System.currentTimeMillis()
        val primary = runCatching {
            val resp = client.get("$url?t=$timestamp") {
                header("User-Agent", "LumoStore-App")
            }
            if (resp.status.isOk()) {
                val txt = resp.bodyAsText()
                if (txt.isNotBlank() && !txt.trimStart().startsWith("<")) txt else null
            } else null
        }.getOrNull()
        if (primary != null) return primary

        // Fallback to jsDelivr CDN when raw.githubusercontent.com is unreachable or throttled
        val cdnUrl = rawGithubToJsDelivr(url)
        if (cdnUrl != null) {
            return runCatching {
                val resp = client.get("$cdnUrl?t=$timestamp") {
                    header("User-Agent", "LumoStore-App")
                }
                if (resp.status.isOk()) {
                    val txt = resp.bodyAsText()
                    if (txt.isNotBlank() && !txt.trimStart().startsWith("<")) txt else null
                } else null
            }.getOrNull()
        }
        return null
    }

    private fun rawGithubToJsDelivr(rawUrl: String): String? {
        val m = Regex("""^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""")
            .find(rawUrl.substringBefore("?").trim()) ?: return null
        val owner = m.groupValues[1]
        val repo = m.groupValues[2]
        val branch = m.groupValues[3]
        val path = m.groupValues[4]
        return "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
    }

    // ---------- LIVE GITHUB DISCOVERY & SEARCH (KOMI-STYLE) ----------

    suspend fun fetchGitHubDiscoverFeed(
        mode: GitHubFeedMode,
        userToken: String? = null
    ): List<GitHubRepoSummary> {
        val token = userToken?.trim()?.ifBlank { null }
        val q = when (mode) {
            GitHubFeedMode.TRENDING -> "topic:android stars:>150"
            GitHubFeedMode.RECENTLY_UPDATED -> "topic:android stars:>30"
            GitHubFeedMode.NEW_RELEASES -> "android apk stars:>25"
        }.encodeURLParameter()
        val sort = when (mode) {
            GitHubFeedMode.TRENDING -> "stars"
            GitHubFeedMode.RECENTLY_UPDATED, GitHubFeedMode.NEW_RELEASES -> "updated"
        }
        val url = "https://api.github.com/search/repositories?q=$q&sort=$sort&order=desc&per_page=20"
        val (resp, _) = tryGet(url, token)
        if (!resp.status.isOk()) {
            checkRateLimitSilent(resp.status, resp.headers, token)
            return emptyList()
        }
        return runCatching { resp.body<GitHubSearchResponse>().items }.getOrDefault(emptyList())
    }

    suspend fun searchGitHubRepos(
        query: String,
        userToken: String? = null
    ): List<GitHubRepoSummary> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        val token = userToken?.trim()?.ifBlank { null }
        val q = "$clean android in:name,description,topics".encodeURLParameter()
        val url = "https://api.github.com/search/repositories?q=$q&sort=stars&order=desc&per_page=20"
        val (resp, _) = tryGet(url, token)
        if (!resp.status.isOk()) {
            checkRateLimitSilent(resp.status, resp.headers, token)
            return emptyList()
        }
        return runCatching { resp.body<GitHubSearchResponse>().items }.getOrDefault(emptyList())
    }

    suspend fun fetchDeveloperProfile(
        username: String,
        userToken: String? = null
    ): DeveloperProfileData? {
        val cleanUser = username.trim().removePrefix("@")
        if (cleanUser.isBlank()) return null
        val token = userToken?.trim()?.ifBlank { null }
        val userUrl = "https://api.github.com/users/$cleanUser"
        val (uResp, _) = tryGet(userUrl, token)
        if (!uResp.status.isOk()) {
            checkRateLimitSilent(uResp.status, uResp.headers, token)
            return null
        }

        val profile = runCatching { uResp.body<GitHubUserProfile>() }.getOrNull() ?: return null
        val reposUrl = "https://api.github.com/users/$cleanUser/repos?sort=updated&per_page=30"
        val (rResp, _) = tryGet(reposUrl, token)
        val repos = if (rResp.status.isOk()) {
            runCatching { rResp.body<List<GitHubRepoSummary>>() }
                .getOrDefault(emptyList())
                .sortedByDescending { it.stargazersCount }
        } else emptyList()

        return DeveloperProfileData(user = profile, repos = repos)
    }

    private fun checkRateLimitSilent(status: HttpStatusCode, headers: io.ktor.http.Headers, token: String?) {
        val remaining = headers["x-ratelimit-remaining"]?.toIntOrNull() ?: -1
        if ((status == HttpStatusCode.Forbidden || status == HttpStatusCode.TooManyRequests) && remaining == 0 && token.isNullOrBlank()) {
            unauthRateLimitedUntilMs = System.currentTimeMillis() + 15L * 60_000L
        }
    }

    // ---------- AUTO-FETCH REPO INFO ----------

    @Serializable
    private data class RepoApiData(
        val name: String = "",
        @SerialName("full_name") val fullName: String = "",
        val description: String? = null,
        val owner: OwnerApiData = OwnerApiData(),
        @SerialName("html_url") val htmlUrl: String = "",
        @SerialName("stargazers_count") val stargazersCount: Int = 0,
        val homepage: String? = null,
        val topics: List<String> = emptyList(),
        val license: LicenseApiData? = null,
        @SerialName("default_branch") val defaultBranch: String = "main"
    )

    @Serializable
    private data class LicenseApiData(
        @SerialName("spdx_id") val spdxId: String? = null,
        val name: String = ""
    )

    @Serializable
    private data class OwnerApiData(
        val login: String = "",
        val name: String? = null,
        @SerialName("avatar_url") val avatarUrl: String = ""
    )

    @Serializable
    private data class GitLabProjectDto(
        val name: String = "",
        val description: String? = null,
        @SerialName("path_with_namespace") val pathWithNamespace: String = "",
        @SerialName("web_url") val webUrl: String = "",
        @SerialName("avatar_url") val avatarUrl: String? = null,
        @SerialName("star_count") val starCount: Int = 0,
        val topics: List<String> = emptyList(),
        @SerialName("default_branch") val defaultBranch: String = "main",
        val namespace: GitLabNamespaceDto = GitLabNamespaceDto()
    )

    @Serializable
    private data class GitLabNamespaceDto(
        val name: String = "",
        val path: String = ""
    )

    @Serializable
    private data class CodebergRepoDto(
        val name: String = "",
        @SerialName("full_name") val fullName: String = "",
        val description: String? = null,
        @SerialName("html_url") val htmlUrl: String = "",
        @SerialName("stars_count") val starsCount: Int = 0,
        val website: String? = null,
        @SerialName("default_branch") val defaultBranch: String = "main",
        val owner: CodebergOwnerDto = CodebergOwnerDto()
    )

    @Serializable
    private data class CodebergOwnerDto(
        val login: String = "",
        @SerialName("full_name") val fullName: String? = null,
        @SerialName("avatar_url") val avatarUrl: String = ""
    )

    @Serializable
    private data class GitTreeResponseDto(
        val tree: List<GitTreeEntryDto> = emptyList()
    )

    @Serializable
    private data class GitTreeEntryDto(
        val path: String = "",
        val type: String = ""
    )

    private data class ReadmeParsedData(
        val summary: String = "",
        val logoUrl: String = "",
        val screenshots: List<String> = emptyList(),
        val bannerUrl: String = "",
        val donateUrl: String = ""
    )

    data class ReadmeMediaResult(
        val logoUrl: String = "",
        val screenshots: List<String> = emptyList(),
        val bannerUrl: String = ""
    )

    fun formatRepoDisplayName(rawName: String): String {
        val clean = rawName.trim()
        if (clean.isBlank()) return ""
        return if (clean.contains("-") || clean.contains("_")) {
            clean.split(Regex("[-_]+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { part ->
                    part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString() }
                }
        } else {
            clean.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString() }
        }
    }

    fun deriveTagline(description: String, fallbackName: String = ""): String {
        val clean = description.replace(Regex("\\s+"), " ").trim()
        if (clean.isBlank()) {
            return if (fallbackName.isNotBlank()) "Open-source Android app · $fallbackName" else ""
        }
        val firstSentence = clean.split(Regex("(?<=[.!?])\\s+")).firstOrNull()?.trim().orEmpty().ifBlank { clean }
        if (firstSentence.length <= 76) return firstSentence.trimEnd('.')
        val cut = firstSentence.take(73)
        val lastSpace = cut.lastIndexOf(' ')
        return (if (lastSpace > 24) cut.substring(0, lastSpace) else cut).trimEnd(',', '.', ';', ':') + "…"
    }

    fun extractReadmeMedia(markdown: String, rawBaseUrl: String): ReadmeMediaResult {
        if (markdown.isBlank()) return ReadmeMediaResult()
        val cleanBase = rawBaseUrl.trimEnd('/')
        val mdImg = Regex("""!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
        val htmlImg = Regex("""<img[^>]+src=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)

        val candidates = mutableListOf<Pair<String, String>>() // alt/hint to url
        mdImg.findAll(markdown).forEach { m ->
            candidates += m.groupValues[1] to m.groupValues[2]
        }
        htmlImg.findAll(markdown).forEach { m ->
            val tag = m.value
            val alt = Regex("""alt=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.getOrNull(1).orEmpty()
            candidates += alt to m.groupValues[1]
        }

        val badgeOrMetaHosts = listOf(
            "shields.io", "badgen.net", "codecov.io", "travis-ci.", "circleci.com",
            "github.com/sponsors", "buymeacoffee.com", "ko-fi.com", "liberapay.com",
            "opencollective.com", "star-history.com", "komarev.com", "hits.seeyoufarm",
            "visitor-badge", "f-droid.org/badge", "play.google.com/intl", "img.shields.io",
            "get-it-on-lumo-store", "available-on-lumo-store", "/badges/"
        )

        var logoUrl = ""
        var banner = ""
        val shots = LinkedHashSet<String>()

        for ((alt, rawRef) in candidates) {
            val trimmed = rawRef.trim().removePrefix("<").removeSuffix(">")
            if (trimmed.isBlank() || trimmed.startsWith("data:", ignoreCase = true)) continue

            val resolved = when {
                trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                cleanBase.isNotBlank() -> "$cleanBase/${trimmed.removePrefix("./").removePrefix("/")}"
                else -> continue
            }

            val normalized = normalizeImageUrl(resolved)
            val lower = normalized.lowercase()
            val pathOnly = lower.substringBefore("?").substringBefore("#")
            val filename = pathOnly.substringAfterLast('/')

            if (pathOnly.endsWith(".svg") || pathOnly.endsWith(".gif")) continue
            if (badgeOrMetaHosts.any { lower.contains(it) }) continue
            if (lower.contains("/workflows/") || lower.contains("/actions/") || lower.contains("badge")) continue

            val hasImageExt = pathOnly.endsWith(".png") || pathOnly.endsWith(".jpg") ||
                pathOnly.endsWith(".jpeg") || pathOnly.endsWith(".webp")
            if (!hasImageExt && !lower.contains("githubusercontent.com") && !lower.contains("cloudinary.com") && !lower.contains("imgur.com")) {
                continue
            }

            val isOwnerAvatar = Regex("""^https?://github\.com/[^/]+\.png$""", RegexOption.IGNORE_CASE).matches(pathOnly) ||
                lower.contains("avatars.githubusercontent.com")
            if (isOwnerAvatar) continue

            val hint = "${alt.lowercase()} $filename"
            val isLogoFile = filename.contains("logo") ||
                filename.contains("icon") ||
                filename.contains("ic_launcher") ||
                (alt.lowercase().let { it.contains("logo") || it.contains("app icon") } && pathOnly.endsWith(".png"))

            if (isLogoFile) {
                if (logoUrl.isBlank() && (pathOnly.endsWith(".png") || pathOnly.endsWith(".webp"))) {
                    logoUrl = normalized
                }
                continue
            }

            if (banner.isBlank() && (hint.contains("banner") || hint.contains("hero") || hint.contains("cover") || hint.contains("header"))) {
                banner = normalized
            } else if (shots.size < 8) {
                shots.add(normalized)
            }
        }
        return ReadmeMediaResult(logoUrl = logoUrl, screenshots = shots.toList(), bannerUrl = banner)
    }

    fun extractReadmeScreenshots(markdown: String, rawBaseUrl: String): Pair<List<String>, String> {
        val parsed = extractReadmeMedia(markdown, rawBaseUrl)
        return parsed.screenshots to parsed.bannerUrl
    }

    fun selectLogoAndScreenshotsFromTreePaths(
        paths: List<String>,
        rawBaseUrl: String
    ): Pair<String, List<String>> {
        val cleanBase = rawBaseUrl.trimEnd('/')
        if (cleanBase.isBlank() || paths.isEmpty()) return "" to emptyList()

        val ignoredPathSegments = listOf(
            "/badges/", "/badge/", "mipmap-mdpi/", "mipmap-hdpi/", "mipmap-ldpi/",
            "drawable-ldpi/", "drawable-mdpi/", "/test/", "/androidtest/", "ic_stat_", "ic_action_"
        )

        val pngAndImages = paths.filter { p ->
            val lower = p.lowercase()
            val isImg = lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
            isImg && ignoredPathSegments.none { lower.contains(it) }
        }

        val logoCandidates = pngAndImages.mapNotNull { path ->
            val lower = path.lowercase()
            val file = lower.substringAfterLast('/')
            if (!lower.endsWith(".png") && !lower.endsWith(".webp")) return@mapNotNull null
            val score = when {
                file == "ic_launcher-playstore.png" -> 120
                file == "logo.png" || file == "app_logo.png" -> 115
                file == "icon.png" || file == "app_icon.png" -> 110
                file.contains("logo") && lower.contains("asset") -> 105
                file.contains("logo") -> 95
                file.contains("icon") && lower.contains("fastlane") -> 92
                file.contains("icon") && (lower.contains("asset") || lower.contains("metadata") || lower.contains("art")) -> 88
                file == "ic_launcher.png" && lower.contains("xxxhdpi") -> 80
                file.contains("icon") && !file.startsWith("ic_menu") && !file.startsWith("ic_notif") -> 70
                else -> 0
            }
            if (score > 0) path to score else null
        }.sortedByDescending { it.second }

        val logoUrl = logoCandidates.firstOrNull()?.first?.let { "$cleanBase/${it.trimStart('/')}" }.orEmpty()

        val screenshotCandidates = pngAndImages.filter { path ->
            val lower = path.lowercase()
            val file = lower.substringAfterLast('/')
            val isShotFolder = lower.contains("screenshot") ||
                lower.contains("phonescreenshots") ||
                lower.contains("tabletstuff") ||
                lower.contains("/preview") ||
                lower.contains("/demo")
            val isShotFile = file.contains("screenshot") || file.contains("screen_") || file.startsWith("shot")
            val isNotLogo = !file.contains("logo") && !file.contains("ic_launcher") && file != "icon.png" && !file.contains("banner")
            (isShotFolder || isShotFile) && isNotLogo
        }.distinct().take(8).map { "$cleanBase/${it.trimStart('/')}" }

        return logoUrl to screenshotCandidates
    }

    private suspend fun scanGitHubTreeMedia(owner: String, repo: String, branch: String): Pair<String, List<String>> {
        val treeUrl = "https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1"
        val fromTree = runCatching {
            val (resp, _) = tryGet(treeUrl, null)
            if (!resp.status.isOk()) return@runCatching null
            val dto = resp.body<GitTreeResponseDto>()
            val blobPaths = dto.tree.filter { it.type == "blob" }.map { it.path }
            selectLogoAndScreenshotsFromTreePaths(blobPaths, "https://raw.githubusercontent.com/$owner/$repo/$branch")
        }.getOrNull()
        if (fromTree != null && (fromTree.first.isNotBlank() || fromTree.second.isNotEmpty())) {
            return fromTree
        }
        val probedLogo = probeCommonLogoPaths("https://raw.githubusercontent.com/$owner/$repo/$branch")
        return probedLogo to emptyList()
    }

    private suspend fun probeCommonLogoPaths(rawBaseUrl: String): String {
        val cleanBase = rawBaseUrl.trimEnd('/')
        val common = listOf(
            "assets/ic_lumo_logo.png",
            "assets/logo.png",
            "assets/icon.png",
            "logo.png",
            "icon.png",
            "app_icon.png",
            "app/src/main/ic_launcher-playstore.png",
            "fastlane/metadata/android/en-US/images/icon.png",
            "metadata/en-US/images/icon.png",
            "images/logo.png",
            "images/icon.png",
            "art/logo.png",
            "art/icon.png"
        )
        return coroutineScope {
            val checks = common.map { rel ->
                async {
                    val url = "$cleanBase/$rel"
                    val ok = runCatching {
                        val resp = client.head(url) { header("User-Agent", "LumoStore-App") }
                        resp.status.isOk()
                    }.getOrDefault(false)
                    if (ok) url else null
                }
            }
            checks.mapNotNull { it.await() }.firstOrNull().orEmpty()
        }
    }

    fun extractDonateUrl(markdown: String): String {
        if (markdown.isBlank()) return ""
        val patterns = listOf(
            Regex("""https?://github\.com/sponsors/[A-Za-z0-9_.-]+"""),
            Regex("""https?://(?:www\.)?ko-fi\.com/[A-Za-z0-9_.-]+"""),
            Regex("""https?://(?:www\.)?buymeacoffee\.com/[A-Za-z0-9_.-]+"""),
            Regex("""https?://liberapay\.com/[A-Za-z0-9_.-]+"""),
            Regex("""https?://opencollective\.com/[A-Za-z0-9_.-]+""")
        )
        for (p in patterns) {
            val match = p.find(markdown)?.value
            if (!match.isNullOrBlank()) return match
        }
        return ""
    }

    private fun extractFirstParagraphFromReadme(markdown: String): String {
        if (markdown.isBlank()) return ""
        val lines = markdown.lines()
        val buf = mutableListOf<String>()
        for (raw in lines) {
            val line = raw.trim()
            if (line.isBlank()) {
                if (buf.isNotEmpty()) break
                continue
            }
            if (line.startsWith("#") || line.startsWith("<") || line.startsWith("![") ||
                line.startsWith("[![") || line.startsWith("---") || line.startsWith("```")) {
                if (buf.isNotEmpty()) break
                continue
            }
            val plain = line
                .replace(Regex("""\[([^\]]+)\]\([^)]+\)"""), "$1")
                .replace(Regex("""[`*_~]"""), "")
                .trim()
            if (plain.length >= 18) buf.add(plain)
            if (buf.sumOf { it.length } >= 220) break
        }
        return buf.joinToString(" ").take(280).trim()
    }

    private suspend fun fetchReadmeParsed(rawReadmeUrls: List<String>, rawBaseUrl: String): ReadmeParsedData {
        for (url in rawReadmeUrls) {
            val txt = runCatching {
                val resp = client.get(url) { header("User-Agent", "LumoStore-App") }
                if (resp.status.isOk()) resp.bodyAsText() else ""
            }.getOrDefault("")
            if (txt.isNotBlank() && !txt.trimStart().startsWith("<!DOCTYPE", ignoreCase = true)) {
                val media = extractReadmeMedia(txt, rawBaseUrl)
                return ReadmeParsedData(
                    summary = extractFirstParagraphFromReadme(txt),
                    logoUrl = media.logoUrl,
                    screenshots = media.screenshots,
                    bannerUrl = media.bannerUrl,
                    donateUrl = extractDonateUrl(txt)
                )
            }
        }
        return ReadmeParsedData()
    }

    private fun pickBestReleaseAsset(release: GitHubRelease?): Triple<String, String, String> {
        if (release == null) return Triple("", "", "")
        val version = release.tagName.ifBlank { release.name }.trim()
        val apks = release.assets.filter { isInstallableAsset(it.name) }
        val preferred = apks.firstOrNull {
            val lower = it.name.lowercase()
            lower.contains("arm64") || lower.contains("aarch64")
        } ?: apks.firstOrNull { it.name.lowercase().contains("universal") }
            ?: apks.firstOrNull()
        val dlUrl = preferred?.downloadUrl.orEmpty()
        val sizeStr = formatAssetSize(preferred?.size ?: 0L)
        return Triple(version, dlUrl, sizeStr)
    }

    private fun formatAssetSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
    }

    suspend fun fetchGitLabRepoInfo(inputUrl: String, customDomain: String = ""): RepoInfo? {
        return runCatching {
            val clean = inputUrl.trim().removeSuffix("/").removeSuffix(".git")
            val uri = java.net.URI(if (clean.startsWith("http")) clean else "https://gitlab.com/$clean")
            val rawHost = customDomain.trim().ifBlank { "${uri.scheme ?: "https"}://${uri.host ?: "gitlab.com"}" }
            val host = (if (rawHost.startsWith("http://") || rawHost.startsWith("https://")) rawHost else "https://$rawHost").trimEnd('/')
            val projectPath = uri.path.trim('/').substringBefore("/-/")
            if (!projectPath.contains("/")) return null
            val encoded = projectPath.encodeURLParameter()
            val resp = client.get("$host/api/v4/projects/$encoded") { header("User-Agent", "LumoStore-App") }
            if (!resp.status.isOk()) return null
            val dto: GitLabProjectDto = resp.body()
            val branch = dto.defaultBranch.ifBlank { "main" }
            val resolvedPath = dto.pathWithNamespace.ifBlank { projectPath }
            val rawBase = "$host/$resolvedPath/-/raw/$branch"

            val (latestRel, readme, probedLogo) = coroutineScope {
                val relDef = async { getGitLabLatestRelease(resolvedPath, host) }
                val readmeDef = async {
                    fetchReadmeParsed(
                        listOf("$rawBase/README.md", "$rawBase/readme.md"),
                        rawBase
                    )
                }
                val logoDef = async { probeCommonLogoPaths(rawBase) }
                Triple(relDef.await(), readmeDef.await(), logoDef.await())
            }
            val (latestVer, latestDl, latestSz) = pickBestReleaseAsset(latestRel)
            val desc = dto.description?.trim().orEmpty().ifBlank { readme.summary }
            val displayName = formatRepoDisplayName(dto.name.ifBlank { projectPath.substringAfterLast("/") })
            val detectedLogo = readme.logoUrl.ifBlank { probedLogo }.ifBlank { dto.avatarUrl.orEmpty() }

            RepoInfo(
                owner = dto.namespace.path.ifBlank { projectPath.substringBefore("/") },
                repoName = displayName,
                githubRepo = resolvedPath,
                description = desc,
                suggestedTagline = deriveTagline(desc, displayName),
                authorName = dto.namespace.name.ifBlank { projectPath.substringBefore("/") },
                suggestedIconUrl = detectedLogo,
                developerAvatarUrl = dto.avatarUrl.orEmpty(),
                suggestedCategory = guessCategory(desc, dto.name, dto.topics),
                stars = dto.starCount,
                websiteUrl = dto.webUrl,
                donateUrl = readme.donateUrl,
                topics = dto.topics.take(5),
                latestVersion = latestVer,
                latestDownloadUrl = latestDl,
                latestSize = latestSz,
                latestReleaseNotes = latestRel?.body?.trim().orEmpty(),
                suggestedScreenshots = readme.screenshots,
                suggestedBannerUrl = readme.bannerUrl
            )
        }.getOrNull()
    }

    suspend fun fetchCodebergRepoInfo(inputUrl: String): RepoInfo? {
        return runCatching {
            val clean = inputUrl.trim().removeSuffix("/").removeSuffix(".git")
                .removePrefix("https://codeberg.org/")
                .removePrefix("http://codeberg.org/")
                .substringBefore("/releases")
                .trim('/')
            val parts = clean.split("/")
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1]
            val resp = client.get("https://codeberg.org/api/v1/repos/$owner/$repo") {
                header("User-Agent", "LumoStore-App")
            }
            if (!resp.status.isOk()) return null
            val dto: CodebergRepoDto = resp.body()
            val branch = dto.defaultBranch.ifBlank { "main" }
            val rawBase = "https://codeberg.org/$owner/$repo/raw/branch/$branch"

            val (latestRel, readme, probedLogo) = coroutineScope {
                val relDef = async { getCodebergLatestRelease("$owner/$repo") }
                val readmeDef = async {
                    fetchReadmeParsed(
                        listOf("$rawBase/README.md", "$rawBase/readme.md"),
                        rawBase
                    )
                }
                val logoDef = async { probeCommonLogoPaths(rawBase) }
                Triple(relDef.await(), readmeDef.await(), logoDef.await())
            }
            val (latestVer, latestDl, latestSz) = pickBestReleaseAsset(latestRel)
            val desc = dto.description?.trim().orEmpty().ifBlank { readme.summary }
            val displayName = formatRepoDisplayName(dto.name.ifBlank { repo })
            val detectedLogo = readme.logoUrl.ifBlank { probedLogo }

            RepoInfo(
                owner = owner,
                repoName = displayName,
                githubRepo = "$owner/$repo",
                description = desc,
                suggestedTagline = deriveTagline(desc, displayName),
                authorName = dto.owner.fullName?.takeIf { it.isNotBlank() } ?: dto.owner.login.ifBlank { owner },
                suggestedIconUrl = detectedLogo,
                developerAvatarUrl = dto.owner.avatarUrl,
                suggestedCategory = guessCategory(desc, dto.name),
                stars = dto.starsCount,
                websiteUrl = dto.website.orEmpty(),
                donateUrl = readme.donateUrl,
                latestVersion = latestVer,
                latestDownloadUrl = latestDl,
                latestSize = latestSz,
                latestReleaseNotes = latestRel?.body?.trim().orEmpty(),
                suggestedScreenshots = readme.screenshots,
                suggestedBannerUrl = readme.bannerUrl
            )
        }.getOrNull()
    }

    suspend fun fetchRepoInfo(repoUrl: String, userToken: String? = null): RepoInfo? {
        val cleanRepo = normalizeGithubRepo(repoUrl)
        if (!cleanRepo.contains("/")) return null

        val parts = cleanRepo.split("/")
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]

        val token = userToken?.trim()?.ifBlank { null }
        var repoData: RepoApiData? = null
        if (token != null || System.currentTimeMillis() >= unauthRateLimitedUntilMs) {
            try {
                val repoApiUrl = "https://api.github.com/repos/$owner/$repo"
                val (resp, _) = tryGet(repoApiUrl, token)
                checkRateLimitSilent(resp.status, resp.headers, token)
                if (resp.status.isOk()) {
                    repoData = runCatching { resp.body<RepoApiData>() }.getOrNull()
                }
            } catch (_: Exception) {
            }
        }

        val branch = repoData?.defaultBranch?.ifBlank { "main" } ?: "main"
        val rawBase = "https://raw.githubusercontent.com/$owner/$repo/$branch"

        val (packageName, latestRel, readme, treeMedia) = coroutineScope {
            val pkgDef = async { detectPackageName(owner, repo, branch) }
            val relDef = async { getLatestRelease(owner, repo, userToken) }
            val readmeDef = async {
                fetchReadmeParsed(
                    listOf(
                        "$rawBase/README.md",
                        "$rawBase/readme.md",
                        "https://raw.githubusercontent.com/$owner/$repo/master/README.md"
                    ),
                    rawBase
                )
            }
            val treeDef = async { scanGitHubTreeMedia(owner, repo, branch) }
            listOf(pkgDef.await(), relDef.await(), readmeDef.await(), treeDef.await())
        }
        val pkg = packageName as String
        val rel = latestRel as GitHubRelease?
        val parsedReadme = readme as ReadmeParsedData
        @Suppress("UNCHECKED_CAST")
        val typedTreeMedia = treeMedia as Pair<String, List<String>>
        val (treeLogo, treeShots) = typedTreeMedia

        val (latestVer, latestDl, latestSz) = pickBestReleaseAsset(rel)
        val mergedScreenshots = (parsedReadme.screenshots + treeShots).distinct().take(8)
        val detectedLogoUrl = parsedReadme.logoUrl.ifBlank { treeLogo }

        if (repoData == null) {
            val htmlDesc = runCatching {
                val html = client.get("https://github.com/$owner/$repo") {
                    header("User-Agent", "LumoStore-App")
                }.bodyAsText()
                Regex("""<meta\s+(?:name|property)="(?:description|og:description)"\s+content="([^"]*)"""")
                    .find(html)?.groupValues?.getOrNull(1)?.let(::unescapeHtml).orEmpty()
            }.getOrDefault("")
            val resolvedDesc = htmlDesc.ifBlank { parsedReadme.summary }.ifBlank { "$repo on GitHub" }
            val displayName = formatRepoDisplayName(repo)
            return RepoInfo(
                owner = owner,
                repoName = displayName,
                githubRepo = "$owner/$repo",
                description = resolvedDesc,
                suggestedTagline = deriveTagline(resolvedDesc, displayName),
                authorName = owner,
                packageName = pkg,
                suggestedIconUrl = detectedLogoUrl,
                developerAvatarUrl = "https://github.com/$owner.png",
                suggestedCategory = guessCategory(resolvedDesc, repo),
                donateUrl = parsedReadme.donateUrl,
                latestVersion = latestVer,
                latestDownloadUrl = latestDl,
                latestSize = latestSz,
                latestReleaseNotes = rel?.body?.trim().orEmpty(),
                suggestedScreenshots = mergedScreenshots,
                suggestedBannerUrl = parsedReadme.bannerUrl
            )
        }

        val resolvedDesc = repoData.description?.trim().orEmpty().ifBlank { parsedReadme.summary }
        val rawTitle = repoData.name.ifBlank { repo }
        val displayName = formatRepoDisplayName(rawTitle)
        val category = guessCategory(resolvedDesc, rawTitle, repoData.topics)

        return RepoInfo(
            owner = owner,
            repoName = displayName,
            githubRepo = "$owner/$repo",
            description = resolvedDesc,
            suggestedTagline = deriveTagline(resolvedDesc, displayName),
            authorName = repoData.owner.name?.takeIf { it.isNotBlank() } ?: owner,
            packageName = pkg,
            suggestedIconUrl = detectedLogoUrl,
            developerAvatarUrl = repoData.owner.avatarUrl.ifBlank { "https://github.com/$owner.png" },
            suggestedCategory = category,
            stars = repoData.stargazersCount,
            license = repoData.license?.spdxId?.takeIf { it != "NOASSERTION" } ?: "",
            websiteUrl = repoData.homepage?.trim()?.takeIf { it.startsWith("http") } ?: "",
            donateUrl = parsedReadme.donateUrl,
            topics = repoData.topics.take(5),
            latestVersion = latestVer,
            latestDownloadUrl = latestDl,
            latestSize = latestSz,
            latestReleaseNotes = rel?.body?.trim().orEmpty(),
            suggestedScreenshots = mergedScreenshots,
            suggestedBannerUrl = parsedReadme.bannerUrl
        )
    }

    private suspend fun detectPackageName(owner: String, repo: String, preferredBranch: String = "main"): String {
        val paths = listOf(
            "app/build.gradle.kts",
            "app/build.gradle",
            "composeApp/build.gradle.kts",
            "androidApp/build.gradle.kts",
            "mobile/build.gradle.kts",
            "app/src/main/AndroidManifest.xml",
            "build.gradle.kts",
            "build.gradle"
        )
        val branches = listOf(preferredBranch, "main", "master").distinct()

        for (branch in branches) {
            for (path in paths) {
                val url = "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
                try {
                    val resp = client.get(url) {
                        header("User-Agent", "LumoStore-App")
                    }
                    if (!resp.status.isOk()) continue
                    val text = resp.bodyAsText()

                    val kts = Regex("""applicationId\s*=\s*["']([a-zA-Z][a-zA-Z0-9_.]+)["']""").find(text)
                    if (kts != null) return kts.groupValues[1]

                    val groovy = Regex("""applicationId\s+["']([a-zA-Z][a-zA-Z0-9_.]+)["']""").find(text)
                    if (groovy != null) return groovy.groupValues[1]

                    val ns = Regex("""namespace\s*(?:=)?\s*["']([a-zA-Z][a-zA-Z0-9_.]+)["']""").find(text)
                    if (ns != null) return ns.groupValues[1]

                    if (path.endsWith("AndroidManifest.xml")) {
                        val pkgAttr = Regex("""package\s*=\s*["']([a-zA-Z][a-zA-Z0-9_.]+)["']""").find(text)
                        if (pkgAttr != null) return pkgAttr.groupValues[1]
                    }
                } catch (_: Exception) {
                    // try next path
                }
            }
        }
        return ""
    }

    private fun guessCategory(
        description: String,
        repoName: String,
        topics: List<String> = emptyList()
    ): String {
        val text = "$description $repoName ${topics.joinToString(" ")}".lowercase()
        return when {
            text.contains("game") -> "Games"
            text.contains("music") || text.contains("player") || text.contains("video") ||
                    text.contains("audio") || text.contains("media") -> "Media"
            text.contains("learn") || text.contains("course") || text.contains("study") ||
                    text.contains("education") -> "Educational"
            text.contains("note") || text.contains("todo") || text.contains("task") ||
                    text.contains("calendar") -> "Productivity"
            text.contains("chat") || text.contains("social") || text.contains("message") -> "Social"
            text.contains("tool") || text.contains("utility") -> "Tools"
            text.contains("develop") || text.contains("code") || text.contains("git") -> "Developer"
            else -> "Utility"
        }
    }

    fun parseCatalog(jsonString: String): List<CatalogItem> {
        return try {
            val items: List<CatalogItem> = jsonParser.decodeFromString(jsonString)
            items.map { item ->
                val cleanDl = item.downloadUrl.trim().takeIf {
                    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                }.orEmpty()
                item.copy(
                    id = item.id.ifBlank { item.name.lowercase().replace(Regex("[^a-z0-9]"), "") },
                    icon = ImageHostValidator.normalizeUrl(item.icon),
                    screenshots = item.screenshots.map { ImageHostValidator.normalizeUrl(it) },
                    bannerUrl = ImageHostValidator.normalizeUrl(item.bannerUrl),
                    developerAvatarUrl = ImageHostValidator.normalizeUrl(item.developerAvatarUrl),
                    promoImageUrl = ImageHostValidator.normalizeUrl(item.promoImageUrl),
                    downloadUrl = cleanDl,
                    githubRepo = normalizeGithubRepo(item.githubRepo),
                    repoUrl = normalizeRepoUrl(item.repoUrl, item.githubRepo)
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("LumoStore", "parseCatalog error: ${e.message}")
            emptyList()
        }
    }

    fun encodeCatalogSubmissionJson(item: CatalogItem): String {
        return prettyJson.encodeToString(listOf(item))
    }

    fun encodeCatalogEntryJson(item: CatalogItem): String {
        return prettyJson.encodeToString(item)
    }
}
