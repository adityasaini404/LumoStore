package com.lumo.store.data

import android.content.Context

object StorePreferences {
    private const val PREF_NAME = "lumo_store_prefs"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_WIFI_ONLY = "wifi_only_downloads"
    private const val KEY_COMPACT_MODE = "compact_mode"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_CUSTOM_ACCENT = "custom_accent_argb"
    private const val KEY_IGNORED_UPDATES = "ignored_updates"
    private const val KEY_RECENTLY_VIEWED = "recently_viewed"
    private const val KEY_PREFERRED_ARCH_PREFIX = "pref_arch_"

    // Personalization
    private const val KEY_CARD_STYLE = "card_style" // "Luminous", "Editorial", "Compact"
    private const val KEY_HOME_TRENDING = "home_show_trending"
    private const val KEY_HOME_UPDATED = "home_show_updated"
    private const val KEY_HOME_RECOMMENDED = "home_show_recommended"
    private const val KEY_HOME_RECENT = "home_show_recent"
    private const val KEY_DEFAULT_SOURCE = "default_download_source"
    private const val KEY_LANGUAGE = "app_language"

    // Haptics
    private const val KEY_HAPTICS_MASTER = "haptics_master"
    private const val KEY_HAPTICS_NAV = "haptics_nav"
    private const val KEY_HAPTICS_BUTTONS = "haptics_buttons"
    private const val KEY_HAPTICS_DL_START = "haptics_dl_start"
    private const val KEY_HAPTICS_DL_DONE = "haptics_dl_done"
    private const val KEY_HAPTICS_ERRORS = "haptics_errors"
    private const val KEY_HAPTICS_INTENSITY = "haptics_intensity" // "Light", "Medium", "Crisp"

    // Downloads
    private const val KEY_CONCURRENT_DL = "concurrent_downloads"
    private const val KEY_AUTO_RETRY = "auto_retry_downloads"
    private const val KEY_DL_NOTIFS = "download_notifications"

    // Developer Image Upload Providers (optional user/dev keys)
    private const val KEY_IMGBB_KEY = "dev_imgbb_api_key"
    private const val KEY_CLOUDINARY_CLOUD = "dev_cloudinary_cloud"
    private const val KEY_CLOUDINARY_PRESET = "dev_cloudinary_preset"

    private const val MAX_RECENT = 14
    private const val DELIM = "\u001F"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isDynamicColor(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DYNAMIC_COLOR, false)
    fun setDynamicColor(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()

    fun isWifiOnly(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_WIFI_ONLY, false)
    fun setWifiOnly(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()

    fun isCompactMode(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_COMPACT_MODE, false)
    fun setCompactMode(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_COMPACT_MODE, enabled).apply()

    fun isReduceMotion(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_REDUCE_MOTION, false)
    fun setReduceMotion(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()

    fun getCustomAccentArgb(ctx: Context): Long? {
        val v = prefs(ctx).getLong(KEY_CUSTOM_ACCENT, -1L)
        return if (v == -1L) null else v
    }

    fun setCustomAccentArgb(ctx: Context, argb: Long?) {
        val ed = prefs(ctx).edit()
        if (argb == null) ed.remove(KEY_CUSTOM_ACCENT) else ed.putLong(KEY_CUSTOM_ACCENT, argb)
        ed.apply()
    }

    fun getCardStyle(ctx: Context): String =
        prefs(ctx).getString(KEY_CARD_STYLE, "Luminous") ?: "Luminous"
    fun setCardStyle(ctx: Context, style: String) =
        prefs(ctx).edit().putString(KEY_CARD_STYLE, style).apply()

    fun showHomeTrending(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HOME_TRENDING, true)
    fun setShowHomeTrending(ctx: Context, show: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HOME_TRENDING, show).apply()

    fun showHomeUpdated(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HOME_UPDATED, true)
    fun setShowHomeUpdated(ctx: Context, show: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HOME_UPDATED, show).apply()

    fun showHomeRecommended(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HOME_RECOMMENDED, true)
    fun setShowHomeRecommended(ctx: Context, show: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HOME_RECOMMENDED, show).apply()

    fun showHomeRecent(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HOME_RECENT, true)
    fun setShowHomeRecent(ctx: Context, show: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HOME_RECENT, show).apply()

    fun getDefaultDownloadSource(ctx: Context): String =
        prefs(ctx).getString(KEY_DEFAULT_SOURCE, "Auto") ?: "Auto"
    fun setDefaultDownloadSource(ctx: Context, source: String) =
        prefs(ctx).edit().putString(KEY_DEFAULT_SOURCE, source).apply()

    fun getAppLanguage(ctx: Context): String =
        prefs(ctx).getString(KEY_LANGUAGE, "System") ?: "System"
    fun setAppLanguage(ctx: Context, lang: String) =
        prefs(ctx).edit().putString(KEY_LANGUAGE, lang).apply()

    // Haptics
    fun isHapticsEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_MASTER, true)
    fun setHapticsEnabled(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_MASTER, enabled).apply()

    fun isHapticsNav(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_NAV, true)
    fun setHapticsNav(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_NAV, enabled).apply()

    fun isHapticsButtons(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_BUTTONS, true)
    fun setHapticsButtons(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_BUTTONS, enabled).apply()

    fun isHapticsDownloadStart(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_DL_START, true)
    fun setHapticsDownloadStart(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_DL_START, enabled).apply()

    fun isHapticsDownloadComplete(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_DL_DONE, true)
    fun setHapticsDownloadComplete(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_DL_DONE, enabled).apply()

    fun isHapticsErrors(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS_ERRORS, true)
    fun setHapticsErrors(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_HAPTICS_ERRORS, enabled).apply()

    fun getHapticsIntensity(ctx: Context): String =
        prefs(ctx).getString(KEY_HAPTICS_INTENSITY, "Medium") ?: "Medium"
    fun setHapticsIntensity(ctx: Context, intensity: String) =
        prefs(ctx).edit().putString(KEY_HAPTICS_INTENSITY, intensity).apply()

    // Downloads
    fun getMaxConcurrentDownloads(ctx: Context): Int =
        prefs(ctx).getInt(KEY_CONCURRENT_DL, 2).coerceIn(1, 3)
    fun setMaxConcurrentDownloads(ctx: Context, count: Int) =
        prefs(ctx).edit().putInt(KEY_CONCURRENT_DL, count.coerceIn(1, 3)).apply()

    fun isAutoRetryEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_RETRY, true)
    fun setAutoRetryEnabled(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_AUTO_RETRY, enabled).apply()

    fun isDownloadNotificationsEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DL_NOTIFS, true)
    fun setDownloadNotificationsEnabled(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_DL_NOTIFS, enabled).apply()

    // Developer Upload Keys
    fun getImgBbKey(ctx: Context): String = prefs(ctx).getString(KEY_IMGBB_KEY, "") ?: ""
    fun setImgBbKey(ctx: Context, key: String) =
        prefs(ctx).edit().putString(KEY_IMGBB_KEY, key.trim()).apply()

    fun getCloudinaryCloud(ctx: Context): String = prefs(ctx).getString(KEY_CLOUDINARY_CLOUD, "") ?: ""
    fun setCloudinaryCloud(ctx: Context, cloud: String) =
        prefs(ctx).edit().putString(KEY_CLOUDINARY_CLOUD, cloud.trim()).apply()

    fun getCloudinaryPreset(ctx: Context): String = prefs(ctx).getString(KEY_CLOUDINARY_PRESET, "") ?: ""
    fun setCloudinaryPreset(ctx: Context, preset: String) =
        prefs(ctx).edit().putString(KEY_CLOUDINARY_PRESET, preset.trim()).apply()

    fun getIgnoredUpdates(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_IGNORED_UPDATES, emptySet())?.toSet() ?: emptySet()

    fun setIgnoreUpdate(ctx: Context, appId: String, ignored: Boolean): Set<String> {
        val current = getIgnoredUpdates(ctx).toMutableSet()
        if (ignored) current.add(appId) else current.remove(appId)
        prefs(ctx).edit().putStringSet(KEY_IGNORED_UPDATES, current).apply()
        return current
    }

    fun getPreferredArch(ctx: Context, appId: String): String? =
        prefs(ctx).getString("$KEY_PREFERRED_ARCH_PREFIX$appId", null)

    fun setPreferredArch(ctx: Context, appId: String, arch: String?) {
        val ed = prefs(ctx).edit()
        if (arch.isNullOrBlank()) ed.remove("$KEY_PREFERRED_ARCH_PREFIX$appId")
        else ed.putString("$KEY_PREFERRED_ARCH_PREFIX$appId", arch)
        ed.apply()
    }

    fun getRecentlyViewed(ctx: Context): List<String> {
        val raw = prefs(ctx).getString(KEY_RECENTLY_VIEWED, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(DELIM).filter { it.isNotBlank() }
    }

    fun recordRecentlyViewed(ctx: Context, appId: String): List<String> {
        if (appId.isBlank()) return getRecentlyViewed(ctx)
        val updated = (listOf(appId) + getRecentlyViewed(ctx).filterNot { it == appId }).take(MAX_RECENT)
        prefs(ctx).edit().putString(KEY_RECENTLY_VIEWED, updated.joinToString(DELIM)).apply()
        return updated
    }
}
