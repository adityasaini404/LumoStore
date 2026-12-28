package com.lumo.store.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumo.store.data.*
import com.lumo.store.platform.SentinelReport
import com.lumo.store.platform.SentinelScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps

    private val _modApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val modApps: StateFlow<List<AppInfo>> = _modApps

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    private val _isError = MutableStateFlow(false)
    val isError: StateFlow<Boolean> = _isError

    private val _favorites = MutableStateFlow(FavoritesManager.getFavorites(application))
    val favorites: StateFlow<Set<String>> = _favorites

    private val _ignoredUpdates = MutableStateFlow(StorePreferences.getIgnoredUpdates(application))
    val ignoredUpdates: StateFlow<Set<String>> = _ignoredUpdates

    private val _recentlyViewed = MutableStateFlow(StorePreferences.getRecentlyViewed(application))
    val recentlyViewed: StateFlow<List<String>> = _recentlyViewed

    private val _trackedRepos = MutableStateFlow(TrackedReposManager.getTracked(application))
    val trackedRepos: StateFlow<List<TrackedRepo>> = _trackedRepos

    private val _lastSyncedAt = MutableStateFlow(CacheManager.getLastSyncTime(application))
    val lastSyncedAt: StateFlow<Long> = _lastSyncedAt

    private val _mirrorCount = MutableStateFlow(0)
    val mirrorCount: StateFlow<Int> = _mirrorCount

    // Live GitHub Feed & Search
    private val _githubFeedMode = MutableStateFlow(GitHubFeedMode.TRENDING)
    val githubFeedMode: StateFlow<GitHubFeedMode> = _githubFeedMode

    private val _githubFeed = MutableStateFlow<List<GitHubRepoSummary>>(emptyList())
    val githubFeed: StateFlow<List<GitHubRepoSummary>> = _githubFeed

    private val _githubFeedLoading = MutableStateFlow(false)
    val githubFeedLoading: StateFlow<Boolean> = _githubFeedLoading

    private val _githubSearchResults = MutableStateFlow<List<GitHubRepoSummary>>(emptyList())
    val githubSearchResults: StateFlow<List<GitHubRepoSummary>> = _githubSearchResults

    private val _githubSearchLoading = MutableStateFlow(false)
    val githubSearchLoading: StateFlow<Boolean> = _githubSearchLoading

    // Developer Profile Sheet
    private val _developerProfile = MutableStateFlow<DeveloperProfileData?>(null)
    val developerProfile: StateFlow<DeveloperProfileData?> = _developerProfile

    private val _developerLoading = MutableStateFlow(false)
    val developerLoading: StateFlow<Boolean> = _developerLoading

    // Release History per app (strictly keyed by app.id so releases never leak across apps)
    private val _releaseHistoryMap = MutableStateFlow<Map<String, List<GitHubRelease>>>(emptyMap())
    val releaseHistoryMap: StateFlow<Map<String, List<GitHubRelease>>> = _releaseHistoryMap

    private val _releaseHistoryLoadingId = MutableStateFlow<String?>(null)
    val releaseHistoryLoadingId: StateFlow<String?> = _releaseHistoryLoadingId

    private val _resolvingAppId = MutableStateFlow<String?>(null)
    val resolvingAppId: StateFlow<String?> = _resolvingAppId

    // Lumo Sentinel Security Scanner
    private val _sentinelReport = MutableStateFlow<SentinelReport?>(null)
    val sentinelReport: StateFlow<SentinelReport?> = _sentinelReport

    private val _sentinelScanning = MutableStateFlow(false)
    val sentinelScanning: StateFlow<Boolean> = _sentinelScanning

    private val _sentinelProgress = MutableStateFlow(0 to 0)
    val sentinelProgress: StateFlow<Pair<Int, Int>> = _sentinelProgress

    val deviceAbis: List<String> = Build.SUPPORTED_ABIS?.toList() ?: listOf("arm64-v8a")

    private val catalogUrl = "https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/apps.json"
    private val modsUrl    = "https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/mods.json"
    private val mirrorUrl  = "https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/mirror.json"

    private var lastRemoteModItems: List<CatalogItem> = emptyList()

    init { loadApps() }

    fun findAppByName(name: String): AppInfo? {
        val all = _apps.value + _modApps.value
        return all.firstOrNull { it.id == name }
            ?: all.firstOrNull { it.name == name }
            ?: all.firstOrNull { it.id.equals(name, ignoreCase = true) || it.name.equals(name, ignoreCase = true) }
    }

    fun toggleFavorite(appId: String) {
        FavoritesManager.toggleFavorite(getApplication(), appId)
        _favorites.value = FavoritesManager.getFavorites(getApplication())
    }

    fun toggleIgnoreUpdate(appId: String) {
        val nextIgnored = !_ignoredUpdates.value.contains(appId)
        _ignoredUpdates.value = StorePreferences.setIgnoreUpdate(getApplication(), appId, nextIgnored)
        _apps.value = _apps.value.map { if (it.id == appId) it.copy(isUpdateIgnored = nextIgnored) else it }
        _modApps.value = _modApps.value.map { if (it.id == appId) it.copy(isUpdateIgnored = nextIgnored) else it }
    }

    fun recordViewed(appId: String) {
        _recentlyViewed.value = StorePreferences.recordRecentlyViewed(getApplication(), appId)
    }

    fun setPreferredArch(appId: String, arch: String?) {
        StorePreferences.setPreferredArch(getApplication(), appId, arch)
    }

    fun getPreferredArch(appId: String): String? =
        StorePreferences.getPreferredArch(getApplication(), appId)

    fun refresh() {
        loadApps(userInitiated = true)
    }

    fun clearCacheAndReload() {
        CacheManager.clearAll(getApplication())
        _lastSyncedAt.value = 0L
        loadApps(userInitiated = true)
    }

    fun runSentinelScan() {
        if (_sentinelScanning.value) return
        viewModelScope.launch {
            _sentinelScanning.value = true
            _sentinelProgress.value = 0 to 0
            try {
                val report = SentinelScanner.scanInstalledUserApps(getApplication()) { done, total ->
                    _sentinelProgress.value = done to total
                }
                _sentinelReport.value = report
            } finally {
                _sentinelScanning.value = false
            }
        }
    }

    // ---------- MOD VAULT MANAGEMENT ----------

    fun addOrUpdateLocalMod(entry: ModEntry) {
        ModVaultManager.addOrUpdateMod(getApplication(), entry)
        viewModelScope.launch {
            rebuildModList()
        }
    }

    fun removeLocalMod(id: String) {
        ModVaultManager.removeMod(getApplication(), id)
        viewModelScope.launch {
            rebuildModList()
        }
    }

    fun exportModsJson(): String {
        val remoteOnly = _modApps.value.filterNot { it.isLocalMod }
        return ModVaultManager.exportModsJson(getApplication(), remoteOnly)
    }

    fun importModsJson(raw: String): Result<Int> {
        val res = ModVaultManager.importModsJson(getApplication(), raw)
        if (res.isSuccess) {
            viewModelScope.launch { rebuildModList() }
        }
        return res
    }

    private suspend fun rebuildModList(allowRemoteReleaseFetch: Boolean = true) {
        val localMods = ModVaultManager.getLocalMods(getApplication())
        val localBuilt = withContext(Dispatchers.IO) {
            localMods.map { entry ->
                buildAppFromCatalogItem(
                    item = entry.toCatalogItem(),
                    userToken = null,
                    mirror = null,
                    isTracked = false,
                    forgeLabel = "Custom Mod",
                    isLocalMod = true,
                    allowRemoteReleaseFetch = allowRemoteReleaseFetch
                )
            }
        }
        val remoteBuilt = withContext(Dispatchers.IO) {
            lastRemoteModItems.map { item ->
                buildAppFromCatalogItem(
                    item = item.copy(isMod = true, section = "mod"),
                    userToken = null,
                    mirror = null,
                    isTracked = false,
                    forgeLabel = "Mod Vault",
                    isLocalMod = false,
                    allowRemoteReleaseFetch = allowRemoteReleaseFetch
                )
            }
        }
        val localIds = localBuilt.map { it.id }.toSet()
        _modApps.value = localBuilt + remoteBuilt.filterNot { it.id in localIds }
    }

    // ---------- LIVE GITHUB DISCOVERY & DEVELOPER PROFILE ----------

    fun loadGitHubFeed(mode: GitHubFeedMode, force: Boolean = false) {
        if (!force && _githubFeedMode.value == mode && _githubFeed.value.isNotEmpty()) return
        _githubFeedMode.value = mode
        viewModelScope.launch {
            _githubFeedLoading.value = true
            try {
                val items = withContext(Dispatchers.IO) {
                    GitHubApi.fetchGitHubDiscoverFeed(mode, null)
                }
                _githubFeed.value = items
            } catch (_: Exception) {
            } finally {
                _githubFeedLoading.value = false
            }
        }
    }

    fun searchGitHub(query: String) {
        if (query.trim().length < 2) {
            _githubSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _githubSearchLoading.value = true
            try {
                val items = withContext(Dispatchers.IO) {
                    GitHubApi.searchGitHubRepos(query, null)
                }
                _githubSearchResults.value = items
            } catch (_: Exception) {
            } finally {
                _githubSearchLoading.value = false
            }
        }
    }

    fun loadDeveloperProfile(username: String) {
        viewModelScope.launch {
            _developerLoading.value = true
            _developerProfile.value = null
            try {
                val data = withContext(Dispatchers.IO) {
                    GitHubApi.fetchDeveloperProfile(username, null)
                }
                _developerProfile.value = data
            } catch (_: Exception) {
            } finally {
                _developerLoading.value = false
            }
        }
    }

    fun clearDeveloperProfile() {
        _developerProfile.value = null
    }

    fun loadReleaseHistory(app: AppInfo) {
        val appKey = app.id.ifBlank { app.name }
        viewModelScope.launch {
            _releaseHistoryLoadingId.value = appKey
            try {
                val releases = withContext(Dispatchers.IO) {
                    when {
                        app.githubRepo.contains("/") -> {
                            val parts = app.githubRepo.split("/")
                            if (parts.size >= 2) GitHubApi.getReleases(parts[0], parts[1], null, perPage = 8)
                            else emptyList()
                        }
                        app.gitlabRepo.contains("/") -> {
                            GitHubApi.getGitLabReleases(app.gitlabRepo, app.gitlabDomain, perPage = 8)
                        }
                        app.codebergRepo.contains("/") -> {
                            GitHubApi.getCodebergReleases(app.codebergRepo, limit = 8)
                        }
                        app.nostrRepo.isNotBlank() || app.repoUrl.contains("gitworkshop.dev", ignoreCase = true) -> {
                            GitWorkshopApi.getReleases(app.nostrRepo.ifBlank { app.repoUrl })
                        }
                        else -> emptyList()
                    }
                }
                _releaseHistoryMap.value = _releaseHistoryMap.value + (appKey to releases)

                val summedDownloads = GitHubApi.sumInstallableDownloads(releases)
                val latestRel = GitHubApi.pickPrimaryRelease(releases)
                val mainApk = latestRel?.assets
                    ?.filter { GitHubApi.isInstallableAsset(it.name) }
                    ?.let { list -> list.firstOrNull { detectArch(it.name) == "arm64-v8a" } ?: list.firstOrNull() }
                val resolvedSize = if (app.size.isBlank() && mainApk != null && mainApk.size > 0L) formatSize(mainApk.size) else ""
                if (summedDownloads > app.downloadCount || resolvedSize.isNotBlank()) {
                    fun patchStats(list: List<AppInfo>): List<AppInfo> = list.map { cur ->
                        if ((cur.id.isNotBlank() && cur.id == app.id) || cur.name == app.name) {
                            cur.copy(
                                downloadCount = maxOf(cur.downloadCount, summedDownloads),
                                size = cur.size.ifBlank { resolvedSize }
                            )
                        } else cur
                    }
                    _apps.value = patchStats(_apps.value)
                    _modApps.value = patchStats(_modApps.value)
                }
            } catch (_: Exception) {
                _releaseHistoryMap.value = _releaseHistoryMap.value + (appKey to emptyList())
            } finally {
                if (_releaseHistoryLoadingId.value == appKey) {
                    _releaseHistoryLoadingId.value = null
                }
            }
        }
    }

    suspend fun addTrackedRepoFromUrl(rawUrl: String): Result<AppInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = TrackedReposManager.parseRepoUrl(rawUrl)
                ?: throw IllegalArgumentException("Enter a valid GitHub, GitLab, Codeberg, or GitWorkshop URL")

            val (forge, ownerRepo, domain) = parsed

            val tracked = when (forge) {
                ForgeSource.GITHUB -> {
                    val info = runCatching { GitHubApi.fetchRepoInfo(ownerRepo, null) }.getOrNull()
                    TrackedRepo(
                        id = "tracked_${ownerRepo.lowercase().replace("/", "_")}",
                        name = info?.repoName?.ifBlank { null } ?: ownerRepo.substringAfter("/"),
                        repoUrl = "$domain/$ownerRepo",
                        forge = "GITHUB",
                        ownerRepo = ownerRepo,
                        domain = domain,
                        packageName = info?.packageName.orEmpty(),
                        iconUrl = info?.suggestedIconUrl.orEmpty(),
                        description = info?.description.orEmpty().ifBlank { "Tracked GitHub repository" },
                        category = info?.suggestedCategory ?: "Tracked",
                        author = info?.authorName?.ifBlank { null } ?: ownerRepo.substringBefore("/"),
                        tagline = info?.suggestedTagline.orEmpty(),
                        downloadUrl = info?.latestDownloadUrl.orEmpty(),
                        websiteUrl = info?.websiteUrl.orEmpty(),
                        license = info?.license.orEmpty(),
                        version = info?.latestVersion.orEmpty(),
                        screenshots = info?.suggestedScreenshots.orEmpty(),
                        bannerUrl = info?.suggestedBannerUrl.orEmpty(),
                        developerAvatarUrl = info?.developerAvatarUrl.orEmpty(),
                        tags = info?.topics.orEmpty(),
                        donateUrl = info?.donateUrl.orEmpty()
                    )
                }
                ForgeSource.GITLAB -> {
                    val info = runCatching { GitHubApi.fetchGitLabRepoInfo("$domain/$ownerRepo") }.getOrNull()
                    TrackedRepo(
                        id = "tracked_gl_${ownerRepo.lowercase().replace("/", "_")}",
                        name = info?.repoName?.ifBlank { null } ?: ownerRepo.substringAfter("/"),
                        repoUrl = "$domain/$ownerRepo",
                        forge = "GITLAB",
                        ownerRepo = ownerRepo,
                        domain = domain,
                        iconUrl = info?.suggestedIconUrl.orEmpty(),
                        author = info?.authorName?.ifBlank { null } ?: ownerRepo.substringBefore("/"),
                        category = info?.suggestedCategory ?: "Tracked",
                        description = info?.description?.ifBlank { null } ?: "Tracked GitLab repository",
                        tagline = info?.suggestedTagline.orEmpty(),
                        downloadUrl = info?.latestDownloadUrl.orEmpty(),
                        websiteUrl = info?.websiteUrl.orEmpty(),
                        version = info?.latestVersion.orEmpty(),
                        screenshots = info?.suggestedScreenshots.orEmpty(),
                        bannerUrl = info?.suggestedBannerUrl.orEmpty(),
                        developerAvatarUrl = info?.developerAvatarUrl.orEmpty(),
                        tags = info?.topics.orEmpty(),
                        donateUrl = info?.donateUrl.orEmpty()
                    )
                }
                ForgeSource.CODEBERG -> {
                    val info = runCatching { GitHubApi.fetchCodebergRepoInfo("$domain/$ownerRepo") }.getOrNull()
                    TrackedRepo(
                        id = "tracked_cb_${ownerRepo.lowercase().replace("/", "_")}",
                        name = info?.repoName?.ifBlank { null } ?: ownerRepo.substringAfter("/"),
                        repoUrl = "$domain/$ownerRepo",
                        forge = "CODEBERG",
                        ownerRepo = ownerRepo,
                        domain = domain,
                        iconUrl = info?.suggestedIconUrl.orEmpty(),
                        author = info?.authorName?.ifBlank { null } ?: ownerRepo.substringBefore("/"),
                        category = info?.suggestedCategory ?: "Tracked",
                        description = info?.description?.ifBlank { null } ?: "Tracked Codeberg repository",
                        tagline = info?.suggestedTagline.orEmpty(),
                        downloadUrl = info?.latestDownloadUrl.orEmpty(),
                        websiteUrl = info?.websiteUrl.orEmpty(),
                        version = info?.latestVersion.orEmpty(),
                        screenshots = info?.suggestedScreenshots.orEmpty(),
                        bannerUrl = info?.suggestedBannerUrl.orEmpty(),
                        developerAvatarUrl = info?.developerAvatarUrl.orEmpty(),
                        donateUrl = info?.donateUrl.orEmpty()
                    )
                }
                ForgeSource.GITWORKSHOP -> {
                    val info = runCatching { GitWorkshopApi.fetchRepoInfo(rawUrl) }.getOrNull()
                    val cleanSlug = ownerRepo.lowercase().replace(Regex("[^a-z0-9]"), "_").take(28)
                    TrackedRepo(
                        id = "tracked_gw_$cleanSlug",
                        name = info?.repoName?.ifBlank { null } ?: ownerRepo.substringAfterLast("/"),
                        repoUrl = info?.websiteUrl?.ifBlank { null } ?: "https://gitworkshop.dev/$ownerRepo",
                        forge = "GITWORKSHOP",
                        ownerRepo = ownerRepo,
                        domain = "https://gitworkshop.dev",
                        iconUrl = info?.suggestedIconUrl.orEmpty(),
                        author = info?.authorName?.ifBlank { null } ?: "Nostr Dev",
                        category = info?.suggestedCategory ?: "Developer",
                        description = info?.description?.ifBlank { null } ?: "Decentralized Nostr Git repository"
                    )
                }
                ForgeSource.DIRECT -> {
                    val cleanSlug = rawUrl.lowercase().replace(Regex("[^a-z0-9]"), "_").take(28)
                    TrackedRepo(
                        id = "tracked_direct_$cleanSlug",
                        name = rawUrl.substringAfterLast("/").ifBlank { "Custom App" },
                        repoUrl = rawUrl,
                        forge = "DIRECT",
                        ownerRepo = rawUrl,
                        downloadUrl = rawUrl,
                        websiteUrl = rawUrl
                    )
                }
            }

            _trackedRepos.value = TrackedReposManager.addOrUpdate(getApplication(), tracked)
            val built = buildAppFromCatalogItem(tracked.toCatalogItem(), null, null, isTracked = true, forgeLabel = forge.name)
            val current = _apps.value.filterNot { it.id == built.id }
            _apps.value = (listOf(built) + current).distinctBy { it.id.ifBlank { it.name } }
            built
        }
    }

    suspend fun trackGitHubSummary(repo: GitHubRepoSummary): Result<AppInfo> =
        addTrackedRepoFromUrl(repo.htmlUrl.ifBlank { repo.fullName })

    suspend fun addSubmittedCatalogItem(item: CatalogItem): Result<AppInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = item.id.ifBlank {
                "sub_${item.name.lowercase().replace(Regex("[^a-z0-9]"), "")}"
            }.ifBlank { "sub_${System.currentTimeMillis() % 100000}" }

            val forgeEnum = when {
                item.nostrRepo.isNotBlank() -> ForgeSource.GITWORKSHOP
                item.gitlabRepo.contains("/") -> ForgeSource.GITLAB
                item.codebergRepo.contains("/") -> ForgeSource.CODEBERG
                item.githubRepo.contains("/") -> ForgeSource.GITHUB
                else -> ForgeSource.DIRECT
            }

            val forgeLabel = when (forgeEnum) {
                ForgeSource.GITWORKSHOP -> "GitWorkshop"
                ForgeSource.GITLAB -> "GitLab"
                ForgeSource.CODEBERG -> "Codeberg"
                ForgeSource.GITHUB -> "GitHub"
                ForgeSource.DIRECT -> if (item.downloadUrl.isNotBlank()) "Direct APK" else "Website"
            }

            val ownerRepo = when (forgeEnum) {
                ForgeSource.GITWORKSHOP -> item.nostrRepo
                ForgeSource.GITLAB -> item.gitlabRepo
                ForgeSource.CODEBERG -> item.codebergRepo
                ForgeSource.GITHUB -> item.githubRepo
                ForgeSource.DIRECT -> item.downloadUrl.ifBlank { item.websiteUrl }.ifBlank { item.repoUrl }
            }

            val domain = when (forgeEnum) {
                ForgeSource.GITWORKSHOP -> "https://gitworkshop.dev"
                ForgeSource.GITLAB -> TrackedReposManager.normalizeDomainHost(item.gitlabDomain, "gitlab.com")
                ForgeSource.CODEBERG -> "https://codeberg.org"
                ForgeSource.GITHUB -> "https://github.com"
                ForgeSource.DIRECT -> ""
            }

            val resolvedRepoUrl = item.repoUrl.ifBlank {
                when (forgeEnum) {
                    ForgeSource.GITWORKSHOP -> "https://gitworkshop.dev/${item.nostrRepo}"
                    ForgeSource.GITLAB -> "https://$domain/${item.gitlabRepo}"
                    ForgeSource.CODEBERG -> "https://codeberg.org/${item.codebergRepo}"
                    ForgeSource.GITHUB -> "https://github.com/${item.githubRepo}"
                    ForgeSource.DIRECT -> item.websiteUrl.ifBlank { item.downloadUrl }
                }
            }

            val persistedItem = item.copy(
                id = cleanId,
                repoUrl = resolvedRepoUrl
            )

            // Persist the developer's submitted app (including custom metadata & Direct APK / Website)
            val tracked = TrackedRepo(
                id = cleanId,
                name = persistedItem.name,
                repoUrl = persistedItem.repoUrl,
                forge = forgeEnum.name,
                ownerRepo = ownerRepo,
                domain = domain,
                packageName = persistedItem.packageName,
                iconUrl = persistedItem.icon,
                description = persistedItem.description,
                category = persistedItem.category.ifBlank { "Utility" },
                author = persistedItem.author,
                tagline = persistedItem.tagline,
                downloadUrl = persistedItem.downloadUrl,
                websiteUrl = persistedItem.websiteUrl,
                license = persistedItem.license,
                version = persistedItem.version,
                screenshots = persistedItem.screenshots,
                bannerUrl = persistedItem.bannerUrl,
                developerAvatarUrl = persistedItem.developerAvatarUrl,
                promoImageUrl = persistedItem.promoImageUrl,
                tags = persistedItem.tags,
                donateUrl = persistedItem.donateUrl
            )
            _trackedRepos.value = TrackedReposManager.addOrUpdate(getApplication(), tracked)

            val built = buildAppFromCatalogItem(
                item = persistedItem,
                userToken = null,
                mirror = null,
                isTracked = true,
                forgeLabel = forgeLabel
            )
            val current = _apps.value.filterNot { it.id == built.id }
            _apps.value = (listOf(built) + current).distinctBy { it.id.ifBlank { it.name } }
            built
        }
    }

    fun removeTrackedRepo(appId: String) {
        _trackedRepos.value = TrackedReposManager.remove(getApplication(), appId)
        _apps.value = _apps.value.filterNot { it.id == appId && it.isTrackedByUser }
    }

    fun exportBackupJson(): String = TrackedReposManager.exportBackupJson(getApplication())

    fun importBackupJson(raw: String): Result<LumoBackupPayload> {
        val result = TrackedReposManager.importBackupJson(getApplication(), raw)
        if (result.isSuccess) {
            _favorites.value = FavoritesManager.getFavorites(getApplication())
            _ignoredUpdates.value = StorePreferences.getIgnoredUpdates(getApplication())
            _trackedRepos.value = TrackedReposManager.getTracked(getApplication())
            loadApps(userInitiated = true)
        }
        return result
    }

    fun markPackageInstalled(packageName: String?, fallbackApp: AppInfo? = null) {
        val pkgClean = packageName?.trim().orEmpty()
        val pm = getApplication<Application>().packageManager
        val resolvedPkg = pkgClean.ifBlank { fallbackApp?.packageName.orEmpty() }
        val appName = fallbackApp?.name.orEmpty()
        val match = checkInstalled(pm, resolvedPkg, appName)

        fun patch(list: List<AppInfo>): List<AppInfo> = list.map { cur ->
            val matchesPkg = resolvedPkg.isNotBlank() && cur.packageName.equals(resolvedPkg, ignoreCase = true)
            val matchesId = fallbackApp != null && fallbackApp.id.isNotBlank() && cur.id == fallbackApp.id
            val matchesName = fallbackApp != null && cur.name.equals(fallbackApp.name, ignoreCase = true)
            if (matchesPkg || matchesId || matchesName) {
                val installedVer = match.installedVersion ?: cur.version.takeIf { it != "N/A" } ?: cur.installedVersion
                cur.copy(
                    packageName = cur.packageName.ifBlank { match.resolvedPackageName.ifBlank { resolvedPkg } },
                    isInstalled = true,
                    installedVersion = installedVer,
                    isLaunchable = if (match.isInstalled) match.isLaunchable else true,
                    isUpdateAvailable = false
                )
            } else cur
        }
        _apps.value = patch(_apps.value)
        _modApps.value = patch(_modApps.value)
        refreshInstalledStatus()
    }

    fun refreshInstalledStatus() {
        val ignored = StorePreferences.getIgnoredUpdates(getApplication())
        _ignoredUpdates.value = ignored
        val curApps = _apps.value
        val curMods = _modApps.value
        if (curApps.isEmpty() && curMods.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            fun updateList(list: List<AppInfo>): List<AppInfo> = list.map { app ->
                val match = checkInstalled(pm, app.packageName, app.name)
                val resolvedPkg = app.packageName.ifBlank { match.resolvedPackageName }
                val updateAvail = match.isInstalled && match.installedVersion != null &&
                        VersionUtils.isNewerVersion(match.installedVersion, app.version)
                app.copy(
                    packageName = resolvedPkg,
                    isInstalled = match.isInstalled,
                    installedVersion = match.installedVersion,
                    isLaunchable = match.isLaunchable,
                    isUpdateAvailable = updateAvail,
                    isUpdateIgnored = ignored.contains(app.id)
                )
            }
            _apps.value = updateList(curApps)
            _modApps.value = updateList(curMods)
        }
    }

    fun loadApps(userInitiated: Boolean = false) {
        viewModelScope.launch {
            try {
                if (userInitiated) _isRefreshing.value = true
                _isError.value = false

                val appCtx = getApplication<Application>()
                val tracked = TrackedReposManager.getTracked(appCtx)
                _trackedRepos.value = tracked

                // 1. Instant cold-start render from cached catalog + cached releases (ZERO network/API calls)
                val cachedJson = CacheManager.getCatalog(appCtx)
                if (cachedJson != null && _apps.value.isEmpty()) {
                    val cachedCatalog = GitHubApi.parseCatalog(cachedJson)
                    if (cachedCatalog.isNotEmpty()) {
                        val (openItems, inlineModItems) = cachedCatalog.partition { !it.isMod && !it.section.equals("mod", ignoreCase = true) }
                        _apps.value = processCatalog(
                            catalog = openItems,
                            tracked = tracked,
                            userToken = null,
                            mirror = null,
                            allowRemoteReleaseFetch = false,
                            forceRefreshReleases = false
                        )
                        lastRemoteModItems = inlineModItems
                        rebuildModList(allowRemoteReleaseFetch = false)
                        _loading.value = false
                    }
                }

                // 2. Fetch mirror + catalog + mods concurrently from primary & CDN
                withContext(Dispatchers.IO) {
                    val (mirror, networkJson, modsJsonRaw) = coroutineScope {
                        val mirrorDef = async { GitHubApi.fetchMirror(mirrorUrl) }
                        val catDef = async { GitHubApi.fetchCatalogRaw(catalogUrl) }
                        val modsDef = async { GitHubApi.fetchCatalogRaw(modsUrl) }
                        Triple(mirrorDef.await(), catDef.await(), modsDef.await())
                    }
                    _mirrorCount.value = mirror?.size ?: 0

                    val remoteModsFromFile = if (!modsJsonRaw.isNullOrBlank() && !modsJsonRaw.trimStart().startsWith("<")) {
                        GitHubApi.parseCatalog(modsJsonRaw)
                    } else emptyList()

                    val catalogSourceJson = networkJson ?: cachedJson
                    if (networkJson != null) {
                        CacheManager.saveCatalog(appCtx, networkJson)
                        _lastSyncedAt.value = CacheManager.getLastSyncTime(appCtx)
                    }

                    val parsedCatalog = catalogSourceJson?.let { GitHubApi.parseCatalog(it) }.orEmpty()
                    if (parsedCatalog.isNotEmpty()) {
                        val (openItems, inlineModItems) = parsedCatalog.partition { !it.isMod && !it.section.equals("mod", ignoreCase = true) }
                        _apps.value = processCatalog(
                            catalog = openItems,
                            tracked = tracked,
                            userToken = null,
                            mirror = mirror,
                            allowRemoteReleaseFetch = true,
                            forceRefreshReleases = userInitiated
                        )
                        lastRemoteModItems = (remoteModsFromFile + inlineModItems).distinctBy { it.id }
                        rebuildModList(allowRemoteReleaseFetch = true)
                        ReleaseCache.flush(appCtx)
                        _isError.value = false
                    } else {
                        if (remoteModsFromFile.isNotEmpty()) {
                            lastRemoteModItems = remoteModsFromFile
                        }
                        rebuildModList(allowRemoteReleaseFetch = true)
                        if (_apps.value.isEmpty()) _isError.value = true
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("LumoStore", "FATAL", e)
                if (_apps.value.isEmpty()) _isError.value = true
            } finally {
                _loading.value = false
                _isRefreshing.value = false
            }
        }
    }

    fun ensureAppReleaseLoaded(app: AppInfo) {
        val hasForgeSource = app.githubRepo.contains("/") ||
            app.gitlabRepo.contains("/") ||
            app.codebergRepo.contains("/") ||
            app.nostrRepo.isNotBlank()
        val needsResolve = app.downloadUrl.isBlank() ||
            app.size.isBlank() ||
            (app.variants.isEmpty() && hasForgeSource) ||
            (app.downloadCount == 0L && (app.githubRepo.contains("/") || app.codebergRepo.contains("/")))
        if (!needsResolve) return
        if (!hasForgeSource && app.downloadUrl.isBlank()) return

        val key = app.id.ifBlank { app.name }
        if (_resolvingAppId.value == key) return

        viewModelScope.launch {
            _resolvingAppId.value = key
            try {
                val releases = withContext(Dispatchers.IO) {
                    when {
                        app.githubRepo.contains("/") -> {
                            val parts = app.githubRepo.split("/")
                            GitHubApi.getReleases(parts[0], parts[1], null, perPage = 12)
                        }
                        app.gitlabRepo.contains("/") -> GitHubApi.getGitLabReleases(app.gitlabRepo, app.gitlabDomain, perPage = 8)
                        app.codebergRepo.contains("/") -> GitHubApi.getCodebergReleases(app.codebergRepo, limit = 12)
                        app.nostrRepo.isNotBlank() -> listOfNotNull(GitWorkshopApi.getLatestRelease(app.nostrRepo))
                        else -> emptyList()
                    }
                }
                val release = GitHubApi.pickPrimaryRelease(releases)
                if (release != null) {
                    val apkAssets = release.assets.filter { GitHubApi.isInstallableAsset(it.name) }
                    val variants = apkAssets.map { asset ->
                        ApkVariant(
                            filename = asset.name,
                            arch = detectArch(asset.name),
                            size = asset.size,
                            downloadUrl = asset.downloadUrl,
                            downloadCount = asset.downloadCount
                        )
                    }
                    val mainAsset = apkAssets.firstOrNull { detectArch(it.name) == "arm64-v8a" }
                        ?: apkAssets.firstOrNull { detectArch(it.name) == "universal" }
                        ?: apkAssets.firstOrNull()
                    val resolvedDlUrl = mainAsset?.downloadUrl?.takeIf { it.isNotBlank() } ?: app.downloadUrl
                    val rawSize = mainAsset?.size?.takeIf { it > 0L }
                        ?: withContext(Dispatchers.IO) { GitHubApi.probeRemoteFileSize(resolvedDlUrl) }
                    val sizeStr = if (rawSize > 0L) formatSize(rawSize) else app.size
                    val newVersion = release.tagName.ifBlank { app.version }
                    val notes = release.body.ifBlank { app.releaseNotes }
                    val updatedAt = release.publishedAt.ifBlank { app.updatedAt }
                    val totalDl = maxOf(app.downloadCount, GitHubApi.sumInstallableDownloads(releases))

                    if (resolvedDlUrl.isNotBlank() || variants.isNotEmpty()) {
                        val updateAvail = app.isInstalled && app.installedVersion != null &&
                            VersionUtils.isNewerVersion(app.installedVersion, newVersion)

                        val cacheKey = cacheKeyFor(app)
                        if (cacheKey.isNotBlank()) {
                            ReleaseCache.put(
                                getApplication(),
                                cacheKey,
                                CachedRelease(
                                    version = newVersion,
                                    releaseNotes = notes,
                                    sizeStr = sizeStr,
                                    downloadUrl = resolvedDlUrl,
                                    updatedAt = updatedAt,
                                    downloadCount = totalDl,
                                    variants = variants.map { v ->
                                        MirrorVariant(v.filename, v.arch, v.size, v.downloadUrl, v.downloadCount)
                                    }
                                )
                            )
                        }

                        fun patchList(list: List<AppInfo>): List<AppInfo> = list.map { cur ->
                            if ((cur.id.isNotBlank() && cur.id == app.id) || cur.name == app.name) {
                                cur.copy(
                                    version = newVersion,
                                    size = sizeStr,
                                    downloadUrl = resolvedDlUrl,
                                    releaseNotes = notes,
                                    updatedAt = updatedAt,
                                    downloadCount = totalDl,
                                    variants = if (variants.isNotEmpty()) variants else cur.variants,
                                    isUpdateAvailable = updateAvail
                                )
                            } else cur
                        }
                        _apps.value = patchList(_apps.value)
                        _modApps.value = patchList(_modApps.value)
                    }
                } else if (app.size.isBlank() && app.downloadUrl.isNotBlank()) {
                    val probed = withContext(Dispatchers.IO) { GitHubApi.probeRemoteFileSize(app.downloadUrl) }
                    if (probed > 0L) {
                        val sizeStr = formatSize(probed)
                        fun patchSize(list: List<AppInfo>): List<AppInfo> = list.map { cur ->
                            if ((cur.id.isNotBlank() && cur.id == app.id) || cur.name == app.name) {
                                cur.copy(size = sizeStr)
                            } else cur
                        }
                        _apps.value = patchSize(_apps.value)
                        _modApps.value = patchSize(_modApps.value)
                    }
                }
            } finally {
                if (_resolvingAppId.value == key) _resolvingAppId.value = null
            }
        }
    }

    private suspend fun processCatalog(
        catalog: List<CatalogItem>,
        tracked: List<TrackedRepo>,
        userToken: String?,
        mirror: Map<String, MirrorEntry>?,
        allowRemoteReleaseFetch: Boolean = true,
        forceRefreshReleases: Boolean = false
    ): List<AppInfo> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(6)
        val curated = coroutineScope {
            catalog.map { item ->
                async {
                    semaphore.withPermit {
                        val label = when {
                            item.nostrRepo.isNotBlank() -> "GitWorkshop"
                            item.gitlabRepo.isNotBlank() -> "GitLab"
                            item.codebergRepo.isNotBlank() -> "Codeberg"
                            item.githubRepo.isNotBlank() -> "GitHub"
                            else -> "Website"
                        }
                        buildAppFromCatalogItem(
                            item = item,
                            userToken = userToken,
                            mirror = mirror,
                            isTracked = false,
                            forgeLabel = label,
                            allowRemoteReleaseFetch = allowRemoteReleaseFetch,
                            forceRefreshReleases = forceRefreshReleases
                        )
                    }
                }
            }.awaitAll()
        }
        val existingRepos = curated.mapNotNull { it.githubRepo.takeIf(String::isNotBlank)?.lowercase() }.toSet()
        val trackedApps = coroutineScope {
            tracked
                .filterNot { it.ownerRepo.isNotBlank() && it.ownerRepo.lowercase() in existingRepos }
                .map { tr ->
                    async {
                        semaphore.withPermit {
                            val label = when (tr.forge) {
                                "GITWORKSHOP" -> "GitWorkshop"
                                "GITLAB" -> "GitLab"
                                "CODEBERG" -> "Codeberg"
                                "DIRECT" -> if (tr.downloadUrl.isNotBlank()) "Direct APK" else "Website"
                                else -> "GitHub"
                            }
                            buildAppFromCatalogItem(
                                item = tr.toCatalogItem(),
                                userToken = userToken,
                                mirror = null,
                                isTracked = true,
                                forgeLabel = label,
                                allowRemoteReleaseFetch = allowRemoteReleaseFetch,
                                forceRefreshReleases = forceRefreshReleases
                            )
                        }
                    }
                }.awaitAll()
        }
        (trackedApps + curated).distinctBy { it.id.ifBlank { it.name } }
    }

    private suspend fun buildAppFromCatalogItem(
        item: CatalogItem,
        userToken: String?,
        mirror: Map<String, MirrorEntry>?,
        isTracked: Boolean,
        forgeLabel: String,
        isLocalMod: Boolean = false,
        allowRemoteReleaseFetch: Boolean = true,
        forceRefreshReleases: Boolean = false
    ): AppInfo {
        val appCtx = getApplication<Application>()
        val pm = appCtx.packageManager
        val ignored = StorePreferences.getIgnoredUpdates(appCtx)
        val id = item.id.ifBlank { item.name.lowercase().replace(Regex("[^a-z0-9]"), "") }

        var version = item.version.ifBlank { "N/A" }
        var sizeStr = item.size
        var actualDownloadUrl = item.downloadUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }.orEmpty()
        var isInstalled = false
        var installedVersion: String? = null
        var isLaunchable = false
        var isUpdateAvailable = false
        var resolvedPkg = item.packageName
        var releaseNotes = "No release notes available."
        var downloadCount = 0L
        var updatedAt = ""
        var stars = 0
        var variants: List<ApkVariant> = emptyList()

        val repoCacheKey = when {
            item.githubRepo.isNotBlank() -> "gh:${item.githubRepo.lowercase()}"
            item.gitlabRepo.isNotBlank() -> "gl:${item.gitlabDomain}:${item.gitlabRepo.lowercase()}"
            item.codebergRepo.isNotBlank() -> "cb:${item.codebergRepo.lowercase()}"
            item.nostrRepo.isNotBlank() -> "gw:${item.nostrRepo}"
            else -> ""
        }

        val mEntry = GitHubApi.lookupMirrorEntry(mirror, item, repoCacheKey)
        if (mEntry != null) {
            if (mEntry.version.isNotBlank()) version = mEntry.version
            val resolvedBytes = mEntry.size.takeIf { it > 0L }
                ?: mEntry.variants.firstOrNull { it.size > 0L }?.size
                ?: 0L
            if (resolvedBytes > 0L) sizeStr = formatSize(resolvedBytes)
            if (mEntry.releaseNotes.isNotBlank()) releaseNotes = mEntry.releaseNotes
            if (mEntry.downloadUrl.isNotBlank()) actualDownloadUrl = mEntry.downloadUrl
            downloadCount = mEntry.downloadCount
            updatedAt = mEntry.updatedAt
            stars = mEntry.stars
            variants = mEntry.variants.map { v ->
                ApkVariant(
                    filename = v.filename,
                    arch = v.arch,
                    size = v.size,
                    downloadUrl = v.downloadUrl,
                    downloadCount = v.downloadCount
                )
            }
        }

        val needsHydration = mEntry == null ||
            sizeStr.isBlank() ||
            (repoCacheKey.isNotBlank() && variants.isEmpty()) ||
            (downloadCount == 0L && item.githubRepo.contains("/"))

        if (needsHydration && repoCacheKey.isNotBlank()) {
            val cachedRel = if (!forceRefreshReleases) ReleaseCache.get(appCtx, repoCacheKey) else null
            val cacheHasStats = cachedRel != null &&
                (cachedRel.sizeStr.isNotBlank() || cachedRel.downloadCount > 0L)
            if (cachedRel != null && cacheHasStats && !forceRefreshReleases) {
                if (cachedRel.version.isNotBlank()) version = cachedRel.version
                if (sizeStr.isBlank() && cachedRel.sizeStr.isNotBlank()) sizeStr = cachedRel.sizeStr
                if (releaseNotes == "No release notes available." && cachedRel.releaseNotes.isNotBlank()) releaseNotes = cachedRel.releaseNotes
                if (updatedAt.isBlank() && cachedRel.updatedAt.isNotBlank()) updatedAt = cachedRel.updatedAt
                downloadCount = maxOf(downloadCount, cachedRel.downloadCount)
                if (actualDownloadUrl.isBlank()) actualDownloadUrl = cachedRel.downloadUrl
                if (variants.isEmpty()) {
                    variants = cachedRel.variants.map { v ->
                        ApkVariant(v.filename, v.arch, v.size, v.downloadUrl, v.downloadCount)
                    }
                }
            } else if (allowRemoteReleaseFetch) {
                val releases: List<GitHubRelease> = try {
                    when {
                        item.githubRepo.contains("/") -> {
                            val parts = item.githubRepo.split("/")
                            GitHubApi.getReleases(parts[0], parts[1], userToken, perPage = 12)
                        }
                        item.gitlabRepo.contains("/") -> {
                            GitHubApi.getGitLabReleases(item.gitlabRepo, item.gitlabDomain, perPage = 8)
                        }
                        item.codebergRepo.contains("/") -> {
                            GitHubApi.getCodebergReleases(item.codebergRepo, limit = 12)
                        }
                        item.nostrRepo.isNotBlank() -> {
                            listOfNotNull(GitWorkshopApi.getLatestRelease(item.nostrRepo))
                        }
                        else -> emptyList()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                val release = GitHubApi.pickPrimaryRelease(releases)

                if (release != null) {
                    if (release.tagName.isNotBlank()) version = release.tagName
                    if (release.body.isNotBlank()) releaseNotes = release.body
                    if (release.publishedAt.isNotBlank()) updatedAt = release.publishedAt

                    val apkAssets = release.assets.filter { GitHubApi.isInstallableAsset(it.name) }
                    if (apkAssets.isNotEmpty()) {
                        variants = apkAssets.map { asset ->
                            ApkVariant(
                                filename = asset.name,
                                arch = detectArch(asset.name),
                                size = asset.size,
                                downloadUrl = asset.downloadUrl,
                                downloadCount = asset.downloadCount
                            )
                        }
                        val mainAsset = apkAssets.firstOrNull { detectArch(it.name) == "arm64-v8a" }
                            ?: apkAssets.firstOrNull { detectArch(it.name) == "universal" }
                            ?: apkAssets.firstOrNull()
                        if (mainAsset != null) {
                            if (mainAsset.size > 0L) sizeStr = formatSize(mainAsset.size)
                            if (mainAsset.downloadUrl.isNotBlank()) actualDownloadUrl = mainAsset.downloadUrl
                        }
                    }
                    downloadCount = maxOf(downloadCount, GitHubApi.sumInstallableDownloads(releases))

                    if (actualDownloadUrl.isNotBlank() || variants.isNotEmpty()) {
                        ReleaseCache.put(
                            appCtx,
                            repoCacheKey,
                            CachedRelease(
                                version = version,
                                releaseNotes = releaseNotes,
                                sizeStr = sizeStr,
                                downloadUrl = actualDownloadUrl,
                                updatedAt = updatedAt,
                                downloadCount = downloadCount,
                                variants = variants.map { v ->
                                    MirrorVariant(v.filename, v.arch, v.size, v.downloadUrl, v.downloadCount)
                                }
                            ),
                            flushToDisk = false
                        )
                    }
                } else {
                    // Fallback to stale cached release if network lookup returned null
                    ReleaseCache.getStaleIfAvailable(appCtx, repoCacheKey)?.let { stale ->
                        if (stale.version.isNotBlank()) version = stale.version
                        if (sizeStr.isBlank() && stale.sizeStr.isNotBlank()) sizeStr = stale.sizeStr
                        if (releaseNotes == "No release notes available." && stale.releaseNotes.isNotBlank()) releaseNotes = stale.releaseNotes
                        if (updatedAt.isBlank() && stale.updatedAt.isNotBlank()) updatedAt = stale.updatedAt
                        downloadCount = maxOf(downloadCount, stale.downloadCount)
                        if (actualDownloadUrl.isBlank()) actualDownloadUrl = stale.downloadUrl
                        if (variants.isEmpty()) {
                            variants = stale.variants.map { v ->
                                ApkVariant(v.filename, v.arch, v.size, v.downloadUrl, v.downloadCount)
                            }
                        }
                    }
                }
            }
        }

        if (item.packageName.isNotBlank() || item.name.isNotBlank()) {
            val match = checkInstalled(pm, item.packageName, item.name)
            isInstalled = match.isInstalled
            installedVersion = match.installedVersion
            isLaunchable = match.isLaunchable
            if (resolvedPkg.isBlank()) resolvedPkg = match.resolvedPackageName
            if (isInstalled && installedVersion != null) {
                isUpdateAvailable = VersionUtils.isNewerVersion(installedVersion, version)
            }
        }

        return AppInfo(
            name = item.name,
            id = id,
            tagline = item.tagline,
            description = item.description,
            icon = item.icon.ifBlank {
                if (!isTracked && item.githubRepo.contains("/")) "https://github.com/${item.githubRepo.split("/")[0]}.png"
                else ""
            },
            repoUrl = item.repoUrl,
            githubRepo = item.githubRepo,
            gitlabRepo = item.gitlabRepo,
            gitlabDomain = item.gitlabDomain,
            codebergRepo = item.codebergRepo,
            nostrRepo = item.nostrRepo,
            category = item.category,
            author = item.author,
            screenshots = item.screenshots,
            bannerUrl = item.bannerUrl,
            developerAvatarUrl = item.developerAvatarUrl,
            promoImageUrl = item.promoImageUrl,
            featured = item.featured,
            tags = item.tags,
            license = item.license,
            websiteUrl = item.websiteUrl,
            donateUrl = item.donateUrl,
            isTrackedByUser = isTracked,
            forgeLabel = forgeLabel,
            isMod = item.isMod || item.section.equals("mod", ignoreCase = true),
            isLocalMod = isLocalMod,
            modFeatures = item.modFeatures,
            baseVersion = item.baseVersion,
            version = version,
            installedVersion = installedVersion,
            size = sizeStr,
            downloadUrl = actualDownloadUrl,
            packageName = resolvedPkg,
            isInstalled = isInstalled,
            isLaunchable = isLaunchable,
            isUpdateAvailable = isUpdateAvailable,
            isUpdateIgnored = ignored.contains(id),
            releaseNotes = releaseNotes,
            updatedAt = updatedAt,
            stars = stars,
            downloadCount = downloadCount,
            variants = variants
        )
    }

    private fun TrackedRepo.toCatalogItem(): CatalogItem = CatalogItem(
        id = id,
        name = name,
        tagline = tagline,
        description = description,
        icon = iconUrl,
        repoUrl = repoUrl,
        githubRepo = if (forge == "GITHUB") ownerRepo else "",
        gitlabRepo = if (forge == "GITLAB") ownerRepo else "",
        gitlabDomain = if (forge == "GITLAB") domain else "",
        codebergRepo = if (forge == "CODEBERG") ownerRepo else "",
        nostrRepo = if (forge == "GITWORKSHOP") ownerRepo else "",
        category = category,
        author = author,
        packageName = packageName,
        downloadUrl = downloadUrl,
        websiteUrl = websiteUrl,
        license = license,
        version = version,
        screenshots = screenshots,
        bannerUrl = bannerUrl,
        developerAvatarUrl = developerAvatarUrl,
        promoImageUrl = promoImageUrl,
        tags = tags,
        donateUrl = donateUrl
    )

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
    }

    private data class InstalledMatch(
        val isInstalled: Boolean,
        val installedVersion: String?,
        val isLaunchable: Boolean,
        val resolvedPackageName: String
    )

    private fun checkInstalled(
        pm: PackageManager,
        packageName: String,
        appName: String = ""
    ): InstalledMatch {
        if (packageName.isNotBlank()) {
            try {
                val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, 0)
                }
                val installedVersion = pInfo.versionName ?: "0"
                val hasLaunchIntent = runCatching { pm.getLaunchIntentForPackage(packageName) != null }.getOrDefault(false)
                return InstalledMatch(true, installedVersion, hasLaunchIntent, packageName)
            } catch (_: Exception) { }
        }

        if (appName.isNotBlank()) {
            try {
                val installedApps = pm.getInstalledApplications(0)
                val labelMatch = installedApps.firstOrNull { app ->
                    val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault("")
                    label.trim().equals(appName.trim(), ignoreCase = true)
                }
                if (labelMatch != null) {
                    val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(labelMatch.packageName, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(labelMatch.packageName, 0)
                    }
                    val launchable = runCatching { pm.getLaunchIntentForPackage(labelMatch.packageName) != null }.getOrDefault(false)
                    return InstalledMatch(true, pInfo.versionName ?: "0", launchable, labelMatch.packageName)
                }
            } catch (_: Exception) { }
        }
        return InstalledMatch(false, null, false, packageName)
    }

    private fun cacheKeyFor(app: AppInfo): String = when {
        app.githubRepo.isNotBlank() -> "gh:${app.githubRepo.lowercase()}"
        app.gitlabRepo.isNotBlank() -> "gl:${app.gitlabDomain}:${app.gitlabRepo.lowercase()}"
        app.codebergRepo.isNotBlank() -> "cb:${app.codebergRepo.lowercase()}"
        app.nostrRepo.isNotBlank() -> "gw:${app.nostrRepo}"
        else -> ""
    }

    private fun detectArch(filename: String): String {
        val lower = filename.lowercase()
        return when {
            lower.contains("arm64-v8a") || lower.contains("arm64") || lower.contains("aarch64") -> "arm64-v8a"
            lower.contains("armeabi-v7a") || lower.contains("armv7") || lower.contains("armeabi") -> "armeabi-v7a"
            lower.contains("x86_64") -> "x86_64"
            lower.contains("x86") -> "x86"
            lower.contains("universal") -> "universal"
            else -> "universal"
        }
    }
}
