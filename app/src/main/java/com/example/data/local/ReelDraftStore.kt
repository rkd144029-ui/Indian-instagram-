package com.example.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Persistent draft or local-account Reel stored safely inside internal app storage (`filesDir`).
 * Copies picked gallery media so videos, covers, and voiceovers NEVER disappear when
 * switching screens, closing the app, or after temporary ContentResolver grants expire.
 */
data class SavedReelEntry(
    val id: String,
    val ownerKey: String,
    val isDraft: Boolean,
    val videoPath: String,
    val coverPath: String = "",
    val voiceoverPath: String = "",
    val audioUrl: String = "",
    val audioTitle: String = "",
    val audioArtist: String = "",
    val audioVolume: Int = 100,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val overlayText: String = "",
    val overlayCaption: String = "",
    val stickerText: String = "",
    val caption: String = "",
    val hashtags: String = "",
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val promptText: String = "",
    val taggedPeople: String = "",
    val location: String = "",
    val linkUrl: String = "",
    val isAiGenerated: Boolean = false,
    val visibility: String = "public",
    val isTrialReel: Boolean = false,
    val shareToFacebook: Boolean = false,
    val shareToWhatsApp: Boolean = false,
    val shareToStory: Boolean = false,
    val productTitle: String = "",
    val productPriceInr: Long = 0L,
    val productLink: String = "",
    val reminderText: String = "",
    val adLabel: String = "",
    val allowGifts: Boolean = false,
    val scheduledAtMs: Long = 0L,
    val highQuality: Boolean = true,
    val allowTemplate: Boolean = true,
    val voiceTranslation: String = "",
    val hideLikeCount: Boolean = false,
    val hideShareCount: Boolean = false,
    val allowDownloads: Boolean = true,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val videoFile: File? get() = videoPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    val coverFile: File? get() = coverPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    val voiceoverFile: File? get() = voiceoverPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
}

class ReelDraftStore(private val context: Context) {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val mediaDir: File
        get() = File(context.applicationContext.filesDir, "saved_reels_media").apply { mkdirs() }

    private fun keyFor(ownerKey: String, isDraft: Boolean): String =
        if (isDraft) "drafts_${ownerKey.ifBlank { "default" }}" else "local_reels_${ownerKey.ifBlank { "default" }}"

    fun loadAll(ownerKey: String, isDraft: Boolean): List<SavedReelEntry> {
        val raw = prefs.getString(keyFor(ownerKey, isDraft), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pollArr = o.optJSONArray("pollOptions")
                    val pollOpts = buildList {
                        if (pollArr != null) {
                            for (j in 0 until pollArr.length()) {
                                val s = pollArr.optString(j)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    }
                    val entry = SavedReelEntry(
                        id = o.optString("id"),
                        ownerKey = o.optString("ownerKey", ownerKey),
                        isDraft = o.optBoolean("isDraft", isDraft),
                        videoPath = o.optString("videoPath"),
                        coverPath = o.optString("coverPath"),
                        voiceoverPath = o.optString("voiceoverPath"),
                        audioUrl = o.optString("audioUrl"),
                        audioTitle = o.optString("audioTitle"),
                        audioArtist = o.optString("audioArtist"),
                        audioVolume = o.optInt("audioVolume", 100),
                        trimStartMs = o.optLong("trimStartMs", 0L),
                        trimEndMs = o.optLong("trimEndMs", 0L),
                        overlayText = o.optString("overlayText"),
                        overlayCaption = o.optString("overlayCaption"),
                        stickerText = o.optString("stickerText"),
                        caption = o.optString("caption"),
                        hashtags = o.optString("hashtags"),
                        pollQuestion = o.optString("pollQuestion"),
                        pollOptions = pollOpts,
                        promptText = o.optString("promptText"),
                        taggedPeople = o.optString("taggedPeople"),
                        location = o.optString("location"),
                        linkUrl = o.optString("linkUrl"),
                        isAiGenerated = o.optBoolean("isAiGenerated", false),
                        visibility = o.optString("visibility", "public"),
                        isTrialReel = o.optBoolean("isTrialReel", false),
                        shareToFacebook = o.optBoolean("shareToFacebook", false),
                        shareToWhatsApp = o.optBoolean("shareToWhatsApp", false),
                        shareToStory = o.optBoolean("shareToStory", false),
                        productTitle = o.optString("productTitle"),
                        productPriceInr = o.optLong("productPriceInr", 0L),
                        productLink = o.optString("productLink"),
                        reminderText = o.optString("reminderText"),
                        adLabel = o.optString("adLabel"),
                        allowGifts = o.optBoolean("allowGifts", false),
                        scheduledAtMs = o.optLong("scheduledAtMs", 0L),
                        highQuality = o.optBoolean("highQuality", true),
                        allowTemplate = o.optBoolean("allowTemplate", true),
                        voiceTranslation = o.optString("voiceTranslation"),
                        hideLikeCount = o.optBoolean("hideLikeCount", false),
                        hideShareCount = o.optBoolean("hideShareCount", false),
                        allowDownloads = o.optBoolean("allowDownloads", true),
                        likesCount = o.optLong("likesCount", 0L),
                        commentsCount = o.optLong("commentsCount", 0L),
                        sharesCount = o.optLong("sharesCount", 0L),
                        viewsCount = o.optLong("viewsCount", 0L),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                    )
                    if (entry.id.isNotBlank() && entry.videoFile != null) add(entry)
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    suspend fun saveEntry(
        entry: SavedReelEntry,
        videoUri: Uri?,
        coverUri: Uri?,
        voiceoverUri: Uri?
    ): Result<SavedReelEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val id = entry.id.ifBlank { UUID.randomUUID().toString().take(12) }
            val copiedVideo = when {
                videoUri != null -> copyUriIfExternal(videoUri, "vid_${id}.mp4")
                entry.videoPath.isNotBlank() -> entry.videoPath
                else -> error("Video file is required.")
            }
            val copiedCover = when {
                coverUri != null -> copyUriIfExternal(coverUri, "cov_${id}.jpg")
                else -> entry.coverPath
            }
            val copiedVoice = when {
                voiceoverUri != null -> copyUriIfExternal(voiceoverUri, "vo_${id}.m4a")
                else -> entry.voiceoverPath
            }
            val saved = entry.copy(
                id = id,
                videoPath = copiedVideo,
                coverPath = copiedCover,
                voiceoverPath = copiedVoice
            )
            val current = loadAll(saved.ownerKey, saved.isDraft).filterNot { it.id == id }.toMutableList()
            current.add(0, saved)
            persist(saved.ownerKey, saved.isDraft, current)
            saved
        }
    }

    fun updateMetadata(ownerKey: String, isDraft: Boolean, updated: SavedReelEntry): List<SavedReelEntry> {
        val current = loadAll(ownerKey, isDraft).map { if (it.id == updated.id) updated else it }
        persist(ownerKey, isDraft, current)
        return current
    }

    fun deleteEntry(ownerKey: String, isDraft: Boolean, id: String): List<SavedReelEntry> {
        val existing = loadAll(ownerKey, isDraft)
        val target = existing.firstOrNull { it.id == id }
        val updated = existing.filterNot { it.id == id }
        persist(ownerKey, isDraft, updated)
        target?.let {
            if (it.videoPath.startsWith(mediaDir.absolutePath)) runCatching { File(it.videoPath).delete() }
            if (it.coverPath.startsWith(mediaDir.absolutePath)) runCatching { File(it.coverPath).delete() }
            if (it.voiceoverPath.startsWith(mediaDir.absolutePath)) runCatching { File(it.voiceoverPath).delete() }
        }
        return updated
    }

    private fun copyUriIfExternal(uri: Uri, targetName: String): String {
        val uriPath = uri.path.orEmpty()
        if (uri.scheme == "file" && uriPath.startsWith(mediaDir.absolutePath) && File(uriPath).exists()) {
            return uriPath
        }
        val dest = File(mediaDir, targetName)
        if (uri.scheme == "file") {
            val src = File(uriPath)
            if (src.exists()) {
                src.copyTo(dest, overwrite = true)
                return dest.absolutePath
            }
        }
        val input = context.applicationContext.contentResolver.openInputStream(uri)
            ?: error("Unable to read selected file.")
        input.use { src ->
            dest.outputStream().use { out -> src.copyTo(out) }
        }
        return dest.absolutePath
    }

    private fun persist(ownerKey: String, isDraft: Boolean, items: List<SavedReelEntry>) {
        val arr = JSONArray()
        items.forEach { e ->
            val obj = JSONObject().apply {
                put("id", e.id)
                put("ownerKey", e.ownerKey)
                put("isDraft", e.isDraft)
                put("videoPath", e.videoPath)
                put("coverPath", e.coverPath)
                put("voiceoverPath", e.voiceoverPath)
                put("audioUrl", e.audioUrl)
                put("audioTitle", e.audioTitle)
                put("audioArtist", e.audioArtist)
                put("audioVolume", e.audioVolume)
                put("trimStartMs", e.trimStartMs)
                put("trimEndMs", e.trimEndMs)
                put("overlayText", e.overlayText)
                put("overlayCaption", e.overlayCaption)
                put("stickerText", e.stickerText)
                put("caption", e.caption)
                put("hashtags", e.hashtags)
                put("pollQuestion", e.pollQuestion)
                put("pollOptions", JSONArray(e.pollOptions))
                put("promptText", e.promptText)
                put("taggedPeople", e.taggedPeople)
                put("location", e.location)
                put("linkUrl", e.linkUrl)
                put("isAiGenerated", e.isAiGenerated)
                put("visibility", e.visibility)
                put("isTrialReel", e.isTrialReel)
                put("shareToFacebook", e.shareToFacebook)
                put("shareToWhatsApp", e.shareToWhatsApp)
                put("shareToStory", e.shareToStory)
                put("productTitle", e.productTitle)
                put("productPriceInr", e.productPriceInr)
                put("productLink", e.productLink)
                put("reminderText", e.reminderText)
                put("adLabel", e.adLabel)
                put("allowGifts", e.allowGifts)
                put("scheduledAtMs", e.scheduledAtMs)
                put("highQuality", e.highQuality)
                put("allowTemplate", e.allowTemplate)
                put("voiceTranslation", e.voiceTranslation)
                put("hideLikeCount", e.hideLikeCount)
                put("hideShareCount", e.hideShareCount)
                put("allowDownloads", e.allowDownloads)
                put("likesCount", e.likesCount)
                put("commentsCount", e.commentsCount)
                put("sharesCount", e.sharesCount)
                put("viewsCount", e.viewsCount)
                put("createdAtMs", e.createdAtMs)
            }
            arr.put(obj)
        }
        prefs.edit().putString(keyFor(ownerKey, isDraft), arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "indian_instagram_reels_store"
    }
}
