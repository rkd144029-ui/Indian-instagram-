package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPrivate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val privateAccount: Boolean = false,
    val messagePrivacy: String = "following",
    val language: String = "en",
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFollows: Boolean = true,
    val notifyMessages: Boolean = true,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val privateAccount: Boolean = false,
    val messagePrivacy: String = "following",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val verified: Boolean = false,
    val suspended: Boolean = false,
    val onlineNow: Boolean = false,
    val showActivityStatus: Boolean = true,
    val lastSeenAt: Timestamp? = null,
    val monetizationActive: Boolean = false,
    val displayNameLower: String = "",
    val searchTokens: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String = "",
    val caption: String = "",
    val mediaUrl: String = "",
    val mediaUrls: List<String> = emptyList(),
    val location: String = "",
    val mediaType: String = "image",
    val hashtags: List<String> = emptyList(),
    val taggedPeople: List<String> = emptyList(),
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicAudioUrl: String = "",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val removed: Boolean = false,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reel(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String = "",
    val caption: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val audioTitle: String = "",
    val audioArtist: String = "",
    val audioUrl: String = "",
    val audioVolume: Int = 100,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val overlayText: String = "",
    val overlayCaption: String = "",
    val stickerText: String = "",
    val voiceoverUrl: String = "",
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val promptText: String = "",
    val taggedPeople: List<String> = emptyList(),
    val location: String = "",
    val linkUrl: String = "",
    val isAiGenerated: Boolean = false,
    val isTrialReel: Boolean = false,
    val hideLikeCount: Boolean = false,
    val hideShareCount: Boolean = false,
    val allowDownloads: Boolean = true,
    val allowTemplate: Boolean = true,
    val allowGifts: Boolean = false,
    val productTitle: String = "",
    val productPriceInr: Long = 0L,
    val productLink: String = "",
    val adLabel: String = "",
    val reminderText: String = "",
    val scheduledAtMs: Long = 0L,
    val highQuality: Boolean = true,
    val voiceTranslation: String = "",
    val shareToStory: Boolean = false,
    val removed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String = "",
    val mediaUrl: String = "",
    val mediaType: String = "image",
    val caption: String = "",
    val textColorHex: String = "#FFFFFF",
    val stickerText: String = "",
    val mention: String = "",
    val effect: String = "none",
    val drawData: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicAudioUrl: String = "",
    val audience: String = "public",
    val reactionsCount: Long = 0L,
    val expiresAtMs: Long = 0L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryView(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val storyAuthorId: String = "",
    val viewerId: String = "",
    val viewerUsername: String = "",
    val viewerDisplayName: String = "",
    val viewerAvatarUrl: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val parentCommentId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val reaction: String = "heart",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRecord(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val imageUrl: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val type: String = "like",
    val targetId: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockRecord(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Hashtag(
    @DocumentId val id: String = "",
    val tag: String = "",
    val postsCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val text: String = "",
    val emoji: String = "",
    val songTitle: String = "",
    val songArtist: String = "",
    val songAudioUrl: String = "",
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentViewRecord(
    @DocumentId val id: String = "",
    val viewerId: String = "",
    val creatorId: String = "",
    val contentType: String = "post",
    val contentId: String = "",
    val valid: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonetizationApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val followersAtApply: Long = 0L,
    val validViews90dAtApply: Long = 0L,
    val status: String = "pending",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val appliedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductItem(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerUsername: String = "",
    val sellerDisplayName: String = "",
    val sellerAvatarUrl: String = "",
    val title: String = "",
    val description: String = "",
    val priceInr: Long = 0L,
    val category: String = "General",
    val imageUrl: String = "",
    val sharesCount: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
