package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminLog
import com.example.data.model.AppNotification
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.ContentViewRecord
import com.example.data.model.Conversation
import com.example.data.model.Hashtag
import com.example.data.model.ModerationReport
import com.example.data.model.MonetizationApplication
import com.example.data.model.Post
import com.example.data.model.ProductItem
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UiState
import com.example.data.model.UserNote
import com.example.data.model.UserPrivate
import com.example.data.model.UserProfile
import com.example.data.repository.ContentRepository
import com.example.data.repository.MonetizationRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.SocialOpsRepository
import com.example.data.firestore.normalizeSearchQuery
import com.example.data.firestore.rankAccountMatch
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SocialViewModel(
    private val profileRepo: ProfileRepository,
    private val contentRepo: ContentRepository,
    private val opsRepo: SocialOpsRepository,
    private val notesRepo: NotesRepository,
    private val monetizationRepo: MonetizationRepository,
    val currentUserId: String
) : ViewModel() {

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast = _toast.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _adminReports = MutableStateFlow<List<ModerationReport>>(emptyList())
    val adminReports: StateFlow<List<ModerationReport>> = _adminReports.asStateFlow()

    private val _adminLogs = MutableStateFlow<List<AdminLog>>(emptyList())
    val adminLogs: StateFlow<List<AdminLog>> = _adminLogs.asStateFlow()

    private val _adminMonetizationApps = MutableStateFlow<List<MonetizationApplication>>(emptyList())
    val adminMonetizationApps: StateFlow<List<MonetizationApplication>> = _adminMonetizationApps.asStateFlow()

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        profileRepo.observeProfile(currentUserId).asUiState("myProfile")

    val myPrivateState: StateFlow<UiState<UserPrivate?>> =
        profileRepo.observeMyPrivateAccount(currentUserId).asUiState("myPrivate")

    val profilesState: StateFlow<UiState<List<UserProfile>>> =
        profileRepo.observeActiveProfiles().asUiState("profiles")

    val postsState: StateFlow<UiState<List<Post>>> =
        contentRepo.observePublicPosts().asUiState("posts")

    val reelsState: StateFlow<UiState<List<Reel>>> =
        contentRepo.observePublicReels().asUiState("reels")

    val myStoriesState: StateFlow<UiState<List<Story>>> =
        contentRepo.observeMyStories(currentUserId).asUiState("myStories")

    val storiesState: StateFlow<UiState<List<Story>>> =
        combine(
            contentRepo.observeActiveStories().catch { error -> unwrapOrThrow(error, "stories"); emit(emptyList()) },
            contentRepo.observeMyStories(currentUserId).catch { error -> unwrapOrThrow(error, "myStories"); emit(emptyList()) }
        ) { publicActive, mineAll ->
            val now = System.currentTimeMillis()
            val merged = LinkedHashMap<String, Story>()
            mineAll.filter { it.expiresAtMs > now && !it.archived }.forEach { merged[it.id] = it }
            publicActive.filter { it.expiresAtMs > now && !it.archived }.forEach { merged.putIfAbsent(it.id, it) }
            UiState.Success(merged.values.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }) as UiState<List<Story>>
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val hashtagsState: StateFlow<UiState<List<Hashtag>>> =
        contentRepo.observeTrendingHashtags().asUiState("hashtags")

    val followingIds: StateFlow<Set<String>> =
        profileRepo.observeFollowing(currentUserId)
            .map { list -> list.map { it.followingId }.toSet() }
            .catch { error -> unwrapOrThrow(error, "following"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val blockedIds: StateFlow<Set<String>> =
        profileRepo.observeBlocks(currentUserId)
            .map { list -> list.map { it.blockedId }.toSet() }
            .catch { error -> unwrapOrThrow(error, "blocks"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val blockedByIds: StateFlow<Set<String>> =
        profileRepo.observeBlockedBy(currentUserId)
            .map { list -> list.map { it.blockerId }.toSet() }
            .catch { error -> unwrapOrThrow(error, "blockedBy"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val allHiddenBlockedIds: StateFlow<Set<String>> =
        combine(blockedIds, blockedByIds) { mine, theirs -> mine + theirs }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    // Global Account Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchState = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
    val searchState: StateFlow<UiState<List<UserProfile>>> = _searchState.asStateFlow()

    private val _searchHasMore = MutableStateFlow(false)
    val searchHasMore: StateFlow<Boolean> = _searchHasMore.asStateFlow()

    private val _searchLoadingMore = MutableStateFlow(false)
    val searchLoadingMore: StateFlow<Boolean> = _searchLoadingMore.asStateFlow()

    private var searchCursor: String? = null
    private var searchJob: Job? = null
    private var searchIndexSyncedForUid: String? = null

    val likedKeys: StateFlow<Set<String>> =
        contentRepo.observeMyLikes(currentUserId)
            .map { list -> list.map { "${it.targetType}:${it.targetId}" }.toSet() }
            .catch { error -> unwrapOrThrow(error, "likes"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val savedPostIds: StateFlow<Set<String>> =
        contentRepo.observeMySavedPosts(currentUserId)
            .map { list -> list.map { it.postId }.filterNot { it.startsWith("reel_") }.toSet() }
            .catch { error -> unwrapOrThrow(error, "savedPosts"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val savedReelIds: StateFlow<Set<String>> =
        contentRepo.observeMySavedPosts(currentUserId)
            .map { list -> list.map { it.postId }.filter { it.startsWith("reel_") }.map { it.removePrefix("reel_") }.toSet() }
            .catch { error -> unwrapOrThrow(error, "savedReels"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        opsRepo.observeConversations(currentUserId).asUiState("conversations")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        opsRepo.observeNotifications(currentUserId).asUiState("notifications")

    val notesState: StateFlow<UiState<List<UserNote>>> =
        notesRepo.observeActiveNotes().asUiState("notes")

    private val _validViewsLastUpdatedMs = MutableStateFlow(System.currentTimeMillis())
    val validViewsLastUpdatedMs: StateFlow<Long> = _validViewsLastUpdatedMs.asStateFlow()

    val validViews90dRecords: StateFlow<List<ContentViewRecord>> =
        monetizationRepo.observeMyValidViewRecords90d(currentUserId)
            .map { records ->
                _validViewsLastUpdatedMs.value = System.currentTimeMillis()
                records
            }
            .catch { error -> unwrapOrThrow(error, "validViews90dRecords"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val validViews90d: StateFlow<Long> =
        validViews90dRecords
            .map { it.size.toLong() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0L)

    val myMonetizationApp: StateFlow<MonetizationApplication?> =
        monetizationRepo.observeMyApplication(currentUserId)
            .catch { error -> unwrapOrThrow(error, "myMonetizationApp"); emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val productsState: StateFlow<UiState<List<ProductItem>>> =
        monetizationRepo.observeActiveProducts().asUiState("products")

    init {
        viewModelScope.launch {
            val admin = profileRepo.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            if (admin) {
                launch {
                    opsRepo.observeAdminReports()
                        .catch { error -> unwrapOrThrow(error, "adminReports") }
                        .collect { _adminReports.value = it }
                }
                launch {
                    opsRepo.observeAdminLogs()
                        .catch { error -> unwrapOrThrow(error, "adminLogs") }
                        .collect { _adminLogs.value = it }
                }
                launch {
                    monetizationRepo.observeAllApplications()
                        .catch { error -> unwrapOrThrow(error, "adminMonetizationApps") }
                        .collect { _adminMonetizationApps.value = it }
                }
            }
        }
        viewModelScope.launch {
            myProfileState
                .map { (it as? UiState.Success)?.data }
                .filterNotNull()
                .distinctUntilChanged { a, b -> a.userId == b.userId && a.displayName == b.displayName && a.username == b.username }
                .collect { profile ->
                    if (searchIndexSyncedForUid != profile.userId || profile.displayNameLower.isBlank() || profile.searchTokens.isEmpty()) {
                        searchIndexSyncedForUid = profile.userId
                        profileRepo.syncSearchIndexIfNeeded(profile)
                    }
                }
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> =
        profileRepo.observeProfile(userId)
            .catch { error -> unwrapOrThrow(error, "peerProfile:$userId"); emit(null) }

    fun observeFollowers(userId: String): Flow<List<com.example.data.model.FollowRecord>> =
        profileRepo.observeFollowers(userId)
            .catch { error -> unwrapOrThrow(error, "followers:$userId"); emit(emptyList()) }

    fun observeFollowingForUser(userId: String): Flow<List<com.example.data.model.FollowRecord>> =
        profileRepo.observeFollowing(userId)
            .catch { error -> unwrapOrThrow(error, "following:$userId"); emit(emptyList()) }

    fun searchPeople(query: String, immediate: Boolean = false) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchCursor = null
        _searchHasMore.value = false
        _searchLoadingMore.value = false

        val normalized = normalizeSearchQuery(query)
        _searchState.value = UiState.Loading
        searchJob = viewModelScope.launch {
            if (!immediate && normalized.isNotEmpty()) {
                delay(220L)
            }
            val result = profileRepo.searchAccountsPage(
                rawQuery = normalized,
                pageSize = SEARCH_PAGE_SIZE,
                lastUsernameCursor = null
            )
            result.onSuccess { page ->
                searchCursor = page.nextUsernameCursor
                _searchHasMore.value = page.hasMore
                _searchState.value = UiState.Success(page.accounts)
            }.onFailure { err ->
                _searchState.value = UiState.Error(err.localizedMessage ?: "Account search failed")
            }
        }
    }

    fun loadMoreSearchResults() {
        val cursor = searchCursor ?: return
        if (_searchLoadingMore.value || !_searchHasMore.value) return
        val normalized = normalizeSearchQuery(_searchQuery.value)
        val existing = (_searchState.value as? UiState.Success)?.data ?: emptyList()

        _searchLoadingMore.value = true
        viewModelScope.launch {
            val result = profileRepo.searchAccountsPage(
                rawQuery = normalized,
                pageSize = SEARCH_PAGE_SIZE,
                lastUsernameCursor = cursor
            )
            result.onSuccess { page ->
                val merged = LinkedHashMap<String, UserProfile>()
                existing.forEach { merged[it.userId] = it }
                page.accounts.forEach { merged[it.userId] = it }
                val sorted = if (normalized.isEmpty()) {
                    merged.values.sortedWith(
                        compareByDescending<UserProfile> { it.verified }
                            .thenByDescending { it.followersCount }
                            .thenBy { it.username }
                    )
                } else {
                    merged.values.sortedWith(
                        compareBy<UserProfile> { rankAccountMatch(it.username, it.displayName, normalized) }
                            .thenByDescending { it.verified }
                            .thenByDescending { it.followersCount }
                            .thenBy { it.username }
                    )
                }
                searchCursor = page.nextUsernameCursor
                _searchHasMore.value = page.hasMore
                _searchState.value = UiState.Success(sorted)
            }.onFailure { err ->
                _toast.tryEmit(err.localizedMessage ?: "Could not load more accounts")
            }
            _searchLoadingMore.value = false
        }
    }

    fun clearSearch() {
        searchPeople("", immediate = true)
    }

    fun observeComments(targetType: String, targetId: String): Flow<List<Comment>> =
        contentRepo.observeComments(targetType, targetId)
            .catch { error -> unwrapOrThrow(error, "comments"); emit(emptyList()) }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        opsRepo.observeMessages(conversationId)
            .catch { error -> unwrapOrThrow(error, "messages"); emit(emptyList()) }

    fun observeUserPosts(userId: String, includeArchived: Boolean = false): Flow<List<Post>> =
        contentRepo.observeUserPosts(userId, includeArchived = includeArchived)
            .catch { error -> unwrapOrThrow(error, "userPosts"); emit(emptyList()) }

    fun observeUserReels(userId: String, includePrivate: Boolean = false): Flow<List<Reel>> =
        contentRepo.observeUserReels(userId, includePrivate = includePrivate)
            .catch { error -> unwrapOrThrow(error, "userReels"); emit(emptyList()) }

    private fun currentProfile(): UserProfile? =
        (myProfileState.value as? UiState.Success)?.data

    fun setupProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarUrl: String,
        languageCode: String
    ) = runAction(successMessage = "Profile ready! Welcome to Indian Instagram.") {
        profileRepo.setupProfile(username, displayName, bio, avatarUrl, languageCode)
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        avatarUrl: String,
        coverUrl: String
    ) = runAction(successMessage = "Profile updated") {
        profileRepo.updateProfileDetails(displayName, bio, avatarUrl, coverUrl)
    }

    fun updatePrivacyAndNotifications(
        privateAccount: Boolean,
        messagePrivacy: String,
        language: String,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean
    ) = runAction(successMessage = "Preferences saved") {
        profileRepo.updatePrivacyAndNotifications(
            privateAccount, messagePrivacy, language,
            notifyLikes, notifyComments, notifyFollows, notifyMessages
        )
    }

    fun toggleFollow(targetUserId: String) {
        val me = currentProfile() ?: return
        val isFollowing = targetUserId in followingIds.value
        runAction(successMessage = null) {
            profileRepo.toggleFollow(targetUserId, me, isFollowing)
        }
    }

    fun toggleBlock(targetUserId: String) {
        val isBlocked = targetUserId in blockedIds.value
        runAction(successMessage = if (isBlocked) "User unblocked" else "User blocked") {
            profileRepo.toggleBlock(targetUserId, isBlocked)
        }
    }

    fun createPost(
        caption: String,
        mediaUrl: String,
        hashtags: String,
        visibility: String,
        mediaUrls: List<String> = emptyList(),
        location: String = "",
        taggedPeople: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicAudioUrl: String = "",
        mediaType: String = "",
        clientPostId: String = ""
    ) {
        viewModelScope.launch {
            createPostAwait(
                caption = caption,
                mediaUrl = mediaUrl,
                hashtags = hashtags,
                visibility = visibility,
                mediaUrls = mediaUrls,
                location = location,
                taggedPeople = taggedPeople,
                musicTitle = musicTitle,
                musicArtist = musicArtist,
                musicAudioUrl = musicAudioUrl,
                mediaType = mediaType,
                clientPostId = clientPostId
            )
        }
    }

    suspend fun createPostAwait(
        caption: String,
        mediaUrl: String,
        hashtags: String,
        visibility: String,
        mediaUrls: List<String> = emptyList(),
        location: String = "",
        taggedPeople: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicAudioUrl: String = "",
        mediaType: String = "",
        clientPostId: String = ""
    ): Result<Unit> {
        val me = currentProfile() ?: return Result.failure(IllegalStateException("Profile अभी लोड नहीं हुआ। कृपया पुनः प्रयास करें।"))
        _isBusy.value = true
        return try {
            val res = contentRepo.createPost(
                author = me,
                captionRaw = caption,
                mediaUrlRaw = mediaUrl,
                hashtagsRaw = hashtags,
                visibilityRaw = visibility,
                mediaUrlsRaw = mediaUrls,
                locationRaw = location,
                taggedPeopleRaw = taggedPeople,
                musicTitleRaw = musicTitle,
                musicArtistRaw = musicArtist,
                musicAudioUrlRaw = musicAudioUrl,
                mediaTypeRaw = mediaType,
                clientPostId = clientPostId
            )
            res.onSuccess { _toast.tryEmit("Post सफलतापूर्वक Publish हुई!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Post publish नहीं हो सकी।") }
            res
        } finally {
            _isBusy.value = false
        }
    }

    fun createReel(
        caption: String,
        videoUrl: String,
        thumbnailUrl: String,
        hashtags: String
    ) {
        val me = currentProfile() ?: return
        runAction(successMessage = "Reel published") {
            contentRepo.createReel(me, caption, videoUrl, thumbnailUrl, hashtags)
        }
    }

    suspend fun publishReelFull(
        caption: String,
        videoUrl: String,
        thumbnailUrl: String,
        hashtags: String,
        visibility: String,
        extras: Map<String, Any>,
        shareToStory: Boolean
    ): Result<String> {
        val me = currentProfile() ?: return Result.failure(IllegalStateException("Profile not loaded yet."))
        _isBusy.value = true
        return try {
            val res = contentRepo.createReelFull(
                author = me,
                captionRaw = caption,
                videoUrlRaw = videoUrl,
                thumbnailUrlRaw = thumbnailUrl,
                hashtagsRaw = hashtags,
                visibilityRaw = visibility,
                extras = extras
            )
            res.onSuccess {
                if (shareToStory) {
                    val storyMedia = thumbnailUrl.ifBlank { videoUrl }
                    contentRepo.createStory(
                        author = me,
                        captionRaw = caption.ifBlank { "New Reel" }.take(200),
                        mediaUrlRaw = storyMedia,
                        audienceRaw = visibility,
                        mediaTypeRaw = if (thumbnailUrl.isNotBlank()) "image" else "video",
                        stickerTextRaw = "New Reel",
                        musicTitleRaw = (extras["audioTitle"] as? String).orEmpty(),
                        musicArtistRaw = (extras["audioArtist"] as? String).orEmpty(),
                        musicAudioUrlRaw = (extras["audioUrl"] as? String).orEmpty()
                    )
                }
                _toast.tryEmit("Reel सफलतापूर्वक Publish हुई!")
            }.onFailure {
                _toast.tryEmit(it.localizedMessage ?: "Reel publish failed")
            }
            res
        } finally {
            _isBusy.value = false
        }
    }

    fun updateReel(
        reelId: String,
        caption: String,
        hashtags: String,
        visibility: String,
        location: String,
        hideLikeCount: Boolean,
        hideShareCount: Boolean,
        allowDownloads: Boolean,
        allowTemplate: Boolean
    ) = runAction(successMessage = "Reel updated") {
        contentRepo.updateReel(
            reelId = reelId,
            captionRaw = caption,
            hashtagsRaw = hashtags,
            visibilityRaw = visibility,
            locationRaw = location,
            hideLikeCount = hideLikeCount,
            hideShareCount = hideShareCount,
            allowDownloads = allowDownloads,
            allowTemplate = allowTemplate
        )
    }

    fun createStory(
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String = "",
        stickerText: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicAudioUrl: String = "",
        mention: String = "",
        effect: String = "none",
        drawData: String = "",
        textColorHex: String = "#FFFFFF",
        clientStoryId: String = ""
    ) {
        viewModelScope.launch {
            createStoryAwait(
                caption = caption,
                mediaUrl = mediaUrl,
                audience = audience,
                mediaType = mediaType,
                stickerText = stickerText,
                musicTitle = musicTitle,
                musicArtist = musicArtist,
                musicAudioUrl = musicAudioUrl,
                mention = mention,
                effect = effect,
                drawData = drawData,
                textColorHex = textColorHex,
                clientStoryId = clientStoryId
            )
        }
    }

    suspend fun createStoryAwait(
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String = "",
        stickerText: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicAudioUrl: String = "",
        mention: String = "",
        effect: String = "none",
        drawData: String = "",
        textColorHex: String = "#FFFFFF",
        clientStoryId: String = ""
    ): Result<Unit> {
        val me = currentProfile() ?: return Result.failure(IllegalStateException("Profile अभी लोड नहीं हुआ। कृपया पुनः प्रयास करें।"))
        _isBusy.value = true
        return try {
            val res = contentRepo.createStory(
                me, caption, mediaUrl, audience,
                mediaTypeRaw = mediaType,
                stickerTextRaw = stickerText,
                musicTitleRaw = musicTitle,
                musicArtistRaw = musicArtist,
                musicAudioUrlRaw = musicAudioUrl,
                mentionRaw = mention,
                effectRaw = effect,
                drawDataRaw = drawData,
                textColorHexRaw = textColorHex,
                clientStoryId = clientStoryId
            )
            res.onSuccess { _toast.tryEmit("Story 24 घंटे के लिए Live हो गई!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Story publish नहीं हो सकी।") }
            res
        } finally {
            _isBusy.value = false
        }
    }

    fun setPostArchived(postId: String, archived: Boolean) =
        runAction(if (archived) "Post moved to Archive" else "Post restored to Profile") {
            contentRepo.setPostArchived(postId, archived)
        }

    fun setStoryArchived(storyId: String, archived: Boolean) =
        runAction(if (archived) "Story moved to Archive" else "Story restored") {
            contentRepo.setStoryArchived(storyId, archived)
        }

    fun deletePost(postId: String) = runAction("Post removed") { contentRepo.deletePost(postId) }
    fun deleteReel(reelId: String) = runAction("Reel removed") { contentRepo.deleteReel(reelId) }
    fun deleteStory(storyId: String) = runAction("Story deleted") { contentRepo.deleteStory(storyId) }

    fun toggleLike(targetType: String, targetId: String, targetOwnerId: String, reaction: String = "heart") {
        val me = currentProfile() ?: return
        val key = "$targetType:$targetId"
        val liked = key in likedKeys.value
        runAction(successMessage = null) {
            contentRepo.toggleLike(targetType, targetId, targetOwnerId, me, liked, reaction)
        }
    }

    fun toggleSavePost(postId: String) {
        val saved = postId in savedPostIds.value
        runAction(successMessage = if (saved) "Removed from saved" else "Saved to bookmarks") {
            contentRepo.toggleSavePost(postId, saved)
        }
    }

    fun toggleSaveReel(reelId: String) {
        val saved = reelId in savedReelIds.value
        runAction(successMessage = if (saved) "Removed reel from saved" else "Reel saved") {
            contentRepo.toggleSavePost("reel_$reelId", saved)
        }
    }

    fun shareItem(targetType: String, targetId: String) = runAction(successMessage = null) {
        contentRepo.incrementShareCount(targetType, targetId)
    }

    fun addComment(targetType: String, targetId: String, targetOwnerId: String, text: String, parentCommentId: String = "") {
        val me = currentProfile() ?: return
        runAction(successMessage = null) {
            contentRepo.addComment(targetType, targetId, targetOwnerId, me, text, parentCommentId)
        }
    }

    fun recordStoryView(story: Story) {
        val me = currentProfile() ?: return
        viewModelScope.launch {
            contentRepo.recordStoryView(story, me)
        }
    }

    fun observeStoryViews(storyId: String, storyAuthorId: String): Flow<List<StoryView>> =
        contentRepo.observeStoryViews(storyId, storyAuthorId)

    fun sendMessage(peerId: String, text: String, imageUrl: String = "", onSuccess: (String) -> Unit = {}) {
        val me = currentProfile() ?: return
        viewModelScope.launch {
            val result = opsRepo.sendMessage(peerId, me, text, imageUrl)
            result.onSuccess { convId -> onSuccess(convId) }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to send message") }
        }
    }

    fun markMessageRead(conversationId: String, messageId: String) {
        viewModelScope.launch { opsRepo.markMessageRead(conversationId, messageId) }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { opsRepo.markNotificationRead(notificationId) }
    }

    fun updatePresence(online: Boolean) {
        val me = currentProfile() ?: return
        viewModelScope.launch {
            profileRepo.updatePresence(online = online, showActivityStatus = me.showActivityStatus)
        }
    }

    fun setActivityStatusVisible(visible: Boolean) =
        runAction(if (visible) "Online status visible" else "Online status hidden") {
            profileRepo.setActivityStatusVisible(visible)
        }

    fun publishNote(
        text: String,
        emoji: String,
        songTitle: String,
        songArtist: String,
        songAudioUrl: String
    ) {
        val me = currentProfile() ?: return
        runAction("Note live for 24h") {
            notesRepo.publishNote(me, text, emoji, songTitle, songArtist, songAudioUrl)
        }
    }

    fun deleteMyNote() = runAction("Note deleted") {
        notesRepo.deleteMyNote()
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String = "") =
        runAction("Report submitted to moderation queue") {
            opsRepo.submitReport(targetType, targetId, reason, details)
        }

    fun adminResolveReport(reportId: String, status: String, note: String) =
        runAction("Report updated") {
            opsRepo.adminResolveReport(reportId, status, note)
        }

    fun adminSetSuspended(targetUid: String, suspend: Boolean) =
        runAction(if (suspend) "Account suspended" else "Account restored") {
            opsRepo.adminSetUserSuspended(targetUid, suspend)
        }

    fun adminModerateContent(targetType: String, targetId: String, remove: Boolean) =
        runAction(if (remove) "Content hidden" else "Content restored") {
            opsRepo.adminModerateContent(targetType, targetId, remove)
        }

    fun recordValidView(contentType: String, contentId: String, creatorId: String) {
        viewModelScope.launch {
            monetizationRepo.recordValidView(contentType, contentId, creatorId)
        }
    }

    fun applyForMonetization() {
        val me = currentProfile() ?: return
        runAction("Monetization application submitted for Admin Approval!") {
            monetizationRepo.applyForMonetization(
                profile = me,
                followersCount = me.followersCount,
                validViews90d = validViews90d.value
            )
        }
    }

    fun adminReviewMonetization(targetUid: String, approve: Boolean, note: String) =
        runAction(if (approve) "Monetization Approved & Activated!" else "Monetization Application Rejected") {
            monetizationRepo.adminReviewApplication(targetUid, approve, note)
        }

    fun createProduct(
        title: String,
        description: String,
        priceInr: Long,
        category: String,
        imageUrl: String
    ) {
        val me = currentProfile() ?: return
        runAction("Product listed on Shopping!") {
            monetizationRepo.createProduct(me, title, description, priceInr, category, imageUrl)
        }
    }

    fun deleteProduct(productId: String) =
        runAction("Product removed") {
            monetizationRepo.deleteProduct(productId)
        }

    fun shareProduct(productId: String) =
        runAction(null) {
            monetizationRepo.incrementProductShare(productId)
        }

    fun deleteMyProfileData(username: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            profileRepo.deleteMyProfileData(username)
                .onSuccess {
                    _toast.tryEmit("Your profile data has been removed")
                    onDone()
                }
                .onFailure {
                    _toast.tryEmit(it.localizedMessage ?: "Could not delete profile data")
                }
            _isBusy.value = false
        }
    }

    private fun runAction(successMessage: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                    .onSuccess { if (!successMessage.isNullOrBlank()) _toast.tryEmit(successMessage) }
                    .onFailure { _toast.tryEmit(it.localizedMessage ?: "Operation failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun <T> Flow<T>.asUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error, tag)
                emit(UiState.Error(root.message ?: "Unable to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun unwrapOrThrow(error: Throwable, tag: String): Throwable {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Stream error on $tag", root)
        return root
    }

    private companion object {
        const val TAG = "SocialVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val SEARCH_PAGE_SIZE = 20
    }
}
