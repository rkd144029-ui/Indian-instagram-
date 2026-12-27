package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.formatRelativeTime
import com.example.data.local.SeenStoriesStore
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.StoryCircleAvatar
import com.example.ui.components.StoryRingState
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.LinkBlue
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import com.example.ui.theme.StoryYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

fun isAuthorVisibleToViewer(
    authorId: String,
    viewerId: String,
    followingIds: Set<String>,
    privateAccountUserIds: Set<String>,
    blockedIds: Set<String>
): Boolean {
    if (authorId in blockedIds) return false
    if (authorId == viewerId) return true
    if (authorId in privateAccountUserIds && authorId !in followingIds) return false
    return true
}

@Composable
fun HomeFeedScreen(
    myProfile: UserProfile,
    postsState: UiState<List<Post>>,
    reelsState: UiState<List<Reel>> = UiState.Success(emptyList()),
    storiesState: UiState<List<Story>>,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    privateAccountUserIds: Set<String> = emptySet(),
    likedKeys: Set<String>,
    savedPostIds: Set<String>,
    unreadNotifications: Int,
    onOpenNotifications: () -> Unit,
    onOpenCreateStory: () -> Unit,
    onOpenCreatePost: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenReel: (String) -> Unit = {},
    onOpenComments: (Post) -> Unit,
    onOpenReport: (type: String, id: String, label: String) -> Unit,
    onToggleLikePost: (Post) -> Unit,
    onToggleSavePost: (String) -> Unit,
    onToggleFollowUser: (String) -> Unit,
    onSharePost: (Post) -> Unit,
    onArchivePost: (String) -> Unit = {},
    onDeletePost: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onReactStory: (Story) -> Unit,
    onArchiveStory: (String) -> Unit = {},
    onDeleteStory: (String) -> Unit,
    onRecordStoryView: (Story) -> Unit = {},
    observeStoryViews: (storyId: String, storyAuthorId: String) -> Flow<List<StoryView>> = { _, _ -> emptyFlow() },
    onRecordValidView: (Post) -> Unit = {},
    onlineUserIds: Set<String> = emptySet()
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val mutedColor = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFEFEFEF)

    val seenStore = remember(context) { SeenStoriesStore(context) }
    var seenStoryIds by remember(myProfile.userId) { mutableStateOf(seenStore.loadSeenIds(myProfile.userId)) }
    var snapshotSeenIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var feedFilter by remember { mutableStateOf("global") }
    var activeStoryStack by remember { mutableStateOf<List<Story>?>(null) }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val activeStories = ((storiesState as? UiState.Success)?.data ?: emptyList())
        .filter {
            it.expiresAtMs > nowMs &&
                !it.archived &&
                isAuthorVisibleToViewer(it.authorId, myProfile.userId, followingIds, privateAccountUserIds, blockedIds)
        }

    val myActiveStories = remember(activeStories, myProfile.userId) {
        activeStories.filter { it.authorId == myProfile.userId }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    }
    val myRingState = remember(myActiveStories, seenStoryIds) {
        when {
            myActiveStories.isEmpty() -> StoryRingState.NONE
            myActiveStories.any { it.id !in seenStoryIds } -> StoryRingState.UNSEEN
            else -> StoryRingState.SEEN
        }
    }

    // Group other users' active stories into 1 circular bubble per user;
    // prioritize followed users first, then unseen stories first!
    val otherStoryGroups = remember(activeStories, myProfile.userId, seenStoryIds, followingIds) {
        activeStories
            .filter { it.authorId != myProfile.userId }
            .groupBy { it.authorId }
            .values
            .map { stack -> stack.sortedBy { it.createdAt?.toDate()?.time ?: 0L } }
            .sortedWith(
                compareBy<List<Story>>(
                    { stack -> if (stack.first().authorId in followingIds) 0 else 1 },
                    { stack -> if (stack.any { it.id !in seenStoryIds }) 0 else 1 },
                    { stack -> -(stack.last().createdAt?.toDate()?.time ?: 0L) }
                )
            )
    }

    val visibleReels = ((reelsState as? UiState.Success)?.data ?: emptyList())
        .filter {
            !it.removed &&
                isAuthorVisibleToViewer(it.authorId, myProfile.userId, followingIds, privateAccountUserIds, blockedIds) &&
                (feedFilter == "global" || it.authorId in followingIds || it.authorId == myProfile.userId)
        }
        .take(10)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        // Screenshot-1 style top bar: '+' left, centered app name, Heart notification right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onOpenCreatePost,
                modifier = Modifier.testTag("home_create_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.createPost,
                    tint = onBg,
                    modifier = Modifier.size(28.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { feedFilter = if (feedFilter == "global") "following" else "global" }
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = onBg, fontWeight = FontWeight.ExtraBold)) {
                            append("Indian ")
                        }
                        withStyle(
                            SpanStyle(
                                brush = Brush.linearGradient(listOf(StoryPink, StoryPurple)),
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append("Instagram")
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 22.sp,
                        letterSpacing = (-0.5).sp
                    )
                )
            }

            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("home_notifications_button")
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = strings.notifications,
                        tint = onBg,
                        modifier = Modifier.size(26.dp)
                    )
                    if (unreadNotifications > 0) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(StoryPink)
                                .border(1.5.dp, pageBg, CircleShape)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .background(pageBg),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                // Stories Strip (matching Screenshot 1 spacing & vibrant rings)
                item(key = "stories_strip") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(top = 6.dp, bottom = 10.dp)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item(key = "add_story") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clickable {
                                            if (myActiveStories.isNotEmpty()) {
                                                snapshotSeenIds = seenStoryIds
                                                activeStoryStack = myActiveStories
                                            } else {
                                                onOpenCreateStory()
                                            }
                                        }
                                        .testTag("add_story_tile")
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        StoryCircleAvatar(
                                            imageUrl = myProfile.avatarUrl,
                                            displayName = myProfile.displayName,
                                            size = 64.dp,
                                            ringState = myRingState,
                                            ringGapColor = pageBg,
                                            seenRingColor = if (isDark) Color(0xFF52525B) else Color(0xFFBDBDBD)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (myActiveStories.isNotEmpty()) StoryPink else onBg)
                                                .border(2.dp, pageBg, CircleShape)
                                                .clickable(onClick = onOpenCreateStory),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = strings.addStory,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = when {
                                            myActiveStories.isEmpty() -> strings.addStory
                                            myRingState == StoryRingState.SEEN -> "Viewed ✓"
                                            else -> "Your Story"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = if (myRingState == StoryRingState.UNSEEN) onBg else mutedColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            items(otherStoryGroups, key = { it.first().authorId }) { stack ->
                                val latest = stack.last()
                                val hasUnseen = stack.any { it.id !in seenStoryIds }
                                val isOnline = latest.authorId in onlineUserIds
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clickable {
                                            snapshotSeenIds = seenStoryIds
                                            activeStoryStack = stack
                                        }
                                        .testTag("story_circle_${latest.authorUsername}")
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        StoryCircleAvatar(
                                            imageUrl = latest.authorAvatarUrl,
                                            displayName = latest.authorDisplayName,
                                            size = 64.dp,
                                            ringState = if (hasUnseen) StoryRingState.UNSEEN else StoryRingState.SEEN,
                                            ringGapColor = pageBg,
                                            seenRingColor = if (isDark) Color(0xFF52525B) else Color(0xFFBDBDBD)
                                        )
                                        if (isOnline) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(EmeraldBright)
                                                    .border(2.dp, pageBg, CircleShape)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = latest.authorUsername,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = if (hasUnseen) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (hasUnseen) onBg else mutedColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.7.dp, color = hairline)
                }

                // Subtle Global / Following pill toggle strip
                item(key = "feed_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeedPillTab(
                            label = strings.forYouTab,
                            selected = feedFilter == "global",
                            isDark = isDark,
                            tag = "feed_global_chip",
                            onClick = { feedFilter = "global" }
                        )
                        FeedPillTab(
                            label = strings.followingTab,
                            selected = feedFilter == "following",
                            isDark = isDark,
                            tag = "feed_following_chip",
                            onClick = { feedFilter = "following" }
                        )
                    }
                }

                when (postsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 56.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = StoryPink)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    postsState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val visiblePosts = postsState.data.filter { post ->
                            !post.archived &&
                                !post.removed &&
                                isAuthorVisibleToViewer(post.authorId, myProfile.userId, followingIds, privateAccountUserIds, blockedIds) &&
                                (feedFilter == "global" || post.authorId in followingIds || post.authorId == myProfile.userId)
                        }
                        if (visiblePosts.isEmpty() && visibleReels.isEmpty()) {
                            item(key = "empty_feed") {
                                EmptyFeedCard(
                                    title = strings.feedEmptyTitle,
                                    subtitle = strings.feedEmptySubtitle,
                                    cta = strings.createPost,
                                    isDark = isDark,
                                    onCta = onOpenCreatePost
                                )
                            }
                        } else {
                            // Strictly Posts and Reels ONLY inside Home Feed — ZERO Stories!
                            items(visiblePosts.size, key = { "post_${visiblePosts[it].id}" }) { idx ->
                                val post = visiblePosts[idx]
                                val isLiked = "post:${post.id}" in likedKeys
                                val isSaved = post.id in savedPostIds
                                val isMine = post.authorId == myProfile.userId
                                val isFollowingAuthor = post.authorId in followingIds
                                FeedPostItem(
                                    post = post,
                                    isLiked = isLiked,
                                    isSaved = isSaved,
                                    isMine = isMine,
                                    isFollowingAuthor = isFollowingAuthor,
                                    isDark = isDark,
                                    onOpenAuthor = { onOpenProfile(post.authorId) },
                                    onToggleFollow = { onToggleFollowUser(post.authorId) },
                                    onLike = { onToggleLikePost(post) },
                                    onComment = { onOpenComments(post) },
                                    onSave = { onToggleSavePost(post.id) },
                                    onShare = {
                                        onSharePost(post)
                                        val shareText = "${post.caption}\n— @${post.authorUsername} on Indian Instagram"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(intent, strings.share)) }
                                    },
                                    onReport = { onOpenReport("post", post.id, "post by @${post.authorUsername}") },
                                    onBlock = { onBlockUser(post.authorId) },
                                    onArchive = { onArchivePost(post.id) },
                                    onDelete = { onDeletePost(post.id) },
                                    onRecordValidView = { onRecordValidView(post) }
                                )
                                HorizontalDivider(thickness = 0.6.dp, color = hairline)

                                // Compact Reels discovery shelf inside Home Feed (after 1st post)
                                if (idx == 0 && visibleReels.isNotEmpty()) {
                                    HomeReelsShelf(
                                        reels = visibleReels,
                                        onOpenReel = onOpenReel
                                    )
                                    HorizontalDivider(thickness = 0.6.dp, color = hairline)
                                }
                            }
                            if (visiblePosts.isEmpty() && visibleReels.isNotEmpty()) {
                                item(key = "home_reels_only") {
                                    HomeReelsShelf(reels = visibleReels, onOpenReel = onOpenReel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeStoryStack?.let { stack ->
        MultiStoryViewerDialog(
            stories = stack,
            currentUserId = myProfile.userId,
            likedKeys = likedKeys,
            previouslySeenIds = snapshotSeenIds,
            onMarkSeen = { id ->
                seenStoryIds = seenStore.markSeen(myProfile.userId, id)
            },
            onRecordStoryView = onRecordStoryView,
            observeStoryViews = observeStoryViews,
            onDismiss = { activeStoryStack = null },
            onReact = onReactStory,
            onArchive = { s ->
                onArchiveStory(s.id)
                activeStoryStack = null
            },
            onDelete = { s ->
                onDeleteStory(s.id)
                activeStoryStack = null
            }
        )
    }
}

@Composable
private fun HomeReelsShelf(
    reels: List<Reel>,
    onOpenReel: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Reels",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(reels, key = { "home_reel_${it.id}" }) { reel ->
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(9f / 14f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF18181B))
                        .clickable { onOpenReel(reel.id) }
                ) {
                    if (reel.thumbnailUrl.startsWith("https://")) {
                        AsyncImage(
                            model = reel.thumbnailUrl,
                            contentDescription = reel.caption,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(StoryPurple, StoryPink))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Reel video",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = formatCompactCount(reel.viewsCount),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPillTab(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bgBrush = if (selected) {
        Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))
    } else {
        Brush.linearGradient(
            if (isDark) listOf(Color(0xFF1F2421), Color(0xFF1F2421))
            else listOf(Color(0xFFF3F4F6), Color(0xFFF3F4F6))
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgBrush)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else if (isDark) Color(0xFFD1D5DB) else Color(0xFF374151)
        )
    }
}

@Composable
private fun FeedPostItem(
    post: Post,
    isLiked: Boolean,
    isSaved: Boolean,
    isMine: Boolean,
    isFollowingAuthor: Boolean,
    isDark: Boolean,
    onOpenAuthor: () -> Unit,
    onToggleFollow: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onArchive: () -> Unit = {},
    onDelete: () -> Unit,
    onRecordValidView: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White

    var menuOpen by remember { mutableStateOf(false) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    var videoPlaying by remember(post.id) { mutableStateOf(false) }
    var songPlaying by remember(post.id) { mutableStateOf(false) }
    var songPlayer by remember(post.id) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(post.id) {
        onDispose {
            runCatching { songPlayer?.stop(); songPlayer?.release() }
            songPlayer = null
        }
    }
    val heartTint by animateColorAsState(
        targetValue = if (isLiked) Color(0xFFEF4444) else onBg,
        label = "heartTint"
    )
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heartScale"
    )

    val isVideo = post.mediaType == "video" ||
        post.mediaUrl.lowercase().let { it.contains(".mp4") || it.contains(".webm") || it.contains(".mov") }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(750)
            showDoubleTapHeart = false
        }
    }

    // Genuine valid view tracking: only count after viewing for 1.5s (server blocks self-views & duplicates)
    LaunchedEffect(post.id, isMine) {
        if (!isMine) {
            delay(1500L)
            onRecordValidView()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(pageBg)
            .padding(bottom = 12.dp)
            .testTag("post_card_${post.id}")
    ) {
        // Post header (matching Screenshot 1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                imageUrl = post.authorAvatarUrl,
                displayName = post.authorDisplayName,
                size = 38.dp,
                // Strict Story/Post separation: NEVER display Story ring inside Home Feed posts
                showStoryRing = false,
                onClick = onOpenAuthor
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenAuthor)
            ) {
                Text(
                    text = post.authorUsername,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = onBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isVideo) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = muted,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                    } else if (post.location.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = StoryPink,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    Text(
                        text = when {
                            post.location.isNotBlank() && isVideo -> "${post.location} · Video"
                            post.location.isNotBlank() -> post.location
                            isVideo -> "${post.authorDisplayName} · Video"
                            else -> post.authorDisplayName
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isMine) {
                Surface(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(8.dp),
                    color = if (isFollowingAuthor) {
                        if (isDark) Color(0xFF1F2421) else Color(0xFFF3F4F6)
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = if (isFollowingAuthor) Color.Transparent else if (isDark) Color(0xFF3F4642) else Color(0xFFD1D5DB),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(end = 2.dp)
                        .testTag("feed_follow_button_${post.id}")
                ) {
                    Text(
                        text = if (isFollowingAuthor) strings.following else strings.follow,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = onBg,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = onBg
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (isMine) {
                        DropdownMenuItem(
                            text = { Text("Archive Post") },
                            onClick = { menuOpen = false; onArchive() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(strings.report) },
                            onClick = { menuOpen = false; onReport() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.block) },
                            onClick = { menuOpen = false; onBlock() }
                        )
                    }
                }
            }
        }

        // Edge-to-edge full-width media canvas (Multiple Photo Carousel or Single Photo/Video)
        val carouselUrls = remember(post.mediaUrls, post.mediaUrl) {
            post.mediaUrls.filter { it.startsWith("https://") }
                .ifEmpty { listOfNotNull(post.mediaUrl.takeIf { it.startsWith("https://") }) }
        }
        if (carouselUrls.size > 1) {
            val pagerState = rememberPagerState(pageCount = { carouselUrls.size })
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 4.2f)
                        .background(if (isDark) Color(0xFF151917) else Color(0xFFF3F4F6))
                        .pointerInput(isLiked) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (!isLiked) onLike()
                                    showDoubleTapHeart = true
                                }
                            )
                        }
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        AsyncImage(
                            model = carouselUrls[page],
                            contentDescription = "Photo ${page + 1} of ${carouselUrls.size}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1}/${carouselUrls.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDoubleTapHeart,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(88.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(carouselUrls.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (active) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (active) StoryPink else muted.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        } else if (post.mediaUrl.startsWith("https://")) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 4.2f)
                    .background(if (isDark) Color(0xFF151917) else Color(0xFFF3F4F6))
                    .pointerInput(isLiked) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (!isLiked) onLike()
                                showDoubleTapHeart = true
                            },
                            onTap = {
                                if (isVideo) videoPlaying = !videoPlaying
                            }
                        )
                    }
            ) {
                if (isVideo && videoPlaying) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(post.mediaUrl))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = post.mediaUrl,
                        contentDescription = post.caption.ifBlank { "Shared post" },
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                if (isVideo) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (videoPlaying) Icons.Rounded.Pause else Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (videoPlaying) "Playing" else "Video",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    if (!videoPlaying) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .size(34.dp)
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showDoubleTapHeart,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(88.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))
                    )
                    .pointerInput(isLiked) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (!isLiked) onLike()
                                showDoubleTapHeart = true
                            }
                        )
                    }
                    .padding(horizontal = 24.dp, vertical = 34.dp)
            ) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        // Action row (Screenshot 1: Like, Comment, Share on left, Save on right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onLike, modifier = Modifier.testTag("like_post_button")) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = strings.like,
                    tint = heartTint,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(heartScale)
                )
            }
            if (post.likesCount > 0) {
                Text(
                    text = formatCompactCount(post.likesCount),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = onBg
                )
            }
            IconButton(onClick = onComment, modifier = Modifier.testTag("comment_post_button")) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = strings.comment,
                    tint = onBg,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (post.commentsCount > 0) {
                Text(
                    text = formatCompactCount(post.commentsCount),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = onBg
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.testTag("share_post_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = strings.share,
                    tint = onBg,
                    modifier = Modifier.size(23.dp)
                )
            }
            if (post.sharesCount > 0) {
                Text(
                    text = formatCompactCount(post.sharesCount),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = onBg
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSave, modifier = Modifier.testTag("save_post_button")) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) strings.saved else strings.save,
                    tint = if (isSaved) onBg else onBg,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        // Caption + hashtags + timestamp
        Column(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (post.mediaUrl.startsWith("https://") && post.caption.isNotBlank()) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = onBg)) {
                            append(post.authorUsername)
                            append("  ")
                        }
                        withStyle(SpanStyle(color = onBg)) {
                            append(post.caption)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp)
                )
            }
            if (post.musicTitle.isNotBlank()) {
                Surface(
                    onClick = {
                        if (post.musicAudioUrl.startsWith("https://")) {
                            if (songPlaying) {
                                runCatching { songPlayer?.pause() }
                                songPlaying = false
                            } else {
                                if (songPlayer == null) {
                                    runCatching {
                                        MediaPlayer().apply {
                                            setDataSource(post.musicAudioUrl)
                                            setOnCompletionListener { songPlaying = false }
                                            setOnPreparedListener { start(); songPlaying = true }
                                            prepareAsync()
                                            songPlayer = this
                                        }
                                    }
                                } else {
                                    runCatching { songPlayer?.start(); songPlaying = true }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    color = if (isDark) Color(0xFF1F2421) else Color(0xFFF3F4F6)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (songPlaying) Icons.Rounded.Pause else Icons.Rounded.MusicNote,
                            contentDescription = "Song",
                            tint = StoryPink,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = buildString {
                                append(post.musicTitle)
                                if (post.musicArtist.isNotBlank()) append(" · ${post.musicArtist}")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = onBg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (post.taggedPeople.isNotEmpty()) {
                Text(
                    text = "Tagged: " + post.taggedPeople.joinToString(" ") { "@$it" },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = StoryPink
                )
            }
            if (post.hashtags.isNotEmpty()) {
                Text(
                    text = post.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = if (isDark) Color(0xFF93C5FD) else LinkBlue
                )
            }
            val ts = post.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            Text(
                text = formatRelativeTime(ts),
                style = MaterialTheme.typography.labelSmall,
                color = muted
            )
        }
    }
}

@Composable
private fun EmptyFeedCard(
    title: String,
    subtitle: String,
    cta: String,
    isDark: Boolean,
    onCta: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color(0xFFF6F7FA),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_feed_1797761944171),
                contentDescription = "Empty feed illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onCta,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                modifier = Modifier.testTag("empty_feed_create_button")
            ) {
                Text(cta, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}


