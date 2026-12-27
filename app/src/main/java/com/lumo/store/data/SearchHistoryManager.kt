package com.lumo.store.data

import android.content.Context

object SearchHistoryManager {
    private const val PREF_NAME = "lumo_search_history"
    private const val KEY_HISTORY = "recent_queries"
    private const val MAX_ITEMS = 8
    private const val DELIM = "\u001F"

    fun getHistory(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(DELIM).filter { it.isNotBlank() }
    }

    fun addQuery(context: Context, query: String): List<String> {
        val clean = query.trim()
        if (clean.length < 2) return getHistory(context)
        val updated = (listOf(clean) + getHistory(context).filterNot { it.equals(clean, ignoreCase = true) })
            .take(MAX_ITEMS)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, updated.joinToString(DELIM)).apply()
        return updated
    }

    fun removeQuery(context: Context, query: String): List<String> {
        val updated = getHistory(context).filterNot { it.equals(query, ignoreCase = true) }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, updated.joinToString(DELIM)).apply()
        return updated
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_HISTORY).apply()
    }
}
