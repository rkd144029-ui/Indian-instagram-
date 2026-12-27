package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.deterministicDocId
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.sanitizeHashtags
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.model.Comment
import com.example.data.model.Hashtag
import com.example.data.model.LikeRecord
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.SavedPost
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ContentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observePublicPosts(limitCount: Long = 100L): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.removed && !it.archived }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "posts"); throw error }
        )
    }

    /**
     * Fetches posts belonging to [authorId].
     * When viewing another user's profile (`authorId != uid`), explicitly filters
     * `visibility == "public"` so Firestore Security Rules never reject the query
     * due to that user's archived or followers-only posts.
     */
    fun observeUserPosts(authorId: String, includeArchived: Boolean = false): Flow<List<Post>> = flow {
        val uid = requireUserId()
        val query = if (authorId == uid) {
            db.collection("posts")
                .whereEqualTo("authorId", authorId)
                .limit(100)
        } else {
            db.collection("posts")
                .whereEqualTo("authorId", authorId)
                .whereEqualTo("visibility", "public")
                .limit(100)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.removed && ((includeArchived && authorId == uid) || !it.archived) }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "posts"); throw error }
        )
    }

    fun observePublicReels(limitCount: Long = 100L): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reels")
                .whereEqualTo("visibility", "public")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.removed }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "reels"); throw error }
        )
    }

    /**
     * Fetches reels belonging to [authorId].
     * When [includePrivate] is true (own profile), returns ALL non-removed reels including
     * followers-only, trial, and scheduled reels so uploaded videos never disappear.
     */
    fun observeUserReels(authorId: String, includePrivate: Boolean = false): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        val query = if (includePrivate && authorId == uid) {
            db.collection("reels")
                .whereEqualTo("authorId", authorId)
                .limit(100)
        } else {
            db.collection("reels")
                .whereEqualTo("authorId", authorId)
                .whereEqualTo("visibility", "public")
                .limit(100)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.removed }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "reels"); throw error }
        )
    }

    fun observeActiveStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("audience", "public")
                .limit(150)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        // Strictly hide expired (>24h) and archived stories; NEVER delete so Owner Story Archive keeps them
                        .filter { it.expiresAtMs > now && !it.archived }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "stories"); throw error }
        )
    }

    fun observeMyStories(ownerUid: String): Flow<List<Story>> = flow {
        val uid = requireUserId()
        if (ownerUid != uid) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("stories")
                .whereEqualTo("authorId", uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "my_stories"); throw error }
        )
    }

    fun observeMyLikes(uid: String): Flow<List<LikeRecord>> =
        db.collection("likes")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { it.toObjects(LikeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "likes"); throw error }

    fun observeMySavedPosts(uid: String): Flow<List<SavedPost>> =
        db.collection("savedPosts")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { it.toObjects(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "savedPosts"); throw error }

    fun observeComments(targetType: String, targetId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("comments")
                .whereEqualTo("targetType", targetType)
                .whereEqualTo("targetId", targetId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "comments"); throw error }
        )
    }

    fun observeTrendingHashtags(): Flow<List<Hashtag>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("hashtags")
                .whereGreaterThanOrEqualTo("postsCount", 1L)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Hashtag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.postsCount }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "hashtags"); throw error }
        )
    }

    suspend fun createPost(
        author: UserProfile,
        captionRaw: String,
        mediaUrlRaw: String,
        hashtagsRaw: String,
        visibilityRaw: String,
        mediaUrlsRaw: List<String> = emptyList(),
        locationRaw: String = "",
        taggedPeopleRaw: String = "",
        musicTitleRaw: String = "",
        musicArtistRaw: String = "",
        musicAudioUrlRaw: String = "",
        mediaTypeRaw: String = "",
        clientPostId: String = ""
    ): Result<Unit> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val caption = captionRaw.trim().take(1000)
            val cleanUrls = mediaUrlsRaw.map { sanitizeHttpsUrl(it) }.filter { it.isNotEmpty() }.take(10)
            val mediaUrl = sanitizeHttpsUrl(mediaUrlRaw).ifEmpty { cleanUrls.firstOrNull().orEmpty() }
            val finalMediaUrls = if (cleanUrls.isNotEmpty()) cleanUrls else listOfNotNull(mediaUrl.takeIf { it.isNotEmpty() })
            require(caption.isNotEmpty() || mediaUrl.isNotEmpty()) { "Add a caption or photo/video." }
            val lowerUrl = mediaUrl.lowercase()
            val mediaType = when {
                mediaUrl.isEmpty() -> "text"
                mediaTypeRaw == "video" -> "video"
                mediaTypeRaw == "image" -> "image"
                lowerUrl.contains(".mp4") || lowerUrl.contains(".webm") || lowerUrl.contains(".mov") ||
                    lowerUrl.contains(".m4v") || lowerUrl.contains(".3gp") || lowerUrl.contains(".m3u8") -> "video"
                else -> "image"
            }
            val tags = sanitizeHashtags("$hashtagsRaw $caption")
            val taggedPeople = taggedPeopleRaw
                .split(',', ' ', '\n')
                .map { it.trim().removePrefix("@").lowercase() }
                .filter { it.matches(Regex("^[a-z0-9_]{2,24}$")) }
                .distinct()
                .take(15)
            val musicTitle = musicTitleRaw.trim().take(80)
            val musicArtist = musicArtistRaw.trim().take(80)
            val musicAudioUrl = sanitizeHttpsUrl(musicAudioUrlRaw)
            val visibility = if (visibilityRaw == "followers") "followers" else "public"
            val location = locationRaw.trim().take(100)

            val safeDocId = clientPostId.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_-]{8,64}$")) }
            val postRef = if (safeDocId != null) db.collection("posts").document(safeDocId) else db.collection("posts").document()
            path = postRef.path
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorUsername" to author.username.ifBlank { "creator" },
                "authorDisplayName" to author.displayName.ifBlank { "Creator" },
                "authorAvatarUrl" to sanitizeHttpsUrl(author.avatarUrl),
                "caption" to caption,
                "mediaUrl" to mediaUrl,
                "mediaType" to mediaType,
                "hashtags" to tags,
                "visibility" to visibility,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "removed" to false,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (finalMediaUrls.isNotEmpty()) payload["mediaUrls"] = finalMediaUrls
            if (location.isNotEmpty()) payload["location"] = location
            if (taggedPeople.isNotEmpty()) payload["taggedPeople"] = taggedPeople
            if (musicTitle.isNotEmpty()) payload["musicTitle"] = musicTitle
            if (musicArtist.isNotEmpty()) payload["musicArtist"] = musicArtist
            if (musicAudioUrl.isNotEmpty()) payload["musicAudioUrl"] = musicAudioUrl

            // Transaction prevents duplicate Post docs and double-counted postsCount on retries/double-taps
            val profileRef = db.collection("profiles").document(uid)
            val created = db.runTransaction { tx ->
                val existingPost = tx.get(postRef)
                if (existingPost.exists()) {
                    false
                } else {
                    tx.set(postRef, payload)
                    val profileSnap = tx.get(profileRef)
                    if (profileSnap.exists()) {
                        tx.update(
                            profileRef,
                            mapOf(
                                "postsCount" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    true
                }
            }.await()

            if (created) {
                tags.take(5).forEach { tag ->
                    incrementHashtagSafe(tag)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun incrementHashtagSafe(tag: String) {
        if (!tag.matches(Regex("^[a-z0-9_]{1,40}$"))) return
        try {
            val ref = db.collection("hashtags").document(tag)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "tag" to tag,
                        "postsCount" to 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking discovery index update
        }
    }

    suspend fun createReel(
        author: UserProfile,
        captionRaw: String,
        videoUrlRaw: String,
        thumbnailUrlRaw: String,
        hashtagsRaw: String
    ): Result<Unit> = createReelFull(
        author = author,
        captionRaw = captionRaw,
        videoUrlRaw = videoUrlRaw,
        thumbnailUrlRaw = thumbnailUrlRaw,
        hashtagsRaw = hashtagsRaw,
        extras = emptyMap()
    ).map { }

    suspend fun createReelFull(
        author: UserProfile,
        captionRaw: String,
        videoUrlRaw: String,
        thumbnailUrlRaw: String,
        hashtagsRaw: String,
        visibilityRaw: String = "public",
        extras: Map<String, Any> = emptyMap()
    ): Result<String> {
        var path = "reels"
        return try {
            val uid = requireUserId()
            val videoUrl = sanitizeHttpsUrl(videoUrlRaw)
            require(videoUrl.isNotEmpty()) { "Enter a valid HTTPS video URL (MP4)." }
            val caption = captionRaw.trim().take(600)
            val thumbnailUrl = sanitizeHttpsUrl(thumbnailUrlRaw)
            val tags = sanitizeHashtags("$hashtagsRaw $caption")
            val visibility = if (visibilityRaw == "followers") "followers" else "public"

            val ref = db.collection("reels").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorUsername" to author.username.ifBlank { "creator" },
                "authorDisplayName" to author.displayName.ifBlank { "Creator" },
                "authorAvatarUrl" to sanitizeHttpsUrl(author.avatarUrl),
                "caption" to caption,
                "videoUrl" to videoUrl,
                "thumbnailUrl" to thumbnailUrl,
                "hashtags" to tags,
                "visibility" to visibility,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "viewsCount" to 0L,
                "removed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Merge validated optional metadata fields (never overriding core identity/counters)
            val allowedExtras = setOf(
                "audioTitle", "audioArtist", "audioUrl", "audioVolume",
                "trimStartMs", "trimEndMs", "overlayText", "overlayCaption",
                "stickerText", "voiceoverUrl", "pollQuestion", "pollOptions",
                "promptText", "taggedPeople", "location", "linkUrl",
                "isAiGenerated", "isTrialReel", "hideLikeCount", "hideShareCount",
                "allowDownloads", "allowTemplate", "allowGifts",
                "productTitle", "productPriceInr", "productLink",
                "adLabel", "reminderText", "scheduledAtMs", "highQuality",
                "voiceTranslation", "shareToStory"
            )
            extras.forEach { (k, v) ->
                if (k in allowedExtras) payload[k] = v
            }
            ref.set(payload).await()

            // Index hashtags non-blockingly so search/trending stays fresh
            tags.take(5).forEach { tag -> incrementHashtagSafe(tag) }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReel(
        reelId: String,
        captionRaw: String,
        hashtagsRaw: String,
        visibilityRaw: String,
        locationRaw: String = "",
        hideLikeCount: Boolean = false,
        hideShareCount: Boolean = false,
        allowDownloads: Boolean = true,
        allowTemplate: Boolean = true
    ): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            requireUserId()
            require(reelId.isNotBlank()) { "Reel ID missing." }
            val caption = captionRaw.trim().take(600)
            val tags = sanitizeHashtags("$hashtagsRaw $caption")
            val visibility = if (visibilityRaw == "followers") "followers" else "public"
            db.collection("reels").document(reelId).update(
                mapOf(
                    "caption" to caption,
                    "hashtags" to tags,
                    "visibility" to visibility,
                    "location" to locationRaw.trim().take(100),
                    "hideLikeCount" to hideLikeCount,
                    "hideShareCount" to hideShareCount,
                    "allowDownloads" to allowDownloads,
                    "allowTemplate" to allowTemplate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: UserProfile,
        captionRaw: String,
        mediaUrlRaw: String,
        audienceRaw: String,
        mediaTypeRaw: String = "",
        stickerTextRaw: String = "",
        musicTitleRaw: String = "",
        musicArtistRaw: String = "",
        musicAudioUrlRaw: String = "",
        mentionRaw: String = "",
        effectRaw: String = "none",
        drawDataRaw: String = "",
        textColorHexRaw: String = "#FFFFFF",
        clientStoryId: String = ""
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val caption = captionRaw.trim().take(240)
            val mediaUrl = sanitizeHttpsUrl(mediaUrlRaw)
            val stickerText = stickerTextRaw.trim().take(60)
            val mention = mentionRaw.trim().removePrefix("@").take(38)
            val effect = effectRaw.trim().lowercase().take(24).ifBlank { "none" }
            val drawData = drawDataRaw.take(7900)
            val textColorHex = textColorHexRaw.trim().take(16).ifBlank { "#FFFFFF" }
            val musicTitle = musicTitleRaw.trim().take(80)
            val musicArtist = musicArtistRaw.trim().take(80)
            val musicAudioUrl = sanitizeHttpsUrl(musicAudioUrlRaw)
            require(caption.isNotEmpty() || mediaUrl.isNotEmpty() || stickerText.isNotEmpty() || drawData.isNotEmpty()) {
                "Add a story photo, video, text, sticker, or drawing."
            }
            val lowerUrl = mediaUrl.lowercase()
            val mediaType = when {
                mediaUrl.isEmpty() -> "text"
                mediaTypeRaw == "video" || lowerUrl.contains(".mp4") || lowerUrl.contains(".webm") || lowerUrl.contains(".mov") ||
                    lowerUrl.contains(".m4v") || lowerUrl.contains(".3gp") -> "video"
                else -> "image"
            }
            val audience = if (audienceRaw == "followers") "followers" else "public"
            val expiresAtMs = System.currentTimeMillis() + 24L * 60L * 60L * 1000L

            val safeDocId = clientStoryId.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_-]{8,64}$")) }
            val ref = if (safeDocId != null) db.collection("stories").document(safeDocId) else db.collection("stories").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorUsername" to author.username.ifBlank { "creator" },
                "authorDisplayName" to author.displayName.ifBlank { "Creator" },
                "authorAvatarUrl" to sanitizeHttpsUrl(author.avatarUrl),
                "mediaUrl" to mediaUrl,
                "mediaType" to mediaType,
                "caption" to caption,
                "textColorHex" to textColorHex,
                "effect" to effect,
                "audience" to audience,
                "reactionsCount" to 0L,
                "expiresAtMs" to expiresAtMs,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (stickerText.isNotEmpty()) payload["stickerText"] = stickerText
            if (mention.isNotEmpty()) payload["mention"] = mention
            if (drawData.isNotEmpty()) payload["drawData"] = drawData
            if (musicTitle.isNotEmpty()) payload["musicTitle"] = musicTitle
            if (musicArtist.isNotEmpty()) payload["musicArtist"] = musicArtist
            if (musicAudioUrl.isNotEmpty()) payload["musicAudioUrl"] = musicAudioUrl
            db.runTransaction { tx ->
                if (!tx.get(ref).exists()) {
                    tx.set(ref, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPostArchived(postId: String, archived: Boolean): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID missing." }
            db.collection("posts").document(postId).update(
                mapOf(
                    "archived" to archived,
                    // Moving archived posts to followers visibility prevents them from showing in public feeds
                    "visibility" to if (archived) "followers" else "public",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setStoryArchived(storyId: String, archived: Boolean): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            require(storyId.isNotBlank()) { "Story ID missing." }
            db.collection("stories").document(storyId).update(
                mapOf("archived" to archived)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = runSafeDelete("stories", storyId)
    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Document ID missing." }
            val postRef = db.collection("posts").document(postId)
            val profileRef = db.collection("profiles").document(uid)
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) return@runTransaction
                val authorId = postSnap.getString("authorId").orEmpty()
                val profileSnap = if (authorId == uid) tx.get(profileRef) else null
                tx.delete(postRef)
                if (profileSnap != null && profileSnap.exists()) {
                    val currentCount = profileSnap.getLong("postsCount") ?: 0L
                    if (currentCount > 0L) {
                        tx.update(
                            profileRef,
                            mapOf(
                                "postsCount" to FieldValue.increment(-1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
    suspend fun deleteReel(reelId: String): Result<Unit> = runSafeDelete("reels", reelId)

    private suspend fun runSafeDelete(collection: String, docId: String): Result<Unit> {
        val path = "$collection/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Document ID missing." }
            db.collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        actor: UserProfile,
        currentlyLiked: Boolean,
        reaction: String = "heart"
    ): Result<Unit> {
        var path = "likes"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("likes").document(deterministicDocId(uid, targetType, targetId))
            val collection = when (targetType) {
                "reel" -> "reels"
                "story" -> "stories"
                else -> "posts"
            }
            val targetRef = db.collection(collection).document(targetId)
            path = likeRef.path
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                val countField = if (targetType == "story") "reactionsCount" else "likesCount"
                val updateMap = if (targetType == "story") {
                    mapOf(countField to FieldValue.increment(-1L))
                } else {
                    mapOf(countField to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                }
                batch.update(targetRef, updateMap)
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "targetType" to targetType,
                        "targetId" to targetId,
                        "reaction" to reaction.take(16),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val countField = if (targetType == "story") "reactionsCount" else "likesCount"
                val updateMap = if (targetType == "story") {
                    mapOf(countField to FieldValue.increment(1L))
                } else {
                    mapOf(countField to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                }
                batch.update(targetRef, updateMap)
                if (targetOwnerId.isNotBlank() && targetOwnerId != uid) {
                    val notifRef = db.collection("notifications").document()
                    batch.set(
                        notifRef,
                        mapOf(
                            "recipientId" to targetOwnerId,
                            "actorId" to uid,
                            "actorUsername" to actor.username.ifBlank { "creator" },
                            "type" to "like",
                            "targetId" to targetId,
                            "message" to "@${actor.username} liked your $targetType",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "savedPosts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("savedPosts").document(deterministicDocId(uid, postId))
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(targetType: String, targetId: String): Result<Unit> {
        val collection = if (targetType == "reel") "reels" else "posts"
        val path = "$collection/$targetId"
        return try {
            requireUserId()
            db.collection(collection).document(targetId)
                .update(
                    mapOf(
                        "sharesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        actor: UserProfile,
        textRaw: String,
        parentCommentId: String = ""
    ): Result<Unit> {
        var path = "comments"
        return try {
            val uid = requireUserId()
            val text = textRaw.trim().take(500)
            require(text.isNotEmpty()) { "Comment cannot be empty." }
            val commentRef = db.collection("comments").document()
            val collection = if (targetType == "reel") "reels" else "posts"
            path = commentRef.path
            val batch = db.batch()
            val commentPayload = mutableMapOf<String, Any>(
                "targetType" to targetType,
                "targetId" to targetId,
                "authorId" to uid,
                "authorUsername" to actor.username.ifBlank { "creator" },
                "authorAvatarUrl" to sanitizeHttpsUrl(actor.avatarUrl),
                "text" to text,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (parentCommentId.isNotBlank()) {
                commentPayload["parentCommentId"] = parentCommentId
            }
            batch.set(commentRef, commentPayload)
            batch.update(
                db.collection(collection).document(targetId),
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (targetOwnerId.isNotBlank() && targetOwnerId != uid) {
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientId" to targetOwnerId,
                        "actorId" to uid,
                        "actorUsername" to actor.username.ifBlank { "creator" },
                        "type" to "comment",
                        "targetId" to targetId,
                        "message" to "@${actor.username} commented: ${text.take(80)}",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStoryView(story: Story, viewer: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (story.id.isBlank() || story.authorId.isBlank() || story.authorId == uid) {
            return Result.success(Unit)
        }
        val docId = "${story.id}_$uid"
        val path = "storyViews/$docId"
        return try {
            val ref = db.collection("storyViews").document(docId)
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "storyId" to story.id,
                        "storyAuthorId" to story.authorId,
                        "viewerId" to uid,
                        "viewerUsername" to viewer.username.ifBlank { "creator" }.take(30),
                        "viewerDisplayName" to viewer.displayName.ifBlank { "Creator" }.take(60),
                        "viewerAvatarUrl" to sanitizeHttpsUrl(viewer.avatarUrl),
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeStoryViews(storyId: String, storyAuthorId: String): Flow<List<StoryView>> = flow {
        val uid = auth.currentUser?.uid ?: run {
            emit(emptyList())
            return@flow
        }
        if (storyId.isBlank() || storyAuthorId != uid) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("storyViews")
                .whereEqualTo("storyId", storyId)
                .whereEqualTo("storyAuthorId", uid)
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StoryView::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, uid, OperationType.LIST, "storyViews")
                    emit(emptyList())
                }
        )
    }

    private fun logFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(fsError ?: error, op, path)
        }
    }
}
