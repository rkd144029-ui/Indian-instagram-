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
import com.example.data.model.UiState
import com.example.data.model.UserNote
import com.example.data.model.UserPrivate
import com.example.data.model.UserProfile
import com.example.data.repository.ContentRepository
import com.example.data.repository.MonetizationRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.SocialOpsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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

    val storiesState: StateFlow<UiState<List<Story>>> =
        contentRepo.observeActiveStories().asUiState("stories")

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
    }

    fun observeComments(targetType: String, targetId: String): Flow<List<Comment>> =
        contentRepo.observeComments(targetType, targetId)
            .catch { error -> unwrapOrThrow(error, "comments"); emit(emptyList()) }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        opsRepo.observeMessages(conversationId)
            .catch { error -> unwrapOrThrow(error, "messages"); emit(emptyList()) }

    fun observeUserPosts(userId: String): Flow<List<Post>> =
        contentRepo.observeUserPosts(userId)
            .catch { error -> unwrapOrThrow(error, "userPosts"); emit(emptyList()) }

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
        location: String = ""
    ) {
        val me = currentProfile() ?: return
        runAction(successMessage = "Post published") {
            contentRepo.createPost(me, caption, mediaUrl, hashtags, visibility, mediaUrls, location)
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

    fun createStory(
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String = "",
        stickerText: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicAudioUrl: String = ""
    ) {
        val me = currentProfile() ?: return
        runAction(successMessage = "Story live for 24h") {
            contentRepo.createStory(
                me, caption, mediaUrl, audience,
                mediaTypeRaw = mediaType,
                stickerTextRaw = stickerText,
                musicTitleRaw = musicTitle,
                musicArtistRaw = musicArtist,
                musicAudioUrlRaw = musicAudioUrl
            )
        }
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
    }
}
