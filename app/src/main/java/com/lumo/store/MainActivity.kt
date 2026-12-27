package com.lumo.store

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lumo.store.data.AppInfo
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.ThemeManager
import com.lumo.store.data.VersionUtils
import com.lumo.store.screens.*
import com.lumo.store.ui.components.BottomNavBar
import com.lumo.store.ui.components.DeveloperProfileSheet
import com.lumo.store.ui.components.LumoDownloadDialog
import com.lumo.store.ui.components.LumoSurfaceCard
import com.lumo.store.ui.components.SentinelSheet
import com.lumo.store.ui.theme.LumoTheme
import com.lumo.store.ui.theme.LumoThemes
import com.lumo.store.viewmodel.AppViewModel
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadViewModel
import kotlinx.coroutines.launch

private object LumoSplashSession {
    var shown = false
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            var currentTheme by remember { mutableStateOf(ThemeManager.getTheme(context)) }
            var customAccentArgb by remember { mutableStateOf(StorePreferences.getCustomAccentArgb(context)) }
            var useDynamicColor by remember { mutableStateOf(StorePreferences.isDynamicColor(context)) }
            var wifiOnly by remember { mutableStateOf(StorePreferences.isWifiOnly(context)) }
            var compactMode by remember { mutableStateOf(StorePreferences.isCompactMode(context)) }
            var cardStyle by remember { mutableStateOf(StorePreferences.getCardStyle(context)) }
            var reduceMotion by remember { mutableStateOf(StorePreferences.isReduceMotion(context)) }

            val systemDark = isSystemInDarkTheme()
            val isDark = remember(currentTheme, systemDark) {
                LumoThemes.isDarkForTheme(currentTheme, systemDark)
            }

            LaunchedEffect(isDark) {
                if (isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            LumoTheme(
                themeName = currentTheme,
                useDynamicColor = useDynamicColor,
                customAccentArgb = customAccentArgb,
                cardStyle = cardStyle,
                reduceMotion = reduceMotion
            ) {
                LumoNavHost(
                    currentTheme = currentTheme,
                    customAccentArgb = customAccentArgb,
                    useDynamicColor = useDynamicColor,
                    wifiOnly = wifiOnly,
                    compactMode = compactMode,
                    cardStyle = cardStyle,
                    reduceMotion = reduceMotion,
                    onThemeChange = { newTheme ->
                        currentTheme = newTheme
                        ThemeManager.setTheme(context, newTheme)
                    },
                    onCustomAccentChange = { argb ->
                        customAccentArgb = argb
                        StorePreferences.setCustomAccentArgb(context, argb)
                    },
                    onDynamicColorChange = { enabled ->
                        useDynamicColor = enabled
                        StorePreferences.setDynamicColor(context, enabled)
                    },
                    onWifiOnlyChange = { enabled ->
                        wifiOnly = enabled
                        StorePreferences.setWifiOnly(context, enabled)
                    },
                    onCompactModeChange = { enabled ->
                        compactMode = enabled
                        StorePreferences.setCompactMode(context, enabled)
                    },
                    onCardStyleChange = { style ->
                        cardStyle = style
                        StorePreferences.setCardStyle(context, style)
                    },
                    onReduceMotionChange = { reduced ->
                        reduceMotion = reduced
                        StorePreferences.setReduceMotion(context, reduced)
                    }
                )
            }
        }
    }
}

@Composable
fun LumoNavHost(
    currentTheme: String,
    customAccentArgb: Long?,
    useDynamicColor: Boolean,
    wifiOnly: Boolean,
    compactMode: Boolean,
    cardStyle: String,
    reduceMotion: Boolean,
    onThemeChange: (String) -> Unit,
    onCustomAccentChange: (Long?) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onCardStyleChange: (String) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val viewModel: AppViewModel = viewModel()
    val downloadViewModel: DownloadViewModel = viewModel()
    val scope = rememberCoroutineScope()

    val apps by viewModel.apps.collectAsState()
    val modApps by viewModel.modApps.collectAsState()
    val loadingApps by viewModel.loading.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val lastSyncedAt by viewModel.lastSyncedAt.collectAsState()
    val mirrorCount by viewModel.mirrorCount.collectAsState()
    val downloadState by downloadViewModel.downloadState.collectAsState()
    val downloadTasks by downloadViewModel.downloadTasks.collectAsState()
    val activeDialogTaskId by downloadViewModel.activeDialogTaskId.collectAsState()
    val pendingInstallPrompt by downloadViewModel.pendingInstallPrompt.collectAsState()
    val permissionRequiredTask by downloadViewModel.permissionRequiredTask.collectAsState()
    val developerProfile by viewModel.developerProfile.collectAsState()
    val developerLoading by viewModel.developerLoading.collectAsState()
    val releaseHistoryMap by viewModel.releaseHistoryMap.collectAsState()
    val releaseHistoryLoadingId by viewModel.releaseHistoryLoadingId.collectAsState()
    val resolvingAppId by viewModel.resolvingAppId.collectAsState()
    val sentinelReport by viewModel.sentinelReport.collectAsState()
    val sentinelScanning by viewModel.sentinelScanning.collectAsState()
    val sentinelProgress by viewModel.sentinelProgress.collectAsState()
    val context = LocalContext.current

    var activeDeveloperUsername by remember { mutableStateOf<String?>(null) }
    var showSentinelSheet by remember { mutableStateOf(false) }

    val openDeveloperSheet: (String) -> Unit = { username ->
        activeDeveloperUsername = username
        viewModel.loadDeveloperProfile(username)
    }

    var isAppForeground by remember { mutableStateOf(true) }
    var resumeInstallTaskIdAfterPermission by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isAppForeground = true
        viewModel.refreshInstalledStatus()
        downloadViewModel.cleanupCompletedIfInstalled(context, apps + modApps)
        val pendingPermTaskId = resumeInstallTaskIdAfterPermission
        if (pendingPermTaskId != null && downloadViewModel.canInstallPackages(context)) {
            resumeInstallTaskIdAfterPermission = null
            downloadViewModel.clearPermissionPrompt()
            downloadViewModel.installTaskApk(context, pendingPermTaskId)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        isAppForeground = false
    }

    // Immediate package install / replace / uninstall listener: auto-deletes downloaded APK, clears queue, and flips button to "Open"
    val latestApps by rememberUpdatedState(apps + modApps)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val pkg = intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                when (action) {
                    Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REPLACED -> {
                        if (pkg != null) {
                            viewModel.markPackageInstalled(pkg)
                            downloadViewModel.cleanupInstalledPackage(context, pkg, latestApps)
                        } else {
                            viewModel.refreshInstalledStatus()
                        }
                    }
                    Intent.ACTION_PACKAGE_REMOVED -> {
                        if (!replacing) viewModel.refreshInstalledStatus()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        downloadViewModel.installedAppEvents.collect { installedApp ->
            viewModel.markPackageInstalled(installedApp.packageName, installedApp)
        }
    }

    LaunchedEffect(apps, modApps, downloadTasks) {
        downloadViewModel.cleanupCompletedIfInstalled(context, apps + modApps)
    }

    var showAppUpdateDialog by remember { mutableStateOf(false) }
    var updateVersion by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }
    var checkedSelfUpdate by remember { mutableStateOf(false) }

    val currentVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    LaunchedEffect(apps) {
        if (apps.isNotEmpty() && !checkedSelfUpdate) {
            checkedSelfUpdate = true
            val selfApp = apps.find {
                it.packageName == context.packageName ||
                        it.githubRepo.equals("adityasaini404/LumoStore", ignoreCase = true)
            }
            if (selfApp != null && selfApp.version != "N/A") {
                if (VersionUtils.isNewerVersion(currentVersion, selfApp.version)) {
                    updateVersion = selfApp.version
                    updateUrl = selfApp.downloadUrl.ifBlank {
                        "https://github.com/adityasaini404/LumoStore/releases/latest/download/lumostore.apk"
                    }
                    showAppUpdateDialog = true
                }
            }
        }
    }

    if (showAppUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showAppUpdateDialog = false },
            icon = {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Update Available", fontWeight = FontWeight.Bold) },
            text = {
                Text("Lumo Store $updateVersion is available. Update now for the latest improvements and fixes.")
            },
            confirmButton = {
                Button(onClick = {
                    showAppUpdateDialog = false
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl)))
                    } catch (_: Exception) {
                        Toast.makeText(context, "Could not open browser", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Update Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppUpdateDialog = false }) { Text("Later") }
            }
        )
    }

    var showSplash by remember { mutableStateOf(!LumoSplashSession.shown) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val updatesCount = remember(apps) { apps.count { it.isUpdateAvailable && !it.isUpdateIgnored } }
    val activeDownloadsCount = remember(downloadTasks) {
        downloadTasks.count {
            it.status == DownloadStatus.Downloading ||
                it.status == DownloadStatus.Queued ||
                it.status == DownloadStatus.Paused ||
                it.status == DownloadStatus.Installing
        }
    }

    val openDetail: (AppInfo) -> Unit = { app ->
        viewModel.recordViewed(app.id)
        val navKey = app.id.ifBlank { app.name }
        navController.navigate("detail/${Uri.encode(navKey)}")
    }

    val handleQuickAction: (AppInfo) -> Unit = { app ->
        val existingTask = downloadTasks.firstOrNull {
            it.app.id == app.id && it.status != DownloadStatus.Cancelled
        }
        when {
            existingTask?.status == DownloadStatus.Downloading || existingTask?.status == DownloadStatus.Queued ->
                downloadViewModel.pauseDownload(context, existingTask.taskId)
            existingTask?.status == DownloadStatus.Paused ->
                downloadViewModel.resumeDownload(context, existingTask.taskId)
            existingTask?.status == DownloadStatus.Failed ->
                downloadViewModel.retryTask(context, existingTask.taskId)
            existingTask?.status == DownloadStatus.Completed && !existingTask.isInstalled ->
                downloadViewModel.installTaskApk(context, existingTask.taskId)
            app.isInstalled && !app.isUpdateAvailable -> {
                if (app.isLaunchable) downloadViewModel.openApp(context, app)
                else openDetail(app)
            }
            app.variants.size <= 1 && app.downloadUrl.isNotBlank() ->
                downloadViewModel.startDownload(
                    context = context,
                    app = app,
                    openDialog = false,
                    sourceRoute = currentRoute.orEmpty()
                )
            else -> openDetail(app)
        }
    }

    if (showSplash) {
        SplashScreen(onTimeout = {
            LumoSplashSession.shown = true
            showSplash = false
        })
    } else {
        val showBottomBar = currentRoute == "discover" ||
                currentRoute == "explore" ||
                currentRoute == "downloads" ||
                currentRoute == "search" ||
                currentRoute?.startsWith("library") == true ||
                currentRoute == "settings"

        val transitionMs = if (reduceMotion) 0 else 240
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = "discover",
                enterTransition = {
                    scaleIn(initialScale = if (reduceMotion) 1f else 0.96f, animationSpec = tween(transitionMs, easing = FastOutSlowInEasing)) +
                            fadeIn(animationSpec = tween(transitionMs))
                },
                exitTransition = {
                    scaleOut(targetScale = if (reduceMotion) 1f else 0.97f, animationSpec = tween(transitionMs, easing = FastOutSlowInEasing)) +
                            fadeOut(animationSpec = tween(transitionMs))
                },
                popEnterTransition = {
                    scaleIn(initialScale = if (reduceMotion) 1f else 0.97f, animationSpec = tween(transitionMs, easing = FastOutSlowInEasing)) +
                            fadeIn(animationSpec = tween(transitionMs))
                },
                popExitTransition = {
                    scaleOut(targetScale = if (reduceMotion) 1f else 0.96f, animationSpec = tween(transitionMs, easing = FastOutSlowInEasing)) +
                            fadeOut(animationSpec = tween(transitionMs))
                }
            ) {
                composable("discover") {
                    DiscoverScreen(
                        viewModel = viewModel,
                        downloadState = downloadState,
                        downloadTasks = downloadTasks,
                        compactMode = compactMode,
                        onAppClick = openDetail,
                        onActionClick = handleQuickAction,
                        onPauseTask = { taskId -> downloadViewModel.pauseDownload(context, taskId) },
                        onResumeTask = { taskId -> downloadViewModel.resumeDownload(context, taskId) },
                        onRetryTask = { taskId -> downloadViewModel.retryTask(context, taskId) },
                        onCancelTask = { taskId -> downloadViewModel.cancelTask(context, taskId) },
                        onInstallTask = { taskId -> downloadViewModel.installTaskApk(context, taskId) },
                        onOpenDownloads = {
                            navController.navigate("downloads") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        },
                        onSearchClick = {
                            navController.navigate("search") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        },
                        onUpdatesClick = {
                            navController.navigate("library/Updates") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        },
                        onUpdateAllClick = { updateList -> downloadViewModel.enqueueAll(context, updateList) },
                        onSubmitClick = { navController.navigate("submit") },
                        onProfileClick = {
                            navController.navigate("settings") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable("mods") {
                    ModsScreen(
                        viewModel = viewModel,
                        downloadState = downloadState,
                        onAppClick = openDetail,
                        onActionClick = handleQuickAction,
                        onSubmitModClick = { navController.navigate("submit") },
                        onExploreStoreClick = {
                            navController.navigate("discover") {
                                popUpTo("discover") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable("explore") {
                    ExploreScreen(
                        viewModel = viewModel,
                        downloadState = downloadState,
                        downloadTasks = downloadTasks,
                        onAppClick = openDetail,
                        onActionClick = handleQuickAction,
                        onOpenDeveloper = openDeveloperSheet
                    )
                }

                composable("downloads") {
                    DownloadsScreen(
                        downloadViewModel = downloadViewModel,
                        onAppClick = openDetail,
                        onBrowseStoreClick = {
                            navController.navigate("discover") {
                                popUpTo("discover") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable("search") {
                    SearchScreen(
                        viewModel = viewModel,
                        downloadState = downloadState,
                        downloadTasks = downloadTasks,
                        onBack = { navController.popBackStack() },
                        onAppClick = openDetail,
                        onActionClick = handleQuickAction,
                        onOpenDeveloper = openDeveloperSheet
                    )
                }

                composable(
                    route = "library/{tab}",
                    arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "Updates" })
                ) { backStack ->
                    val tab = backStack.arguments?.getString("tab") ?: "Updates"
                    LibraryScreen(
                        viewModel = viewModel,
                        downloadState = downloadState,
                        downloadTasks = downloadTasks,
                        initialTab = tab,
                        onAppClick = openDetail,
                        onActionClick = handleQuickAction,
                        onUpdateAllClick = { updateList -> downloadViewModel.enqueueAll(context, updateList) },
                        onUninstallClick = { app -> downloadViewModel.uninstallApp(context, app) },
                        onExportApkClick = { app -> downloadViewModel.exportAndShareApk(context, app) },
                        onOpenSentinel = { showSentinelSheet = true },
                        onSubmitClick = { navController.navigate("submit") }
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        currentTheme = currentTheme,
                        customAccentArgb = customAccentArgb,
                        useDynamicColor = useDynamicColor,
                        wifiOnly = wifiOnly,
                        compactMode = compactMode,
                        cardStyle = cardStyle,
                        reduceMotion = reduceMotion,
                        favoritesCount = favorites.size,
                        catalogCount = apps.size + modApps.size,
                        mirrorCount = mirrorCount,
                        lastSyncedAt = lastSyncedAt,
                        onThemeChange = onThemeChange,
                        onCustomAccentChange = onCustomAccentChange,
                        onDynamicColorChange = onDynamicColorChange,
                        onWifiOnlyChange = onWifiOnlyChange,
                        onCompactModeChange = onCompactModeChange,
                        onCardStyleChange = onCardStyleChange,
                        onReduceMotionChange = onReduceMotionChange,
                        onOpenFavorites = {
                            navController.navigate("library/Favorites") {
                                popUpTo("discover")
                            }
                        },
                        onOpenDownloads = {
                            navController.navigate("downloads") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        },
                        onOpenSubmit = { navController.navigate("submit") },
                        onOpenMods = {
                            navController.navigate("mods") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        },
                        onOpenDeveloper = { navController.navigate("about") },
                        onOpenSentinel = { showSentinelSheet = true },
                        onRefreshInstalled = { viewModel.refreshInstalledStatus() },
                        onSyncNow = { viewModel.refresh() },
                        onClearCache = { viewModel.clearCacheAndReload() },
                        onExportBackup = { viewModel.exportBackupJson() },
                        onImportBackup = { raw ->
                            viewModel.importBackupJson(raw).map { p ->
                                p.favorites.size + p.trackedRepos.size
                            }
                        }
                    )
                }

                composable("detail/{name}") { backStackEntry ->
                    val encodedName = backStackEntry.arguments?.getString("name") ?: ""
                    val name = Uri.decode(encodedName)
                    val app = remember(apps, modApps, name) { viewModel.findAppByName(name) }
                    if (app != null) {
                        val appKey = app.id.ifBlank { app.name }
                        val related = remember(apps, modApps, app.id, app.isMod) {
                            val pool = if (app.isMod) modApps else apps
                            pool.filter { it.id != app.id && it.category.equals(app.category, ignoreCase = true) }
                                .take(6)
                        }
                        val appTask = remember(downloadTasks, app.id) {
                            downloadTasks.firstOrNull { it.app.id == app.id }
                        }
                        AppDetailScreen(
                            app = app,
                            relatedApps = related,
                            releaseHistory = releaseHistoryMap[appKey].orEmpty(),
                            releaseHistoryLoading = releaseHistoryLoadingId == appKey,
                            isFavorite = favorites.contains(app.id),
                            isResolvingRelease = resolvingAppId == appKey,
                            downloadState = downloadState,
                            appTask = appTask,
                            localDownloadedFile = downloadViewModel.getLocalApkFile(context, app),
                            onToggleFavorite = { viewModel.toggleFavorite(app.id) },
                            onToggleIgnoreUpdate = { viewModel.toggleIgnoreUpdate(app.id) },
                            onLoadReleaseHistory = { viewModel.loadReleaseHistory(app) },
                            onResolveRelease = { viewModel.ensureAppReleaseLoaded(app) },
                            onOpenDeveloper = openDeveloperSheet,
                            onBack = { navController.popBackStack() },
                            onRelatedAppClick = openDetail,
                            onDownloadClick = { target, variant ->
                                downloadViewModel.startDownload(
                                    context = context,
                                    app = target,
                                    variant = variant,
                                    openDialog = false,
                                    sourceRoute = "detail/$encodedName"
                                )
                            },
                            onPauseTask = { taskId -> downloadViewModel.pauseDownload(context, taskId) },
                            onResumeTask = { taskId -> downloadViewModel.resumeDownload(context, taskId) },
                            onRetryTask = { taskId -> downloadViewModel.retryTask(context, taskId) },
                            onCancelTask = { taskId -> downloadViewModel.cancelTask(context, taskId) },
                            onOpenDownloadDialog = { taskId -> downloadViewModel.openDownloadDialog(taskId) },
                            onInstallDownloaded = { downloadViewModel.installApk(context, app.name) },
                            onCancelDownload = { downloadViewModel.cancelDownload() },
                            onUninstallClick = { target -> downloadViewModel.uninstallApp(context, target) },
                            onExportApkClick = { target -> downloadViewModel.exportAndShareApk(context, target) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (loadingApps) {
                                CircularProgressIndicator()
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Text(
                                        "App not found in catalog",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FilledTonalButton(onClick = { navController.popBackStack() }) {
                                        Text("Go Back")
                                    }
                                }
                            }
                        }
                    }
                }

                composable("submit") {
                    SubmitScreen(
                        onAddToLibrary = { item -> viewModel.addSubmittedCatalogItem(item) },
                        onAddedOpenApp = { added ->
                            val navKey = added.id.ifBlank { added.name }
                            navController.navigate("detail/${Uri.encode(navKey)}") {
                                popUpTo("submit") { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("about") { AboutMeScreen(onBack = { navController.popBackStack() }) }
            }

            if (showBottomBar) {
                BottomNavBar(
                    currentTab = when {
                        currentRoute == "explore" || currentRoute == "search" -> "Explore"
                        currentRoute == "downloads" -> "Downloads"
                        currentRoute?.startsWith("library") == true -> "Apps"
                        currentRoute == "settings" -> "Settings"
                        else -> "Discover"
                    },
                    updatesCount = updatesCount,
                    activeDownloadsCount = activeDownloadsCount,
                    onTabSelected = { tab ->
                        when (tab) {
                            "Discover" -> navController.navigate("discover") {
                                popUpTo("discover") { inclusive = true }
                                launchSingleTop = true
                            }
                            "Explore" -> navController.navigate("explore") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                            "Downloads" -> navController.navigate("downloads") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                            "Apps" -> navController.navigate("library/Updates") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                            "Settings" -> navController.navigate("settings") {
                                popUpTo("discover")
                                launchSingleTop = true
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            activeDeveloperUsername?.let { username ->
                DeveloperProfileSheet(
                    username = username,
                    profileData = developerProfile,
                    isLoading = developerLoading,
                    onTrackRepo = { repo ->
                        scope.launch {
                            val res = viewModel.trackGitHubSummary(repo)
                            res.onSuccess { tracked ->
                                activeDeveloperUsername = null
                                viewModel.clearDeveloperProfile()
                                openDetail(tracked)
                            }
                        }
                    },
                    onDismiss = {
                        activeDeveloperUsername = null
                        viewModel.clearDeveloperProfile()
                    }
                )
            }

            if (showSentinelSheet) {
                SentinelSheet(
                    report = sentinelReport,
                    isScanning = sentinelScanning,
                    progress = sentinelProgress,
                    onStartScan = { viewModel.runSentinelScan() },
                    onDismiss = { showSentinelSheet = false }
                )
            }

            // Custom Lumo Download Progress Dialog (auto-closes upon verified completion)
            val dialogTask = remember(downloadTasks, activeDialogTaskId) {
                activeDialogTaskId?.let { id -> downloadTasks.firstOrNull { it.taskId == id } }
            }
            if (dialogTask != null && dialogTask.status != DownloadStatus.Cancelled) {
                LumoDownloadDialog(
                    task = dialogTask,
                    onPause = { downloadViewModel.pauseDownload(context, dialogTask.taskId) },
                    onResume = { downloadViewModel.resumeDownload(context, dialogTask.taskId) },
                    onRetry = { downloadViewModel.retryTask(context, dialogTask.taskId) },
                    onCancel = { downloadViewModel.cancelTask(context, dialogTask.taskId) },
                    onHideToBackground = { downloadViewModel.dismissDownloadDialog() }
                )
            }

            // Android 8+ Install Unknown Apps Permission Recovery Dialog
            permissionRequiredTask?.let { permTask ->
                Dialog(
                    onDismissRequest = { downloadViewModel.clearPermissionPrompt() },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    LumoSurfaceCard(
                        modifier = Modifier.fillMaxWidth(0.90f).widthIn(max = 420.dp),
                        cornerRadius = 26.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Security,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "Permission Needed to Install",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${permTask.app.name} finished downloading, but Android requires enabling \"Install unknown apps\" for Lumo Store before launching the installer.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { downloadViewModel.clearPermissionPrompt() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Text("Later", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = {
                                        resumeInstallTaskIdAfterPermission = permTask.taskId
                                        downloadViewModel.clearPermissionPrompt()
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                        Uri.parse("package:${context.packageName}")
                                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }.onFailure {
                                                Toast.makeText(context, "Open Settings > Apps > Lumo Store > Install unknown apps", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Text("Allow Install", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Lifecycle-aware, exactly-once auto-install when download completes on relevant foreground screen
            LaunchedEffect(pendingInstallPrompt?.eventId, isAppForeground, currentRoute) {
                val prompt = pendingInstallPrompt ?: return@LaunchedEffect
                if (!isAppForeground) return@LaunchedEffect

                val detailArg = navBackStackEntry?.arguments?.getString("name")?.let { Uri.decode(it) }
                val isOnMatchingDetail = currentRoute?.startsWith("detail") == true &&
                        (detailArg == prompt.app.id || detailArg == prompt.app.name)
                val isOnDownloads = currentRoute == "downloads"
                val isOnInitiatingScreen = prompt.sourceRoute.isNotBlank() &&
                        currentRoute == prompt.sourceRoute &&
                        currentRoute?.startsWith("detail") != true

                // Always consume completion event cleanly once in foreground so it never triggers duplicates
                downloadViewModel.consumePendingInstallPrompt(prompt.eventId)

                if (isOnMatchingDetail || isOnDownloads || isOnInitiatingScreen) {
                    kotlinx.coroutines.delay(250)
                    downloadViewModel.installTaskApk(context, prompt.taskId)
                }
            }
        }
    }
}
