package com.example.data.firestore

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun sanitizeHashtags(raw: String): List<String> =
    raw.split(Regex("[\\s,]+"))
        .map { it.trim().removePrefix("#").lowercase().replace(Regex("[^a-z0-9_]"), "") }
        .filter { it.length in 1..40 }
        .distinct()
        .take(15)

fun sanitizeHttpsUrl(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("https://") && trimmed.length <= 1200) trimmed else ""
}

fun isValidUsername(raw: String): Boolean =
    raw.matches(Regex("^[a-z0-9_]{3,24}$"))

fun conversationIdFor(uidA: String, uidB: String): String =
    listOf(uidA, uidB).sorted().joinToString("_")

fun deterministicDocId(vararg parts: String): String =
    parts.joinToString("_").replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(150)

fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
    return when {
        diffSec < 60 -> "${diffSec}s"
        diffSec < 3600 -> "${diffSec / 60}m"
        diffSec < 86400 -> "${diffSec / 3600}h"
        else -> "${diffSec / 86400}d"
    }
}

fun normalizeSearchQuery(raw: String): String =
    raw.trim().removePrefix("@").lowercase()

/**
 * Generates lowercase prefix, word, and digit-stripped tokens so Firestore
 * `array-contains` matches partial handles (e.g. "abhay" -> "701abhaychauhan")
 * and display names case-insensitively. Capped at 40 tokens to keep index lean.
 */
fun buildSearchTokens(username: String, displayName: String): List<String> {
    val u = username.trim().lowercase()
    val d = displayName.trim().lowercase()
    val tokens = LinkedHashSet<String>()

    fun addPrefixes(word: String, maxLen: Int = 18) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        tokens.add(clean.take(24))
        val limit = clean.length.coerceAtMost(maxLen)
        for (len in 2..limit) {
            tokens.add(clean.substring(0, len))
        }
    }

    // Username full, underscore/digit splits, and alpha-only tail (e.g. 701abhaychauhan -> abhaychauhan)
    addPrefixes(u, maxLen = 24)
    u.split('_', '.', '-').forEach { part -> addPrefixes(part) }
    val leadingDigitsStripped = u.dropWhile { it.isDigit() || it == '_' }
    if (leadingDigitsStripped.length >= 2 && leadingDigitsStripped != u) {
        addPrefixes(leadingDigitsStripped)
    }
    u.split(Regex("[0-9_]+")).filter { it.length >= 2 }.forEach { part ->
        addPrefixes(part)
    }

    // Display name words and joined lowercase form
    addPrefixes(d.replace(Regex("\\s+"), ""), maxLen = 18)
    d.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { word ->
        addPrefixes(word.replace(Regex("[^a-z0-9_]"), ""))
    }

    return tokens.filter { it.length in 2..24 }.take(40)
}

/**
 * Lower score = higher relevance.
 * 0 = exact username, 1 = username prefix, 2 = displayName exact/prefix,
 * 3 = username substring, 4 = displayName substring / token match.
 */
fun rankAccountMatch(username: String, displayName: String, rawQuery: String): Int {
    val q = normalizeSearchQuery(rawQuery)
    if (q.isEmpty()) return 5
    val u = username.trim().lowercase()
    val d = displayName.trim().lowercase()
    return when {
        u == q -> 0
        u.startsWith(q) -> 1
        d == q || d.startsWith(q) || d.split(Regex("\\s+")).any { it.startsWith(q) } -> 2
        u.contains(q) -> 3
        d.contains(q) -> 4
        else -> 5
    }
}

