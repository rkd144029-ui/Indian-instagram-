package com.example.data.local

import android.content.Context
import com.example.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight zero-PII recent account item saved in Recent Searches.
 */
data class RecentSearchAccount(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String = "",
    val verified: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val privateAccount: Boolean = false
) {
    fun toUserProfile(): UserProfile = UserProfile(
        userId = userId,
        username = username,
        displayName = displayName,
        avatarUrl = avatarUrl,
        verified = verified,
        followersCount = followersCount,
        followingCount = followingCount,
        privateAccount = privateAccount
    )
}

/**
 * Persistent per-user Search History store (Recent text queries + recently visited accounts).
 * Survives app refresh/restart and never stores passwords, emails, or phone numbers.
 */
class SearchHistoryStore(private val context: Context) {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun queriesKey(ownerUid: String) = "queries_${ownerUid.ifBlank { "default" }}"
    private fun accountsKey(ownerUid: String) = "accounts_${ownerUid.ifBlank { "default" }}"

    fun loadRecentQueries(ownerUid: String): List<String> {
        val raw = prefs.getString(queriesKey(ownerUid), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addRecentQuery(ownerUid: String, queryRaw: String): List<String> {
        val q = queryRaw.trim().take(48)
        if (q.length < 2) return loadRecentQueries(ownerUid)
        val updated = buildList {
            add(q)
            loadRecentQueries(ownerUid)
                .filterNot { it.equals(q, ignoreCase = true) }
                .forEach { add(it) }
        }.take(MAX_QUERIES)
        prefs.edit().putString(queriesKey(ownerUid), JSONArray(updated).toString()).apply()
        return updated
    }

    fun removeRecentQuery(ownerUid: String, query: String): List<String> {
        val updated = loadRecentQueries(ownerUid).filterNot { it.equals(query, ignoreCase = true) }
        prefs.edit().putString(queriesKey(ownerUid), JSONArray(updated).toString()).apply()
        return updated
    }

    fun loadRecentAccounts(ownerUid: String): List<RecentSearchAccount> {
        val raw = prefs.getString(accountsKey(ownerUid), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uid = o.optString("userId")
                    val username = o.optString("username")
                    if (uid.isNotBlank() && username.isNotBlank()) {
                        add(
                            RecentSearchAccount(
                                userId = uid,
                                username = username,
                                displayName = o.optString("displayName", username),
                                avatarUrl = o.optString("avatarUrl"),
                                verified = o.optBoolean("verified", false),
                                followersCount = o.optLong("followersCount", 0L),
                                followingCount = o.optLong("followingCount", 0L),
                                privateAccount = o.optBoolean("privateAccount", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addRecentAccount(ownerUid: String, profile: UserProfile): List<RecentSearchAccount> {
        if (profile.userId.isBlank() || profile.username.isBlank()) return loadRecentAccounts(ownerUid)
        val item = RecentSearchAccount(
            userId = profile.userId,
            username = profile.username,
            displayName = profile.displayName.ifBlank { profile.username },
            avatarUrl = profile.avatarUrl,
            verified = profile.verified,
            followersCount = profile.followersCount,
            followingCount = profile.followingCount,
            privateAccount = profile.privateAccount
        )
        val updated = buildList {
            add(item)
            loadRecentAccounts(ownerUid)
                .filterNot { it.userId == item.userId }
                .forEach { add(it) }
        }.take(MAX_ACCOUNTS)
        persistAccounts(ownerUid, updated)
        return updated
    }

    fun removeRecentAccount(ownerUid: String, targetUid: String): List<RecentSearchAccount> {
        val updated = loadRecentAccounts(ownerUid).filterNot { it.userId == targetUid }
        persistAccounts(ownerUid, updated)
        return updated
    }

    fun clearAll(ownerUid: String) {
        prefs.edit()
            .remove(queriesKey(ownerUid))
            .remove(accountsKey(ownerUid))
            .apply()
    }

    private fun persistAccounts(ownerUid: String, items: List<RecentSearchAccount>) {
        val arr = JSONArray()
        items.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("userId", a.userId)
                    put("username", a.username)
                    put("displayName", a.displayName)
                    put("avatarUrl", a.avatarUrl)
                    put("verified", a.verified)
                    put("followersCount", a.followersCount)
                    put("followingCount", a.followingCount)
                    put("privateAccount", a.privateAccount)
                }
            )
        }
        prefs.edit().putString(accountsKey(ownerUid), arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "indian_instagram_search_history"
        const val MAX_QUERIES = 12
        const val MAX_ACCOUNTS = 10
    }
}
