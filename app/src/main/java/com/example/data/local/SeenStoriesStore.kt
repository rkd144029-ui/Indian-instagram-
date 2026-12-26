package com.example.data.local

import android.content.Context
import org.json.JSONArray

/**
 * Persistent per-UID tracker of seen Story IDs so Story rings immediately turn from
 * colorful gradient (unseen) to muted gray (seen) and stay accurate across app restarts.
 */
class SeenStoriesStore(private val context: Context) {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun key(ownerUid: String) = "seen_${ownerUid.ifBlank { "default" }}"

    fun loadSeenIds(ownerUid: String): Set<String> {
        val raw = prefs.getString(key(ownerUid), null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun markSeen(ownerUid: String, storyId: String): Set<String> {
        val clean = storyId.trim()
        if (clean.isEmpty()) return loadSeenIds(ownerUid)
        val current = loadSeenIds(ownerUid).toMutableList()
        current.remove(clean)
        current.add(clean)
        val bounded = if (current.size > MAX_IDS) current.takeLast(MAX_IDS) else current
        prefs.edit().putString(key(ownerUid), JSONArray(bounded).toString()).apply()
        return bounded.toSet()
    }

    private companion object {
        const val PREFS_NAME = "indian_instagram_seen_stories"
        const val MAX_IDS = 500
    }
}
