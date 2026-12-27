package com.lumo.store.data

import android.content.Context

/**
 * SharedPreferences storage for the user's profile:
 * display name, role badge, short bio, and avatar index (0..7).
 */
object UserProfileManager {
    private const val PREF = "lumo_profile"
    private const val KEY_NAME = "display_name"
    private const val KEY_AVATAR = "avatar_index"
    private const val KEY_ROLE = "profile_role"
    private const val KEY_BIO = "profile_bio"

    const val AVATAR_COUNT = 8

    val presetRoles: List<String> = listOf(
        "FOSS Explorer",
        "Indie Developer",
        "App Collector",
        "Privacy Advocate",
        "Beta Tester"
    )

    fun getName(context: Context): String {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_NAME, "") ?: ""
    }

    fun setName(context: Context, name: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_NAME, name.trim()).apply()
    }

    /** Returns the saved avatar index (0..7). Defaults to 0 (Robot). */
    fun getAvatarIndex(context: Context): Int {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getInt(KEY_AVATAR, 0).coerceIn(0, AVATAR_COUNT - 1)
    }

    fun setAvatarIndex(context: Context, index: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putInt(KEY_AVATAR, index.coerceIn(0, AVATAR_COUNT - 1)).apply()
    }

    fun getRole(context: Context): String {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_ROLE, "")?.takeIf { it.isNotBlank() } ?: "FOSS Explorer"
    }

    fun setRole(context: Context, role: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_ROLE, role.trim().ifBlank { "FOSS Explorer" }).apply()
    }

    fun getBio(context: Context): String {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_BIO, "") ?: ""
    }

    fun setBio(context: Context, bio: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_BIO, bio.trim()).apply()
    }
}
