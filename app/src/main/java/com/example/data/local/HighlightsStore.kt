package com.example.data.local

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * A persistent, user-owned Story Highlight saved on the device.
 * Media files are copied into app-private `filesDir/highlights/` so
 * Photo Picker read grants never expire across app restarts.
 */
data class ProfileHighlight(
    val id: String,
    val ownerKey: String,
    val title: String,
    val mediaPath: String,
    val isVideo: Boolean,
    val coverPath: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    /** Best image path/URI to display inside the circular highlight ring. */
    val effectiveCoverModel: Any?
        get() {
            val coverFile = coverPath.takeIf { it.isNotBlank() }?.let(::File)
            if (coverFile != null && coverFile.exists()) return coverFile
            if (!isVideo) {
                val mediaFile = mediaPath.takeIf { it.isNotBlank() }?.let(::File)
                if (mediaFile != null && mediaFile.exists()) return mediaFile
            }
            return null
        }

    val mediaFile: File?
        get() = mediaPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
}

class HighlightsStore(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mediaDir: File = File(context.filesDir, "highlights").apply { mkdirs() }

    private fun keyFor(ownerKey: String): String = "highlights_v1_${ownerKey.ifBlank { "default" }}"

    fun load(ownerKey: String): List<ProfileHighlight> {
        val raw = prefs.getString(keyFor(ownerKey), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ProfileHighlight(
                            id = o.optString("id"),
                            ownerKey = o.optString("ownerKey", ownerKey),
                            title = o.optString("title", "Highlight"),
                            mediaPath = o.optString("mediaPath"),
                            isVideo = o.optBoolean("isVideo", false),
                            coverPath = o.optString("coverPath"),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun save(ownerKey: String, items: List<ProfileHighlight>) {
        val arr = JSONArray()
        items.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("ownerKey", h.ownerKey)
                    put("title", h.title)
                    put("mediaPath", h.mediaPath)
                    put("isVideo", h.isVideo)
                    put("coverPath", h.coverPath)
                    put("createdAtMs", h.createdAtMs)
                }
            )
        }
        prefs.edit().putString(keyFor(ownerKey), arr.toString()).apply()
    }

    suspend fun create(
        ownerKey: String,
        title: String,
        mediaUri: Uri,
        isVideo: Boolean,
        coverUri: Uri?
    ): Result<List<ProfileHighlight>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().take(24).ifBlank { "Highlight" }
            val copiedMedia = copyUriToInternal(mediaUri, fallbackExt = if (isVideo) "mp4" else "jpg")
                ?: error("Could not read selected file from Gallery.")
            val copiedCover = if (coverUri != null) {
                copyUriToInternal(coverUri, fallbackExt = "jpg").orEmpty()
            } else {
                ""
            }
            val newItem = ProfileHighlight(
                id = UUID.randomUUID().toString(),
                ownerKey = ownerKey,
                title = cleanTitle,
                mediaPath = copiedMedia,
                isVideo = isVideo,
                coverPath = copiedCover,
                createdAtMs = System.currentTimeMillis()
            )
            val updated = listOf(newItem) + load(ownerKey)
            save(ownerKey, updated)
            updated
        }
    }

    suspend fun update(
        ownerKey: String,
        highlightId: String,
        newTitle: String,
        newCoverUri: Uri?
    ): Result<List<ProfileHighlight>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = newTitle.trim().take(24).ifBlank { "Highlight" }
            val newCoverPath = if (newCoverUri != null) {
                copyUriToInternal(newCoverUri, fallbackExt = "jpg")
            } else {
                null
            }
            val current = load(ownerKey)
            val updated = current.map { item ->
                if (item.id == highlightId) {
                    if (newCoverPath != null && item.coverPath.isNotBlank() && item.coverPath != newCoverPath) {
                        runCatching { File(item.coverPath).delete() }
                    }
                    item.copy(
                        title = cleanTitle,
                        coverPath = newCoverPath ?: item.coverPath
                    )
                } else {
                    item
                }
            }
            save(ownerKey, updated)
            updated
        }
    }

    suspend fun delete(ownerKey: String, highlightId: String): List<ProfileHighlight> = withContext(Dispatchers.IO) {
        val current = load(ownerKey)
        val removed = current.firstOrNull { it.id == highlightId }
        if (removed != null) {
            runCatching { if (removed.mediaPath.isNotBlank()) File(removed.mediaPath).delete() }
            runCatching { if (removed.coverPath.isNotBlank()) File(removed.coverPath).delete() }
        }
        val remaining = current.filterNot { it.id == highlightId }
        save(ownerKey, remaining)
        remaining
    }

    private fun copyUriToInternal(uri: Uri, fallbackExt: String): String? {
        return runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri)
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?.takeIf { it.isNotBlank() && it.length <= 5 }
                ?: fallbackExt
            val target = File(mediaDir, "${UUID.randomUUID()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (target.length() <= 0L) {
                target.delete()
                return null
            }
            target.absolutePath
        }.getOrNull()
    }

    private companion object {
        const val PREFS_NAME = "profile_highlights_prefs"
    }
}
