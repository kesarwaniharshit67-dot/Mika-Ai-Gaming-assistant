package com.mika.ai.os

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object MikaMemoryStore {
    private const val PREF_NAME = "lavaturbo_mika_memory_v7"
    private const val KEY_MEMORIES = "mika_memories_json"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getMemories(ctx: Context): List<MikaMemoryItem> {
        val raw = prefs(ctx).getString(KEY_MEMORIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<MikaMemoryItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = o.optString("text").trim()
                if (t.isNotBlank()) {
                    list.add(
                        MikaMemoryItem(
                            id = o.optLong("id", System.currentTimeMillis() + i),
                            text = t,
                            createdAt = o.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveList(ctx: Context, list: List<MikaMemoryItem>) {
        val arr = JSONArray()
        list.takeLast(40).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("ts", item.createdAt)
                }
            )
        }
        prefs(ctx).edit().putString(KEY_MEMORIES, arr.toString()).apply()
    }

    fun addMemory(ctx: Context, fact: String): List<MikaMemoryItem> {
        val clean = fact.trim().take(160)
        if (clean.isBlank()) return getMemories(ctx)
        val current = getMemories(ctx).toMutableList()
        if (current.none { it.text.equals(clean, ignoreCase = true) }) {
            current.add(MikaMemoryItem(System.currentTimeMillis(), clean))
            saveList(ctx, current)
        }
        return current
    }

    fun deleteMemory(ctx: Context, id: Long): List<MikaMemoryItem> {
        val updated = getMemories(ctx).filterNot { it.id == id }
        saveList(ctx, updated)
        return updated
    }

    fun clearAll(ctx: Context): List<MikaMemoryItem> {
        prefs(ctx).edit().remove(KEY_MEMORIES).apply()
        return emptyList()
    }

    fun buildMemoryPromptBlock(ctx: Context): String {
        val list = getMemories(ctx)
        if (list.isEmpty()) return "No saved user memories yet."
        return "Saved long-term memories about Commander: " + list.takeLast(12).joinToString(" | ") { it.text }
    }

    /**
     * Parses [REMEMBER: <fact>] tags from Gemini output, stores them persistently, and strips them from spoken text.
     */
    fun extractAndSaveFromReply(ctx: Context, rawReply: String): Pair<String, String?> {
        var saved: String? = null
        val regex = Regex("\\[REMEMBER:\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE)
        val cleaned = regex.replace(rawReply) { match ->
            val fact = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (fact.isNotBlank()) {
                addMemory(ctx, fact)
                saved = fact
            }
            ""
        }.trim()
        return cleaned to saved
    }
}
