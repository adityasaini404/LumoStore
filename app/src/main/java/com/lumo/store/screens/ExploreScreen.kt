package com.lumo.store.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumo.store.data.AppInfo
import com.lumo.store.data.SearchHistoryManager
import com.lumo.store.data.TrackedReposManager
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.*
import com.lumo.store.ui.theme.LocalLumoVisualConfig
import com.lumo.store.viewmodel.AppViewModel
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadStatus
import com.lumo.store.viewmodel.DownloadTaskItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ExploreCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val apps: List<AppInfo>
)

private data class DeveloperSpotlight(
    val author: String,
    val avatarUrl: String,
    val appCount: Int,
    val totalStars: Int,
    val leadApp: AppInfo
)

/**
 * Unified Explore, Curated Collections, Categories, Popular Developers, and Debounced Search Hub.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    viewModel: AppViewModel,
    downloadState: DownloadState,
    downloadTasks: List<DownloadTaskItem> = emptyList(),
    initialSearchExpanded: Boolean = false,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit,
    onOpenDeveloper: (String) -> Unit = {}
) {
    val apps by viewModel.apps.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val isError by viewModel.isError.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    val visual = LocalLumoVisualConfig.current

    var searchExpanded by remember(initialSearchExpanded) { mutableStateOf(initialSearchExpanded) }
    var rawQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var isDebouncing by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }
    var sourceFilter by remember { mutableStateOf("All") }
    var searchSort by remember { mutableStateOf("Relevance") }
    var isTrackingDirectUrl by remember { mutableStateOf(false) }
    var activeCollection by remember { mutableStateOf<ExploreCollection?>(null) }
    var recentSearches by remember { mutableStateOf(SearchHistoryManager.getHistory(context)) }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            delay(120)
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(rawQuery) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            debouncedQuery = ""
            isDebouncing = false
            return@LaunchedEffect
        }
        isDebouncing = true
        delay(280)
        debouncedQuery = trimmed
        isDebouncing = false
    }

    val categories = remember(apps) {
        val dynamic = apps.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + dynamic
    }

    val searchSuggestions = remember(rawQuery, apps) {
        val q = rawQuery.trim().lowercase()
        if (q.length < 2) emptyList()
        else {
            buildList {
                apps.filter { it.name.contains(q, ignoreCase = true) }
                    .take(4)
                    .forEach { add(it.name) }
                apps.map { it.author }.distinct()
                    .filter { it.isNotBlank() && it.contains(q, ignoreCase = true) }
                    .take(2)
                    .forEach { add(it) }
                apps.map { it.category }.distinct()
                    .filter { it.isNotBlank() && it.contains(q, ignoreCase = true) }
                    .take(2)
                    .forEach { add(it) }
            }.distinct().take(6)
        }
    }

    val directRepoCandidate = remember(rawQuery) {
        val trimmed = rawQuery.trim()
        if (trimmed.contains("/") && (trimmed.startsWith("http", ignoreCase = true) || trimmed.count { it == '/' } == 1)) {
            TrackedReposManager.parseRepoUrl(trimmed)
        } else null
    }

    val filteredSearchResults = remember(apps, debouncedQuery, selectedCategory, sourceFilter, searchSort) {
        val base = apps.filter { app ->
            val matchesCategory = selectedCategory == "All" || app.category.equals(selectedCategory, ignoreCase = true)
            val matchesSource = when (sourceFilter) {
                "GitHub" -> app.githubRepo.isNotBlank()
                "GitLab" -> app.gitlabRepo.isNotBlank()
                "Codeberg" -> app.codebergRepo.isNotBlank()
                "Installed" -> app.isInstalled
                "Has APK" -> app.downloadUrl.isNotBlank() || app.variants.isNotEmpty()
                else -> true
            }
            val matchesQuery = debouncedQuery.isBlank() ||
                app.name.contains(debouncedQuery, ignoreCase = true) ||
                app.tagline.contains(debouncedQuery, ignoreCase = true) ||
                app.description.contains(debouncedQuery, ignoreCase = true) ||
                app.author.contains(debouncedQuery, ignoreCase = true) ||
                app.category.contains(debouncedQuery, ignoreCase = true) ||
                app.packageName.contains(debouncedQuery, ignoreCase = true) ||
                app.tags.any { it.contains(debouncedQuery, ignoreCase = true) }
            matchesCategory && matchesSource && matchesQuery
        }
        when (searchSort) {
            "Top Starred" -> base.sortedByDescending { it.stars }
            "Recently Updated" -> base.sortedByDescending { it.updatedAt }
            "A–Z" -> base.sortedBy { it.name.lowercase() }
            else -> if (debouncedQuery.isNotBlank()) {
                base.sortedByDescending {
                    val q = debouncedQuery.lowercase()
                    (if (it.name.equals(q, ignoreCase = true)) 1000 else 0) +
                        (if (it.name.startsWith(q, ignoreCase = true)) 400 else 0) +
                        (if (it.name.contains(q, ignoreCase = true)) 200 else 0) +
                        (it.stars.coerceAtMost(500) / 5)
                }
            } else base
        }
    }

    val categoryCounts = remember(apps) {
        apps.groupingBy { it.category.ifBlank { "Utility" } }.eachCount()
    }

    val trendingApps = remember(apps) {
        apps.sortedByDescending { (it.stars * 2L) + it.downloadCount }.take(10)
    }

    val recentlyUpdatedApps = remember(apps) {
        apps.filter { it.updatedAt.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .ifEmpty { apps.reversed() }
            .take(10)
    }

    val openSourceApps = remember(apps) {
        apps.filter {
            it.repoUrl.contains("github.com", ignoreCase = true) ||
                it.repoUrl.contains("gitlab.com", ignoreCase = true) ||
                it.repoUrl.contains("codeberg.org", ignoreCase = true)
        }.sortedByDescending { it.stars }.take(12)
    }

    val collections = remember(apps, trendingApps, recentlyUpdatedApps, openSourceApps) {
        buildList {
            if (openSourceApps.isNotEmpty()) {
                add(
                    ExploreCollection(
                        id = "oss_pillars",
                        title = "Open-Source Pillars",
                        subtitle = "Verified repositories with transparent source",
                        icon = Icons.Outlined.Code,
                        accent = Color(0xFF2DD4BF),
                        apps = openSourceApps
                    )
                )
            }
            if (trendingApps.isNotEmpty()) {
                add(
                    ExploreCollection(
                        id = "community_top",
                        title = "Community Favorites",
                        subtitle = "Most starred & downloaded across Lumo",
                        icon = Icons.Outlined.AutoAwesome,
                        accent = Color(0xFF8B7BFF),
                        apps = trendingApps
                    )
                )
            }
            val utilities = apps.filter {
                it.category.equals("Utility", ignoreCase = true) ||
                    it.category.equals("Utilities", ignoreCase = true) ||
                    it.category.equals("Tools", ignoreCase = true) ||
                    it.category.equals("Productivity", ignoreCase = true)
            }
            if (utilities.isNotEmpty()) {
                add(
                    ExploreCollection(
                        id = "daily_essentials",
                        title = "Daily Essentials",
                        subtitle = "Focused tools built for everyday craft",
                        icon = Icons.Outlined.BuildCircle,
                        accent = Color(0xFF38BDF8),
                        apps = utilities
                    )
                )
            }
            if (recentlyUpdatedApps.isNotEmpty()) {
                add(
                    ExploreCollection(
                        id = "fresh_builds",
                        title = "Fresh Releases",
                        subtitle = "Recently updated builds and hotfixes",
                        icon = Icons.Outlined.NewReleases,
                        accent = Color(0xFFE879F9),
                        apps = recentlyUpdatedApps
                    )
                )
            }
        }
    }

    val popularDevelopers = remember(apps) {
        apps.filter { it.author.isNotBlank() }
            .groupBy { it.author }
            .map { (author, list) ->
                val lead = list.maxByOrNull { it.stars } ?: list.first()
                DeveloperSpotlight(
                    author = author,
                    avatarUrl = lead.developerAvatarUrl.ifBlank { lead.icon },
                    appCount = list.size,
                    totalStars = list.sumOf { it.stars },
                    leadApp = lead
                )
            }
            .sortedByDescending { it.totalStars + it.appCount * 50 }
            .take(10)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            // Top Header + Expandable Search Dock
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = {
                                        LumoHaptics.navSwitch(context)
                                        onBack()
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            }
                            Column {
                                Text(
                                    text = if (searchExpanded) "Search Lumo" else "Explore",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.onBackground
                                )
                                Text(
                                    text = if (searchExpanded) "Apps, developers, tags & categories" else "Curated collections, creators & open-source builds",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                LumoHaptics.buttonTap(context)
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) {
                                    rawQuery = ""
                                    debouncedQuery = ""
                                    keyboard?.hide()
                                }
                            },
                            shape = CircleShape,
                            color = if (searchExpanded) colors.primaryContainer else colors.surfaceContainerHigh,
                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (searchExpanded) "Collapse search" else "Expand search",
                                    tint = if (searchExpanded) colors.onPrimaryContainer else colors.onSurface
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Collapsed Search Trigger OR Expanded Field
                    AnimatedContent(
                        targetState = searchExpanded,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "search_expand_morph"
                    ) { expanded ->
                        if (!expanded) {
                            LumoSurfaceCard(
                                cornerRadius = 18.dp,
                                onClick = {
                                    LumoHaptics.buttonTap(context)
                                    searchExpanded = true
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        "Search ${apps.size} apps, developers, categories...",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Column {
                                OutlinedTextField(
                                    value = rawQuery,
                                    onValueChange = { rawQuery = it },
                                    placeholder = { Text("Search apps, authors, open-source tools...") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary)
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isDebouncing) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            if (rawQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = {
                                                        LumoHaptics.buttonTap(context)
                                                        rawQuery = ""
                                                        debouncedQuery = ""
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                                }
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            val clean = rawQuery.trim()
                                            if (clean.length >= 2) {
                                                recentSearches = SearchHistoryManager.addQuery(context, clean)
                                            }
                                            debouncedQuery = clean
                                            keyboard?.hide()
                                        }
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                )

                                // Instant Suggestions Pill Strip
                                AnimatedVisibility(
                                    visible = searchSuggestions.isNotEmpty(),
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(top = 10.dp)
                                    ) {
                                        items(searchSuggestions) { suggestion ->
                                            AssistChip(
                                                onClick = {
                                                    LumoHaptics.buttonTap(context)
                                                    rawQuery = suggestion
                                                    debouncedQuery = suggestion
                                                    recentSearches = SearchHistoryManager.addQuery(context, suggestion)
                                                    keyboard?.hide()
                                                },
                                                label = { Text(suggestion, fontSize = 12.sp) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Outlined.NorthWest,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                },
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                }

                                // Recent Searches when query is blank
                                AnimatedVisibility(
                                    visible = rawQuery.isBlank() && recentSearches.isNotEmpty(),
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(modifier = Modifier.padding(top = 12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Recent searches",
                                                color = colors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            TextButton(
                                                onClick = {
                                                    LumoHaptics.buttonTap(context)
                                                    SearchHistoryManager.clear(context)
                                                    recentSearches = emptyList()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                            ) {
                                                Text("Clear all", fontSize = 12.sp)
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            recentSearches.forEach { term ->
                                                InputChip(
                                                    selected = false,
                                                    onClick = {
                                                        LumoHaptics.buttonTap(context)
                                                        rawQuery = term
                                                        debouncedQuery = term
                                                        recentSearches = SearchHistoryManager.addQuery(context, term)
                                                    },
                                                    label = { Text(term, fontSize = 12.sp) },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Outlined.History,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        Icon(
                                                            Icons.Default.Close,
                                                            contentDescription = "Remove",
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clickable {
                                                                    recentSearches = SearchHistoryManager.removeQuery(context, term)
                                                                }
                                                        )
                                                    },
                                                    shape = CircleShape
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Category Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    items(categories) { category ->
                        val selected = selectedCategory.equals(category, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                LumoHaptics.tabSwitch(context)
                                selectedCategory = category
                            },
                            label = {
                                Text(
                                    category,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            shape = CircleShape
                        )
                    }
                }
            }

            // Loading / Offline States
            if (loading && apps.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text("Syncing Lumo catalog...", color = colors.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }
            } else if (isError && apps.isEmpty()) {
                item {
                    LumoStateView(
                        kind = LumoStateKind.NO_INTERNET,
                        title = "Catalog offline",
                        subtitle = "Check your connection and retry syncing repositories.",
                        actionLabel = "Retry Sync",
                        onAction = { viewModel.loadApps(userInitiated = true) }
                    )
                }
            } else if (debouncedQuery.isNotBlank() || selectedCategory != "All" || sourceFilter != "All") {
                // Direct Repository URL quick track banner
                if (directRepoCandidate != null) {
                    val (forge, ownerRepo, _) = directRepoCandidate
                    item(key = "direct_repo_card") {
                        LumoSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            cornerRadius = 20.dp,
                            accentGlow = colors.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.primaryContainer,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Outlined.Link, null, tint = colors.primary)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Add $ownerRepo",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Detected ${forge.name.lowercase().replaceFirstChar { it.uppercase() }} repository link",
                                        fontSize = 11.5.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (!isTrackingDirectUrl) {
                                            isTrackingDirectUrl = true
                                            scope.launch {
                                                val res = viewModel.addTrackedRepoFromUrl(rawQuery.trim())
                                                isTrackingDirectUrl = false
                                                res.onSuccess { added ->
                                                    Toast.makeText(context, "Added ${added.name}", Toast.LENGTH_SHORT).show()
                                                    onAppClick(added)
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Could not add repository", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isTrackingDirectUrl,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    if (isTrackingDirectUrl) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                                    } else {
                                        Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Smart Source & Sort Filter Rail
                item(key = "search_smart_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(listOf("All", "GitHub", "GitLab", "Codeberg", "Installed", "Has APK")) { f ->
                                FilterChip(
                                    selected = sourceFilter == f,
                                    onClick = {
                                        LumoHaptics.tabSwitch(context)
                                        sourceFilter = f
                                    },
                                    label = { Text(f, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    shape = CircleShape
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(listOf("Relevance", "Top Starred", "Recently Updated", "A–Z")) { s ->
                                AssistChip(
                                    onClick = {
                                        LumoHaptics.tabSwitch(context)
                                        searchSort = s
                                    },
                                    label = {
                                        Text(
                                            s,
                                            fontSize = 11.sp,
                                            fontWeight = if (searchSort == s) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (searchSort == s) colors.primary else colors.onSurfaceVariant
                                        )
                                    },
                                    leadingIcon = if (searchSort == s) {
                                        { Icon(Icons.Default.Check, null, tint = colors.primary, modifier = Modifier.size(13.dp)) }
                                    } else null,
                                    shape = CircleShape
                                )
                            }
                        }
                    }
                }

                // Active Search / Category Results Mode
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (debouncedQuery.isNotBlank())
                                "${filteredSearchResults.size} matches for \"$debouncedQuery\""
                            else "$selectedCategory (${filteredSearchResults.size})",
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (selectedCategory != "All" || debouncedQuery.isNotBlank() || sourceFilter != "All") {
                            TextButton(
                                onClick = {
                                    LumoHaptics.buttonTap(context)
                                    rawQuery = ""
                                    debouncedQuery = ""
                                    selectedCategory = "All"
                                    sourceFilter = "All"
                                }
                            ) {
                                Text("Reset filters", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (filteredSearchResults.isEmpty()) {
                    item {
                        LumoStateView(
                            kind = LumoStateKind.NO_RESULTS,
                            title = "Nothing matched",
                            subtitle = "Try another keyword, developer handle, or reset category filters.",
                            actionLabel = "Reset Search",
                            onAction = {
                                rawQuery = ""
                                debouncedQuery = ""
                                selectedCategory = "All"
                                sourceFilter = "All"
                            }
                        )
                    }
                } else {
                    items(filteredSearchResults, key = { "explore_result_${it.id}" }) { app ->
                        val task = downloadTasks.firstOrNull { it.app.id == app.id && it.status != DownloadStatus.Cancelled }
                        val isFallback = task == null && downloadState.app?.id == app.id
                        val isDl = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading)
                        val progress = task?.progress ?: if (isFallback) downloadState.progress else 0f

                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp).animateItem()) {
                            AppCard(
                                app = app,
                                isFavorite = favorites.contains(app.id),
                                isDownloading = isDl,
                                downloadProgress = progress,
                                isPaused = task?.status == DownloadStatus.Paused,
                                isFailed = task?.status == DownloadStatus.Failed,
                                isQueued = task?.status == DownloadStatus.Queued,
                                isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                onActionClick = { onActionClick(app) },
                                onClick = {
                                    if (debouncedQuery.length >= 2) {
                                        recentSearches = SearchHistoryManager.addQuery(context, debouncedQuery)
                                    }
                                    onAppClick(app)
                                }
                            )
                        }
                    }
                }
            } else {
                // Curated Explore Mode
                // 1. Featured Collections
                if (collections.isNotEmpty()) {
                    item {
                        ExploreSectionHeader(
                            title = "Featured Collections",
                            subtitle = "Hand-crafted bundles across the ecosystem"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(collections, key = { it.id }) { collection ->
                                CollectionCard(
                                    collection = collection,
                                    onClick = {
                                        LumoHaptics.appOpen(context)
                                        activeCollection = collection
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }

                // 2. Browse by Category
                if (categoryCounts.isNotEmpty()) {
                    item {
                        ExploreSectionHeader(
                            title = "Categories",
                            subtitle = "Distinct realms tailored to your workflow"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(categoryCounts.entries.toList(), key = { it.key }) { (cat, count) ->
                                ExploreCategoryTile(
                                    category = cat,
                                    count = count,
                                    onClick = {
                                        LumoHaptics.tabSwitch(context)
                                        selectedCategory = cat
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }

                // 3. Popular Developers
                if (popularDevelopers.isNotEmpty()) {
                    item {
                        ExploreSectionHeader(
                            title = "Popular Developers",
                            subtitle = "Independent builders shaping Lumo Store"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(popularDevelopers, key = { it.author }) { dev ->
                                DeveloperExploreCard(
                                    dev = dev,
                                    onClick = {
                                        LumoHaptics.appOpen(context)
                                        onOpenDeveloper(dev.author)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }

                // 4. Trending Releases
                if (trendingApps.isNotEmpty()) {
                    item {
                        ExploreSectionHeader(
                            title = "Trending Now",
                            subtitle = "Rising rapidly in community momentum"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(trendingApps, key = { "explore_trend_${it.id}" }) { app ->
                                val task = downloadTasks.firstOrNull { it.app.id == app.id }
                                val isDl = (task?.status == DownloadStatus.Downloading) ||
                                    (downloadState.app?.id == app.id && downloadState.status == DownloadStatus.Downloading)
                                val progress = task?.progress ?: if (downloadState.app?.id == app.id) downloadState.progress else 0f
                                ExploreMiniHighlightCard(
                                    app = app,
                                    isDownloading = isDl,
                                    progress = progress,
                                    onClick = { onAppClick(app) },
                                    onActionClick = { onActionClick(app) }
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }

                // 5. Open-Source Highlights
                if (openSourceApps.isNotEmpty()) {
                    item {
                        ExploreSectionHeader(
                            title = "Open-Source Showcase",
                            subtitle = "Auditable repositories from GitHub, GitLab & Codeberg"
                        )
                    }
                    items(openSourceApps.take(8), key = { "explore_oss_${it.id}" }) { app ->
                        val task = downloadTasks.firstOrNull { it.app.id == app.id && it.status != DownloadStatus.Cancelled }
                        val isFallback = task == null && downloadState.app?.id == app.id
                        val isDl = task?.status == DownloadStatus.Downloading || (isFallback && downloadState.status == DownloadStatus.Downloading)
                        val progress = task?.progress ?: if (isFallback) downloadState.progress else 0f
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                            AppCard(
                                app = app,
                                isFavorite = favorites.contains(app.id),
                                isDownloading = isDl,
                                downloadProgress = progress,
                                isPaused = task?.status == DownloadStatus.Paused,
                                isFailed = task?.status == DownloadStatus.Failed,
                                isQueued = task?.status == DownloadStatus.Queued,
                                isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                speedBytesPerSec = task?.speedBytesPerSec ?: if (isFallback) downloadState.speedBytesPerSec else 0L,
                                bytesDownloaded = task?.bytesDownloaded ?: if (isFallback) downloadState.bytesDownloaded else 0L,
                                totalBytes = task?.totalBytes ?: if (isFallback) downloadState.totalBytes else 0L,
                                onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                onActionClick = { onActionClick(app) },
                                onClick = { onAppClick(app) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Collection Detail Dialog
    activeCollection?.let { collection ->
        Dialog(
            onDismissRequest = { activeCollection = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .heightIn(max = 560.dp),
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, collection.accent.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = collection.accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(collection.icon, contentDescription = null, tint = collection.accent)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(collection.title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.onSurface)
                                Text("${collection.apps.size} apps • ${collection.subtitle}", fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconButton(onClick = { activeCollection = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (collection.apps.isEmpty()) {
                        LumoStateView(
                            kind = LumoStateKind.EMPTY_COLLECTION,
                            title = "Empty Collection",
                            subtitle = "No applications currently match this collection."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(collection.apps, key = { "col_${collection.id}_${it.id}" }) { app ->
                                val task = downloadTasks.firstOrNull { it.app.id == app.id && it.status != DownloadStatus.Cancelled }
                                AppCard(
                                    app = app,
                                    isFavorite = favorites.contains(app.id),
                                    isDownloading = task?.status == DownloadStatus.Downloading,
                                    downloadProgress = task?.progress ?: 0f,
                                    isQueued = task?.status == DownloadStatus.Queued,
                                    isPaused = task?.status == DownloadStatus.Paused,
                                    isFailed = task?.status == DownloadStatus.Failed,
                                    isCompleted = task?.status == DownloadStatus.Completed && !task.isInstalled,
                                    speedBytesPerSec = task?.speedBytesPerSec ?: 0L,
                                    bytesDownloaded = task?.bytesDownloaded ?: 0L,
                                    totalBytes = task?.totalBytes ?: 0L,
                                    onFavoriteToggle = { viewModel.toggleFavorite(app.id) },
                                    onActionClick = { onActionClick(app) },
                                    onClick = {
                                        activeCollection = null
                                        onAppClick(app)
                                    }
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
private fun ExploreSectionHeader(title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun CollectionCard(
    collection: ExploreCollection,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LumoSurfaceCard(
        modifier = Modifier.width(236.dp),
        cornerRadius = 22.dp,
        accentGlow = collection.accent,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            collection.accent.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = collection.accent.copy(alpha = 0.2f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(collection.icon, contentDescription = null, tint = collection.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(shape = CircleShape, color = colors.surfaceContainerHighest) {
                        Text(
                            "${collection.apps.size} apps",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(collection.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(collection.subtitle, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun ExploreCategoryTile(
    category: String,
    count: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = categoryAccentColor(category)
    val icon = when (category.lowercase()) {
        "tools", "utility", "utilities" -> Icons.Outlined.Build
        "media", "music", "video" -> Icons.Outlined.PlayCircle
        "developer" -> Icons.Outlined.Terminal
        "productivity" -> Icons.Outlined.Bolt
        "games", "game" -> Icons.Outlined.SportsEsports
        "educational", "education", "learning" -> Icons.Outlined.School
        "social" -> Icons.Outlined.Forum
        else -> Icons.Outlined.Apps
    }
    LumoSurfaceCard(
        modifier = Modifier.width(136.dp),
        cornerRadius = 18.dp,
        accentGlow = accent,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(category, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count apps", fontSize = 11.5.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeveloperExploreCard(
    dev: DeveloperSpotlight,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LumoSurfaceCard(
        modifier = Modifier.width(172.dp),
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIconView(
                iconUrl = dev.avatarUrl,
                appName = dev.author,
                size = 52.dp,
                cornerRadius = 26.dp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                dev.author,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${dev.appCount} app${if (dev.appCount == 1) "" else "s"} • ★ ${dev.totalStars}",
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExploreMiniHighlightCard(
    app: AppInfo,
    isDownloading: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = rememberIconDominantColor(app.icon) ?: categoryAccentColor(app.category)
    LumoSurfaceCard(
        modifier = Modifier.width(214.dp),
        cornerRadius = 20.dp,
        accentGlow = accent,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    iconUrl = app.icon,
                    appName = app.name,
                    size = 46.dp,
                    cornerRadius = 13.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.name, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.author.ifBlank { app.category }, fontSize = 11.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                app.tagline.ifBlank { app.description.ifBlank { app.category } },
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    FormatUtils.computeDisplayRating(app.stars, app.downloadCount)?.let { "★ $it" } ?: FormatUtils.formatVersion(app.version),
                    fontSize = 11.5.sp,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
                LumoMorphActionButton(
                    app = app,
                    isDownloading = isDownloading,
                    downloadProgress = progress,
                    onClick = onActionClick
                )
            }
        }
    }
}
