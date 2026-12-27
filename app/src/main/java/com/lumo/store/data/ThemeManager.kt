package com.lumo.store.data

import android.content.Context

object ThemeManager {
    private const val PREF_NAME = "lumo_settings"
    private const val KEY_THEME = "app_theme"

    const val DEFAULT_THEME = "Lumo Nocturne"
    const val SYSTEM_THEME = "System Default"

    fun getTheme(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_THEME, DEFAULT_THEME) ?: DEFAULT_THEME
        return normalizeThemeName(stored)
    }

    fun normalizeThemeName(raw: String): String = when (raw) {
        "Dark", "Orion Dark", "Dusk", "Cyber Grape", "Sunset", "Rose Quartz" -> DEFAULT_THEME
        "Light", "Orion Light", "Nordic Ice" -> "Lumo Daylight"
        "Amoled" -> "AMOLED"
        "Forest", "Ocean" -> "Obsidian Mint"
        "System" -> SYSTEM_THEME
        else -> raw
    }

    fun setTheme(context: Context, themeName: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME, normalizeThemeName(themeName)).apply()
    }
}
