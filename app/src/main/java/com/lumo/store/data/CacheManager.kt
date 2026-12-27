package com.lumo.store.data

import android.content.Context
import java.io.File

object CacheManager {
    private const val CACHE_FILE_NAME = "lumo_catalog_cache.json"
    private const val PREF_NAME = "lumo_cache_meta"
    private const val KEY_LAST_SYNC = "last_sync_at"

    fun saveCatalog(context: Context, jsonString: String) {
        try {
            val file = File(context.filesDir, CACHE_FILE_NAME)
            file.writeText(jsonString)
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
        } catch (e: Exception) {
            android.util.Log.e("LumoStore", "Cache save failed: ${e.message}")
        }
    }

    fun getCatalog(context: Context): String? {
        return try {
            val file = File(context.filesDir, CACHE_FILE_NAME)
            if (file.exists()) file.readText() else null
        } catch (e: Exception) {
            null
        }
    }

    fun getLastSyncTime(context: Context): Long {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SYNC, 0L)
    }

    fun clearAll(context: Context) {
        try {
            File(context.filesDir, CACHE_FILE_NAME).delete()
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit().remove(KEY_LAST_SYNC).apply()
            ReleaseCache.clear(context)
        } catch (e: Exception) {
            android.util.Log.e("LumoStore", "Cache clear failed: ${e.message}")
        }
    }
}
