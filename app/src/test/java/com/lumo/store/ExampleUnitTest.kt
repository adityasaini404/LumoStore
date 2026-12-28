package com.lumo.store

import com.lumo.store.data.ApkVariant
import com.lumo.store.data.CatalogItem
import com.lumo.store.data.ForgeSource
import com.lumo.store.data.GitHubApi
import com.lumo.store.data.GitHubAsset
import com.lumo.store.data.GitHubRelease
import com.lumo.store.data.GitWorkshopApi
import com.lumo.store.data.ImageHostKind
import com.lumo.store.data.ImageHostValidator
import com.lumo.store.data.LauncherIconManager
import com.lumo.store.data.LumoSupportConfig
import com.lumo.store.data.MirrorEntry
import com.lumo.store.data.ModEntry
import com.lumo.store.data.ThemeManager
import com.lumo.store.data.TrackedReposManager
import com.lumo.store.data.UserProfileManager
import com.lumo.store.data.VersionUtils
import com.lumo.store.data.selectBestVariant
import com.lumo.store.platform.ApkBundleHelper
import com.lumo.store.platform.ApkInspector
import com.lumo.store.platform.SentinelAppResult
import com.lumo.store.screens.SubmitFormHelper
import com.lumo.store.ui.components.FormatUtils
import com.lumo.store.ui.components.LumoBadgeHelper
import com.lumo.store.ui.components.LumoBadgeStyle
import com.lumo.store.ui.theme.LumoThemes
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import com.lumo.store.viewmodel.DownloadViewModel
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun versionComparison_handlesPrefixesAndBuildMeta() {
        assertTrue(VersionUtils.isNewerVersion("1.1.0", "v1.2.0"))
        assertTrue(VersionUtils.isNewerVersion("1.0", "1.0.1"))
        assertFalse(VersionUtils.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(VersionUtils.isNewerVersion("1.5.0 (100)", "v1.5.0"))
        assertFalse(VersionUtils.isNewerVersion("1.0.0", "N/A"))
    }

    @Test
    fun githubRepoNormalization_handlesUrlsAndSlashes() {
        assertEquals("adityasaini404/LumoStore", GitHubApi.normalizeGithubRepo("https://github.com/adityasaini404/LumoStore/"))
        assertEquals("adityasaini404/LumoStore", GitHubApi.normalizeGithubRepo("https://github.com/adityasaini404/LumoStore/releases/latest"))
        assertEquals("adityasaini404/LumoStore", GitHubApi.normalizeGithubRepo("adityasaini404/LumoStore.git"))
    }

    @Test
    fun imageUrlNormalization_convertsBlobToRaw() {
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/icon.png",
            GitHubApi.normalizeImageUrl("https://github.com/user/repo/blob/main/icon.png?raw=true")
        )
    }

    @Test
    fun catalogParserAndEncoder_roundTripSafely() {
        val raw = """
            [
              {
                "name": "Lumo Notes",
                "description": "Fast \"markdown\" notes\nwith newlines",
                "githubRepo": "https://github.com/user/lumo-notes/",
                "category": "Productivity"
              }
            ]
        """.trimIndent()
        val parsed = GitHubApi.parseCatalog(raw)
        assertEquals(1, parsed.size)
        assertEquals("lumonotes", parsed.first().id)
        assertEquals("user/lumo-notes", parsed.first().githubRepo)
        assertEquals("https://github.com/user/lumo-notes", parsed.first().repoUrl)

        val encoded = GitHubApi.encodeCatalogSubmissionJson(
            CatalogItem(name = "Test \"App\"", description = "Line 1\nLine 2", githubRepo = "a/b")
        )
        val reparsed = GitHubApi.parseCatalog(encoded)
        assertEquals(1, reparsed.size)
        assertEquals("Test \"App\"", reparsed.first().name)
        assertEquals("Line 1\nLine 2", reparsed.first().description)
    }

    @Test
    fun variantSelection_prefersLockedThenDeviceAbiThenUniversal() {
        val armv7 = ApkVariant(filename = "app-armv7.apk", arch = "armeabi-v7a")
        val arm64 = ApkVariant(filename = "app-arm64.apk", arch = "arm64-v8a")
        val universal = ApkVariant(filename = "app-universal.apk", arch = "universal")

        assertEquals(arm64, selectBestVariant(listOf(armv7, universal, arm64), listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals(armv7, selectBestVariant(listOf(armv7, universal, arm64), listOf("arm64-v8a"), preferredArch = "armeabi-v7a"))
        assertEquals(universal, selectBestVariant(listOf(armv7, universal), listOf("x86_64")))
    }

    @Test
    fun multiForgeRepoParser_supportsGithubGitlabCodeberg() {
        val gh = TrackedReposManager.parseRepoUrl("https://github.com/RookieEnough/Orion-Store")
        assertEquals(Triple(ForgeSource.GITHUB, "RookieEnough/Orion-Store", "https://github.com"), gh)

        val gl = TrackedReposManager.parseRepoUrl("https://gitlab.com/AuroraOSS/AuroraStore")
        assertEquals(Triple(ForgeSource.GITLAB, "AuroraOSS/AuroraStore", "https://gitlab.com"), gl)

        val cb = TrackedReposManager.parseRepoUrl("https://codeberg.org/Freeyourgadget/Gadgetbridge")
        assertEquals(Triple(ForgeSource.CODEBERG, "Freeyourgadget/Gadgetbridge", "https://codeberg.org"), cb)
    }

    @Test
    fun apkInspector_detectsFrameworksTrackersAndPermLabels() {
        val frameworks = ApkInspector.detectFrameworks(
            entries = listOf("assets/flutter_assets/kernel_blob.bin", "lib/arm64-v8a/libflutter.so"),
            packages = setOf("androidx/compose/runtime")
        )
        assertTrue("Flutter" in frameworks)
        assertTrue("Jetpack Compose" in frameworks)

        val trackers = ApkInspector.detectTrackers(setOf("com/google/firebase/analytics/zzb", "io/sentry/core"))
        assertEquals(2, trackers.size)

        assertEquals("Read contacts", ApkInspector.permLabel("android.permission.READ_CONTACTS"))
    }

    @Test
    fun bundleHelper_choosesMatchingAbiAndDpiSplits() {
        val splits = listOf(
            "base.apk",
            "split_config.arm64_v8a.apk",
            "split_config.armeabi_v7a.apk",
            "split_config.xxhdpi.apk",
            "split_config.mdpi.apk"
        )
        val picked = ApkBundleHelper.chooseMatchingSplits(splits, listOf("arm64-v8a"), 480)
        assertTrue("base.apk" in picked)
        assertTrue("split_config.arm64_v8a.apk" in picked)
        assertTrue("split_config.xxhdpi.apk" in picked)
        assertFalse("split_config.armeabi_v7a.apk" in picked)
        assertFalse("split_config.mdpi.apk" in picked)
    }

    @Test
    fun assetFilter_acceptsApkAndBundles() {
        assertTrue(GitHubApi.isInstallableAsset("app-release.apk"))
        assertTrue(GitHubApi.isInstallableAsset("app-bundle.apks"))
        assertTrue(GitHubApi.isInstallableAsset("game.xapk"))
        assertTrue(GitHubApi.isInstallableAsset("bundle.apkm"))
        assertFalse(GitHubApi.isInstallableAsset("checksums.sha256"))
    }

    @Test
    fun modEntryAndCatalog_roundTripGitlabCodebergAndMods() {
        val entry = ModEntry(
            id = "mod_player_x",
            name = "Player X Mod",
            version = "2.5.0",
            baseVersion = "2.4.9",
            author = "Lumo Modder",
            downloadUrl = "https://example.com/playerx.apk",
            modFeatures = listOf("Ad-Free", "Pro Unlocked")
        )
        val cat = entry.toCatalogItem()
        assertTrue(cat.isMod)
        assertEquals("mod", cat.section)
        assertEquals("2.4.9", cat.baseVersion)
        assertEquals(listOf("Ad-Free", "Pro Unlocked"), cat.modFeatures)

        val multiForge = CatalogItem(
            name = "Forge App",
            description = "From GitLab and Mod vault",
            gitlabRepo = "auroraoss/aurorastore",
            gitlabDomain = "gitlab.com",
            codebergRepo = "user/cb-app",
            downloadUrl = "https://example.com/app.apk",
            isMod = true,
            section = "mod",
            modFeatures = listOf("No Tracking"),
            baseVersion = "1.0.0",
            version = "1.0.1"
        )
        val encoded = GitHubApi.encodeCatalogSubmissionJson(multiForge)
        val decoded = GitHubApi.parseCatalog(encoded).first()
        assertTrue(decoded.isMod)
        assertEquals("mod", decoded.section)
        assertEquals("auroraoss/aurorastore", decoded.gitlabRepo)
        assertEquals("user/cb-app", decoded.codebergRepo)
        assertEquals(listOf("No Tracking"), decoded.modFeatures)
        assertEquals("1.0.0", decoded.baseVersion)
        assertEquals("1.0.1", decoded.version)
    }

    @Test
    fun sentinelAppResult_storesSecurityMetricsCleanly() {
        val clean = SentinelAppResult(
            appName = "CleanApp",
            packageName = "com.example.clean",
            versionName = "1.2.0",
            trackers = emptyList(),
            dangerousPermCount = 0,
            debugSigned = false,
            debuggable = false,
            page16kReady = true,
            frameworks = listOf("Jetpack Compose"),
            riskScore = 0
        )
        assertEquals(0, clean.riskScore)
        assertTrue(clean.trackers.isEmpty())
        assertEquals(true, clean.page16kReady)
    }

    @Test
    fun gitworkshopParser_supportsDecentralizedNostrUrlsAndNpub() {
        val npubHex = GitWorkshopApi.decodeNpubToHex("npub180cvv07tjdrrgpa0j7j7tmnyl2yr6yr7l8j4s3evf6u64th6gkwsyjh6w6")
        assertEquals("3bf0c63fcb93463407af97a5e5ee64fa883d107ef9e558472c4eb9aaaefa459d", npubHex)

        val gwUrl = "https://gitworkshop.dev/npub180cvv07tjdrrgpa0j7j7tmnyl2yr6yr7l8j4s3evf6u64th6gkwsyjh6w6/ngit"
        val parsed = TrackedReposManager.parseRepoUrl(gwUrl)
        assertNotNull(parsed)
        assertEquals(ForgeSource.GITWORKSHOP, parsed!!.first)
        assertTrue(parsed.second.endsWith("/ngit"))

        val nostrUri = GitWorkshopApi.parseTarget("nostr://danconwaydev.com/relay.ngit.dev/ngit")
        assertNotNull(nostrUri)
        assertEquals("ngit", nostrUri!!.identifier)

        val cat = CatalogItem(
            name = "Nostr Git",
            description = "Decentralized app",
            nostrRepo = "npub180cvv07tjdrrgpa0j7j7tmnyl2yr6yr7l8j4s3evf6u64th6gkwsyjh6w6/ngit"
        )
        val encoded = GitHubApi.encodeCatalogSubmissionJson(cat)
        val decoded = GitHubApi.parseCatalog(encoded).first()
        assertEquals(cat.nostrRepo, decoded.nostrRepo)
    }

    @Test
    fun submitFormHelper_normalizesMultiForgeAndWebsiteSubmissions() {
        assertEquals("GitLab", TrackedReposManager.detectSourceType("https://gitlab.com/AuroraOSS/AuroraStore"))
        assertEquals("Codeberg", TrackedReposManager.detectSourceType("https://codeberg.org/Freeyourgadget/Gadgetbridge"))
        assertEquals("Website / APK", TrackedReposManager.detectSourceType("https://example.org/releases/app-v1.apk"))

        val (glHost, glPath) = TrackedReposManager.parseGitLabInput("https://git.f-droid.org/fdroid/fdroidclient/-/releases")
        assertEquals("git.f-droid.org", glHost)
        assertEquals("fdroid/fdroidclient", glPath)

        val cbPath = TrackedReposManager.normalizeCodebergRepo("https://codeberg.org/Freeyourgadget/Gadgetbridge/releases")
        assertEquals("Freeyourgadget/Gadgetbridge", cbPath)

        val websiteMissing = SubmitFormHelper.buildMissingFields(
            sourceType = "Website / APK",
            name = "My Web App",
            repoUrl = "",
            githubRepo = "",
            gitlabRepo = "",
            codebergRepo = "",
            nostrRepo = "",
            downloadUrl = "",
            websiteUrl = "https://myapp.example.com"
        )
        assertTrue(websiteMissing.isEmpty())

        val builtGl = SubmitFormHelper.buildCatalogItem(
            sourceType = "GitLab",
            repoUrl = "https://git.f-droid.org/fdroid/fdroidclient/-/releases",
            name = "F-Droid",
            tagline = "Free Software Catalog",
            description = "",
            author = "",
            githubRepo = "",
            gitlabRepo = "",
            gitlabDomain = "gitlab.com",
            codebergRepo = "",
            nostrRepo = "",
            category = "Utility",
            packageName = "org.fdroid.fdroid",
            screenshots = emptyList(),
            downloadUrl = "",
            license = "GPL-3.0",
            websiteUrl = "",
            appVersion = "",
            iconUrl = ""
        )
        assertEquals("fdroid/fdroidclient", builtGl.gitlabRepo)
        assertEquals("git.f-droid.org", builtGl.gitlabDomain)
        assertEquals("https://git.f-droid.org/fdroid/fdroidclient", builtGl.repoUrl)
        assertEquals("fdroid", builtGl.author)
    }

    @Test
    fun submitFormHelper_validatesAndBuildsAllFiveSourcesIndependently() {
        val gh = SubmitFormHelper.buildCatalogItem(
            sourceType = "GitHub",
            repoUrl = "https://github.com/adityasaini404/LumoStore",
            name = "Lumo Store",
            tagline = "Open-source app store",
            description = "",
            author = "",
            githubRepo = "https://github.com/adityasaini404/LumoStore",
            gitlabRepo = "ignored/gl",
            gitlabDomain = "gitlab.com",
            codebergRepo = "ignored/cb",
            nostrRepo = "ignored/nostr",
            category = "Utility",
            packageName = "com.lumo.store",
            screenshots = emptyList(),
            downloadUrl = "",
            license = "MIT",
            websiteUrl = "",
            appVersion = "",
            iconUrl = "",
            developerAvatarUrl = "https://github.com/adityasaini404.png",
            tags = listOf("android", "compose"),
            donateUrl = "https://github.com/sponsors/adityasaini404"
        )
        assertEquals("adityasaini404/LumoStore", gh.githubRepo)
        assertEquals("", gh.gitlabRepo)
        assertEquals("", gh.codebergRepo)
        assertEquals("", gh.nostrRepo)
        // App icon URL must remain empty when not explicitly provided by developer
        assertEquals("", gh.icon)
        assertEquals("https://github.com/adityasaini404.png", gh.developerAvatarUrl)
        assertEquals(listOf("android", "compose"), gh.tags)
        assertEquals("https://github.com/sponsors/adityasaini404", gh.donateUrl)

        val cb = SubmitFormHelper.buildCatalogItem(
            sourceType = "Codeberg",
            repoUrl = "",
            name = "Gadgetbridge",
            tagline = "",
            description = "",
            author = "",
            githubRepo = "ignored/gh",
            gitlabRepo = "",
            gitlabDomain = "gitlab.com",
            codebergRepo = "https://codeberg.org/Freeyourgadget/Gadgetbridge/releases",
            nostrRepo = "",
            category = "Tools",
            packageName = "",
            screenshots = emptyList(),
            downloadUrl = "",
            license = "",
            websiteUrl = "",
            appVersion = "",
            iconUrl = ""
        )
        assertEquals("Freeyourgadget/Gadgetbridge", cb.codebergRepo)
        assertEquals("", cb.githubRepo)
        assertEquals("https://codeberg.org/Freeyourgadget/Gadgetbridge", cb.repoUrl)

        val direct = SubmitFormHelper.buildCatalogItem(
            sourceType = "Website / APK",
            repoUrl = "",
            name = "DirectApp",
            tagline = "",
            description = "",
            author = "Indie Studio",
            githubRepo = "ignored/gh",
            gitlabRepo = "ignored/gl",
            gitlabDomain = "",
            codebergRepo = "",
            nostrRepo = "",
            category = "Media",
            packageName = "org.indie.direct",
            screenshots = emptyList(),
            downloadUrl = "https://example.org/direct-v2.apk",
            license = "GPL-3.0",
            websiteUrl = "https://example.org",
            appVersion = "2.0.0",
            iconUrl = ""
        )
        assertEquals("", direct.githubRepo)
        assertEquals("https://example.org/direct-v2.apk", direct.downloadUrl)
        assertEquals("https://example.org", direct.websiteUrl)
        assertEquals("2.0.0", direct.version)
    }

    @Test
    fun launcherIconsAndProfileConfig_haveUniqueAliasesAndPresets() {
        val icons = LauncherIconManager.allIcons
        assertEquals(5, icons.size)
        assertEquals(icons.size, icons.map { it.id }.distinct().size)
        assertEquals(icons.size, icons.map { it.aliasClassName }.distinct().size)
        assertTrue(icons.all { it.aliasClassName.startsWith("com.lumo.store.MainActivityAlias") })

        assertEquals(8, UserProfileManager.AVATAR_COUNT)
        assertTrue(UserProfileManager.presetRoles.contains("FOSS Explorer"))
        assertTrue(UserProfileManager.presetRoles.contains("Indie Developer"))
        assertEquals(4, LumoThemes.all.size)
        assertTrue(LumoThemes.all.any { it.id == "Lumo Nocturne" })
        assertTrue(LumoThemes.all.any { it.id == "Lumo Daylight" })
        assertTrue(LumoThemes.all.any { it.id == "AMOLED" })
        assertTrue(LumoThemes.all.any { it.id == "Obsidian Mint" })
        assertEquals("Lumo Nocturne", LumoThemes.find("Cyber Grape").id)
        assertEquals("Lumo Daylight", LumoThemes.find("Nordic Ice").id)
    }

    @Test
    fun imageHostValidator_recognizesAndNormalizesExternalHosts() {
        val cloudinary = ImageHostValidator.validate("https://res.cloudinary.com/demo/image/upload/v1/lumo_icon.png")
        assertTrue(cloudinary.isValid)
        assertEquals(ImageHostKind.CLOUDINARY, cloudinary.hostKind)

        val imgurShare = ImageHostValidator.validate("https://imgur.com/AbCdE12")
        assertTrue(imgurShare.isValid)
        assertEquals(ImageHostKind.IMGUR, imgurShare.hostKind)
        assertEquals("https://i.imgur.com/AbCdE12.png", imgurShare.normalizedUrl)

        val imgurGallery = ImageHostValidator.validate("https://imgur.com/gallery/xyz123")
        assertFalse(imgurGallery.isValid)

        val imgbbDirect = ImageHostValidator.validate("https://i.ibb.co/abc123/banner.webp")
        assertTrue(imgbbDirect.isValid)
        assertEquals(ImageHostKind.IMGBB, imgbbDirect.hostKind)

        val postimages = ImageHostValidator.validate("https://i.postimg.cc/test123/shot.jpg")
        assertTrue(postimages.isValid)
        assertEquals(ImageHostKind.POSTIMAGES, postimages.hostKind)

        val imagekit = ImageHostValidator.validate("https://ik.imagekit.io/lumo/promo.png")
        assertTrue(imagekit.isValid)
        assertEquals(ImageHostKind.IMAGEKIT, imagekit.hostKind)

        val firebase = ImageHostValidator.validate("https://firebasestorage.googleapis.com/v0/b/app/o/icon.png?alt=media")
        assertTrue(firebase.isValid)
        assertEquals(ImageHostKind.FIREBASE_STORAGE, firebase.hostKind)

        val supabase = ImageHostValidator.validate("https://xyz.supabase.co/storage/v1/object/public/assets/banner.png")
        assertTrue(supabase.isValid)
        assertEquals(ImageHostKind.SUPABASE_STORAGE, supabase.hostKind)

        val invalidScheme = ImageHostValidator.validate("ftp://example.com/icon.png")
        assertFalse(invalidScheme.isValid)
    }

    @Test
    fun themeManagerAndFormatUtils_preserveLumoIdentityDefaults() {
        assertEquals("Lumo Nocturne", ThemeManager.normalizeThemeName("Orion Dark"))
        assertEquals("Lumo Daylight", ThemeManager.normalizeThemeName("Orion Light"))
        assertEquals("System Default", ThemeManager.normalizeThemeName("System"))
        assertTrue(LumoThemes.isDarkForTheme("System Default", systemIsDark = true))
        assertFalse(LumoThemes.isDarkForTheme("System Default", systemIsDark = false))
        assertTrue(LumoThemes.isDarkForTheme("Lumo Nocturne", systemIsDark = false))
        assertFalse(LumoThemes.isDarkForTheme("Lumo Daylight", systemIsDark = true))

        assertEquals("4.8", FormatUtils.computeDisplayRating(stars = 3000, downloads = 50000L))
        assertNull(FormatUtils.computeDisplayRating(stars = 0, downloads = 0L))
        assertEquals("1.5M", FormatUtils.formatDownloads(1_500_000L))

        val richMediaItem = SubmitFormHelper.buildCatalogItem(
            sourceType = "GitHub",
            repoUrl = "https://github.com/lumo/sample",
            name = "Sample Media",
            tagline = "Test",
            description = "Rich media test",
            author = "Lumo",
            githubRepo = "",
            gitlabRepo = "",
            gitlabDomain = "",
            codebergRepo = "",
            nostrRepo = "",
            category = "Media",
            packageName = "",
            screenshots = listOf("https://github.com/u/r/blob/main/shot1.png"),
            downloadUrl = "",
            license = "MIT",
            websiteUrl = "",
            appVersion = "1.0.0",
            iconUrl = "https://res.cloudinary.com/demo/image/upload/icon.png",
            bannerUrl = "https://i.ibb.co/xyz/banner.webp",
            developerAvatarUrl = "https://i.imgur.com/DevAv12.png",
            promoImageUrl = "https://ik.imagekit.io/lumo/promo.jpg"
        )
        assertEquals("https://raw.githubusercontent.com/u/r/main/shot1.png", richMediaItem.screenshots.first())
        assertEquals("https://i.ibb.co/xyz/banner.webp", richMediaItem.bannerUrl)
        assertEquals("https://i.imgur.com/DevAv12.png", richMediaItem.developerAvatarUrl)
        assertEquals("https://ik.imagekit.io/lumo/promo.jpg", richMediaItem.promoImageUrl)
    }

    @Test
    fun downloadStatesAndDialogState_coverFullLifecycleConsistently() {
        val expectedStates = setOf(
            DownloadStatus.Idle,
            DownloadStatus.Queued,
            DownloadStatus.Downloading,
            DownloadStatus.Paused,
            DownloadStatus.Completed,
            DownloadStatus.Failed,
            DownloadStatus.Cancelled,
            DownloadStatus.Installing
        )
        assertEquals(expectedStates, DownloadStatus.entries.toSet())

        val defaultState = DownloadState()
        assertEquals(DownloadStatus.Idle, defaultState.status)
        assertFalse(defaultState.isInstalled)

        val vm = DownloadViewModel()
        assertNull(vm.activeDialogTaskId.value)
        assertNull(vm.pendingInstallPrompt.value)
        assertNull(vm.permissionRequiredTask.value)

        val sanitized = GitHubApi.parseCatalog("""
            [{"name":"Sample","downloadUrl":"#","githubRepo":"https://github.com/u/r"}]
        """.trimIndent()).first()
        assertEquals("", sanitized.downloadUrl)
        assertEquals("u/r", sanitized.githubRepo)
    }

    @Test
    fun readmeExtractor_filtersBadgesAndResolvesScreenshots() {
        val md = """
            # My Cool App
            [![Build](https://img.shields.io/badge/build-passing-green)](https://example.com)
            ![Logo](./assets/ic_launcher.png)
            ![Hero Banner](./assets/hero_banner.png)
            ![Home Screen](./screenshots/home.png)
            <img src="https://i.imgur.com/Screen2.png" alt="Details" />
            Support me at https://ko-fi.com/mycooldev
        """.trimIndent()
        val (shots, banner) = GitHubApi.extractReadmeScreenshots(
            markdown = md,
            rawBaseUrl = "https://raw.githubusercontent.com/user/my-cool-app/main"
        )
        assertEquals("https://raw.githubusercontent.com/user/my-cool-app/main/assets/hero_banner.png", banner)
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/user/my-cool-app/main/screenshots/home.png",
                "https://i.imgur.com/Screen2.png"
            ),
            shots
        )
        assertEquals("https://ko-fi.com/mycooldev", GitHubApi.extractDonateUrl(md))
        assertEquals("My Cool App", GitHubApi.formatRepoDisplayName("my-cool_app"))
        assertEquals(
            "Fast offline-first Kotlin reader",
            GitHubApi.deriveTagline("Fast offline-first Kotlin reader. More details follow here.")
        )

        val media = GitHubApi.extractReadmeMedia(
            markdown = """
                ![Dev](https://github.com/myuser.png)
                ![App Logo](./assets/app_logo.png)
                ![Preview](./screenshots/screen_1.png)
            """.trimIndent(),
            rawBaseUrl = "https://raw.githubusercontent.com/myuser/cool-app/main"
        )
        assertEquals("https://raw.githubusercontent.com/myuser/cool-app/main/assets/app_logo.png", media.logoUrl)
        assertEquals(listOf("https://raw.githubusercontent.com/myuser/cool-app/main/screenshots/screen_1.png"), media.screenshots)

        val (treeLogo, treeShots) = GitHubApi.selectLogoAndScreenshotsFromTreePaths(
            paths = listOf(
                "README.md",
                "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
                "assets/icon.png",
                "fastlane/metadata/android/en-US/images/phoneScreenshots/01.png",
                "fastlane/metadata/android/en-US/images/phoneScreenshots/02.png",
                "assets/badges/get-it-on-lumo-store.png"
            ),
            rawBaseUrl = "https://raw.githubusercontent.com/myuser/cool-app/main"
        )
        assertEquals("https://raw.githubusercontent.com/myuser/cool-app/main/assets/icon.png", treeLogo)
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/myuser/cool-app/main/fastlane/metadata/android/en-US/images/phoneScreenshots/01.png",
                "https://raw.githubusercontent.com/myuser/cool-app/main/fastlane/metadata/android/en-US/images/phoneScreenshots/02.png"
            ),
            treeShots
        )
    }

    @Test
    fun badgeHelperAndChecksumMatcher_workAccurately() {
        val mdDark = LumoBadgeHelper.buildMarkdown("Lumo Notes", "https://github.com/u/lumo-notes", LumoBadgeStyle.DARK)
        assertTrue(mdDark.contains("get-it-on-lumo-store.svg"))
        assertTrue(mdDark.endsWith("(https://github.com/u/lumo-notes)"))

        val htmlLight = LumoBadgeHelper.buildHtml("Lumo Notes", "https://github.com/u/lumo-notes", LumoBadgeStyle.LIGHT, usePng = true)
        assertTrue(htmlLight.contains("get-it-on-lumo-store-light.png"))
        assertTrue(htmlLight.contains("height=\"68\""))

        val compact = LumoBadgeHelper.buildMarkdown("Lumo Notes", "https://github.com/u/lumo-notes", LumoBadgeStyle.COMPACT)
        assertTrue(compact.contains("available-on-lumo-store.svg"))

        val hash = "a3f5c8e21b4099112233445566778899aabbccddeeff00112233445566778899"
        assertTrue(ApkInspector.matchesReleaseChecksum(hash, "SHA-256: $hash"))
        assertFalse(ApkInspector.matchesReleaseChecksum(hash, "No checksum included"))
    }

    @Test
    fun githubIssuePayload_prefillsSingleCatalogObjectWithinUrlLimit() {
        val longShots = (1..8).map { "https://raw.githubusercontent.com/myuser/my-very-long-app-name/main/fastlane/metadata/android/en-US/images/phoneScreenshots/screen_0$it.png" }
        val item = SubmitFormHelper.buildCatalogItem(
            sourceType = "GitHub",
            repoUrl = "https://github.com/myuser/my-very-long-app-name",
            name = "My Cool App",
            tagline = "Clean open-source companion app",
            description = "Detailed description ".repeat(45),
            author = "myuser",
            githubRepo = "",
            gitlabRepo = "",
            gitlabDomain = "",
            codebergRepo = "",
            nostrRepo = "",
            category = "Utility",
            packageName = "org.myuser.coolapp",
            screenshots = longShots,
            downloadUrl = "",
            license = "MIT",
            websiteUrl = "https://example.org",
            appVersion = "1.2.3",
            iconUrl = "https://raw.githubusercontent.com/myuser/my-very-long-app-name/main/assets/logo.png"
        )

        val entryJson = GitHubApi.encodeCatalogEntryJson(item)
        assertTrue(entryJson.trimStart().startsWith("{"))
        assertTrue(entryJson.trimEnd().endsWith("}"))
        assertEquals(1, GitHubApi.parseCatalog("[$entryJson]").size)

        val payload = SubmitFormHelper.buildGitHubIssuePayload(item, "GitHub")
        assertTrue(payload.issueUrl.startsWith("https://github.com/adityasaini404/lumo-store-apps/issues/new?title="))
        assertTrue(payload.issueUrl.contains("body="))
        assertFalse(payload.body.contains("paste below", ignoreCase = true))
        assertTrue(payload.body.contains("```json"))
        assertTrue(payload.issueUrl.length <= 7200)
    }

    @Test
    fun supportConfig_buildsValidUpiPaymentUriWithCreatorId() {
        assertEquals("adityasaini404@ptaxis", LumoSupportConfig.CREATOR_UPI_ID)
        val uriNoAmt = LumoSupportConfig.buildUpiPayUrl()
        assertTrue(uriNoAmt.startsWith("upi://pay?pa=adityasaini404%40ptaxis"))
        assertTrue(uriNoAmt.contains("cu=INR"))

        val uriWithAmt = LumoSupportConfig.buildUpiPayUrl(amountInr = 99)
        assertTrue(uriWithAmt.contains("am=99"))
    }

    @Test
    fun mirrorAndReleaseAggregation_sumsAllNonDraftReleasesAndMatchesCaseInsensitively() {
        val r1 = GitHubRelease(
            tagName = "v2.0.0",
            prerelease = false,
            assets = listOf(
                GitHubAsset(name = "app-arm64.apk", size = 5_766_153L, downloadCount = 1200L),
                GitHubAsset(name = "SHA256SUMS.txt", size = 256L, downloadCount = 900L)
            )
        )
        val r2 = GitHubRelease(
            tagName = "v1.0.0",
            prerelease = false,
            assets = listOf(
                GitHubAsset(name = "app-universal.apk", size = 5_500_000L, downloadCount = 532L)
            )
        )
        val rDraft = GitHubRelease(
            tagName = "v3.0.0-draft",
            draft = true,
            assets = listOf(GitHubAsset(name = "draft.apk", size = 100L, downloadCount = 9999L))
        )

        val picked = GitHubApi.pickPrimaryRelease(listOf(rDraft, r1, r2))
        assertEquals("v2.0.0", picked?.tagName)
        assertEquals(1732L, GitHubApi.sumInstallableDownloads(listOf(rDraft, r1, r2)))

        val mirror = mapOf(
            "AdityaSaini404/DotMelo" to MirrorEntry(
                version = "v1.0.0",
                size = 5_766_153L,
                downloadCount = 1732L,
                latestDownloadCount = 1732L,
                releaseCount = 1
            )
        )
        val item = CatalogItem(name = "DotMelo", id = "dotmelo", githubRepo = "adityasaini404/dotmelo")
        val resolved = GitHubApi.lookupMirrorEntry(mirror, item)
        assertNotNull(resolved)
        assertEquals(1732L, resolved?.downloadCount)
        assertEquals(5_766_153L, resolved?.size)
    }
}
