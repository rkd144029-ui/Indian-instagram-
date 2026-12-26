package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import com.example.data.local.SavedReelEntry
import com.example.data.model.Reel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Full editable draft/upload state shared across Step 1 (Select Video),
 * Step 2 (Edit Video), Step 3 (Posting Details), and More Options.
 */
data class ReelComposerState(
    val entryId: String = "",
    val videoUri: Uri? = null,
    val videoDurationMs: Long = 0L,
    val coverUri: Uri? = null,
    val coverFrameMs: Long = 500L,
    val audioUri: Uri? = null,
    val audioTitle: String = "",
    val audioArtist: String = "",
    val audioUrl: String = "",
    val audioVolume: Int = 100,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val overlayText: String = "",
    val overlayCaption: String = "",
    val stickerText: String = "",
    val voiceoverUri: Uri? = null,
    val caption: String = "",
    val hashtags: String = "",
    val pollQuestion: String = "",
    val pollOption1: String = "",
    val pollOption2: String = "",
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
    // More Options
    val productTitle: String = "",
    val productPriceInr: String = "",
    val productLink: String = "",
    val reminderText: String = "",
    val adLabel: String = "",
    val allowGifts: Boolean = false,
    val scheduledDateLabel: String = "",
    val scheduledAtMs: Long = 0L,
    val highQuality: Boolean = true,
    val allowTemplate: Boolean = true,
    val voiceTranslation: String = "",
    val hideLikeCount: Boolean = false,
    val hideShareCount: Boolean = false,
    val allowDownloads: Boolean = true
) {
    fun buildPollOptions(): List<String> =
        listOf(pollOption1.trim(), pollOption2.trim()).filter { it.isNotBlank() }

    fun toFirestoreExtras(uploadedAudioUrl: String, uploadedVoiceoverUrl: String): Map<String, Any> {
        val cleanAudioUrl = uploadedAudioUrl.ifBlank { audioUrl }.takeIf { it.startsWith("https://") }.orEmpty()
        val cleanVoiceUrl = uploadedVoiceoverUrl.takeIf { it.startsWith("https://") }.orEmpty()
        val cleanLink = linkUrl.trim().takeIf { it.startsWith("https://") }.orEmpty()
        val cleanProdLink = productLink.trim().takeIf { it.startsWith("https://") }.orEmpty()
        val taggedList = taggedPeople
            .split(",", " ")
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(15)
        val price = productPriceInr.filter { it.isDigit() }.toLongOrNull() ?: 0L

        return buildMap {
            if (audioTitle.isNotBlank()) put("audioTitle", audioTitle.trim().take(80))
            if (audioArtist.isNotBlank()) put("audioArtist", audioArtist.trim().take(80))
            if (cleanAudioUrl.isNotBlank()) put("audioUrl", cleanAudioUrl)
            put("audioVolume", audioVolume.coerceIn(0, 100))
            put("trimStartMs", trimStartMs.coerceAtLeast(0L))
            if (trimEndMs > 0L) put("trimEndMs", trimEndMs)
            if (overlayText.isNotBlank()) put("overlayText", overlayText.trim().take(120))
            if (overlayCaption.isNotBlank()) put("overlayCaption", overlayCaption.trim().take(240))
            if (stickerText.isNotBlank()) put("stickerText", stickerText.trim().take(60))
            if (cleanVoiceUrl.isNotBlank()) put("voiceoverUrl", cleanVoiceUrl)
            if (pollQuestion.isNotBlank()) put("pollQuestion", pollQuestion.trim().take(120))
            val pollOpts = buildPollOptions()
            if (pollOpts.isNotEmpty()) put("pollOptions", pollOpts)
            if (promptText.isNotBlank()) put("promptText", promptText.trim().take(120))
            if (taggedList.isNotEmpty()) put("taggedPeople", taggedList)
            if (location.isNotBlank()) put("location", location.trim().take(100))
            if (cleanLink.isNotBlank()) put("linkUrl", cleanLink)
            put("isAiGenerated", isAiGenerated)
            put("isTrialReel", isTrialReel)
            put("hideLikeCount", hideLikeCount)
            put("hideShareCount", hideShareCount)
            put("allowDownloads", allowDownloads)
            put("allowTemplate", allowTemplate)
            put("allowGifts", allowGifts)
            if (productTitle.isNotBlank()) put("productTitle", productTitle.trim().take(80))
            if (price > 0L) put("productPriceInr", price.coerceAtMost(10_000_000L))
            if (cleanProdLink.isNotBlank()) put("productLink", cleanProdLink)
            if (adLabel.isNotBlank()) put("adLabel", adLabel.trim().take(60))
            if (reminderText.isNotBlank()) put("reminderText", reminderText.trim().take(100))
            if (scheduledAtMs > 0L) put("scheduledAtMs", scheduledAtMs)
            put("highQuality", highQuality)
            if (voiceTranslation.isNotBlank()) put("voiceTranslation", voiceTranslation.trim().take(40))
            put("shareToStory", shareToStory)
        }
    }

    fun toSavedEntry(ownerKey: String, isDraft: Boolean): SavedReelEntry = SavedReelEntry(
        id = entryId,
        ownerKey = ownerKey,
        isDraft = isDraft,
        videoPath = if (videoUri?.scheme == "file") videoUri.path.orEmpty() else "",
        coverPath = if (coverUri?.scheme == "file") coverUri.path.orEmpty() else "",
        voiceoverPath = if (voiceoverUri?.scheme == "file") voiceoverUri.path.orEmpty() else "",
        audioUrl = audioUrl,
        audioTitle = audioTitle,
        audioArtist = audioArtist,
        audioVolume = audioVolume,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        overlayText = overlayText,
        overlayCaption = overlayCaption,
        stickerText = stickerText,
        caption = caption,
        hashtags = hashtags,
        pollQuestion = pollQuestion,
        pollOptions = buildPollOptions(),
        promptText = promptText,
        taggedPeople = taggedPeople,
        location = location,
        linkUrl = linkUrl,
        isAiGenerated = isAiGenerated,
        visibility = visibility,
        isTrialReel = isTrialReel,
        shareToFacebook = shareToFacebook,
        shareToWhatsApp = shareToWhatsApp,
        shareToStory = shareToStory,
        productTitle = productTitle,
        productPriceInr = productPriceInr.filter { it.isDigit() }.toLongOrNull() ?: 0L,
        productLink = productLink,
        reminderText = reminderText,
        adLabel = adLabel,
        allowGifts = allowGifts,
        scheduledAtMs = scheduledAtMs,
        highQuality = highQuality,
        allowTemplate = allowTemplate,
        voiceTranslation = voiceTranslation,
        hideLikeCount = hideLikeCount,
        hideShareCount = hideShareCount,
        allowDownloads = allowDownloads,
        createdAtMs = System.currentTimeMillis()
    )

    companion object {
        fun fromSavedEntry(entry: SavedReelEntry): ReelComposerState = ReelComposerState(
            entryId = entry.id,
            videoUri = entry.videoFile?.let(Uri::fromFile),
            coverUri = entry.coverFile?.let(Uri::fromFile),
            voiceoverUri = entry.voiceoverFile?.let(Uri::fromFile),
            audioUrl = entry.audioUrl,
            audioTitle = entry.audioTitle,
            audioArtist = entry.audioArtist,
            audioVolume = entry.audioVolume,
            trimStartMs = entry.trimStartMs,
            trimEndMs = entry.trimEndMs,
            overlayText = entry.overlayText,
            overlayCaption = entry.overlayCaption,
            stickerText = entry.stickerText,
            caption = entry.caption,
            hashtags = entry.hashtags,
            pollQuestion = entry.pollQuestion,
            pollOption1 = entry.pollOptions.getOrNull(0).orEmpty(),
            pollOption2 = entry.pollOptions.getOrNull(1).orEmpty(),
            promptText = entry.promptText,
            taggedPeople = entry.taggedPeople,
            location = entry.location,
            linkUrl = entry.linkUrl,
            isAiGenerated = entry.isAiGenerated,
            visibility = entry.visibility,
            isTrialReel = entry.isTrialReel,
            shareToFacebook = entry.shareToFacebook,
            shareToWhatsApp = entry.shareToWhatsApp,
            shareToStory = entry.shareToStory,
            productTitle = entry.productTitle,
            productPriceInr = if (entry.productPriceInr > 0L) entry.productPriceInr.toString() else "",
            productLink = entry.productLink,
            reminderText = entry.reminderText,
            adLabel = entry.adLabel,
            allowGifts = entry.allowGifts,
            scheduledAtMs = entry.scheduledAtMs,
            highQuality = entry.highQuality,
            allowTemplate = entry.allowTemplate,
            voiceTranslation = entry.voiceTranslation,
            hideLikeCount = entry.hideLikeCount,
            hideShareCount = entry.hideShareCount,
            allowDownloads = entry.allowDownloads
        )
    }
}

/**
 * Curated audio label presets (royalty-free tag metadata).
 * Users can also pick & upload their own legal MP3/M4A/WAV/OGG file or keep Original Audio.
 */
data class ReelAudioPreset(
    val id: String,
    val title: String,
    val artist: String,
    val category: String
)

val TrendingReelAudioPresets = listOf(
    ReelAudioPreset("orig", "Original audio", "Your Video Sound", "Original"),
    ReelAudioPreset("tr1", "Desi Lo-Fi Vibes", "Trending Beat", "Trending"),
    ReelAudioPreset("tr2", "Jaipur Sunset Flute", "Indian Acoustic", "Trending"),
    ReelAudioPreset("tr3", "Mumbai Night Drive", "Electronic Mix", "Trending"),
    ReelAudioPreset("tr4", "Punjabi Dhol Drop", "Dance Beat", "Trending"),
    ReelAudioPreset("tr5", "Monsoon Piano", "Chill Instrumental", "Calm"),
    ReelAudioPreset("tr6", "Travel Vlog Pulse", "Upbeat Pop", "Travel"),
    ReelAudioPreset("tr7", "Festive Sitar Groove", "Fusion Classic", "Festival"),
    ReelAudioPreset("tr8", "Gym Trap Energy", "Workout Beat", "Fitness")
)

val ReelStickerPresets = listOf(
    "🔥 Trending",
    "🇮🇳 Made in India",
    "✨ New Drop",
    "🎵 Vibes",
    "📍 Live Here",
    "❤️ Love This",
    "😂 Wait for End",
    "💡 Pro Tip"
)

suspend fun getVideoDurationMs(context: Context, videoUri: Uri): Long = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, videoUri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}

suspend fun extractVideoThumbnailFile(
    context: Context,
    videoUri: Uri,
    frameMs: Long = 500L
): File? = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, videoUri)
        val bitmap = retriever.getFrameAtTime(frameMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
            ?: return@withContext null
        val dir = File(context.cacheDir, "reel_covers").apply { mkdirs() }
        val outFile = File(dir, "cover_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        bitmap.recycle()
        outFile
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

fun shareReelExternal(
    context: Context,
    targetPackage: String?,
    caption: String,
    videoUrl: String
) {
    val body = buildString {
        if (caption.isNotBlank()) append(caption.trim()).append("\n")
        if (videoUrl.isNotBlank()) append(videoUrl)
    }.ifBlank { "Check out my new Reel on Indian Instagram!" }

    val baseIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    if (!targetPackage.isNullOrBlank()) {
        val targeted = Intent(baseIntent).apply { setPackage(targetPackage) }
        val launched = runCatching { context.startActivity(targeted) }.isSuccess
        if (launched) return
    }
    runCatching {
        context.startActivity(Intent.createChooser(baseIntent, "Share Reel"))
    }.onFailure {
        Toast.makeText(context, "Unable to open share menu", Toast.LENGTH_SHORT).show()
    }
}

fun downloadReelVideo(context: Context, reel: Reel) {
    if (!reel.allowDownloads) {
        Toast.makeText(context, "Creator ने इस Reel का download बंद रखा है।", Toast.LENGTH_SHORT).show()
        return
    }
    if (!reel.videoUrl.startsWith("https://")) {
        Toast.makeText(context, "यह वीडियो local device पर पहले से saved है।", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val fileName = "reel_${reel.authorUsername}_${System.currentTimeMillis()}.mp4"
        val req = DownloadManager.Request(Uri.parse(reel.videoUrl))
            .setTitle("@${reel.authorUsername} Reel")
            .setDescription("Downloading Reel video...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "IndianInstagram/$fileName")
        dm.enqueue(req)
        Toast.makeText(context, "Reel download शुरू हुआ (Movies/IndianInstagram)", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Download विफल: ${it.localizedMessage ?: "unknown error"}", Toast.LENGTH_SHORT).show()
    }
}

fun formatDurationMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
