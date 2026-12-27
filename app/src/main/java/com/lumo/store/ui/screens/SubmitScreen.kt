package com.lumo.store.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import com.lumo.store.data.AppInfo
import com.lumo.store.data.CatalogItem
import com.lumo.store.data.GitHubApi
import com.lumo.store.data.ImageHostValidator
import com.lumo.store.data.ImageValidationResult
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.TrackedReposManager
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.LumoAmbientBackground
import com.lumo.store.ui.components.LumoDeveloperBadgeStudio
import com.lumo.store.ui.components.LumoSurfaceCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object SubmitFormHelper {
    fun buildMissingFields(
        sourceType: String,
        name: String,
        repoUrl: String,
        githubRepo: String,
        gitlabRepo: String,
        codebergRepo: String,
        nostrRepo: String = "",
        downloadUrl: String,
        websiteUrl: String
    ): List<String> = buildList {
        if (name.isBlank()) add("App Name")
        when (sourceType) {
            "GitHub" -> if (githubRepo.isBlank() && repoUrl.isBlank() && downloadUrl.isBlank()) add("GitHub Repo or APK URL")
            "GitLab" -> if (gitlabRepo.isBlank() && repoUrl.isBlank() && downloadUrl.isBlank()) add("GitLab Project or APK URL")
            "Codeberg" -> if (codebergRepo.isBlank() && repoUrl.isBlank() && downloadUrl.isBlank()) add("Codeberg Repo or APK URL")
            "Website / APK" -> if (downloadUrl.isBlank() && websiteUrl.isBlank() && repoUrl.isBlank()) add("APK Download URL or Website")
        }
    }

    fun buildCatalogItem(
        sourceType: String,
        repoUrl: String,
        name: String,
        tagline: String,
        description: String,
        author: String,
        githubRepo: String,
        gitlabRepo: String,
        gitlabDomain: String,
        codebergRepo: String,
        nostrRepo: String,
        category: String,
        packageName: String,
        screenshots: List<String>,
        downloadUrl: String,
        license: String,
        websiteUrl: String,
        appVersion: String,
        iconUrl: String,
        bannerUrl: String = "",
        developerAvatarUrl: String = "",
        promoImageUrl: String = "",
        tags: List<String> = emptyList(),
        donateUrl: String = ""
    ): CatalogItem {
        val rawGh = githubRepo.ifBlank { if (sourceType == "GitHub") repoUrl else "" }
        val cleanGithub = if (rawGh.isNotBlank()) GitHubApi.normalizeGithubRepo(rawGh) else ""

        val rawGl = gitlabRepo.ifBlank { if (sourceType == "GitLab") repoUrl else "" }
        val (detectedGlHost, cleanGitlab) = TrackedReposManager.parseGitLabInput(rawGl, gitlabDomain)
        val effectiveGlHost = if (rawGl.contains("://") && detectedGlHost.isNotBlank()) {
            detectedGlHost
        } else {
            gitlabDomain.ifBlank { detectedGlHost }
        }
        val cleanGitlabDomain = TrackedReposManager.normalizeDomainHost(effectiveGlHost, detectedGlHost)

        val rawCb = codebergRepo.ifBlank { if (sourceType == "Codeberg") repoUrl else "" }
        val cleanCodeberg = TrackedReposManager.normalizeCodebergRepo(rawCb)

        val cleanDownload = downloadUrl.trim().ifBlank {
            if (sourceType == "Website / APK" && repoUrl.trim().lowercase().let {
                    it.startsWith("http") && (it.substringBefore("?").endsWith(".apk") || it.substringBefore("?").endsWith(".apks"))
                }
            ) repoUrl.trim() else ""
        }
        val cleanWebsite = websiteUrl.trim().ifBlank {
            if (sourceType == "Website / APK" && cleanDownload.isBlank() && repoUrl.trim().startsWith("http")) {
                repoUrl.trim()
            } else ""
        }

        val resolvedRepoUrl = when (sourceType) {
            "GitLab" -> if (cleanGitlab.isNotBlank()) "https://$cleanGitlabDomain/$cleanGitlab" else cleanWebsite
            "Codeberg" -> if (cleanCodeberg.isNotBlank()) "https://codeberg.org/$cleanCodeberg" else cleanWebsite
            "Website / APK" -> cleanWebsite.ifBlank { cleanDownload }
            else -> if (cleanGithub.isNotBlank()) "https://github.com/$cleanGithub" else ""
        }

        // App icon URL is strictly developer-provided; never auto-substituted with GitHub owner avatar.
        val developerProvidedIcon = GitHubApi.normalizeImageUrl(iconUrl)

        val finalName = name.trim()
        val finalDesc = description.trim().ifBlank { "$finalName Android app via $sourceType." }
        val finalAuthor = author.trim().ifBlank {
            when (sourceType) {
                "GitHub" -> cleanGithub.substringBefore("/", "Community")
                "GitLab" -> cleanGitlab.substringBefore("/", "Community")
                "Codeberg" -> cleanCodeberg.substringBefore("/", "Community")
                else -> "Independent Developer"
            }
        }

        return CatalogItem(
            name = finalName,
            id = finalName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app${System.currentTimeMillis() % 10000}" },
            tagline = tagline.trim(),
            description = finalDesc,
            icon = developerProvidedIcon,
            repoUrl = resolvedRepoUrl,
            githubRepo = if (sourceType == "GitHub") cleanGithub else "",
            gitlabRepo = if (sourceType == "GitLab") cleanGitlab else "",
            gitlabDomain = if (sourceType == "GitLab" && cleanGitlabDomain != "gitlab.com") cleanGitlabDomain else "",
            codebergRepo = if (sourceType == "Codeberg") cleanCodeberg else "",
            nostrRepo = "",
            category = category.trim().ifBlank { "Utility" },
            author = finalAuthor,
            packageName = packageName.trim(),
            screenshots = screenshots.map { ImageHostValidator.normalizeUrl(it) },
            bannerUrl = ImageHostValidator.normalizeUrl(bannerUrl),
            developerAvatarUrl = ImageHostValidator.normalizeUrl(developerAvatarUrl),
            promoImageUrl = ImageHostValidator.normalizeUrl(promoImageUrl),
            downloadUrl = cleanDownload,
            tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            license = license.trim(),
            websiteUrl = cleanWebsite,
            donateUrl = donateUrl.trim(),
            version = appVersion.trim()
        )
    }

    data class GitHubIssuePayload(
        val title: String,
        val body: String,
        val entryJson: String,
        val issueUrl: String
    )

    fun buildGitHubIssuePayload(item: CatalogItem, sourceType: String): GitHubIssuePayload {
        val baseUrl = "https://github.com/adityasaini404/lumo-store-apps/issues/new"
        val title = "App Submission ($sourceType): ${item.name}"

        fun formatBody(entryItem: CatalogItem, jsonBlock: String): String {
            val sourceUrl = entryItem.repoUrl.ifBlank { entryItem.downloadUrl.ifBlank { entryItem.websiteUrl } }
            return buildString {
                appendLine("### Lumo Store App Submission")
                appendLine()
                appendLine("| Field | Value |")
                appendLine("| :--- | :--- |")
                appendLine("| **App Name** | ${entryItem.name} |")
                appendLine("| **ID** | `${entryItem.id}` |")
                appendLine("| **Source** | $sourceType |")
                appendLine("| **Repository / URL** | ${sourceUrl.ifBlank { "—" }} |")
                appendLine("| **Category** | ${entryItem.category.ifBlank { "Utility" }} |")
                appendLine("| **Developer** | ${entryItem.author.ifBlank { "—" }} |")
                appendLine("| **Package ID** | ${entryItem.packageName.ifBlank { "Auto" }} |")
                appendLine("| **Icon URL** | ${entryItem.icon.ifBlank { "—" }} |")
                if (entryItem.version.isNotBlank()) appendLine("| **Version** | ${entryItem.version} |")
                if (entryItem.license.isNotBlank()) appendLine("| **License** | ${entryItem.license} |")
                appendLine()
                appendLine("### Catalog Entry (`apps.json`)")
                appendLine()
                appendLine("```json")
                appendLine(jsonBlock)
                appendLine("```")
            }.trimEnd()
        }

        val fullJson = GitHubApi.encodeCatalogEntryJson(item)

        // Ensure the GET URL stays safely within GitHub's ~7.8 KB query limit so
        // the summary table and ready-to-copy apps.json object always auto-populate.
        val candidates = listOf(
            item,
            item.copy(
                description = item.description.take(420),
                screenshots = item.screenshots.take(4),
                tags = item.tags.take(5)
            ),
            item.copy(
                tagline = item.tagline.take(100),
                description = item.description.take(240),
                screenshots = item.screenshots.take(2),
                tags = emptyList(),
                bannerUrl = "",
                promoImageUrl = ""
            )
        )

        var chosenBody = formatBody(item, fullJson)
        var chosenUrl = ""
        fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        for (candidate in candidates) {
            val candidateJson = GitHubApi.encodeCatalogEntryJson(candidate)
            val body = formatBody(candidate, candidateJson)
            val url = "$baseUrl?title=${encodeQuery(title)}&labels=app-submission&body=${encodeQuery(body)}"
            chosenBody = body
            chosenUrl = url
            if (url.length <= 7200) break
        }

        return GitHubIssuePayload(
            title = title,
            body = chosenBody,
            entryJson = fullJson,
            issueUrl = chosenUrl
        )
    }
}

private data class AutoFilledSnapshot(
    val name: String = "",
    val tagline: String = "",
    val description: String = "",
    val author: String = "",
    val iconUrl: String = "",
    val packageName: String = "",
    val license: String = "",
    val websiteUrl: String = "",
    val donateUrl: String = "",
    val appVersion: String = "",
    val downloadUrl: String = "",
    val developerAvatarUrl: String = "",
    val bannerUrl: String = "",
    val category: String = "",
    val screenshots: List<String> = emptyList(),
    val tags: List<String> = emptyList()
)

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubmitScreen(
    initialIsMod: Boolean = false,
    onAddToLibrary: (suspend (CatalogItem) -> Result<AppInfo>)? = null,
    onAddedOpenApp: ((AppInfo) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme

    var sourceType by remember { mutableStateOf("GitHub") }
    var repoUrl by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var githubRepo by remember { mutableStateOf("") }
    var gitlabRepo by remember { mutableStateOf("") }
    var gitlabDomain by remember { mutableStateOf("gitlab.com") }
    var codebergRepo by remember { mutableStateOf("") }
    var nostrRepo by remember { mutableStateOf("") }
    var downloadUrl by remember { mutableStateOf("") }
    var appVersion by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var iconUrl by remember { mutableStateOf("") }
    var bannerUrl by remember { mutableStateOf("") }
    var developerAvatarUrl by remember { mutableStateOf("") }
    var promoImageUrl by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Utility") }
    var license by remember { mutableStateOf("") }
    var websiteUrl by remember { mutableStateOf("") }
    var donateUrl by remember { mutableStateOf("") }
    var releaseNotesPreview by remember { mutableStateOf("") }

    var newTagInput by remember { mutableStateOf("") }
    val tagsList = remember { mutableStateListOf<String>() }

    var newScreenshotUrl by remember { mutableStateOf("") }
    val screenshotsList = remember { mutableStateListOf<String>() }
    var lastAuto by remember { mutableStateOf(AutoFilledSnapshot()) }

    // Optional Upload Host Config (ImgBB / Cloudinary unsigned preset)
    var showUploadConfig by remember { mutableStateOf(false) }
    var imgBbKeyInput by remember { mutableStateOf(StorePreferences.getImgBbKey(context)) }
    var cloudNameInput by remember { mutableStateOf(StorePreferences.getCloudinaryCloud(context)) }
    var cloudPresetInput by remember { mutableStateOf(StorePreferences.getCloudinaryPreset(context)) }
    var activeUploadTarget by remember { mutableStateOf("icon") }
    var isUploadingImage by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingImage = true
            val res = ImageHostValidator.uploadImageUri(context, pickedUri)
            isUploadingImage = false
            res.onSuccess { uploadedUrl ->
                when (activeUploadTarget) {
                    "icon" -> iconUrl = uploadedUrl
                    "banner" -> bannerUrl = uploadedUrl
                    "avatar" -> developerAvatarUrl = uploadedUrl
                    "promo" -> promoImageUrl = uploadedUrl
                    "screenshot" -> if (uploadedUrl !in screenshotsList) screenshotsList.add(uploadedUrl)
                }
                Toast.makeText(context, "Image uploaded & linked!", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Upload failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    var showPublishSheet by remember { mutableStateOf(false) }
    var validationBanner by remember { mutableStateOf<String?>(null) }
    var isAddingToLibrary by remember { mutableStateOf(false) }

    var isFetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var fetchSuccess by remember { mutableStateOf(false) }
    var detectedStars by remember { mutableIntStateOf(0) }
    var lastFetchedKey by remember { mutableStateOf("") }
    var fetchJob by remember { mutableStateOf<Job?>(null) }

    val categoriesList = listOf(
        "Utility", "Tools", "Productivity", "Media", "Developer",
        "Games", "Social", "Educational", "Art"
    )

    fun shouldAutoReplace(current: String, previousAuto: String): Boolean =
        current.isBlank() || (previousAuto.isNotBlank() && current == previousAuto)

    fun applyLocalUrlFallback(trimmed: String) {
        if (trimmed.isBlank()) return
        when (sourceType) {
            "GitHub" -> {
                val clean = GitHubApi.normalizeGithubRepo(trimmed)
                if (clean.contains("/")) {
                    githubRepo = clean
                    val owner = clean.substringBefore("/")
                    val repo = clean.substringAfter("/")
                    val formatted = GitHubApi.formatRepoDisplayName(repo)
                    if (shouldAutoReplace(name, lastAuto.name)) name = formatted
                    if (shouldAutoReplace(author, lastAuto.author)) author = owner
                    if (shouldAutoReplace(developerAvatarUrl, lastAuto.developerAvatarUrl)) {
                        developerAvatarUrl = "https://github.com/$owner.png"
                    }
                    // Intentionally keep iconUrl manual so developer adds app's own logo URL
                }
            }
            "GitLab" -> {
                val (host, clean) = TrackedReposManager.parseGitLabInput(trimmed, gitlabDomain)
                if (host.isNotBlank()) gitlabDomain = host
                if (clean.contains("/")) {
                    gitlabRepo = clean
                    val owner = clean.substringBefore("/")
                    val repo = clean.substringAfterLast("/")
                    val formatted = GitHubApi.formatRepoDisplayName(repo)
                    if (shouldAutoReplace(name, lastAuto.name)) name = formatted
                    if (shouldAutoReplace(author, lastAuto.author)) author = owner
                }
            }
            "Codeberg" -> {
                val clean = TrackedReposManager.normalizeCodebergRepo(trimmed)
                if (clean.contains("/")) {
                    codebergRepo = clean
                    val owner = clean.substringBefore("/")
                    val repo = clean.substringAfter("/")
                    val formatted = GitHubApi.formatRepoDisplayName(repo)
                    if (shouldAutoReplace(name, lastAuto.name)) name = formatted
                    if (shouldAutoReplace(author, lastAuto.author)) author = owner
                }
            }
            "Website / APK" -> {
                if (trimmed.startsWith("http", ignoreCase = true)) {
                    val lower = trimmed.substringBefore("?").lowercase()
                    if ((lower.endsWith(".apk") || lower.endsWith(".apks")) && shouldAutoReplace(downloadUrl, lastAuto.downloadUrl)) {
                        downloadUrl = trimmed
                    } else if (shouldAutoReplace(websiteUrl, lastAuto.websiteUrl)) {
                        websiteUrl = trimmed
                    }
                    val filePart = trimmed.substringAfterLast("/").substringBefore("?").substringBeforeLast(".")
                    if (shouldAutoReplace(name, lastAuto.name) && filePart.isNotBlank() && !filePart.contains(".com", ignoreCase = true)) {
                        name = GitHubApi.formatRepoDisplayName(filePart)
                    }
                }
            }
        }
    }

    fun readClipboardText(): String {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        }.getOrDefault("")
    }

    fun activeSourceInput(): String {
        return repoUrl.trim().ifBlank {
            when (sourceType) {
                "GitHub" -> githubRepo.trim()
                "GitLab" -> gitlabRepo.trim()
                "Codeberg" -> codebergRepo.trim()
                else -> downloadUrl.trim().ifBlank { websiteUrl.trim() }
            }
        }
    }

    fun triggerAutoFill(force: Boolean = false) {
        val trimmed = activeSourceInput()
        if (sourceType == "Website / APK") {
            applyLocalUrlFallback(trimmed)
            return
        }
        if (trimmed.length < 4 || !trimmed.contains("/")) {
            if (force) fetchError = "Enter a valid repository URL or owner/repo"
            return
        }
        val cacheKey = "$sourceType|$gitlabDomain|$trimmed"
        if (!force && cacheKey == lastFetchedKey) return

        applyLocalUrlFallback(trimmed)

        fetchJob?.cancel()
        fetchJob = scope.launch {
            if (!force) {
                val quickUrl = trimmed.startsWith("http", ignoreCase = true) || trimmed.count { it == '/' } == 1
                delay(if (quickUrl) 320 else 600)
            }
            isFetching = true
            fetchError = null
            fetchSuccess = false

            try {
                val info = when (sourceType) {
                    "GitHub" -> GitHubApi.fetchRepoInfo(trimmed, null)
                    "GitLab" -> GitHubApi.fetchGitLabRepoInfo(trimmed, gitlabDomain.trim())
                    "Codeberg" -> GitHubApi.fetchCodebergRepoInfo(trimmed)
                    else -> null
                }

                if (info == null) {
                    fetchError = "Offline/fallback filled basics — review details below"
                } else {
                    val prev = lastAuto
                    val nextName = info.repoName.ifBlank { name }
                    val nextDesc = info.description.ifBlank { "$nextName is an open-source Android app." }
                    val nextTagline = info.suggestedTagline.ifBlank { GitHubApi.deriveTagline(nextDesc, nextName) }
                    val nextAuthor = info.authorName.ifBlank { info.owner }
                    val nextCategory = info.suggestedCategory.ifBlank { "Utility" }

                    if (nextName.isNotBlank() && shouldAutoReplace(name, prev.name)) name = nextName
                    if (nextTagline.isNotBlank() && shouldAutoReplace(tagline, prev.tagline)) tagline = nextTagline
                    if (nextDesc.isNotBlank() && shouldAutoReplace(description, prev.description)) description = nextDesc
                    if (nextAuthor.isNotBlank() && shouldAutoReplace(author, prev.author)) author = nextAuthor

                    when (sourceType) {
                        "GitHub" -> githubRepo = info.githubRepo
                        "GitLab" -> gitlabRepo = info.githubRepo
                        "Codeberg" -> codebergRepo = info.githubRepo
                    }

                    // Auto-fill app icon only from repo/README logo/icon PNGs (never from owner profile avatar); developer can always override
                    if (info.suggestedIconUrl.isNotBlank() && shouldAutoReplace(iconUrl, prev.iconUrl)) {
                        iconUrl = info.suggestedIconUrl
                    }
                    if (info.developerAvatarUrl.isNotBlank() && shouldAutoReplace(developerAvatarUrl, prev.developerAvatarUrl)) {
                        developerAvatarUrl = info.developerAvatarUrl
                    }
                    if (info.packageName.isNotBlank() && shouldAutoReplace(packageName, prev.packageName)) {
                        packageName = info.packageName
                    }
                    if (nextCategory.isNotBlank() && (category == "Utility" || category == prev.category)) {
                        category = nextCategory
                    }
                    if (info.license.isNotBlank() && shouldAutoReplace(license, prev.license)) {
                        license = info.license
                    }
                    if (info.websiteUrl.isNotBlank() && shouldAutoReplace(websiteUrl, prev.websiteUrl)) {
                        websiteUrl = info.websiteUrl
                    }
                    if (info.donateUrl.isNotBlank() && shouldAutoReplace(donateUrl, prev.donateUrl)) {
                        donateUrl = info.donateUrl
                    }
                    if (info.latestVersion.isNotBlank() && shouldAutoReplace(appVersion, prev.appVersion)) {
                        appVersion = info.latestVersion
                    }
                    if (info.latestDownloadUrl.isNotBlank() && shouldAutoReplace(downloadUrl, prev.downloadUrl)) {
                        downloadUrl = info.latestDownloadUrl
                    }
                    if (info.suggestedBannerUrl.isNotBlank() && shouldAutoReplace(bannerUrl, prev.bannerUrl)) {
                        bannerUrl = info.suggestedBannerUrl
                    }

                    val existingManualShots = screenshotsList.filterNot { it in prev.screenshots }
                    val mergedShots = (info.suggestedScreenshots + existingManualShots).distinct().take(8)
                    if (mergedShots.isNotEmpty() || screenshotsList.all { it in prev.screenshots }) {
                        screenshotsList.clear()
                        screenshotsList.addAll(mergedShots)
                    }

                    val existingManualTags = tagsList.filterNot { it in prev.tags }
                    val mergedTags = (info.topics + existingManualTags).distinct().take(8)
                    if (mergedTags.isNotEmpty() || tagsList.all { it in prev.tags }) {
                        tagsList.clear()
                        tagsList.addAll(mergedTags)
                    }

                    releaseNotesPreview = info.latestReleaseNotes
                    lastAuto = AutoFilledSnapshot(
                        name = nextName,
                        tagline = nextTagline,
                        description = nextDesc,
                        author = nextAuthor,
                        iconUrl = info.suggestedIconUrl,
                        packageName = info.packageName,
                        license = info.license,
                        websiteUrl = info.websiteUrl,
                        donateUrl = info.donateUrl,
                        appVersion = info.latestVersion,
                        downloadUrl = info.latestDownloadUrl,
                        developerAvatarUrl = info.developerAvatarUrl,
                        bannerUrl = info.suggestedBannerUrl,
                        category = nextCategory,
                        screenshots = info.suggestedScreenshots,
                        tags = info.topics
                    )
                    detectedStars = info.stars
                    lastFetchedKey = cacheKey
                    fetchSuccess = true
                    validationBanner = null
                }
            } catch (e: Exception) {
                fetchError = "Repo metadata unreachable (${e.message ?: "network"}) — basics pre-filled!"
            } finally {
                isFetching = false
            }
        }
    }

    fun applySmartInput(raw: String, immediate: Boolean = false) {
        val detected = TrackedReposManager.detectSourceType(raw)
        if (detected != null && detected != sourceType) {
            sourceType = detected
        }
        when (detected ?: sourceType) {
            "GitHub" -> githubRepo = raw
            "GitLab" -> gitlabRepo = raw
            "Codeberg" -> codebergRepo = raw
            "Website / APK" -> {
                val lower = raw.trim().substringBefore("?").lowercase()
                if (lower.endsWith(".apk") || lower.endsWith(".apks")) downloadUrl = raw
                else websiteUrl = raw
            }
        }
        repoUrl = raw
        validationBanner = null
        if (immediate) triggerAutoFill(force = true)
    }

    LaunchedEffect(repoUrl, sourceType) {
        if (repoUrl.isBlank()) {
            fetchError = null
            fetchSuccess = false
            detectedStars = 0
            lastFetchedKey = ""
        } else {
            triggerAutoFill(force = false)
        }
    }

    fun buildMissingFields(): List<String> = SubmitFormHelper.buildMissingFields(
        sourceType = sourceType,
        name = name,
        repoUrl = repoUrl,
        githubRepo = githubRepo,
        gitlabRepo = gitlabRepo,
        codebergRepo = codebergRepo,
        nostrRepo = nostrRepo,
        downloadUrl = downloadUrl,
        websiteUrl = websiteUrl
    )

    val missingFields = buildMissingFields()
    val requiredFieldsCount = 2
    val filledRatio = ((requiredFieldsCount - missingFields.size).coerceAtLeast(0).toFloat() / requiredFieldsCount.toFloat())
        .coerceIn(0.15f, 1f)

    fun buildCatalogItem(): CatalogItem = SubmitFormHelper.buildCatalogItem(
        sourceType = sourceType,
        repoUrl = repoUrl,
        name = name,
        tagline = tagline,
        description = description,
        author = author,
        githubRepo = githubRepo,
        gitlabRepo = gitlabRepo,
        gitlabDomain = gitlabDomain,
        codebergRepo = codebergRepo,
        nostrRepo = nostrRepo,
        category = category,
        packageName = packageName,
        screenshots = screenshotsList.toList(),
        downloadUrl = downloadUrl,
        license = license,
        websiteUrl = websiteUrl,
        appVersion = appVersion,
        iconUrl = iconUrl,
        bannerUrl = bannerUrl,
        developerAvatarUrl = developerAvatarUrl,
        promoImageUrl = promoImageUrl,
        tags = tagsList.toList(),
        donateUrl = donateUrl
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Submit an App",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground
                    )
                    Text(
                        "GitHub · GitLab · Codeberg · Website / APK",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (missingFields.isEmpty()) colors.primaryContainer else colors.surfaceContainerHigh
                ) {
                    Text(
                        text = if (missingFields.isEmpty()) "Ready ✓" else "${missingFields.size} needed",
                        color = if (missingFields.isEmpty()) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { filledRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 44.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Preview
                item {
                    LivePreviewCard(
                        name = name.ifBlank { "Your App Name" },
                        author = author.ifBlank { "Developer" },
                        category = category.ifBlank { "Utility" },
                        sourceType = sourceType,
                        iconUrl = iconUrl,
                        stars = detectedStars
                    )
                }

                // Source Forge Selector Cards (distinct section per source)
                item {
                    Column {
                        SectionLabel(Icons.Default.Hub, "1. Choose App Source", colors.primary)
                        FormCard {
                            val sourceSpecs = listOf(
                                Triple("GitHub", Icons.Default.Code, Color(0xFF6366F1)),
                                Triple("GitLab", Icons.Outlined.AccountTree, Color(0xFFF97316)),
                                Triple("Codeberg", Icons.Outlined.CloudQueue, Color(0xFF3B82F6)),
                                Triple("Website / APK", Icons.Outlined.Language, Color(0xFF06B6D4))
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                sourceSpecs.forEach { (src, srcIcon, srcAccent) ->
                                    val selected = sourceType == src
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            LumoHaptics.tabSwitch(context)
                                            sourceType = src
                                            repoUrl = when (src) {
                                                "GitHub" -> githubRepo
                                                "GitLab" -> gitlabRepo
                                                "Codeberg" -> codebergRepo
                                                else -> ""
                                            }
                                            fetchError = null
                                            fetchSuccess = false
                                            detectedStars = 0
                                            lastFetchedKey = ""
                                            validationBanner = null
                                        },
                                        leadingIcon = {
                                            Icon(
                                                srcIcon,
                                                contentDescription = null,
                                                tint = if (selected) colors.onPrimaryContainer else srcAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(src, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Separate Dedicated Form Panel for the Selected Source
                item {
                    val sourceAccent = when (sourceType) {
                        "GitHub" -> Color(0xFF6366F1)
                        "GitLab" -> Color(0xFFF97316)
                        "Codeberg" -> Color(0xFF3B82F6)
                        else -> Color(0xFF06B6D4)
                    }
                    Column {
                        SectionLabel(
                            icon = when (sourceType) {
                                "GitLab" -> Icons.Outlined.AccountTree
                                "Codeberg" -> Icons.Outlined.CloudQueue
                                "Website / APK" -> Icons.Outlined.Language
                                else -> Icons.Default.Code
                            },
                            text = "2. $sourceType Setup",
                            color = sourceAccent
                        )
                        LumoSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, accentGlow = sourceAccent) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                when (sourceType) {
                                    "GitHub" -> {
                                        Text(
                                            "Paste a GitHub repo link to auto-fetch metadata, latest release, package ID & screenshots. Add your app's own logo URL below.",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        ForgeInputField(
                                            label = "GitHub Repo URL or owner/repo *",
                                            value = githubRepo,
                                            placeholder = "https://github.com/adityasaini404/LumoStore",
                                            icon = Icons.Default.Code,
                                            accent = sourceAccent,
                                            isFetching = isFetching,
                                            fetchSuccess = fetchSuccess,
                                            onValueChange = { raw -> applySmartInput(raw) },
                                            onPasteClick = {
                                                val clip = readClipboardText()
                                                if (clip.isNotBlank()) applySmartInput(clip, immediate = true)
                                                else Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                            },
                                            onAutoFillClick = { triggerAutoFill(force = true) }
                                        )
                                        QuickSampleRow(
                                            hint = "Example: adityasaini404/LumoStore",
                                            onFillSample = {
                                                applySmartInput("https://github.com/adityasaini404/LumoStore", immediate = true)
                                            }
                                        )
                                        LumoInput("Latest Release Version (Auto-fetched)", appVersion, "v1.0.0", Icons.Default.Tag) { appVersion = it }
                                        LumoInput("Direct .apk Release URL (Auto-fetched)", downloadUrl, "https://.../release.apk", Icons.Default.Download) { downloadUrl = it }
                                        LumoInput("Official Website (Optional)", websiteUrl, "https://...", Icons.Outlined.Language) { websiteUrl = it }
                                    }

                                    "GitLab" -> {
                                        Text(
                                            "Supports gitlab.com and custom self-hosted GitLab instances (e.g. git.f-droid.org). Auto-fills metadata & releases.",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        LumoInput("GitLab Instance Host", gitlabDomain, "gitlab.com", Icons.Outlined.Dns) {
                                            gitlabDomain = it
                                            validationBanner = null
                                        }
                                        ForgeInputField(
                                            label = "GitLab Project URL or group/project *",
                                            value = gitlabRepo,
                                            placeholder = "https://gitlab.com/AuroraOSS/AuroraStore",
                                            icon = Icons.Outlined.AccountTree,
                                            accent = sourceAccent,
                                            isFetching = isFetching,
                                            fetchSuccess = fetchSuccess,
                                            onValueChange = { raw -> applySmartInput(raw) },
                                            onPasteClick = {
                                                val clip = readClipboardText()
                                                if (clip.isNotBlank()) applySmartInput(clip, immediate = true)
                                                else Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                            },
                                            onAutoFillClick = { triggerAutoFill(force = true) }
                                        )
                                        QuickSampleRow(
                                            hint = "Example: AuroraOSS/AuroraStore",
                                            onFillSample = {
                                                gitlabDomain = "gitlab.com"
                                                applySmartInput("https://gitlab.com/AuroraOSS/AuroraStore", immediate = true)
                                            }
                                        )
                                        LumoInput("Latest Release Version (Auto-fetched)", appVersion, "v1.0.0", Icons.Default.Tag) { appVersion = it }
                                        LumoInput("Direct .apk Asset URL (Auto-fetched)", downloadUrl, "https://.../app.apk", Icons.Default.Download) { downloadUrl = it }
                                        LumoInput("Official Website (Optional)", websiteUrl, "https://...", Icons.Outlined.Language) { websiteUrl = it }
                                    }

                                    "Codeberg" -> {
                                        Text(
                                            "Community-hosted Forgejo/Gitea repositories on codeberg.org. Auto-fills metadata & releases.",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        ForgeInputField(
                                            label = "Codeberg Repo URL or owner/repo *",
                                            value = codebergRepo,
                                            placeholder = "https://codeberg.org/Freeyourgadget/Gadgetbridge",
                                            icon = Icons.Outlined.CloudQueue,
                                            accent = sourceAccent,
                                            isFetching = isFetching,
                                            fetchSuccess = fetchSuccess,
                                            onValueChange = { raw -> applySmartInput(raw) },
                                            onPasteClick = {
                                                val clip = readClipboardText()
                                                if (clip.isNotBlank()) applySmartInput(clip, immediate = true)
                                                else Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                            },
                                            onAutoFillClick = { triggerAutoFill(force = true) }
                                        )
                                        QuickSampleRow(
                                            hint = "Example: Freeyourgadget/Gadgetbridge",
                                            onFillSample = {
                                                applySmartInput("https://codeberg.org/Freeyourgadget/Gadgetbridge", immediate = true)
                                            }
                                        )
                                        LumoInput("Latest Release Version (Auto-fetched)", appVersion, "v1.0.0", Icons.Default.Tag) { appVersion = it }
                                        LumoInput("Direct .apk Asset URL (Auto-fetched)", downloadUrl, "https://.../app.apk", Icons.Default.Download) { downloadUrl = it }
                                        LumoInput("Official Website (Optional)", websiteUrl, "https://...", Icons.Outlined.Language) { websiteUrl = it }
                                    }

                                    else -> {
                                        Text(
                                            "Submit an independent app with a direct .apk link and/or official website URL.",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        LumoInput("Direct .apk Download URL *", downloadUrl, "https://example.com/releases/app-v1.apk", Icons.Default.Download) {
                                            downloadUrl = it
                                            validationBanner = null
                                        }
                                        LumoInput("Official Website URL", websiteUrl, "https://example.com", Icons.Outlined.Language) {
                                            websiteUrl = it
                                            validationBanner = null
                                        }
                                        LumoInput("App Version (Optional)", appVersion, "v1.0.0", Icons.Default.Tag) { appVersion = it }
                                    }
                                }

                                if (sourceType != "Website / APK") {
                                    AnimatedVisibility(
                                        visible = fetchError != null || fetchSuccess,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (fetchSuccess) "Auto-fetched from $sourceType! Add your App Logo URL below." else fetchError ?: "",
                                                color = if (fetchSuccess) Color(0xFF10B981) else colors.error,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (fetchSuccess) {
                                                AutoImportSummaryStrip(
                                                    hasVersion = appVersion.isNotBlank(),
                                                    versionLabel = appVersion,
                                                    hasApk = downloadUrl.isNotBlank(),
                                                    hasPackage = packageName.isNotBlank(),
                                                    hasLicense = license.isNotBlank(),
                                                    screenshotsCount = screenshotsList.size,
                                                    hasCustomLogo = iconUrl.isNotBlank()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // App Identity & Category Chips
                item {
                    Column {
                        SectionLabel(Icons.Default.Apps, "3. App Details & Metadata", colors.primary)
                        FormCard {
                            LumoInput("App Name *", name, "e.g. Lumo Notes", Icons.Default.Apps) {
                                name = it
                                validationBanner = null
                            }
                            LumoInput("Short Tagline", tagline, "Fast open-source tool", Icons.AutoMirrored.Filled.ShortText) { tagline = it }
                            LumoInput("Description", description, "What does this app do?", Icons.Default.Description, multiLine = true) { description = it }
                            LumoInput("Developer / Organization", author, "e.g. Aditya Saini", Icons.Default.Person) { author = it }
                            LumoInput("Package Name (Optional)", packageName, "com.example.app", Icons.Default.Android) { packageName = it }
                            LumoInput("License (Optional)", license, "MIT / GPL-3.0", Icons.Outlined.Gavel) { license = it }
                            LumoInput("Donate / Sponsor URL (Optional)", donateUrl, "https://github.com/sponsors/...", Icons.Outlined.VolunteerActivism) { donateUrl = it }

                            Text("Category", color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categoriesList.forEach { cat ->
                                    FilterChip(
                                        selected = category.equals(cat, ignoreCase = true),
                                        onClick = { category = cat },
                                        label = { Text(cat, fontSize = 12.sp) }
                                    )
                                }
                            }

                            Text("Tags (Auto-fetched from topics)", color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newTagInput,
                                    onValueChange = { newTagInput = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("Add tag (e.g. material3, offline)", fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Outlined.Tag, null, tint = colors.primary, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                FilledIconButton(
                                    onClick = {
                                        val cleanTag = newTagInput.trim().lowercase().replace(" ", "-")
                                        if (cleanTag.isNotBlank() && cleanTag !in tagsList) {
                                            tagsList.add(cleanTag)
                                            newTagInput = ""
                                        }
                                    },
                                    enabled = newTagInput.isNotBlank(),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Add, "Add tag")
                                }
                            }
                            if (tagsList.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    tagsList.forEach { tag ->
                                        InputChip(
                                            selected = false,
                                            onClick = { tagsList.remove(tag) },
                                            label = { Text("#$tag", fontSize = 11.sp) },
                                            trailingIcon = { Icon(Icons.Default.Close, "Remove", modifier = Modifier.size(14.dp)) },
                                            shape = CircleShape
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Media (Flexible Developer Image Hosting + Live Previews + Optional Uploader)
                item {
                    fun launchUploadFor(target: String) {
                        if (!ImageHostValidator.hasConfiguredUploadProvider(context)) {
                            showUploadConfig = true
                            Toast.makeText(context, "Add an ImgBB API key or Cloudinary preset to upload directly", Toast.LENGTH_SHORT).show()
                        } else {
                            activeUploadTarget = target
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }

                    Column {
                        SectionLabel(Icons.Default.Image, "4. Developer Media & Hosting", colors.primary, trailing = "Any HTTPS Host")
                        FormCard {
                            Text(
                                "Supports Cloudinary, Imgur, Postimages, ImgBB, ImageKit, Firebase Storage, Supabase Storage, GitHub/GitLab & custom HTTPS (.jpg, .png, .webp).",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showUploadConfig = !showUploadConfig }) {
                                    Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (ImageHostValidator.hasConfiguredUploadProvider(context)) "Upload Host Ready" else "Configure ImgBB / Cloudinary Upload",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (isUploadingImage) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                }
                            }

                            AnimatedVisibility(visible = showUploadConfig) {
                                Surface(
                                    color = colors.surfaceContainerHighest.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Optional Direct Image Upload Keys", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        LumoInput("ImgBB API Key", imgBbKeyInput, "Paste key", Icons.Outlined.Key) {
                                            imgBbKeyInput = it
                                            StorePreferences.setImgBbKey(context, it)
                                        }
                                        LumoInput("Cloudinary Cloud Name", cloudNameInput, "my-cloud", Icons.Outlined.Cloud) {
                                            cloudNameInput = it
                                            StorePreferences.setCloudinaryCloud(context, it)
                                        }
                                        LumoInput("Cloudinary Unsigned Preset", cloudPresetInput, "lumo_unsigned", Icons.Outlined.Tune) {
                                            cloudPresetInput = it
                                            StorePreferences.setCloudinaryPreset(context, it)
                                        }
                                    }
                                }
                            }

                            // 1. App Logo URL (Strictly Developer-Provided)
                            Surface(
                                color = colors.primaryContainer.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "App Logo URL",
                                            color = colors.onSurface,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            color = if (iconUrl.isNotBlank()) Color(0xFF10B981).copy(alpha = 0.18f) else colors.secondaryContainer,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = if (iconUrl.isNotBlank()) "Ready ✓" else "Auto or Manual",
                                                color = if (iconUrl.isNotBlank()) Color(0xFF10B981) else colors.onSecondaryContainer,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "Auto-fetched from repo PNG files named \"logo\" or \"icon\" (never your profile avatar). You can replace or upload a custom logo anytime.",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                    MediaUrlInputWithValidation(
                                        label = "App Logo / Icon URL",
                                        value = iconUrl,
                                        placeholder = "https://res.cloudinary.com/.../app_logo.png",
                                        icon = Icons.Default.Image,
                                        onValueChange = { iconUrl = it },
                                        onPasteClick = {
                                            val clip = readClipboardText()
                                            if (clip.startsWith("http", ignoreCase = true)) {
                                                iconUrl = clip
                                                Toast.makeText(context, "Pasted App Logo URL", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Copy an https:// image link first", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onUploadClick = { launchUploadFor("icon") }
                                    )
                                    if (iconUrl.isNotBlank()) {
                                        val check = remember(iconUrl) { ImageHostValidator.validate(iconUrl) }
                                        MediaPreviewStrip(check = check, previewHeight = 56.dp, previewWidth = 56.dp, corner = 14.dp)
                                    }
                                }
                            }

                            // 2. Banner URL
                            MediaUrlInputWithValidation(
                                label = "Hero Banner URL (Optional)",
                                value = bannerUrl,
                                placeholder = "https://i.imgur.com/.../banner.webp",
                                icon = Icons.Outlined.Panorama,
                                onValueChange = { bannerUrl = it },
                                onUploadClick = { launchUploadFor("banner") }
                            )
                            if (bannerUrl.isNotBlank()) {
                                val check = remember(bannerUrl) { ImageHostValidator.validate(bannerUrl) }
                                MediaPreviewStrip(check = check, previewHeight = 82.dp, previewWidth = 148.dp, corner = 14.dp)
                            }

                            // 3. Promotional Graphic URL
                            MediaUrlInputWithValidation(
                                label = "Promotional Image URL (Optional)",
                                value = promoImageUrl,
                                placeholder = "https://ik.imagekit.io/.../promo.jpg",
                                icon = Icons.Outlined.Campaign,
                                onValueChange = { promoImageUrl = it },
                                onUploadClick = { launchUploadFor("promo") }
                            )
                            if (promoImageUrl.isNotBlank()) {
                                val check = remember(promoImageUrl) { ImageHostValidator.validate(promoImageUrl) }
                                MediaPreviewStrip(check = check, previewHeight = 76.dp, previewWidth = 128.dp, corner = 12.dp)
                            }

                            // 4. Developer Avatar URL
                            MediaUrlInputWithValidation(
                                label = "Developer Avatar URL (Optional)",
                                value = developerAvatarUrl,
                                placeholder = "https://i.postimg.cc/.../avatar.png",
                                icon = Icons.Outlined.AccountCircle,
                                onValueChange = { developerAvatarUrl = it },
                                onUploadClick = { launchUploadFor("avatar") }
                            )
                            if (developerAvatarUrl.isNotBlank()) {
                                val check = remember(developerAvatarUrl) { ImageHostValidator.validate(developerAvatarUrl) }
                                MediaPreviewStrip(check = check, previewHeight = 46.dp, previewWidth = 46.dp, corner = 23.dp)
                            }

                            // 5. Screenshot URLs
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newScreenshotUrl,
                                    onValueChange = { newScreenshotUrl = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("Screenshot URL (Cloudinary, Imgur, ImgBB...)", fontSize = 11.5.sp) },
                                    leadingIcon = { Icon(Icons.Default.PhotoCamera, null, tint = colors.primary, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        IconButton(onClick = { launchUploadFor("screenshot") }) {
                                            Icon(Icons.Outlined.CloudUpload, "Upload Screenshot", modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    singleLine = true
                                )
                                Spacer(Modifier.width(8.dp))
                                FilledIconButton(
                                    onClick = {
                                        val check = ImageHostValidator.validate(newScreenshotUrl)
                                        if (!check.isValid) {
                                            Toast.makeText(context, check.errorMessage ?: "Invalid image URL", Toast.LENGTH_SHORT).show()
                                            return@FilledIconButton
                                        }
                                        val clean = check.normalizedUrl
                                        if (clean.isNotBlank() && clean !in screenshotsList) {
                                            screenshotsList.add(clean)
                                            newScreenshotUrl = ""
                                            if (check.warningMessage != null) {
                                                Toast.makeText(context, check.warningMessage, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = newScreenshotUrl.isNotBlank(),
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Icon(Icons.Default.Add, "Add Screenshot")
                                }
                            }

                            if (screenshotsList.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(
                                        items = screenshotsList,
                                        key = { idx, url -> "shot_${idx}_$url" }
                                    ) { _, url ->
                                        Box(modifier = Modifier.size(width = 84.dp, height = 148.dp)) {
                                            PreviewImageBox(url, 148.dp, 12.dp, modifier = Modifier.fillMaxSize())
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .clickable { screenshotsList.remove(url) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Close, "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Validation warning banner if clicked with missing required fields
                validationBanner?.let { bannerText ->
                    item {
                        Surface(
                            color = colors.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ErrorOutline, null, tint = colors.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    bannerText,
                                    color = colors.onErrorContainer,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Always-clickable Primary Submit Button
                item {
                    Button(
                        onClick = {
                            LumoHaptics.buttonTap(context)
                            focusManager.clearFocus()
                            keyboard?.hide()
                            applyLocalUrlFallback(activeSourceInput())
                            val gaps = buildMissingFields()
                            if (gaps.isNotEmpty()) {
                                val msg = "Please fill: ${gaps.joinToString(", ")}"
                                validationBanner = msg
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            } else {
                                validationBanner = null
                                showPublishSheet = true
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        val actionTitle = when (sourceType) {
                            "GitHub" -> "Submit GitHub App"
                            "GitLab" -> "Submit GitLab App"
                            "Codeberg" -> "Submit Codeberg App"
                            else -> "Submit Website / APK"
                        }
                        Text(
                            if (missingFields.isEmpty()) actionTitle else "$actionTitle (${missingFields.size} needed)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Publish Options Dialog (clean bounded scroll, zero ModalBottomSheet IME / backstack window races)
        if (showPublishSheet) {
            val catalogItem = remember(
                repoUrl, sourceType, name, tagline, description, author, category, githubRepo, gitlabRepo,
                gitlabDomain, codebergRepo, nostrRepo, downloadUrl, packageName, iconUrl, bannerUrl,
                developerAvatarUrl, promoImageUrl, license, websiteUrl, appVersion,
                screenshotsList.toList(), tagsList.toList(), donateUrl
            ) { buildCatalogItem() }
            val issuePayload = remember(catalogItem, sourceType) {
                runCatching { SubmitFormHelper.buildGitHubIssuePayload(catalogItem, sourceType) }
                    .getOrElse {
                        val fallbackEntry = "{\n  \"name\": \"${catalogItem.name}\"\n}"
                        SubmitFormHelper.GitHubIssuePayload(
                            title = "App Submission ($sourceType): ${catalogItem.name}",
                            body = "```json\n$fallbackEntry\n```",
                            entryJson = fallbackEntry,
                            issueUrl = "https://github.com/adityasaini404/lumo-store-apps/issues/new"
                        )
                    }
            }
            val json = issuePayload.entryJson
            val issueUrl = issuePayload.issueUrl

            var showJsonPreview by remember { mutableStateOf(false) }
            var showBadgeStudio by remember { mutableStateOf(true) }

            Dialog(
                onDismissRequest = { if (!isAddingToLibrary) showPublishSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                LumoSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .heightIn(max = 640.dp),
                    cornerRadius = 26.dp,
                    accentGlow = colors.primary
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Ready to Publish!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                Text("Add to your store or submit publicly via GitHub", color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = { if (!isAddingToLibrary) showPublishSheet = false },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, "Close", modifier = Modifier.size(18.dp))
                            }
                        }

                        // 1. Add directly to My Store (Track Now)
                        if (onAddToLibrary != null) {
                            Button(
                                onClick = {
                                    if (!isAddingToLibrary) {
                                        isAddingToLibrary = true
                                        scope.launch {
                                            val res = runCatching { onAddToLibrary(catalogItem) }
                                                .getOrElse { Result.failure(it) }
                                            isAddingToLibrary = false
                                            res.onSuccess { added ->
                                                showPublishSheet = false
                                                delay(120)
                                                Toast.makeText(context, "${added.name} added to your Store!", Toast.LENGTH_LONG).show()
                                                if (onAddedOpenApp != null) onAddedOpenApp(added) else onBack()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Could not add app", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                },
                                enabled = !isAddingToLibrary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                if (isAddingToLibrary) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Adding to Store...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Default.AddCircleOutline, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add to My Store Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // 2. Open GitHub Issue
                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("App JSON", json))
                                }
                                showPublishSheet = false
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(issueUrl)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                    Toast.makeText(context, "Opening pre-filled GitHub Issue!", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, "Could not open browser — apps.json entry copied to clipboard", Toast.LENGTH_LONG).show()
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Public, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Pre-Filled GitHub Issue", fontWeight = FontWeight.Bold)
                        }

                        // 3. Copy & Share JSON
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("App JSON", json))
                                        Toast.makeText(context, "Copied apps.json entry", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Entry", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Lumo Store App Submission: ${catalogItem.name}")
                                            putExtra(Intent.EXTRA_TEXT, json)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Submission JSON"))
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share JSON", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Developer README Badge Studio
                        Surface(
                            color = colors.surfaceContainerHighest.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showBadgeStudio = !showBadgeStudio },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.WorkspacePremium, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Get Lumo Store README Badge", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Icon(
                                        if (showBadgeStudio) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        null,
                                        tint = colors.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(visible = showBadgeStudio) {
                                    LumoDeveloperBadgeStudio(
                                        appName = catalogItem.name,
                                        targetUrl = catalogItem.repoUrl.ifBlank { catalogItem.websiteUrl },
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                }
                            }
                        }

                        // Collapsible JSON Preview so all action buttons stay immediately visible
                        TextButton(
                            onClick = { showJsonPreview = !showJsonPreview },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                if (showJsonPreview) "Hide Catalog JSON ▲" else "Preview Catalog JSON ▼",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (showJsonPreview) {
                            Surface(
                                color = colors.surfaceContainerHighest,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = json,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePreviewCard(
    name: String,
    author: String,
    category: String,
    sourceType: String,
    iconUrl: String,
    stars: Int
) {
    val colors = MaterialTheme.colorScheme
    LumoSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, accentGlow = colors.primary) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceContainerHighest)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (iconUrl.isNotBlank()) {
                    PreviewImageBox(iconUrl, 56.dp, 16.dp, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        name.firstOrNull()?.uppercase() ?: "L",
                        color = colors.primary,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$author · $sourceType", color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = colors.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            category,
                            color = colors.onPrimaryContainer,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (stars > 0) {
                        Text("★ $stars", color = Color(0xFFF59E0B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(
    icon: ImageVector,
    text: String,
    color: Color,
    trailing: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(trailing, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    LumoSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun LumoInput(
    label: String,
    value: String,
    placeholder: String,
    icon: ImageVector,
    multiLine: Boolean = false,
    onValueChange: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 13.sp) },
        leadingIcon = { Icon(icon, null, tint = colors.primary, modifier = Modifier.size(18.dp)) },
        singleLine = !multiLine,
        minLines = if (multiLine) 3 else 1,
        maxLines = if (multiLine) 6 else 1,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PreviewImageBox(
    url: String,
    size: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val clean = ImageHostValidator.normalizeUrl(url)
    SubcomposeAsyncImage(
        model = clean,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        loading = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        },
        error = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.BrokenImage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    )
}

@Composable
private fun MediaUrlInputWithValidation(
    label: String,
    value: String,
    placeholder: String,
    icon: ImageVector,
    onValueChange: (String) -> Unit,
    onPasteClick: (() -> Unit)? = null,
    onUploadClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 12.sp) },
        leadingIcon = { Icon(icon, null, tint = colors.primary, modifier = Modifier.size(18.dp)) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onPasteClick != null && value.isBlank()) {
                    IconButton(onClick = onPasteClick) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste URL", tint = colors.primary, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onUploadClick) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = "Upload Image", tint = colors.primary, modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MediaPreviewStrip(
    check: ImageValidationResult,
    previewHeight: Dp,
    previewWidth: Dp,
    corner: Dp
) {
    val colors = MaterialTheme.colorScheme
    val statusColor = when {
        !check.isValid -> colors.error
        check.warningMessage != null -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        SubcomposeAsyncImage(
            model = check.normalizedUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(previewWidth)
                .height(previewHeight)
                .clip(RoundedCornerShape(corner))
                .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(corner)),
            loading = {
                Box(Modifier.fillMaxSize().background(colors.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            },
            error = {
                Box(Modifier.fillMaxSize().background(colors.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.BrokenImage, null, tint = colors.error, modifier = Modifier.size(18.dp))
                }
            }
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = CircleShape, color = statusColor.copy(alpha = 0.16f)) {
                    Text(
                        text = check.hostLabel,
                        color = statusColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = check.errorMessage ?: check.warningMessage ?: check.normalizedUrl,
                color = if (check.errorMessage != null) colors.error else colors.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ForgeInputField(
    label: String,
    value: String,
    placeholder: String,
    icon: ImageVector,
    accent: Color,
    isFetching: Boolean,
    fetchSuccess: Boolean,
    onValueChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onAutoFillClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 12.5.sp) },
        leadingIcon = { Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp)) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isFetching && value.isBlank()) {
                    IconButton(onClick = onPasteClick) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = "Paste Link",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                when {
                    isFetching -> CircularProgressIndicator(
                        modifier = Modifier.padding(end = 12.dp).size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                    else -> IconButton(onClick = onAutoFillClick) {
                        Icon(
                            imageVector = if (fetchSuccess) Icons.Default.CheckCircle else Icons.Default.Bolt,
                            contentDescription = "Auto-Fill",
                            tint = if (fetchSuccess) Color(0xFF10B981) else accent
                        )
                    }
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        singleLine = true
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoImportSummaryStrip(
    hasVersion: Boolean,
    versionLabel: String,
    hasApk: Boolean,
    hasPackage: Boolean,
    hasLicense: Boolean,
    screenshotsCount: Int,
    hasCustomLogo: Boolean
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (hasVersion) StatusPill("Release $versionLabel", Color(0xFF10B981))
        if (hasApk) StatusPill("APK Ready", Color(0xFF10B981))
        if (hasPackage) StatusPill("Package ID", Color(0xFF10B981))
        if (hasLicense) StatusPill("License", Color(0xFF10B981))
        if (screenshotsCount > 0) StatusPill("$screenshotsCount Screenshots", Color(0xFF10B981))
        StatusPill(
            text = if (hasCustomLogo) "App Logo Ready" else "Add App Logo URL",
            tint = if (hasCustomLogo) Color(0xFF10B981) else Color(0xFFF59E0B)
        )
    }
}

@Composable
private fun StatusPill(text: String, tint: Color) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun QuickSampleRow(
    hint: String,
    onFillSample: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = hint,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AssistChip(
            onClick = onFillSample,
            label = { Text("Try Example", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
            leadingIcon = { Icon(Icons.Default.AutoFixHigh, null, modifier = Modifier.size(14.dp)) }
        )
    }
}
