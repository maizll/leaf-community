package com.maizll.leafcommunity.ui.search

import android.content.Context
import org.json.JSONArray

/**
 * 搜索历史（本地 SharedPreferences，最多 10 条，最新的在最前）。
 * 对应 H5 的 localStorage `mcm_search_hist`，原生改为落盘到应用私有存储。
 */
class SearchHistoryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<String> = read()

    /** 新词置顶、去重，只保留最近 [MAX_ITEMS] 条。 */
    fun add(keyword: String): List<String> {
        val kw = keyword.trim()
        if (kw.isEmpty()) return read()
        val next = (listOf(kw) + read().filter { it != kw }).take(MAX_ITEMS)
        write(next)
        return next
    }

    fun clear(): List<String> {
        prefs.edit().remove(KEY_HISTORY).apply()
        return emptyList()
    }

    private fun read(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val word = arr.optString(i, "").trim()
                if (word.isNotEmpty()) result.add(word)
                if (result.size >= MAX_ITEMS) break
            }
            result.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun write(words: List<String>) {
        val arr = JSONArray()
        words.forEach { arr.put(it) }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    companion object {
        const val MAX_ITEMS = 10
        private const val PREFS_NAME = "mcm_search"
        private const val KEY_HISTORY = "history_v1"
    }
}
