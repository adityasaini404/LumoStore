package com.lumo.store.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Decentralized Git over Nostr (NIP-34) & gitworkshop.dev client.
 *
 * Supports:
 * - https://gitworkshop.dev/r/<naddr1...>
 * - https://gitworkshop.dev/<npub-or-nip05>/<repo>
 * - nostr://<naddr1...> or nostr://<npub-or-nip05>/<repo>
 * - Bare naddr1... coordinates
 *
 * Queries Kind 30617 (Repository Announcement), NIP-94/Blossom file releases (Kind 1063 / 30063),
 * and mirror clone endpoints (Codeberg / GitLab / GitHub / gitworkshop.dev) so GitHub outages
 * never stop app discovery or release installation.
 */
object GitWorkshopApi {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    val DEFAULT_RELAYS = listOf(
        "wss://relay.ngit.dev",
        "wss://gitnostr.com",
        "wss://relay.damus.io",
        "wss://nos.lol"
    )

    data class NostrRepoPointer(
        val identifier: String,
        val pubkeyHex: String = "",
        val relays: List<String> = emptyList(),
        val kind: Int = 30617,
        val canonicalPath: String = "",
        val webUrl: String = ""
    )

    data class NostrEvent(
        val id: String = "",
        val pubkey: String = "",
        val createdAt: Long = 0L,
        val kind: Int = 0,
        val tags: List<List<String>> = emptyList(),
        val content: String = ""
    )

    // ---------------- BECH32 & NIP-19 TLV DECODER ----------------

    private const val BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"

    internal fun decodeBech32Data(bech: String): Pair<String, ByteArray>? {
        val clean = bech.trim().lowercase()
        val pos = clean.lastIndexOf('1')
        if (pos < 1 || pos + 7 > clean.length) return null
        val hrp = clean.substring(0, pos)
        val dataPart = clean.substring(pos + 1)
        val values = IntArray(dataPart.length)
        for (i in dataPart.indices) {
            val idx = BECH32_CHARSET.indexOf(dataPart[i])
            if (idx == -1) return null
            values[i] = idx
        }
        // Strip 6-char checksum & convert 5-bit -> 8-bit
        val payload5Bit = values.copyOfRange(0, values.size - 6)
        val bytes = convertBits5To8(payload5Bit) ?: return null
        return hrp to bytes
    }

    private fun convertBits5To8(data: IntArray): ByteArray? {
        var acc = 0
        var bits = 0
        val out = mutableListOf<Byte>()
        for (v in data) {
            if (v < 0 || v > 31) return null
            acc = (acc shl 5) or v
            bits += 5
            while (bits >= 8) {
                bits -= 8
                out.add(((acc shr bits) and 0xFF).toByte())
            }
        }
        if (bits >= 5 || ((acc shl (8 - bits)) and 0xFF) != 0) {
            // Allow trailing zero padding bits cleanly
            if (bits >= 5) return null
        }
        return out.toByteArray()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    fun decodeNpubToHex(npub: String): String? {
        val (hrp, bytes) = decodeBech32Data(npub) ?: return null
        if (hrp != "npub" || bytes.size != 32) return null
        return bytes.toHex()
    }

    fun decodeNaddr(naddr: String): NostrRepoPointer? {
        val (hrp, bytes) = decodeBech32Data(naddr) ?: return null
        if (hrp != "naddr") return null

        var identifier = ""
        val relays = mutableListOf<String>()
        var pubkeyHex = ""
        var kind = 30617

        var i = 0
        while (i + 2 <= bytes.size) {
            val t = bytes[i].toInt() and 0xFF
            val len = bytes[i + 1].toInt() and 0xFF
            i += 2
            if (i + len > bytes.size) break
            val slice = bytes.copyOfRange(i, i + len)
            i += len
            when (t) {
                0 -> identifier = slice.decodeToString()
                1 -> {
                    val r = slice.decodeToString().trim()
                    if (r.startsWith("ws://") || r.startsWith("wss://")) relays += r
                }
                2 -> if (slice.size == 32) pubkeyHex = slice.toHex()
                3 -> if (slice.size == 4) {
                    kind = ((slice[0].toInt() and 0xFF) shl 24) or
                            ((slice[1].toInt() and 0xFF) shl 16) or
                            ((slice[2].toInt() and 0xFF) shl 8) or
                            (slice[3].toInt() and 0xFF)
                }
            }
        }
        if (identifier.isBlank() && pubkeyHex.isBlank()) return null
        return NostrRepoPointer(
            identifier = identifier,
            pubkeyHex = pubkeyHex,
            relays = relays.distinct(),
            kind = kind,
            canonicalPath = "r/${naddr.trim()}",
            webUrl = "https://gitworkshop.dev/r/${naddr.trim()}"
        )
    }

    // ---------------- URL & TARGET PARSING ----------------

    fun parseTarget(rawInput: String): NostrRepoPointer? {
        val trimmed = rawInput.trim().removeSuffix("/").removeSuffix(".git")
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()

        // Extract bare naddr1... from nostr://naddr1..., gitworkshop.dev/r/naddr1..., or plain naddr1...
        val naddrMatch = Regex("(naddr1[023456789acdefghjklmnpqrstuvwxyz]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (naddrMatch != null) {
            decodeNaddr(naddrMatch.groupValues[1])?.let { return it }
        }

        val cleanedPath = when {
            lower.startsWith("nostr://") -> trimmed.substringAfter("://").trim('/')
            lower.contains("gitworkshop.dev/") -> trimmed.substringAfter("gitworkshop.dev/").trim('/')
            !lower.startsWith("http://") && !lower.startsWith("https://") && trimmed.contains("/") -> trimmed.trim('/')
            else -> return null
        }
        val segments = cleanedPath.split("/").filter { it.isNotBlank() }
        if (segments.isEmpty()) return null

        val ownerPart: String
        val repoPart: String
        if (segments.size >= 3 && (segments[1].startsWith("wss") || segments[1].contains("."))) {
            // nostr://<owner>/<relay-hint>/<repo>
            ownerPart = segments[0]
            repoPart = segments[2]
        } else if (segments.size >= 2) {
            ownerPart = segments[0]
            repoPart = segments[1]
        } else {
            return null
        }

        val pubkeyHex = when {
            ownerPart.lowercase().startsWith("npub1") -> decodeNpubToHex(ownerPart).orEmpty()
            ownerPart.matches(Regex("[0-9a-fA-F]{64}")) -> ownerPart.lowercase()
            else -> ""
        }

        return NostrRepoPointer(
            identifier = repoPart,
            pubkeyHex = pubkeyHex,
            relays = emptyList(),
            canonicalPath = "$ownerPart/$repoPart",
            webUrl = "https://gitworkshop.dev/$ownerPart/$repoPart"
        )
    }

    private suspend fun resolveNip05IfNeeded(ownerSegment: String): String = withContext(Dispatchers.IO) {
        if (ownerSegment.matches(Regex("[0-9a-fA-F]{64}"))) return@withContext ownerSegment.lowercase()
        if (ownerSegment.lowercase().startsWith("npub1")) return@withContext decodeNpubToHex(ownerSegment).orEmpty()
        if (!ownerSegment.contains(".") && !ownerSegment.contains("@")) return@withContext ""

        val (name, domain) = if ("@" in ownerSegment) {
            ownerSegment.substringBefore("@") to ownerSegment.substringAfter("@")
        } else {
            "_" to ownerSegment
        }
        runCatching {
            val req = Request.Builder()
                .url("https://$domain/.well-known/nostr.json?name=${java.net.URLEncoder.encode(name, "UTF-8")}")
                .header("User-Agent", "LumoStore-App")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val body = resp.body?.string().orEmpty()
                val names = json.parseToJsonElement(body).jsonObject["names"]?.jsonObject ?: return@use ""
                names[name]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 64 }.orEmpty()
            }
        }.getOrDefault("")
    }

    // ---------------- NOSTR RELAY WEBSOCKET QUERY ----------------

    private suspend fun queryRelay(relayUrl: String, filterJson: String): List<NostrEvent> = withContext(Dispatchers.IO) {
        val result = CompletableDeferred<List<NostrEvent>>()
        val events = mutableListOf<NostrEvent>()
        val subId = "lumo_${System.nanoTime() % 100000}"

        val ws = runCatching {
            val req = Request.Builder().url(relayUrl).build()
            http.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send("[\"REQ\",\"$subId\",$filterJson]")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val arr = json.parseToJsonElement(text).jsonArray
                        val type = arr.getOrNull(0)?.jsonPrimitive?.contentOrNull
                        when (type) {
                            "EVENT" -> {
                                val evObj = arr.getOrNull(2)?.jsonObject ?: return
                                events += parseNostrEvent(evObj)
                            }
                            "EOSE" -> {
                                webSocket.send("[\"CLOSE\",\"$subId\"]")
                                webSocket.close(1000, "EOSE")
                                if (!result.isCompleted) result.complete(events.toList())
                            }
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!result.isCompleted) result.complete(events.toList())
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!result.isCompleted) result.complete(events.toList())
                }
            })
        }.getOrNull()

        val collected = withTimeoutOrNull(4200L) { result.await() } ?: events.toList()
        runCatching { ws?.cancel() }
        collected
    }

    private fun parseNostrEvent(obj: JsonObject): NostrEvent {
        val tags = (obj["tags"] as? JsonArray).orEmpty().map { tagEl ->
            (tagEl as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }
        }
        return NostrEvent(
            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            pubkey = obj["pubkey"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L,
            kind = obj["kind"]?.jsonPrimitive?.intOrNull ?: 0,
            tags = tags,
            content = obj["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
        )
    }

    private suspend fun fetchNip34Event(pointer: NostrRepoPointer): NostrEvent? {
        var pubHex = pointer.pubkeyHex
        if (pubHex.isBlank() && pointer.canonicalPath.contains("/") && !pointer.canonicalPath.startsWith("r/")) {
            val ownerSeg = pointer.canonicalPath.substringBefore("/")
            pubHex = resolveNip05IfNeeded(ownerSeg)
        }

        val filter = buildString {
            append("{\"kinds\":[30617]")
            if (pubHex.isNotBlank()) append(",\"authors\":[\"$pubHex\"]")
            if (pointer.identifier.isNotBlank()) append(",\"#d\":[\"${pointer.identifier}\"]")
            append(",\"limit\":3}")
        }
        val relays = (pointer.relays + DEFAULT_RELAYS).distinct().take(4)
        for (relay in relays) {
            val found = queryRelay(relay, filter)
            if (found.isNotEmpty()) {
                return found.maxByOrNull { it.createdAt }
            }
        }
        return null
    }

    private fun extractTagValues(event: NostrEvent, key: String): List<String> =
        event.tags.filter { it.firstOrNull() == key }.flatMap { it.drop(1) }.filter { it.isNotBlank() }

    private fun extractFirstTag(event: NostrEvent, key: String): String =
        event.tags.firstOrNull { it.firstOrNull() == key }?.getOrNull(1).orEmpty()

    // ---------------- PUBLIC METADATA & RELEASE RESOLVERS ----------------

    suspend fun fetchRepoInfo(inputUrl: String): RepoInfo? = withContext(Dispatchers.IO) {
        val pointer = parseTarget(inputUrl) ?: return@withContext null
        val ev = fetchNip34Event(pointer)

        val name = ev?.let { extractFirstTag(it, "name") }.orEmpty()
            .ifBlank { pointer.identifier.ifBlank { "Nostr Repository" } }
        val desc = ev?.let { extractFirstTag(it, "description") }.orEmpty()
            .ifBlank { ev?.content?.take(300).orEmpty() }
            .ifBlank { "Decentralized Git repository on Nostr (NIP-34)" }
        val webLinks = ev?.let { extractTagValues(it, "web") }.orEmpty()
        val cloneLinks = ev?.let { extractTagValues(it, "clone") }.orEmpty()
        val imageUrl = ev?.let { extractFirstTag(it, "image").ifBlank { extractFirstTag(it, "icon") } }.orEmpty()
        val owner = pointer.canonicalPath.substringBefore("/").ifBlank { ev?.pubkey?.take(12).orEmpty() }

        // If the NIP-34 event didn't respond, also try reading OpenGraph metadata from gitworkshop.dev page
        if (ev == null) {
            val pageMeta = fetchPageMeta(pointer.webUrl)
            if (pageMeta != null) return@withContext pageMeta.copy(githubRepo = pointer.canonicalPath)
        }

        RepoInfo(
            owner = owner,
            repoName = name,
            githubRepo = pointer.canonicalPath,
            description = desc,
            authorName = owner.removePrefix("npub1").take(14).let { if (owner.startsWith("npub1")) "npub1$it…" else owner },
            suggestedIconUrl = imageUrl,
            suggestedCategory = guessNostrCategory(desc, name),
            websiteUrl = webLinks.firstOrNull() ?: pointer.webUrl,
            topics = cloneLinks.take(2)
        )
    }

    private suspend fun fetchPageMeta(url: String): RepoInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "LumoStore-App").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty()
                val title = Regex("<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1)
                    ?: Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
                    ?: return@use null
                val desc = Regex("<meta[^>]+(?:name|property)=[\"'](?:og:)?description[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1).orEmpty()
                RepoInfo(
                    repoName = title.substringBefore(" - ").substringBefore(" | ").trim(),
                    description = desc.ifBlank { "Decentralized Nostr Git repository" },
                    websiteUrl = url,
                    suggestedCategory = guessNostrCategory(desc, title)
                )
            }
        }.getOrNull()
    }

    suspend fun getReleases(inputUrl: String): List<GitHubRelease> = withContext(Dispatchers.IO) {
        val pointer = parseTarget(inputUrl) ?: return@withContext emptyList()
        val ev = fetchNip34Event(pointer)
        val cloneLinks = ev?.let { extractTagValues(it, "clone") }.orEmpty()
        val webLinks = ev?.let { extractTagValues(it, "web") }.orEmpty()
        val pubHex = ev?.pubkey ?: pointer.pubkeyHex
        val dTag = pointer.identifier

        val releases = mutableListOf<GitHubRelease>()

        // 1. Check mirrored Codeberg / Forgejo / GitLab / GitHub clone URLs listed inside the decentralized NIP-34 announcement
        for (link in cloneLinks + webLinks) {
            val clean = link.removeSuffix(".git").trimEnd('/')
            when {
                clean.contains("codeberg.org/", ignoreCase = true) -> {
                    val repo = clean.substringAfter("codeberg.org/").trim('/')
                    releases += GitHubApi.getCodebergReleases(repo, limit = 8)
                }
                clean.contains("gitlab.com/", ignoreCase = true) -> {
                    val repo = clean.substringAfter("gitlab.com/").trim('/')
                    releases += GitHubApi.getGitLabReleases(repo, perPage = 8)
                }
                clean.contains("github.com/", ignoreCase = true) -> {
                    val repo = GitHubApi.normalizeGithubRepo(clean)
                    val parts = repo.split("/")
                    if (parts.size >= 2) {
                        runCatching { releases += GitHubApi.getReleases(parts[0], parts[1], null, perPage = 8) }
                    }
                }
            }
            if (releases.isNotEmpty()) break
        }

        // 2. Check Nostr NIP-94 / NIP-34 release file metadata events (kind 1063 / 30063) for direct .apk URLs
        if (releases.isEmpty() && pubHex.isNotBlank()) {
            val fileFilter = "{\"kinds\":[1063,30063],\"authors\":[\"$pubHex\"],\"limit\":12}"
            val relays = (pointer.relays + DEFAULT_RELAYS).distinct().take(3)
            for (relay in relays) {
                val fileEvents = queryRelay(relay, fileFilter)
                val apkAssets = fileEvents.mapNotNull { fe ->
                    val url = extractFirstTag(fe, "url")
                    if (url.isBlank() || (!GitHubApi.isInstallableAsset(url) && !url.contains(".apk", ignoreCase = true))) {
                        null
                    } else {
                        val size = extractFirstTag(fe, "size").toLongOrNull() ?: 0L
                        val filename = url.substringAfterLast('/').substringBefore('?').ifBlank { "$dTag.apk" }
                        GitHubAsset(name = filename, size = size, downloadUrl = url)
                    }
                }
                if (apkAssets.isNotEmpty()) {
                    releases += GitHubRelease(
                        tagName = "nostr-${fileEvents.first().createdAt}",
                        name = "$dTag (Nostr Blossom / NIP-94)",
                        body = fileEvents.firstOrNull()?.content.orEmpty().ifBlank { "Decentralized release via Nostr relay." },
                        htmlUrl = pointer.webUrl,
                        assets = apkAssets
                    )
                    break
                }
            }
        }

        releases
    }

    suspend fun getLatestRelease(inputUrl: String): GitHubRelease? = getReleases(inputUrl).firstOrNull()

    private fun guessNostrCategory(desc: String, name: String): String {
        val text = "$desc $name".lowercase()
        return when {
            "git" in text || "code" in text || "nostr" in text -> "Developer"
            "chat" in text || "social" in text || "relay" in text -> "Social"
            "note" in text || "task" in text -> "Productivity"
            "music" in text || "video" in text || "media" in text -> "Media"
            else -> "Tools"
        }
    }
}
