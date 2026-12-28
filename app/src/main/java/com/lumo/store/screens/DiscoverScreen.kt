package com.lumo.store.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumo.store.R
import com.lumo.store.data.AppInfo
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.UserProfileManager
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.*
import com.lumo.store.ui.theme.LocalLumoVisualConfig
import com.lumo.store.viewmodel.AppViewModel
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: AppViewModel,
    downloadState: DownloadState,
    downloadTasks: List<DownloadTaskItem> = emptyList(),
    compactMode: Boolean = false,
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit,
    onPauseTask: (String) -> Unit = {},
    onResumeTask: (String) -> Unit = {},
    onRetryTask: (String) -> Unit = {},
    onCancelTask: (String) -> Unit = {},
    onInstallTask: (String) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onSearchClick: () -> Unit,
    onUpdatesClick: () -> Unit,
    onUpdateAllClick: (List<AppInfo>) -> Unit = {},
    onSubmitClick: () -> Unit = {},
    onProfileClick: () -> Unit
) {
    val apps by viewModel.apps.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isError by viewModel.isError.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val recentlyViewedIds by viewModel.recentlyViewed.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val showScrollTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current

    val userName = UserProfileManager.getName(context).ifBlank { "Explorer" }
    val avatarIndex = UserProfileManager.getAvatarIndex(context)
    val greeting = remember { resolveGreeting() }

    val showTrendingPref = StorePreferences.showHomeTrending(context)
    val showUpdatedPref = StorePreferences.showHomeUpdated(context)
    val showRecommendedPref = StorePreferences.showHomeRecommended(context)
    val showRecentPref = StorePreferences.showHomeRecent(context)

    var selectedCategory by remember { mutableStateOf("All") }
    var sortBy by remember { mutableStateOf("Popular") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    val updateApps = remember(apps) { apps.filter { it.isUpdateAvailable && !it.isUpdateIgnored } }
    val updatesCount = updateApps.size
    val liveTasks = remember(downloadTasks) {
        downloadTasks.filter {
            it.status == DownloadStatus.Downloading ||
                it.status == DownloadStatus.Queued ||
                it.status == DownloadStatus.Paused ||
                it.status == DownloadStatus.Failed ||
                it.status == DownloadStatus.Installing ||
                (it.status == DownloadStatus.Completed && !it.isInstalled)
        }
    }
    val taskByAppId = remember(downloadTasks) {
        downloadTasks
            .filter { it.status != DownloadStatus.Cancelled }
            .associateBy { it.app.id }
    }

    val categories = remember(apps) {
        val counts = apps.groupingBy { it.category.ifBlank { "Utility" } }.eachCount()
        listOf("All" to apps.size) + counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    val daySeed = remember { (System.currentTimeMillis() / 86_400_000L).toInt() }

    // 1. Featured Spotlight Carousel (curated featured or rich showcase apps)
    val featuredApps = remember(apps, daySeed) {
        val explicit = apps.filter { it.featured }
        if (explicit.size >= 3) explicit.take(6)
        else {
            val withShots = apps.filter { it.screenshots.isNotEmpty() }
                .sortedBy { ((it.name.hashCode() xor daySeed) and 0x7FFFFFFF) }
            val fallback = apps.sortedByDescending { it.stars + it.downloadCount }
            (explicit + withShots + fallback).distinctBy { it.id }.take(5)
        }
    }

    // 2. Trending Now (distinct from Featured)
    val trendingApps = remember(apps, featuredApps) {
        val featIds = featuredApps.map { it.id }.toSet()
        apps.filterNot { it.id in featIds }
            .sortedByDescending { it.downloadCount + it.stars * 10L }
            .distinctBy { it.id }
            .take(10)
    }

    // 3. Editor's Picks (rich documented apps distinct from Trending top)
    val editorsPicks = remember(apps, featuredApps, trendingApps) {
        val used = (featuredApps.take(3).map { it.id } + trendingApps.take(3).map { it.id }).toSet()
        apps.filterNot { it.id in used }
            .sortedByDescending {
                (if (it.screenshots.isNotEmpty()) 200 else 0) +
                    (if (it.description.length > 80) 100 else 0) +
                    it.stars
            }
            .take(5)
    }

    // 4. New Arrivals & Recently Updated
    val newArrivals = remember(apps, featuredApps) {
        val featIds = featuredApps.map { it.id }.toSet()
        apps.filterNot { it.id in featIds }.reversed().take(10)
    }

    val recentlyUpdatedApps = remember(apps) {
        apps.filter { it.updatedAt.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .ifEmpty { apps.take(10) }
            .take(10)
    }

    // 5. Recommended Picks
    val recommendedApps = remember(apps, featuredApps, editorsPicks) {
        val skip = (featuredApps.map { it.id } + editorsPicks.map { it.id }).toSet()
        apps.filterNot { it.id in skip }
            .sortedByDescending { it.stars * 4L + (if (it.license.isNotBlank()) 60L else 0L) }
            .ifEmpty { apps }
            .take(10)
    }

    val trackedUserApps = remember(apps) { apps.filter { it.isTrackedByUser } }
    val recentlyViewedApps = remember(apps, recentlyViewedIds) {
        recentlyViewedIds.mapNotNull { id -> apps.find { it.id == id } }.distinctBy { it.id }.take(10)
    }

    val filteredApps = remember(apps, selectedCategory, sortBy, onlyFavorites, favorites) {
        val catFiltered = apps.filter { app ->
            val matchCat = selectedCategory == "All" || app.category.equals(selectedCategory, ignoreCase = true)
            val matchFav = !onlyFavorites || favorites.contains(app.id)
            matchCat && matchFav
        }
        when (sortBy) {
            "Newest" -> catFiltered.sortedByDescending { it.updatedAt }
            "A–Z" -> catFiltered.sortedBy { it.name.lowercase() }
            "Z–A" -> catFiltered.sortedByDescending { it.name.lowercase() }
            else -> catFiltered.sortedByDescending { it.downloadCount + it.stars.toLong() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Lumo Editorial Greeting Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_lumo_logo),
                    contentDescription = "Lumo Store",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting, $userName",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Lumo Store",
                        color = colors.onBackground,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }

                FilledTonalButton(
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onSubmitClick()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Publish", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, colors.primary.copy(alpha = 0.6f), CircleShape)
                        .clickable {
                            LumoHaptics.buttonTap(context)
                            onProfileClick()
                        }
                ) {
                    UserAvatar(
                        avatarIndex = avatarIndex,
                        primaryColor = colors.primary,
                        secondaryColor = colors.secondary,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

                LumoSurfaceCard(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth(),
                    cornerRadius = 20.dp,
                    accentGlow = colors.primary,
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onSearchClick()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Search apps, tools & developers…",
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (apps.isNotEmpty()) {
                            Surface(
                                color = colors.primaryContainer.copy(alpha = 0.72f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${apps.size} FOSS",
                                    color = colors.onPrimaryContainer,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

            Spacer(modifier = Modifier.height(8.dp))

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    LumoHaptics.buttonTap(context)
                    viewModel.refresh()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 124.dp)
                ) {
                    // Quick Category Filter Rail
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item("sort_btn") {
                                FilledTonalButton(
                                    onClick = {
                                        LumoHaptics.buttonTap(context)
                                        showSortDialog = true
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(sortBy, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            item("fav_toggle") {
                                FilledTonalIconToggleButton(
                                    checked = onlyFavorites,
                                    onCheckedChange = {
                                        LumoHaptics.settingToggle(context)
                                        onlyFavorites = it
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        if (onlyFavorites) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Favorites only",
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            items(categories, key = { "cat_${it.first}" }) { (catName, count) ->
                                val selected = catName == selectedCategory
                                val label = if (catName == "All") "All" else "$catName · $count"
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        LumoHaptics.tabSwitch(context)
                                        selectedCategory = catName
                                    },
                                    leadingIcon = {
                                        Icon(categoryIconFor(catName), null, modifier = Modifier.size(14.dp))
                                    },
                                    label = {
                                        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                    },
                                    shape = CircleShape
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (loading && apps.isEmpty()) {
                        item {
                            ShimmerHeroBanner()
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                        items(5) {
                            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                                ShimmerAppCard()
                            }
                        }
                    } else if (isError && apps.isEmpty()) {
                        item {
                            LumoStateView(
                                kind = LumoStateKind.NO_INTERNET,
                                title = "Couldn't reach the catalog",
                                subtitle = "Check your internet connection or try syncing again.",
                                actionLabel = "Retry Sync",
                                onAction = { viewModel.refresh() }
                            )
                        }
                    } else {
                        val isHomeOverview = selectedCategory == "All" && !onlyFavorites

                        // Live Main-Page Downloads Deck (shows instant inline downloads & controls right on Store Home)
                        if (liveTasks.isNotEmpty()) {
                            item(key = "live_downloads_deck") {
                                LumoActiveDownloadsDeck(
                                    tasks = liveTasks,
                                    onAppClick = onAppClick,
                                    onPause = onPauseTask,
                                    onResume = onResumeTask,
                                    onRetry = onRetryTask,
                                    onCancel = onCancelTask,
                                    onInstall = onInstallTask,
                                    onViewAll = onOpenDownloads
                                )
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        // Featured Spotlight Carousel
                        if (isHomeOverview && featuredApps.isNotEmpty()) {
                            item {
                                LumoFeaturedCarousel(
                                    apps = featuredApps,
                                    downloadState = downloadState,
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick,
                                    onActionClick = onActionClick
                                )
                            }
                        }

                        // Updates Banner
                        if (isHomeOverview && updatesCount > 0) {
                            item {
                                LumoUpdatesBanner(
                                    updateApps = updateApps,
                                    onClick = onUpdatesClick,
                                    onUpdateAllClick = { onUpdateAllClick(updateApps) }
                                )
                            }
                        }

                        // Trending Applications
                        if (isHomeOverview && showTrendingPref && trendingApps.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Trending Now",
                                    subtitle = "High-momentum open-source releases"
                                )
                                Spacer(Modifier.height(10.dp))
                                LumoMediumShelf(
                                    apps = trendingApps,
                                    keyPrefix = "trend",
                                    downloadState = downloadState,
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick,
                                    onActionClick = onActionClick
                                )
                            }
                        }

                        // Editor's Picks (Split Wide Cards)
                        if (isHomeOverview && editorsPicks.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Editor's Picks",
                                    subtitle = "Crafted, polished & well-documented"
                                )
                                Spacer(Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(
                                        items = editorsPicks,
                                        key = { idx, app -> "ed_${idx}_${app.id.ifBlank { app.name }}" }
                                    ) { _, app ->
                                        val task = taskByAppId[app.id]
                                        val isFallback = task == null && downloadState.app?.id == app.id
                                        LumoEditorsPickCard(
                                            app = app,
                                            isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                                            downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                                            isQueued = task?.status == DownloadStatus.Queued,
                                            isPaused = task?.status == DownloadStatus.Paused,
                                            isFailed = task?.status == DownloadStatus.Failed,
                                            isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                            onClick = { onAppClick(app) },
                                            onActionClick = { onActionClick(app) }
                                        )
                                    }
                                }
                            }
                        }

                        // Categories Rail (Architectural Tiles)
                        if (isHomeOverview && categories.size > 2) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Categories",
                                    subtitle = "Explore by focus area"
                                )
                                Spacer(Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = categories.filter { it.first != "All" },
                                        key = { "tile_${it.first}" }
                                    ) { (catName, count) ->
                                        LumoCategoryCard(
                                            category = catName,
                                            count = count,
                                            onClick = {
                                                LumoHaptics.tabSwitch(context)
                                                selectedCategory = catName
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // New Arrivals & Recently Updated
                        if (isHomeOverview && newArrivals.size >= 3) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "New Arrivals",
                                    subtitle = "Recently added to Lumo Store"
                                )
                                Spacer(Modifier.height(10.dp))
                                LumoMediumShelf(
                                    apps = newArrivals,
                                    keyPrefix = "newarr",
                                    downloadState = downloadState,
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick,
                                    onActionClick = onActionClick
                                )
                            }
                        }

                        if (isHomeOverview && showUpdatedPref && recentlyUpdatedApps.size >= 3) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Recently Updated",
                                    subtitle = "Fresh builds across GitHub, GitLab & Codeberg"
                                )
                                Spacer(Modifier.height(10.dp))
                                LumoCompactShelf(
                                    apps = recentlyUpdatedApps,
                                    keyPrefix = "fresh",
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick
                                )
                            }
                        }

                        if (isHomeOverview && showRecommendedPref && recommendedApps.size >= 3) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Recommended for You",
                                    subtitle = "Curated open-source favorites"
                                )
                                Spacer(Modifier.height(10.dp))
                                LumoMediumShelf(
                                    apps = recommendedApps,
                                    keyPrefix = "reco",
                                    downloadState = downloadState,
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick,
                                    onActionClick = onActionClick
                                )
                            }
                        }

                        if (isHomeOverview && showRecentPref && recentlyViewedApps.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                SectionHeader(
                                    title = "Recently Viewed",
                                    subtitle = "Jump back in quickly"
                                )
                                Spacer(Modifier.height(10.dp))
                                LumoCompactShelf(
                                    apps = recentlyViewedApps,
                                    keyPrefix = "recview",
                                    taskByAppId = taskByAppId,
                                    onAppClick = onAppClick
                                )
                            }
                        }

                        if (isHomeOverview) {
                            item {
                                Spacer(Modifier.height(20.dp))
                                LumoSurfaceCard(
                                    modifier = Modifier
                                        .padding(horizontal = 18.dp)
                                        .fillMaxWidth(),
                                    cornerRadius = 22.dp,
                                    accentGlow = colors.primary,
                                    onClick = {
                                        LumoHaptics.buttonTap(context)
                                        onSubmitClick()
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(colors.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.RocketLaunch, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "For Android Developers",
                                                color = colors.onSurface,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                "Paste a GitHub/GitLab/Codeberg link to auto-import & grab your README badge",
                                                color = colors.onSurfaceVariant,
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.sp
                                            )
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = colors.primary)
                                    }
                                }
                            }
                        }

                        // Popular Open-Source Catalog Header + Grid/List Toggle
                        item {
                            Spacer(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            onlyFavorites -> "Saved Favorites"
                                            selectedCategory == "All" -> "Popular Open-Source Apps"
                                            else -> selectedCategory
                                        },
                                        color = colors.onSurface,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${filteredApps.size} apps · Sorted by $sortBy",
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                FilledTonalIconButton(
                                    onClick = {
                                        LumoHaptics.buttonTap(context)
                                        isGridView = !isGridView
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isGridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                        contentDescription = "Toggle Grid",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (filteredApps.isEmpty()) {
                            item {
                                LumoStateView(
                                    kind = if (onlyFavorites) LumoStateKind.NO_FAVORITES else LumoStateKind.NO_RESULTS,
                                    title = if (onlyFavorites) "No favorites yet" else "No matching apps",
                                    subtitle = if (onlyFavorites) "Long-press any app or tap the heart icon in App Details." else "Adjust your filter or refresh the catalog.",
                                    actionLabel = "Reset Filters",
                                    onAction = {
                                        selectedCategory = "All"
                                        onlyFavorites = false
                                    }
                                )
                            }
                        } else if (isGridView) {
                            val rows = filteredApps.chunked(2)
                            itemsIndexed(rows, key = { rowIdx, _ -> "grid_row_$rowIdx" }) { _, pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = if (compactMode) 4.dp else 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { app ->
                                        val task = taskByAppId[app.id]
                                        val isFallback = task == null && downloadState.app?.id == app.id
                                        LumoGridAppCard(
                                            app = app,
                                            isFavorite = favorites.contains(app.id),
                                            isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                                            downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                                            isQueued = task?.status == DownloadStatus.Queued,
                                            isPaused = task?.status == DownloadStatus.Paused,
                                            isFailed = task?.status == DownloadStatus.Failed,
                                            isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                            onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                            onClick = { onAppClick(app) },
                                            onActionClick = { onActionClick(app) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = filteredApps,
                                key = { idx, app -> "disc_${idx}_${app.id.ifBlank { app.name }}" }
                            ) { idx, app ->
                                val task = taskByAppId[app.id]
                                val isFallback = task == null && downloadState.app?.id == app.id
                                val isDl = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading)
                                val prog = task?.progress ?: if (isFallback) downloadState.progress else 0f
                                Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                                    AppCard(
                                        app = app,
                                        isFavorite = favorites.contains(app.id),
                                        isDownloading = isDl,
                                        downloadProgress = prog,
                                        isPaused = task?.status == DownloadStatus.Paused || (isFallback && downloadState.status == DownloadStatus.Paused),
                                        isFailed = task?.status == DownloadStatus.Failed || (isFallback && downloadState.status == DownloadStatus.Failed),
                                        isQueued = task?.status == DownloadStatus.Queued,
                                        isCompleted = (task?.status == DownloadStatus.Completed && !task.isInstalled) || (isFallback && downloadState.status == DownloadStatus.Completed && !downloadState.isInstalled),
                                        speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                        bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                        totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                        onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                        onActionClick = { onActionClick(app) },
                                        onClick = { onAppClick(app) },
                                        index = idx,
                                        totalCount = filteredApps.size
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showScrollTop,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 104.dp)
        ) {
            SmallFloatingActionButton(
                onClick = {
                    LumoHaptics.buttonTap(context)
                    scope.launch { listState.animateScrollToItem(0) }
                },
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shape = CircleShape
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Scroll to top")
            }
        }

        // Clean Dialog Sort Picker
        if (showSortDialog) {
            Dialog(
                onDismissRequest = { showSortDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth(0.88f)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Sort Catalog", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(12.dp))
                        listOf(
                            Triple("Popular", "Most downloaded & starred", Icons.AutoMirrored.Filled.TrendingUp),
                            Triple("Newest", "Recently updated builds", Icons.Default.NewReleases),
                            Triple("A–Z", "Alphabetical ascending", Icons.Default.SortByAlpha),
                            Triple("Z–A", "Alphabetical descending", Icons.Default.SortByAlpha)
                        ).forEach { (option, desc, icon) ->
                            val isSelected = sortBy == option
                            Surface(
                                color = if (isSelected) colors.primaryContainer else Color.Transparent,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        LumoHaptics.tabSwitch(context)
                                        sortBy = option
                                        showSortDialog = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, null, tint = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(option, fontSize = 15.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                                        Text(desc, fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                                    }
                                    if (isSelected) Icon(Icons.Default.CheckCircle, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Night Owl mode"
    }
}

@Composable
private fun LumoActiveDownloadsDeck(
    tasks: List<DownloadTaskItem>,
    onAppClick: (AppInfo) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onInstall: (String) -> Unit,
    onViewAll: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val pulse = rememberInfiniteTransition(label = "deck_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(androidx.compose.animation.core.tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "deck_dot"
    )
    val activeCount = tasks.count { it.status == DownloadStatus.Downloading || it.status == DownloadStatus.Queued }

    LumoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        cornerRadius = 24.dp,
        accentGlow = colors.primary
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                (if (activeCount > 0) colors.primary else colors.tertiary)
                                    .copy(alpha = if (activeCount > 0 && !visual.reduceMotion) dotAlpha else 1f)
                            )
                    )
                    Text(
                        text = if (activeCount > 0) "Downloading Now (${tasks.size})" else "Ready & Queued (${tasks.size})",
                        color = colors.onSurface,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                TextButton(
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onViewAll()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("Queue", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(15.dp))
                }
            }

            tasks.take(3).forEach { task ->
                val isDownloading = task.status == DownloadStatus.Downloading
                val isQueued = task.status == DownloadStatus.Queued
                val isPaused = task.status == DownloadStatus.Paused
                val isFailed = task.status == DownloadStatus.Failed
                val isInstalling = task.status == DownloadStatus.Installing
                val isReady = task.status == DownloadStatus.Completed && !task.isInstalled
                val pct = (task.progress * 100).toInt().coerceIn(0, 100)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceContainerHigh.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isFailed -> colors.error.copy(alpha = 0.4f)
                            isReady -> Color(0xFF10B981).copy(alpha = 0.4f)
                            isDownloading -> colors.primary.copy(alpha = 0.45f)
                            else -> colors.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onAppClick(task.app) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconView(
                                iconUrl = task.app.icon,
                                appName = task.app.name,
                                size = 42.dp,
                                cornerRadius = 12.dp,
                                isDownloading = isDownloading || isQueued
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.app.name,
                                    color = colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = when {
                                    isFailed -> task.errorMessage ?: "Download failed"
                                    isInstalling -> "Installing APK…"
                                    isReady -> "Downloaded · Tap Install"
                                    isPaused -> "Paused at $pct%"
                                    isQueued -> "Waiting in queue…"
                                    else -> buildString {
                                        append("$pct%")
                                        if (task.totalBytes > 0L) {
                                            append(" · ${FormatUtils.formatBytes(task.bytesDownloaded)} / ${FormatUtils.formatBytes(task.totalBytes)}")
                                        }
                                        val sp = FormatUtils.formatSpeed(task.speedBytesPerSec)
                                        if (sp.isNotBlank()) append(" · $sp")
                                        val eta = FormatUtils.formatEta(task.etaSeconds)
                                        if (eta.isNotBlank()) append(" · $eta left")
                                    }
                                }
                                Text(
                                    text = sub,
                                    color = when {
                                        isFailed -> colors.error
                                        isReady -> Color(0xFF10B981)
                                        else -> colors.onSurfaceVariant
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = if (isDownloading || isReady) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when {
                                    isReady -> {
                                        FilledTonalButton(
                                            onClick = { onInstall(task.taskId) },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = Color(0xFF10B981).copy(alpha = 0.2f),
                                                contentColor = Color(0xFF10B981)
                                            )
                                        ) {
                                            Icon(Icons.Default.InstallMobile, null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Install", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    isPaused -> {
                                        FilledTonalIconButton(
                                            onClick = { onResume(task.taskId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, "Resume", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    isFailed -> {
                                        FilledTonalIconButton(
                                            onClick = { onRetry(task.taskId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, "Retry", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    isDownloading || isQueued -> {
                                        FilledTonalIconButton(
                                            onClick = { onPause(task.taskId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Pause, "Pause", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    else -> Unit
                                }
                                if (!isInstalling) {
                                    IconButton(
                                        onClick = { onCancel(task.taskId) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Cancel",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        LumoAnimatedSeekProgress(
                            progress = task.progress,
                            isIndeterminate = isQueued || isInstalling || (isDownloading && task.progress <= 0.01f),
                            isPaused = isPaused,
                            isError = isFailed,
                            isCompleted = isReady
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LumoFeaturedCarousel(
    apps: List<AppInfo>,
    downloadState: DownloadState,
    taskByAppId: Map<String, DownloadTaskItem>,
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current
    val pagerState = rememberPagerState(pageCount = { apps.size })

    LaunchedEffect(apps.size, visual.reduceMotion) {
        if (apps.size > 1 && !visual.reduceMotion) {
            while (true) {
                delay(5200)
                if (!pagerState.isScrollInProgress) {
                    val next = (pagerState.currentPage + 1) % apps.size
                    pagerState.animateScrollToPage(next)
                }
            }
        }
    }

    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 18.dp),
            pageSpacing = 12.dp
        ) { page ->
            val app = apps[page]
            val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val scale = if (visual.reduceMotion) 1f else 1f - abs(offset).coerceIn(0f, 1f) * 0.03f
            val task = taskByAppId[app.id]
            val isFallback = task == null && downloadState.app?.id == app.id
            FeaturedCard(
                app = app,
                isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                isQueued = task?.status == DownloadStatus.Queued,
                isPaused = task?.status == DownloadStatus.Paused,
                isFailed = task?.status == DownloadStatus.Failed,
                isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                onClick = { onAppClick(app) },
                onActionClick = { onActionClick(app) },
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            )
        }

        if (apps.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(apps.size) { i ->
                    val selected = pagerState.currentPage == i
                    val w by animateDpAsState(if (selected) 24.dp else 6.dp, label = "lumo_dot")
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(if (selected) colors.primary else colors.outlineVariant)
                    )
                }
            }
        }
    }
}

@Composable
private fun LumoMediumShelf(
    apps: List<AppInfo>,
    keyPrefix: String,
    downloadState: DownloadState,
    taskByAppId: Map<String, DownloadTaskItem>,
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = apps,
            key = { idx, app -> "${keyPrefix}_${idx}_${app.id.ifBlank { app.name }}" }
        ) { _, app ->
            val task = taskByAppId[app.id]
            val isFallback = task == null && downloadState.app?.id == app.id
            LumoMediumAppCard(
                app = app,
                isDownloading = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading),
                downloadProgress = task?.progress ?: if (isFallback) downloadState.progress else 0f,
                isQueued = task?.status == DownloadStatus.Queued,
                isPaused = task?.status == DownloadStatus.Paused,
                isFailed = task?.status == DownloadStatus.Failed,
                isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                onClick = { onAppClick(app) },
                onActionClick = { onActionClick(app) }
            )
        }
    }
}

@Composable
private fun LumoMediumAppCard(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val accent = rememberIconDominantColor(app.icon) ?: categoryAccentColor(app.category)
    val rating = FormatUtils.computeDisplayRating(app.stars, app.downloadCount)
    val dl = FormatUtils.formatDownloads(app.downloadCount)
    val showLiveBar = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)

    LumoSurfaceCard(
        modifier = Modifier.width(164.dp),
        cornerRadius = 22.dp,
        accentGlow = if (isDownloading || isQueued) colors.primary else accent,
        onClick = {
            LumoHaptics.appOpen(context)
            onClick()
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 56.dp,
                    cornerRadius = 16.dp,
                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                    showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                    isDownloading = isDownloading || isQueued
                )
                LumoMorphActionButton(
                    app = app,
                    isDownloading = isDownloading,
                    downloadProgress = downloadProgress,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    isQueued = isQueued,
                    isCompleted = isCompleted,
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onActionClick()
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = app.name,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.author.ifBlank { app.category },
                color = colors.onSurfaceVariant,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(10.dp))
            if (showLiveBar) {
                LumoAnimatedSeekProgress(
                    progress = downloadProgress,
                    isIndeterminate = isQueued || (isDownloading && downloadProgress <= 0.01f),
                    isPaused = isPaused,
                    isError = isFailed,
                    isCompleted = isCompleted
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app.category,
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (rating != null || dl.isNotBlank() || app.size.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (rating != null) {
                                Icon(Icons.Default.Star, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(11.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(rating, color = colors.onSurfaceVariant, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                if (app.size.isNotBlank()) {
                                    Text(" · ${app.size}", color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
                                }
                            } else {
                                Text(
                                    text = listOfNotNull(
                                        dl.takeIf { it.isNotBlank() },
                                        app.size.takeIf { it.isNotBlank() }
                                    ).joinToString(" · "),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1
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
private fun LumoEditorsPickCard(
    app: AppInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val accent = rememberIconDominantColor(app.icon) ?: colors.primary
    val showLiveBar = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)

    LumoSurfaceCard(
        modifier = Modifier.width(276.dp),
        cornerRadius = 24.dp,
        accentGlow = if (isDownloading || isQueued) colors.primary else accent,
        onClick = {
            LumoHaptics.appOpen(context)
            onClick()
        }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 54.dp,
                    cornerRadius = 15.dp,
                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                    showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                    isDownloading = isDownloading || isQueued
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Surface(color = accent.copy(alpha = 0.16f), shape = CircleShape) {
                        Text(
                            text = "EDITOR'S PICK",
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(app.name, color = colors.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.author.ifBlank { app.forgeLabel }, color = colors.onSurfaceVariant, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = app.tagline.ifBlank { app.description },
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = listOfNotNull(
                        app.category.takeIf { it.isNotBlank() },
                        FormatUtils.formatVersion(app.version).takeIf { it != "—" },
                        app.size.takeIf { it.isNotBlank() },
                        FormatUtils.formatDownloads(app.downloadCount).takeIf { it.isNotBlank() }?.let { "$it ↓" }
                    ).take(3).joinToString(" · "),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LumoActionPill(
                    app = app,
                    isDownloadingThisApp = isDownloading,
                    downloadProgress = downloadProgress,
                    isQueued = isQueued,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    isCompleted = isCompleted,
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onActionClick()
                    }
                )
            }
            if (showLiveBar) {
                Spacer(Modifier.height(8.dp))
                LumoAnimatedSeekProgress(
                    progress = downloadProgress,
                    isIndeterminate = isQueued || (isDownloading && downloadProgress <= 0.01f),
                    isPaused = isPaused,
                    isError = isFailed,
                    isCompleted = isCompleted
                )
            }
        }
    }
}

@Composable
private fun LumoCompactShelf(
    apps: List<AppInfo>,
    keyPrefix: String,
    taskByAppId: Map<String, DownloadTaskItem>,
    onAppClick: (AppInfo) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = apps,
            key = { idx, app -> "${keyPrefix}_${idx}_${app.id.ifBlank { app.name }}" }
        ) { _, app ->
            val task = taskByAppId[app.id]
            val isDl = task?.status == DownloadStatus.Downloading || task?.status == DownloadStatus.Queued
            LumoSurfaceCard(
                modifier = Modifier.width(104.dp),
                cornerRadius = 20.dp,
                accentGlow = if (isDl) colors.primary else null,
                onClick = {
                    LumoHaptics.appOpen(context)
                    onAppClick(app)
                }
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppIconView(
                        iconUrl = app.icon,
                        appName = app.name,
                        size = 64.dp,
                        cornerRadius = 18.dp,
                        showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                        showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                        isDownloading = isDl
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = app.name,
                        color = colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDl) "${(task!!.progress * 100).toInt()}%" else FormatUtils.formatVersion(app.version),
                        color = colors.primary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LumoCategoryCard(
    category: String,
    count: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = categoryAccentColor(category)
    LumoSurfaceCard(
        modifier = Modifier.width(126.dp),
        cornerRadius = 20.dp,
        accentGlow = accent,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(categoryIconFor(category), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(category, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count apps", color = colors.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun LumoUpdatesBanner(
    updateApps: List<AppInfo>,
    onClick: () -> Unit,
    onUpdateAllClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    LumoSurfaceCard(
        modifier = Modifier
            .padding(start = 18.dp, end = 18.dp, top = 16.dp)
            .fillMaxWidth(),
        cornerRadius = 22.dp,
        accentGlow = colors.tertiary,
        onClick = {
            LumoHaptics.buttonTap(context)
            onClick()
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val preview = updateApps.take(3)
            Box(
                modifier = Modifier
                    .width((36 + (preview.size - 1) * 18).dp)
                    .height(36.dp)
            ) {
                preview.forEachIndexed { idx, app ->
                    AppIconView(
                        iconUrl = app.icon,
                        appName = app.name,
                        size = 36.dp,
                        cornerRadius = 11.dp,
                        modifier = Modifier.offset(x = (idx * 18).dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${updateApps.size} Update${if (updateApps.size > 1) "s" else ""} Ready",
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = preview.joinToString(", ") { it.name },
                    color = colors.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = {
                    LumoHaptics.buttonTap(context)
                    onUpdateAllClick()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = CircleShape,
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Update All", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun LumoGridAppCard(
    app: AppInfo,
    isFavorite: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float,
    isQueued: Boolean = false,
    isPaused: Boolean = false,
    isFailed: Boolean = false,
    isCompleted: Boolean = false,
    onFavoriteToggle: () -> Unit,
    onClick: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val accent = rememberIconDominantColor(app.icon) ?: categoryAccentColor(app.category)
    val showLiveBar = isDownloading || isQueued || isPaused || isFailed || (isCompleted && !app.isInstalled)

    LumoSurfaceCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        accentGlow = if (isDownloading || isQueued) colors.primary else accent,
        onClick = {
            LumoHaptics.appOpen(context)
            onClick()
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 54.dp,
                    cornerRadius = 15.dp,
                    showUpdateBadge = app.isUpdateAvailable && !app.isUpdateIgnored,
                    showInstalledBadge = app.isInstalled && !app.isUpdateAvailable,
                    isDownloading = isDownloading || isQueued
                )
                IconButton(
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onFavoriteToggle()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFFB7185) else colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(app.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(app.tagline.ifBlank { app.author.ifBlank { app.category } }, color = colors.onSurfaceVariant, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(app.size.ifBlank { FormatUtils.formatVersion(app.version) }, color = colors.onSurfaceVariant, fontSize = 11.sp)
                LumoMorphActionButton(
                    app = app,
                    isDownloading = isDownloading,
                    downloadProgress = downloadProgress,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    isQueued = isQueued,
                    isCompleted = isCompleted,
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        onActionClick()
                    }
                )
            }
            if (showLiveBar) {
                Spacer(Modifier.height(8.dp))
                LumoAnimatedSeekProgress(
                    progress = downloadProgress,
                    isIndeterminate = isQueued || (isDownloading && downloadProgress <= 0.01f),
                    isPaused = isPaused,
                    isError = isFailed,
                    isCompleted = isCompleted
                )
            }
        }
    }
}
