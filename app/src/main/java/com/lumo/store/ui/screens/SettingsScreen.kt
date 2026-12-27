package com.lumo.store.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumo.store.BuildConfig
import com.lumo.store.data.LauncherIconManager
import com.lumo.store.data.LumoAppIconSpec
import com.lumo.store.data.LumoSupportConfig
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.ThemeManager
import com.lumo.store.data.UserProfileManager
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.ui.components.FormatUtils
import com.lumo.store.ui.components.LumoAmbientBackground
import com.lumo.store.ui.components.LumoPrismEmblemCanvas
import com.lumo.store.ui.components.LumoSupportCreatorCard
import com.lumo.store.ui.components.LumoSupportDialog
import com.lumo.store.ui.components.LumoSurfaceCard
import com.lumo.store.ui.theme.LumoThemeSpec
import com.lumo.store.ui.theme.LumoThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    currentTheme: String,
    customAccentArgb: Long? = null,
    useDynamicColor: Boolean,
    wifiOnly: Boolean,
    compactMode: Boolean,
    cardStyle: String = "Luminous",
    reduceMotion: Boolean = false,
    favoritesCount: Int,
    catalogCount: Int,
    mirrorCount: Int,
    lastSyncedAt: Long,
    onThemeChange: (String) -> Unit,
    onCustomAccentChange: (Long?) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onCardStyleChange: (String) -> Unit = {},
    onReduceMotionChange: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenSubmit: () -> Unit,
    onOpenMods: () -> Unit = {},
    onOpenDeveloper: () -> Unit,
    onOpenSentinel: () -> Unit = {},
    onRefreshInstalled: () -> Unit = {},
    onSyncNow: () -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String) -> Result<Int>
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var showIconDialog by remember { mutableStateOf(false) }
    var showProfileEdit by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }

    var displayName by remember { mutableStateOf(UserProfileManager.getName(context)) }
    var avatarIndex by remember { mutableIntStateOf(UserProfileManager.getAvatarIndex(context)) }
    var profileRole by remember { mutableStateOf(UserProfileManager.getRole(context)) }
    var profileBio by remember { mutableStateOf(UserProfileManager.getBio(context)) }
    var selectedIconId by remember { mutableStateOf(LauncherIconManager.getSelectedIconId(context)) }
    val activeIconSpec = remember(selectedIconId) {
        LauncherIconManager.allIcons.firstOrNull { it.id == selectedIconId } ?: LauncherIconManager.allIcons.first()
    }

    // Personalization state
    var defaultSource by remember { mutableStateOf(StorePreferences.getDefaultDownloadSource(context)) }
    var appLanguage by remember { mutableStateOf(StorePreferences.getAppLanguage(context)) }
    var showTrending by remember { mutableStateOf(StorePreferences.showHomeTrending(context)) }
    var showUpdated by remember { mutableStateOf(StorePreferences.showHomeUpdated(context)) }
    var showRecommended by remember { mutableStateOf(StorePreferences.showHomeRecommended(context)) }
    var showRecent by remember { mutableStateOf(StorePreferences.showHomeRecent(context)) }

    // Haptics state
    var hapticsMaster by remember { mutableStateOf(StorePreferences.isHapticsEnabled(context)) }
    var hapticsNav by remember { mutableStateOf(StorePreferences.isHapticsNav(context)) }
    var hapticsButtons by remember { mutableStateOf(StorePreferences.isHapticsButtons(context)) }
    var hapticsDlStart by remember { mutableStateOf(StorePreferences.isHapticsDownloadStart(context)) }
    var hapticsDlDone by remember { mutableStateOf(StorePreferences.isHapticsDownloadComplete(context)) }
    var hapticsErrors by remember { mutableStateOf(StorePreferences.isHapticsErrors(context)) }
    var hapticsIntensity by remember { mutableStateOf(StorePreferences.getHapticsIntensity(context)) }

    // Downloads settings
    var concurrentDownloads by remember { mutableIntStateOf(StorePreferences.getMaxConcurrentDownloads(context)) }
    var autoRetry by remember { mutableStateOf(StorePreferences.isAutoRetryEnabled(context)) }
    var downloadNotifs by remember { mutableStateOf(StorePreferences.isDownloadNotificationsEnabled(context)) }

    // Storage calculation
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var apkDirBytes by remember { mutableLongStateOf(0L) }
    var storageRefreshTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(storageRefreshTrigger) {
        val (cSize, dSize) = withContext(Dispatchers.IO) {
            val c = dirSizeBytes(context.cacheDir)
            val dDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val d = dirSizeBytes(dDir)
            c to d
        }
        cacheBytes = cSize
        apkDirBytes = dSize
    }

    val versionLabel = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
        }.getOrDefault(BuildConfig.VERSION_NAME)
    }

    val lastSyncLabel = remember(lastSyncedAt) {
        if (lastSyncedAt <= 0L) "Not synced yet"
        else SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastSyncedAt))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LumoAmbientBackground()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Settings", color = colors.onBackground, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text("Themes, haptics, downloads & developer tools", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    FilledTonalButton(
                        onClick = {
                            LumoHaptics.buttonTap(context)
                            showThemeDialog = true
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(currentTheme, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            // User Profile Card
            item {
                UserProfileCard(
                    displayName = displayName,
                    role = profileRole,
                    bio = profileBio,
                    avatarIndex = avatarIndex,
                    favoritesCount = favoritesCount,
                    catalogCount = catalogCount,
                    onFavoritesClick = onOpenFavorites,
                    onSubmitClick = onOpenSubmit,
                    onEditClick = {
                        LumoHaptics.buttonTap(context)
                        showProfileEdit = true
                    }
                )
            }

            // 1. APPEARANCE SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(Icons.Outlined.Palette, "Appearance", colors.primary)
                    LumoSurfaceCard(cornerRadius = 24.dp) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            // Dark / Light / System Quick Segmented Control
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Theme Mode", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("Lumo Nocturne", "Dark", Icons.Outlined.DarkMode),
                                        Triple("Lumo Daylight", "Light", Icons.Outlined.LightMode),
                                        Triple(ThemeManager.SYSTEM_THEME, "System", Icons.Outlined.SettingsBrightness)
                                    ).forEach { (themeId, label, icon) ->
                                        val selected = currentTheme.equals(themeId, ignoreCase = true)
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                LumoHaptics.settingToggle(context)
                                                onThemeChange(themeId)
                                            },
                                            leadingIcon = { Icon(icon, null, modifier = Modifier.size(15.dp)) },
                                            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsRowItem(
                                icon = Icons.Outlined.ColorLens,
                                title = "Curated Theme Studio",
                                subtitle = "$currentTheme · ${LumoThemes.all.size} palettes",
                                onClick = { showThemeDialog = true }
                            )
                            ThemeQuickStrip(themes = LumoThemes.all, selectedTheme = currentTheme, onSelect = onThemeChange)

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsRowItem(
                                icon = Icons.Outlined.Tune,
                                title = "Accent & Custom Color",
                                subtitle = if (customAccentArgb != null) "Custom accent active" else "Tap swatch or create custom RGB accent",
                                onClick = { showCustomColorDialog = true }
                            )
                            AccentQuickStrip(
                                customAccentArgb = customAccentArgb,
                                onSelect = {
                                    LumoHaptics.settingToggle(context)
                                    onCustomAccentChange(it)
                                },
                                onOpenPicker = { showCustomColorDialog = true }
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                                SettingsToggleRow(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = "Material You Dynamic Color",
                                    subtitle = "Extract accent & surface tones from wallpaper",
                                    checked = useDynamicColor,
                                    onCheckedChange = {
                                        LumoHaptics.settingToggle(context)
                                        onDynamicColorChange(it)
                                    }
                                )
                            }

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Apps,
                                title = "Launcher App Icon",
                                subtitle = "Active: ${activeIconSpec.title} (${LauncherIconManager.allIcons.size} icons)",
                                onClick = { showIconDialog = true }
                            )
                            AppIconQuickStrip(
                                icons = LauncherIconManager.allIcons,
                                selectedId = selectedIconId,
                                onSelect = { spec ->
                                    if (spec.id != selectedIconId) {
                                        LauncherIconManager.applyIcon(context, spec.id)
                                            .onSuccess {
                                                selectedIconId = spec.id
                                                LumoHaptics.settingToggle(context)
                                                Toast.makeText(context, "Switched launcher icon to ${spec.title}", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, "Could not switch launcher icon", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 2. PERSONALIZATION SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(Icons.Outlined.DashboardCustomize, "Personalization", colors.secondary)
                    LumoSurfaceCard(cornerRadius = 24.dp) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Application Card Style", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Applies across Store, Explore & Search cards", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Luminous", "Editorial", "Compact").forEach { style ->
                                        val selected = cardStyle == style
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                LumoHaptics.settingToggle(context)
                                                onCardStyleChange(style)
                                                onCompactModeChange(style == "Compact")
                                            },
                                            label = { Text(style, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsToggleRow(
                                icon = Icons.Outlined.ViewCompact,
                                title = "Compact Layout Density",
                                subtitle = "Tighter vertical padding in grids and feeds",
                                checked = compactMode,
                                onCheckedChange = {
                                    LumoHaptics.settingToggle(context)
                                    onCompactModeChange(it)
                                }
                            )

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsToggleRow(
                                icon = Icons.Outlined.Animation,
                                title = "Fluid Motion & Transitions",
                                subtitle = "Animated carousels, card scales & progress glow",
                                checked = !reduceMotion,
                                onCheckedChange = {
                                    LumoHaptics.settingToggle(context)
                                    onReduceMotionChange(!it)
                                }
                            )

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Home Shelves Visibility", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShelfFilterPill("Trending", showTrending) {
                                        showTrending = !showTrending
                                        StorePreferences.setShowHomeTrending(context, showTrending)
                                    }
                                    ShelfFilterPill("Updated", showUpdated) {
                                        showUpdated = !showUpdated
                                        StorePreferences.setShowHomeUpdated(context, showUpdated)
                                    }
                                    ShelfFilterPill("Picked", showRecommended) {
                                        showRecommended = !showRecommended
                                        StorePreferences.setShowHomeRecommended(context, showRecommended)
                                    }
                                    ShelfFilterPill("Recent", showRecent) {
                                        showRecent = !showRecent
                                        StorePreferences.setShowHomeRecent(context, showRecent)
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Default Download Source", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf("Auto", "GitHub", "GitLab", "Codeberg", "Direct")) { src ->
                                        FilterChip(
                                            selected = defaultSource == src,
                                            onClick = {
                                                LumoHaptics.settingToggle(context)
                                                defaultSource = src
                                                StorePreferences.setDefaultDownloadSource(context, src)
                                            },
                                            label = { Text(src, fontSize = 12.sp) },
                                            shape = CircleShape
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. HAPTICS SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(Icons.Outlined.Vibration, "Haptics", colors.tertiary)
                    LumoSurfaceCard(cornerRadius = 24.dp) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            SettingsToggleRow(
                                icon = Icons.Outlined.Vibration,
                                title = "Haptic Feedback",
                                subtitle = "Subtle tactile confirmation across gestures & downloads",
                                checked = hapticsMaster,
                                onCheckedChange = { enabled ->
                                    hapticsMaster = enabled
                                    StorePreferences.setHapticsEnabled(context, enabled)
                                    if (enabled) LumoHaptics.settingToggle(context)
                                }
                            )

                            AnimatedVisibility(visible = hapticsMaster) {
                                Column {
                                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                        Text("Vibration Intensity", color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(8.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("Light", "Medium", "Crisp").forEach { level ->
                                                FilterChip(
                                                    selected = hapticsIntensity == level,
                                                    onClick = {
                                                        hapticsIntensity = level
                                                        StorePreferences.setHapticsIntensity(context, level)
                                                        LumoHaptics.buttonTap(context)
                                                    },
                                                    label = { Text(level, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                                    shape = CircleShape,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                                    Text(
                                        "Event Feedback",
                                        color = colors.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                                    )
                                    MiniHapticSwitch("Button Tap Feedback", hapticsButtons) {
                                        hapticsButtons = it; StorePreferences.setHapticsButtons(context, it)
                                        if (it) LumoHaptics.settingToggle(context)
                                    }
                                    MiniHapticSwitch("Navigation Feedback", hapticsNav) {
                                        hapticsNav = it; StorePreferences.setHapticsNav(context, it)
                                        if (it) LumoHaptics.settingToggle(context)
                                    }
                                    MiniHapticSwitch("Download Started Feedback", hapticsDlStart) {
                                        hapticsDlStart = it; StorePreferences.setHapticsDownloadStart(context, it)
                                        if (it) LumoHaptics.downloadStart(context)
                                    }
                                    MiniHapticSwitch("Download Completed Feedback", hapticsDlDone) {
                                        hapticsDlDone = it; StorePreferences.setHapticsDownloadComplete(context, it)
                                        if (it) LumoHaptics.downloadComplete(context)
                                    }
                                    MiniHapticSwitch("Download Failed Feedback", hapticsErrors) {
                                        hapticsErrors = it; StorePreferences.setHapticsErrors(context, it)
                                        if (it) LumoHaptics.error(context)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. DOWNLOADS SECTION
            item {
                val dlDirPath = remember {
                    (context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir).absolutePath
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(Icons.Outlined.Download, "Downloads", colors.primary)
                    LumoSurfaceCard(cornerRadius = 24.dp) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            SettingsRowItem(
                                icon = Icons.Outlined.FolderOpen,
                                title = "Download Location",
                                subtitle = dlDirPath,
                                onClick = {
                                    Toast.makeText(context, "Opening Downloads Manager…", Toast.LENGTH_SHORT).show()
                                    onOpenDownloads()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsToggleRow(
                                icon = Icons.Outlined.Wifi,
                                title = "Wi-Fi Only Downloads",
                                subtitle = "Protect mobile data by pausing cellular APK transfers",
                                checked = wifiOnly,
                                onCheckedChange = {
                                    LumoHaptics.settingToggle(context)
                                    onWifiOnlyChange(it)
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Concurrent Downloads", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Maximum simultaneous APK transfers", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3).forEach { count ->
                                        FilterChip(
                                            selected = concurrentDownloads == count,
                                            onClick = {
                                                LumoHaptics.settingToggle(context)
                                                concurrentDownloads = count
                                                StorePreferences.setMaxConcurrentDownloads(context, count)
                                            },
                                            label = { Text("$count at a time", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                            shape = CircleShape
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsToggleRow(
                                icon = Icons.Outlined.Refresh,
                                title = "Automatic Retry",
                                subtitle = "Retry once automatically on transient network timeouts",
                                checked = autoRetry,
                                onCheckedChange = {
                                    LumoHaptics.settingToggle(context)
                                    autoRetry = it
                                    StorePreferences.setAutoRetryEnabled(context, it)
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsToggleRow(
                                icon = Icons.Outlined.NotificationsActive,
                                title = "Download Alerts & Completion",
                                subtitle = "Show completion confirmation & install prompts",
                                checked = downloadNotifs,
                                onCheckedChange = {
                                    LumoHaptics.settingToggle(context)
                                    downloadNotifs = it
                                    StorePreferences.setDownloadNotificationsEnabled(context, it)
                                }
                            )
                        }
                    }
                }
            }

            // 5. GENERAL, STORAGE & DEVELOPER TOOLS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(Icons.Outlined.Settings, "General, Storage & Security", colors.tertiary)
                    LumoSurfaceCard(cornerRadius = 24.dp) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("Preferred Display Language", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("System", "English", "Hindi").forEach { lang ->
                                        FilterChip(
                                            selected = appLanguage == lang,
                                            onClick = {
                                                LumoHaptics.settingToggle(context)
                                                appLanguage = lang
                                                StorePreferences.setAppLanguage(context, lang)
                                                Toast.makeText(context, "Language preference set to $lang", Toast.LENGTH_SHORT).show()
                                            },
                                            label = { Text(lang, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                            shape = CircleShape
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Storage,
                                title = "Storage & Cache Breakdown",
                                subtitle = "App Cache: ${FormatUtils.formatBytes(cacheBytes)} · APK Staging: ${FormatUtils.formatBytes(apkDirBytes)}",
                                onClick = {
                                    storageRefreshTrigger++
                                    Toast.makeText(context, "Storage stats refreshed", Toast.LENGTH_SHORT).show()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.CleaningServices,
                                title = "Clear Cache & Refresh",
                                subtitle = "Last synced: $lastSyncLabel · $mirrorCount mirrored",
                                onClick = {
                                    onClearCache()
                                    storageRefreshTrigger++
                                    Toast.makeText(context, "Cache cleared & refreshing catalog", Toast.LENGTH_SHORT).show()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.AppRegistration,
                                title = "Refresh Installed App Badges",
                                subtitle = "Re-check device packages & update status",
                                onClick = {
                                    onRefreshInstalled()
                                    Toast.makeText(context, "Installed status refreshed", Toast.LENGTH_SHORT).show()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Sync,
                                title = "Sync Catalog Now",
                                subtitle = "Pull latest open-source releases",
                                onClick = {
                                    onSyncNow()
                                    Toast.makeText(context, "Syncing catalog…", Toast.LENGTH_SHORT).show()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Backup,
                                title = "Export Library Backup",
                                subtitle = "Copy Favorites & Tracked Repos JSON",
                                onClick = {
                                    runCatching {
                                        val json = onExportBackup()
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Lumo Backup", json))
                                        Toast.makeText(context, "Backup JSON copied", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Restore,
                                title = "Restore Backup JSON",
                                subtitle = "Import saved apps & custom repositories",
                                onClick = { showImportDialog = true }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Shield,
                                title = "Lumo Sentinel Security Scan",
                                subtitle = "Audit installed apps for trackers & debug certificates",
                                onClick = onOpenSentinel
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Publish,
                                title = "Submit an Application",
                                subtitle = "Publish via GitHub, GitLab, Codeberg or Website / APK",
                                onClick = onOpenSubmit
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.AutoFixHigh,
                                title = "Mod Vault Channel",
                                subtitle = "View upcoming Mod APK sandbox plans",
                                onClick = onOpenMods
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.PrivacyTip,
                                title = "Privacy Promise",
                                subtitle = "Zero telemetry, zero tracking, 100% transparent",
                                onClick = { showPrivacyDialog = true }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Gavel,
                                title = "Open-Source Licenses",
                                subtitle = "Kotlin, Compose, Material 3, Ktor, Coil, OkHttp",
                                onClick = { showLicensesDialog = true }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Code,
                                title = "Developer Profile",
                                subtitle = "Aditya Saini · GitHub, Discord & Links",
                                onClick = onOpenDeveloper
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Favorite,
                                title = "Support Creator (UPI / Cashfree)",
                                subtitle = "UPI: ${LumoSupportConfig.CREATOR_UPI_ID} · Keep Lumo 100% ad-free",
                                onClick = { showSupportDialog = true }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.Info,
                                title = "About Lumo Store",
                                subtitle = "Version $versionLabel",
                                onClick = { showAboutDialog = true }
                            )
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Outlined.RestartAlt,
                                title = "Reset Appearance Defaults",
                                subtitle = "Restore Lumo Nocturne, Classic icon & motion",
                                onClick = {
                                    onDynamicColorChange(false)
                                    onCustomAccentChange(null)
                                    onThemeChange(ThemeManager.DEFAULT_THEME)
                                    onCardStyleChange("Luminous")
                                    onCompactModeChange(false)
                                    onReduceMotionChange(false)
                                    LauncherIconManager.applyIcon(context, "classic").onSuccess { selectedIconId = "classic" }
                                    Toast.makeText(context, "Appearance restored to defaults", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            // Support Aditya Creator Card right inside Settings
            item {
                LumoSupportCreatorCard()
            }
        }

        if (showSupportDialog) {
            LumoSupportDialog(onDismiss = { showSupportDialog = false })
        }

        // Crash-Safe Dialogs
        if (showProfileEdit) {
            Dialog(
                onDismissRequest = { showProfileEdit = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 8.dp,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 640.dp)
                ) {
                    ProfileEditDialogContent(
                        initialName = displayName,
                        initialRole = profileRole,
                        initialBio = profileBio,
                        initialAvatar = avatarIndex,
                        onDismiss = { showProfileEdit = false },
                        onSave = { newName, newRole, newBio, newAvatar ->
                            displayName = newName.trim()
                            profileRole = newRole.trim().ifBlank { "FOSS Explorer" }
                            profileBio = newBio.trim()
                            avatarIndex = newAvatar
                            UserProfileManager.setName(context, newName)
                            UserProfileManager.setRole(context, profileRole)
                            UserProfileManager.setBio(context, profileBio)
                            UserProfileManager.setAvatarIndex(context, newAvatar)
                            showProfileEdit = false
                            Toast.makeText(context, "Profile updated!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        if (showCustomColorDialog) {
            CustomAccentPickerDialog(
                initialArgb = customAccentArgb ?: colors.primary.toArgb().toLong(),
                onDismiss = { showCustomColorDialog = false },
                onClear = {
                    onCustomAccentChange(null)
                    showCustomColorDialog = false
                },
                onApply = { argb ->
                    onCustomAccentChange(argb)
                    showCustomColorDialog = false
                }
            )
        }

        if (showIconDialog) {
            Dialog(
                onDismissRequest = { showIconDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 620.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Launcher Icon Studio", color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Choose your home-screen badge", color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            IconButton(onClick = { showIconDialog = false }) { Icon(Icons.Default.Close, "Close") }
                        }
                        Spacer(Modifier.height(14.dp))
                        LauncherIconManager.allIcons.forEach { spec ->
                            val isSelected = spec.id == selectedIconId
                            Surface(
                                color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                                shape = RoundedCornerShape(18.dp),
                                border = if (isSelected) BorderStroke(1.5.dp, colors.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (spec.id != selectedIconId) {
                                            LauncherIconManager.applyIcon(context, spec.id)
                                                .onSuccess {
                                                    selectedIconId = spec.id
                                                    LumoHaptics.settingToggle(context)
                                                    Toast.makeText(context, "Launcher icon set to ${spec.title} (home screen updates shortly)", Toast.LENGTH_SHORT).show()
                                                }
                                                .onFailure {
                                                    Toast.makeText(context, "Could not switch launcher icon", Toast.LENGTH_SHORT).show()
                                                }
                                        }
                                        showIconDialog = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MiniLauncherIconPreview(spec = spec, size = 50.dp)
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(spec.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        Text(spec.subtitle, fontSize = 12.sp, color = colors.onSurfaceVariant)
                                    }
                                    if (isSelected) Icon(Icons.Default.CheckCircle, null, tint = colors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showThemeDialog) {
            Dialog(
                onDismissRequest = { showThemeDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 650.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Lumo Theme Studio", color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Text("System mode + ${LumoThemes.all.size} crafted palettes", color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            IconButton(onClick = { showThemeDialog = false }) { Icon(Icons.Default.Close, "Close") }
                        }
                        Spacer(Modifier.height(12.dp))
                        val sysSelected = currentTheme.equals(ThemeManager.SYSTEM_THEME, ignoreCase = true)
                        Surface(
                            color = if (sysSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onThemeChange(ThemeManager.SYSTEM_THEME)
                                    showThemeDialog = false
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.SettingsBrightness, null, tint = colors.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("System Default", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Follows Android Dark / Light mode automatically", fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                                }
                                if (sysSelected) Icon(Icons.Default.CheckCircle, null, tint = colors.primary)
                            }
                        }

                        val rows = LumoThemes.all.chunked(2)
                        rows.forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { spec ->
                                    ThemePreviewCard(
                                        spec = spec,
                                        isSelected = currentTheme.equals(spec.id, ignoreCase = true),
                                        onClick = {
                                            onThemeChange(spec.id)
                                            showThemeDialog = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (showImportDialog) {
            AlertDialog(
                onDismissRequest = { showImportDialog = false },
                title = { Text("Restore Backup", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        placeholder = { Text("Paste exported Lumo backup JSON here") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val res = onImportBackup(importInput)
                        res.onSuccess { count ->
                            showImportDialog = false
                            importInput = ""
                            Toast.makeText(context, "Restored $count items", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, "Invalid backup JSON", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Restore") }
                },
                dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
            )
        }

        if (showPrivacyDialog) {
            AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                title = { Text("Lumo Privacy Promise", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Lumo Store contains zero analytics SDKs, zero ad networks, and zero background tracking. " +
                            "All app downloads stream directly from their verified GitHub, GitLab, Codeberg, or developer HTTPS origins. " +
                            "Your profile, favorites, and tracked repositories remain strictly on your device."
                    )
                },
                confirmButton = { Button(onClick = { showPrivacyDialog = false }) { Text("Got it") } }
            )
        }

        if (showLicensesDialog) {
            AlertDialog(
                onDismissRequest = { showLicensesDialog = false },
                title = { Text("Open-Source Licenses", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("• Jetpack Compose & Material 3 (Apache 2.0)", fontSize = 12.5.sp)
                        Text("• Ktor HTTP Client & Serialization (Apache 2.0)", fontSize = 12.5.sp)
                        Text("• Coil 3 Image Loading (Apache 2.0)", fontSize = 12.5.sp)
                        Text("• Compose Markdown (MIT)", fontSize = 12.5.sp)
                        Text("• AndroidX Navigation & Graphics Shapes (Apache 2.0)", fontSize = 12.5.sp)
                    }
                },
                confirmButton = { Button(onClick = { showLicensesDialog = false }) { Text("Close") } }
            )
        }

        if (showAboutDialog) {
            Dialog(onDismissRequest = { showAboutDialog = false }) {
                LumoSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp, accentGlow = colors.primary) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Lumo Store", color = colors.onSurface, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Version $versionLabel", color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            "A luminous, privacy-respecting open-source Android app marketplace with resumable multi-forge downloads, APK X-Ray inspection, and flexible developer hosting.",
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { showAboutDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun dirSizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
    return total
}

@Composable
private fun SettingsSectionHeader(icon: ImageVector, title: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun SettingsRowItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MiniHapticSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.onSurfaceVariant, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RowScope.ShelfFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
        shape = CircleShape,
        modifier = Modifier.weight(1f)
    )
}

@Composable
private fun AccentQuickStrip(
    customAccentArgb: Long?,
    onSelect: (Long?) -> Unit,
    onOpenPicker: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accentSwatches = listOf(
        null to "Default",
        0xFF8B7BFFL to "Violet",
        0xFF38BDF8L to "Cyan",
        0xFF10B981L to "Emerald",
        0xFFF59E0BL to "Amber",
        0xFFF43F5EL to "Rose",
        0xFFE879F9L to "Magenta"
    )
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(accentSwatches) { (argb, _) ->
            val selected = customAccentArgb == argb
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (argb != null) Color(argb) else colors.surfaceVariant)
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) colors.onSurface else colors.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                if (argb == null) Icon(Icons.Default.AutoAwesome, "Default", tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                else if (selected) Icon(Icons.Default.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        item {
            AssistChip(
                onClick = onOpenPicker,
                label = { Text("Custom RGB", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                leadingIcon = { Icon(Icons.Default.Colorize, null, modifier = Modifier.size(14.dp)) },
                shape = CircleShape
            )
        }
    }
}

@Composable
private fun CustomAccentPickerDialog(
    initialArgb: Long,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onApply: (Long) -> Unit
) {
    val initColor = Color(initialArgb.toInt())
    var red by remember { mutableFloatStateOf(initColor.red) }
    var green by remember { mutableFloatStateOf(initColor.green) }
    var blue by remember { mutableFloatStateOf(initColor.blue) }
    val preview = Color(red = red, green = green, blue = blue)
    val previewArgb = preview.toArgb().toLong() and 0xFFFFFFFFL

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Accent Color", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(preview),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${previewArgb.toString(16).uppercase().padStart(8, '0').takeLast(6)}",
                        color = if (preview.luminance() > 0.5f) Color.Black else Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text("Red (${(red * 255).toInt()})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = red, onValueChange = { red = it })
                Text("Green (${(green * 255).toInt()})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = green, onValueChange = { green = it })
                Text("Blue (${(blue * 255).toInt()})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = blue, onValueChange = { blue = it })
            }
        },
        confirmButton = {
            Button(onClick = { onApply(previewArgb or 0xFF000000L) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text("Reset") }
        }
    )
}

@Composable
private fun ThemeQuickStrip(
    themes: List<LumoThemeSpec>,
    selectedTheme: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(themes, key = { it.id }) { spec ->
            val selected = selectedTheme.equals(spec.id, ignoreCase = true)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(spec.id) }
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(spec.background)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) colors.primary else colors.outlineVariant,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(11.dp).clip(CircleShape).background(spec.primary))
                        Box(Modifier.size(11.dp).clip(CircleShape).background(spec.secondary))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = spec.id.substringBefore(" "),
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    spec: LumoThemeSpec,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(spec.background)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) activeColors.primary else activeColors.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(spec.primary))
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(spec.secondary))
            }
            if (isSelected) Icon(Icons.Default.CheckCircle, null, tint = spec.primary, modifier = Modifier.size(17.dp))
            else Text(if (spec.isDark) "DARK" else "LIGHT", color = spec.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp)).background(spec.surface)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .width(44.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(spec.primary, spec.secondary)))
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(text = spec.id, color = spec.onBackground, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = spec.tagline, color = spec.onSurfaceVariant, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileEditDialogContent(
    initialName: String,
    initialRole: String,
    initialBio: String,
    initialAvatar: Int,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initialName) }
    var role by remember { mutableStateOf(initialRole.ifBlank { "FOSS Explorer" }) }
    var bio by remember { mutableStateOf(initialBio) }
    var selectedAvatar by remember { mutableIntStateOf(initialAvatar.coerceIn(0, UserProfileManager.AVATAR_COUNT - 1)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .imePadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(avatarIndex = selectedAvatar, primaryColor = colors.primary, secondaryColor = colors.secondary, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Customize Profile", color = colors.onSurface, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("Name, role badge, bio & avatar", color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
        }

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(24) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Display Name") },
            placeholder = { Text("Lumo Explorer", fontSize = 14.sp) },
            shape = RoundedCornerShape(14.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it.take(72) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Short Bio / Status") },
            placeholder = { Text("Open-source Android enthusiast", fontSize = 13.sp) },
            shape = RoundedCornerShape(14.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text("Community Role", color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(UserProfileManager.presetRoles) { preset ->
                FilterChip(
                    selected = role == preset,
                    onClick = { role = preset },
                    label = { Text(preset, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Choose Avatar (${UserProfileManager.AVATAR_COUNT} styles)", color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(10.dp))

        val rows = (0 until UserProfileManager.AVATAR_COUNT).chunked(4)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowIds ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    rowIds.forEach { i ->
                        val isSelected = selectedAvatar == i
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(if (isSelected) 3.dp else 1.dp, if (isSelected) colors.primary else colors.outline, CircleShape)
                                .clickable { selectedAvatar = i }
                                .padding(4.dp)
                        ) {
                            UserAvatar(avatarIndex = i, primaryColor = colors.primary, secondaryColor = colors.secondary, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onDismiss, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Cancel", fontWeight = FontWeight.Bold)
            }
            Button(onClick = { onSave(name, role, bio, selectedAvatar) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AppIconQuickStrip(
    icons: List<LumoAppIconSpec>,
    selectedId: String,
    onSelect: (LumoAppIconSpec) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(icons, key = { it.id }) { spec ->
            val isSelected = spec.id == selectedId
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(spec) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant, RoundedCornerShape(16.dp))
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MiniLauncherIconPreview(spec = spec, size = 44.dp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = spec.title.substringBefore(" "),
                    fontSize = 10.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MiniLauncherIconPreview(spec: LumoAppIconSpec, size: Dp) {
    LumoPrismEmblemCanvas(
        modifier = Modifier.size(size),
        startColor = Color(spec.startColorArgb),
        midColor = Color(spec.midColorArgb),
        endColor = Color(spec.endColorArgb),
        cornerRadius = 14.dp
    )
}

@Composable
fun UserProfileCard(
    displayName: String,
    role: String,
    bio: String,
    avatarIndex: Int,
    favoritesCount: Int,
    catalogCount: Int,
    onFavoritesClick: () -> Unit,
    onSubmitClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isLight = colors.background.luminance() > 0.5f
    val infiniteTransition = rememberInfiniteTransition(label = "profile_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseScale"
    )

    val accentColor = colors.primary
    val effectiveName = displayName.ifBlank { "Lumo Explorer" }
    val cardBg = if (isLight) lerp(colors.surfaceContainerLow, colors.primary, 0.08f)
    else lerp(colors.surfaceContainer, colors.primary, 0.14f)

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(78.dp).clip(CircleShape).clickable { onEditClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(72.dp).scale(pulseScale).clip(CircleShape).background(accentColor.copy(alpha = 0.22f)))
                    UserAvatar(avatarIndex = avatarIndex, primaryColor = colors.primary, secondaryColor = colors.secondary, modifier = Modifier.size(64.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = effectiveName,
                        color = colors.onSurface,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = colors.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = role.ifBlank { "FOSS Explorer" },
                                color = colors.onPrimaryContainer,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text("Mirror & Web Releases", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                    }
                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(text = bio, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onEditClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Profile", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onSubmitClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Icon(Icons.Outlined.Publish, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Submit App", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileStat("$favoritesCount", "Favorites", colors.secondary, onClick = onFavoritesClick, modifier = Modifier.weight(1f))
                ProfileStat("$catalogCount", "Catalog", colors.primary, modifier = Modifier.weight(1f))
                ProfileStat("4", "Forges", colors.tertiary, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ProfileStat(
    value: String,
    label: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.12f))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = accent, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun UserAvatar(avatarIndex: Int, primaryColor: Color, secondaryColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension / 2
        drawCircle(
            brush = Brush.linearGradient(listOf(primaryColor, secondaryColor), Offset(0f, 0f), Offset(size.width, size.height)),
            radius = radius,
            center = center
        )
        when (avatarIndex.coerceIn(0, 7)) {
            0 -> drawRobotAvatar(center, radius)
            1 -> drawCatAvatar(center, radius)
            2 -> drawAstronautAvatar(center, radius)
            3 -> drawAlienAvatar(center, radius)
            4 -> drawFoxAvatar(center, radius)
            5 -> drawNinjaAvatar(center, radius)
            6 -> drawStarExplorerAvatar(center, radius)
            7 -> drawOwlAvatar(center, radius)
        }
    }
}

private fun DrawScope.drawRobotAvatar(center: Offset, radius: Float) {
    val white = Color.White
    val dark = Color(0xFF1F2937)
    drawLine(white, Offset(center.x, center.y - radius * 0.78f), Offset(center.x, center.y - radius * 0.5f), radius * 0.05f)
    drawCircle(white, radius * 0.08f, Offset(center.x, center.y - radius * 0.82f))
    val headW = radius * 0.9f
    val headH = radius * 0.72f
    drawRoundRect(white, Offset(center.x - headW / 2, center.y - radius * 0.5f), Size(headW, headH), CornerRadius(headW * 0.22f))
    drawCircle(dark, radius * 0.11f, Offset(center.x - headW * 0.22f, center.y - radius * 0.15f))
    drawCircle(dark, radius * 0.11f, Offset(center.x + headW * 0.22f, center.y - radius * 0.15f))
    drawLine(dark, Offset(center.x - headW * 0.16f, center.y + radius * 0.08f), Offset(center.x + headW * 0.16f, center.y + radius * 0.08f), radius * 0.035f)
}

private fun DrawScope.drawCatAvatar(center: Offset, radius: Float) {
    val white = Color.White
    val dark = Color(0xFF1F2937)
    val pink = Color(0xFFFFB4C8)
    val leftEar = Path().apply {
        moveTo(center.x - radius * 0.55f, center.y - radius * 0.15f)
        lineTo(center.x - radius * 0.55f, center.y - radius * 0.75f)
        lineTo(center.x - radius * 0.15f, center.y - radius * 0.45f)
        close()
    }
    drawPath(leftEar, white)
    val rightEar = Path().apply {
        moveTo(center.x + radius * 0.55f, center.y - radius * 0.15f)
        lineTo(center.x + radius * 0.55f, center.y - radius * 0.75f)
        lineTo(center.x + radius * 0.15f, center.y - radius * 0.45f)
        close()
    }
    drawPath(rightEar, white)
    drawCircle(white, radius * 0.6f, Offset(center.x, center.y + radius * 0.05f))
    drawCircle(dark, radius * 0.09f, Offset(center.x - radius * 0.22f, center.y - radius * 0.05f))
    drawCircle(dark, radius * 0.09f, Offset(center.x + radius * 0.22f, center.y - radius * 0.05f))
    val nose = Path().apply {
        moveTo(center.x - radius * 0.07f, center.y + radius * 0.1f)
        lineTo(center.x + radius * 0.07f, center.y + radius * 0.1f)
        lineTo(center.x, center.y + radius * 0.18f)
        close()
    }
    drawPath(nose, pink)
    val whiskerY = center.y + radius * 0.15f
    drawLine(dark, Offset(center.x - radius * 0.15f, whiskerY), Offset(center.x - radius * 0.55f, whiskerY - radius * 0.08f), radius * 0.025f)
    drawLine(dark, Offset(center.x - radius * 0.15f, whiskerY + radius * 0.05f), Offset(center.x - radius * 0.55f, whiskerY + radius * 0.1f), radius * 0.025f)
    drawLine(dark, Offset(center.x + radius * 0.15f, whiskerY), Offset(center.x + radius * 0.55f, whiskerY - radius * 0.08f), radius * 0.025f)
    drawLine(dark, Offset(center.x + radius * 0.15f, whiskerY + radius * 0.05f), Offset(center.x + radius * 0.55f, whiskerY + radius * 0.1f), radius * 0.025f)
}

private fun DrawScope.drawAstronautAvatar(center: Offset, radius: Float) {
    val white = Color.White
    val visor = Color(0xFF0F172A)
    val shine = Color(0xFF38BDF8)
    drawCircle(white, radius * 0.65f, Offset(center.x, center.y - radius * 0.05f))
    drawCircle(visor, radius * 0.45f, Offset(center.x, center.y - radius * 0.05f))
    drawCircle(shine, radius * 0.12f, Offset(center.x - radius * 0.15f, center.y - radius * 0.25f))
    drawCircle(shine.copy(alpha = 0.6f), radius * 0.07f, Offset(center.x + radius * 0.15f, center.y + radius * 0.05f))
    val collar = Path().apply {
        moveTo(center.x - radius * 0.55f, center.y + radius * 0.55f)
        quadraticTo(center.x, center.y + radius * 0.45f, center.x + radius * 0.55f, center.y + radius * 0.55f)
        lineTo(center.x + radius * 0.55f, center.y + radius * 0.7f)
        lineTo(center.x - radius * 0.55f, center.y + radius * 0.7f)
        close()
    }
    drawPath(collar, white)
}

private fun DrawScope.drawAlienAvatar(center: Offset, radius: Float) {
    val white = Color.White
    val dark = Color(0xFF1F2937)
    val headPath = Path().apply {
        moveTo(center.x, center.y - radius * 0.7f)
        quadraticTo(center.x + radius * 0.7f, center.y - radius * 0.45f, center.x + radius * 0.55f, center.y + radius * 0.25f)
        quadraticTo(center.x, center.y + radius * 0.65f, center.x - radius * 0.55f, center.y + radius * 0.25f)
        quadraticTo(center.x - radius * 0.7f, center.y - radius * 0.45f, center.x, center.y - radius * 0.7f)
        close()
    }
    drawPath(headPath, white)
    drawOval(dark, Offset(center.x - radius * 0.42f, center.y - radius * 0.15f), Size(radius * 0.28f, radius * 0.42f))
    drawOval(dark, Offset(center.x + radius * 0.14f, center.y - radius * 0.15f), Size(radius * 0.28f, radius * 0.42f))
    drawCircle(white, radius * 0.045f, Offset(center.x - radius * 0.32f, center.y - radius * 0.02f))
    drawCircle(white, radius * 0.045f, Offset(center.x + radius * 0.24f, center.y - radius * 0.02f))
    drawLine(dark, Offset(center.x - radius * 0.12f, center.y + radius * 0.35f), Offset(center.x + radius * 0.12f, center.y + radius * 0.35f), radius * 0.035f)
    drawLine(white, Offset(center.x - radius * 0.2f, center.y - radius * 0.65f), Offset(center.x - radius * 0.3f, center.y - radius * 0.85f), radius * 0.04f)
    drawCircle(white, radius * 0.06f, Offset(center.x - radius * 0.3f, center.y - radius * 0.88f))
    drawLine(white, Offset(center.x + radius * 0.2f, center.y - radius * 0.65f), Offset(center.x + radius * 0.3f, center.y - radius * 0.85f), radius * 0.04f)
    drawCircle(white, radius * 0.06f, Offset(center.x + radius * 0.3f, center.y - radius * 0.88f))
}

private fun DrawScope.drawFoxAvatar(center: Offset, radius: Float) {
    val orange = Color(0xFFFF7A30)
    val cream = Color(0xFFFFF7ED)
    val dark = Color(0xFF1F2937)
    val leftEar = Path().apply {
        moveTo(center.x - radius * 0.62f, center.y - radius * 0.08f)
        lineTo(center.x - radius * 0.56f, center.y - radius * 0.72f)
        lineTo(center.x - radius * 0.12f, center.y - radius * 0.42f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(center.x + radius * 0.62f, center.y - radius * 0.08f)
        lineTo(center.x + radius * 0.56f, center.y - radius * 0.72f)
        lineTo(center.x + radius * 0.12f, center.y - radius * 0.42f)
        close()
    }
    drawPath(leftEar, orange)
    drawPath(rightEar, orange)
    drawCircle(orange, radius * 0.56f, Offset(center.x, center.y + radius * 0.05f))
    val muzzle = Path().apply {
        moveTo(center.x - radius * 0.52f, center.y + radius * 0.06f)
        quadraticTo(center.x, center.y + radius * 0.72f, center.x + radius * 0.52f, center.y + radius * 0.06f)
        quadraticTo(center.x, center.y + radius * 0.24f, center.x - radius * 0.52f, center.y + radius * 0.06f)
        close()
    }
    drawPath(muzzle, cream)
    drawCircle(dark, radius * 0.08f, Offset(center.x - radius * 0.22f, center.y - radius * 0.05f))
    drawCircle(dark, radius * 0.08f, Offset(center.x + radius * 0.22f, center.y - radius * 0.05f))
    drawCircle(dark, radius * 0.09f, Offset(center.x, center.y + radius * 0.28f))
}

private fun DrawScope.drawNinjaAvatar(center: Offset, radius: Float) {
    val hood = Color(0xFF111827)
    val skin = Color(0xFFFDE68A)
    val band = Color(0xFFEF4444)
    val dark = Color(0xFF0F172A)
    drawCircle(hood, radius * 0.64f, center)
    drawRoundRect(skin, Offset(center.x - radius * 0.42f, center.y - radius * 0.16f), Size(radius * 0.84f, radius * 0.28f), CornerRadius(radius * 0.12f))
    drawRoundRect(band, Offset(center.x - radius * 0.56f, center.y - radius * 0.34f), Size(radius * 1.12f, radius * 0.16f), CornerRadius(radius * 0.08f))
    drawCircle(dark, radius * 0.075f, Offset(center.x - radius * 0.2f, center.y - radius * 0.02f))
    drawCircle(dark, radius * 0.075f, Offset(center.x + radius * 0.2f, center.y - radius * 0.02f))
}

private fun DrawScope.drawStarExplorerAvatar(center: Offset, radius: Float) {
    val gold = Color(0xFFFBBF24)
    val inner = Color(0xFFFEF3C7)
    val star = Path()
    for (i in 0 until 10) {
        val angle = Math.toRadians((i * 36 - 90).toDouble())
        val r = if (i % 2 == 0) radius * 0.66f else radius * 0.30f
        val x = center.x + (r * kotlin.math.cos(angle)).toFloat()
        val y = center.y + (r * kotlin.math.sin(angle)).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(star, gold)
    drawCircle(inner, radius * 0.20f, center)
}

private fun DrawScope.drawOwlAvatar(center: Offset, radius: Float) {
    val body = Color(0xFFE0E7FF)
    val eyeRing = Color.White
    val dark = Color(0xFF1E1B4B)
    val beak = Color(0xFFF59E0B)
    drawCircle(body, radius * 0.60f, Offset(center.x, center.y + radius * 0.04f))
    drawCircle(eyeRing, radius * 0.24f, Offset(center.x - radius * 0.24f, center.y - radius * 0.04f))
    drawCircle(eyeRing, radius * 0.24f, Offset(center.x + radius * 0.24f, center.y - radius * 0.04f))
    drawCircle(dark, radius * 0.11f, Offset(center.x - radius * 0.24f, center.y - radius * 0.04f))
    drawCircle(dark, radius * 0.11f, Offset(center.x + radius * 0.24f, center.y - radius * 0.04f))
    val tri = Path().apply {
        moveTo(center.x - radius * 0.10f, center.y + radius * 0.10f)
        lineTo(center.x + radius * 0.10f, center.y + radius * 0.10f)
        lineTo(center.x, center.y + radius * 0.28f)
        close()
    }
    drawPath(tri, beak)
}
