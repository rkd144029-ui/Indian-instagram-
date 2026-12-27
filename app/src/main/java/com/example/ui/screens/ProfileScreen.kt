package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.local.SeenStoriesStore
import com.example.data.model.FollowRecord
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UserPrivate
import com.example.data.model.UserProfile
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.FollowListSheet
import com.example.ui.components.ProfileHighlightsSection
import com.example.ui.components.StoryCircleAvatar
import com.example.ui.components.StoryRingState
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.formatCompactCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.LinkBlue
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import com.example.ui.theme.StoryYellow

private val HighlightRingPalettes = listOf(
    listOf(Color(0xFFFCAF45), Color(0xFFEF4444), Color(0xFFD946EF)),
    listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF3B82F6)),
    listOf(Color(0xFF22C55E), Color(0xFF06B6D4), Color(0xFF6366F1)),
    listOf(Color(0xFFFF6B1A), Color(0xFFFFB020), Color(0xFFE1306C))
)

private val UrlPattern = Regex("https?://[^\\s]+")

@Composable
fun ProfileScreen(
    profile: UserProfile,
    isOwnProfile: Boolean,
    myPrivate: UserPrivate?,
    posts: List<Post>,
    reels: List<Reel>,
    savedPosts: List<Post>,
    taggedPosts: List<Post> = emptyList(),
    highlights: List<Story> = emptyList(),
    activeStories: List<Story> = emptyList(),
    archivedStories: List<Story> = emptyList(),
    archivedPosts: List<Post> = emptyList(),
    currentUserId: String = profile.userId,
    likedKeys: Set<String> = emptySet(),
    savedPostIds: Set<String> = emptySet(),
    isFollowing: Boolean,
    isBlocked: Boolean,
    isAdmin: Boolean,
    currentTheme: AppThemeMode,
    currentLanguage: AppLanguage,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenCreatePost: () -> Unit = {},
    onOpenCreateStory: () -> Unit = {},
    onOpenReels: () -> Unit = {},
    onOpenReel: (String) -> Unit = { onOpenReels() },
    onEditReel: (Reel) -> Unit = {},
    onDeleteReel: (String) -> Unit = {},
    onLikePost: (Post) -> Unit = {},
    onSavePost: (String) -> Unit = {},
    onCommentPost: (Post) -> Unit = {},
    onSharePost: (Post) -> Unit = {},
    onArchivePost: (String) -> Unit = {},
    onRestorePost: (String) -> Unit = {},
    onDeletePost: (String) -> Unit = {},
    onReactStory: (Story) -> Unit = {},
    onArchiveStory: (String) -> Unit = {},
    onRestoreStory: (String) -> Unit = {},
    onDeleteStory: (String) -> Unit = {},
    onRecordStoryView: (Story) -> Unit = {},
    observeStoryViews: (storyId: String, storyAuthorId: String) -> Flow<List<StoryView>> = { _, _ -> emptyFlow() },
    profilesById: Map<String, UserProfile> = emptyMap(),
    followingIds: Set<String> = emptySet(),
    observeFollowers: (String) -> Flow<List<FollowRecord>> = { emptyFlow() },
    observeFollowingForUser: (String) -> Flow<List<FollowRecord>> = { emptyFlow() },
    onOpenProfile: (String) -> Unit = {},
    onToggleFollowUser: (String) -> Unit = {},
    onToggleFollow: () -> Unit,
    onToggleBlock: () -> Unit,
    onMessageClick: () -> Unit,
    onReportUser: () -> Unit,
    onEditProfile: (displayName: String, bio: String, avatarUrl: String, coverUrl: String) -> Unit,
    onSavePreferences: (
        privateAccount: Boolean,
        messagePrivacy: String,
        language: AppLanguage,
        themeMode: AppThemeMode,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean
    ) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenEarnDashboard: () -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccountData: () -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val softBtnBg = if (isDark) Color(0xFF1E2328) else Color(0xFFF0F2F5)
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showArchiveSheet by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var storyViewerStack by remember { mutableStateOf<List<Story>?>(null) }
    var selectedPost by remember { mutableStateOf<Post?>(null) }
    var followListTab by remember { mutableStateOf<Int?>(null) }

    val seenStore = remember(context) { SeenStoriesStore(context) }
    var seenStoryIds by remember(currentUserId) { mutableStateOf(seenStore.loadSeenIds(currentUserId)) }
    var snapshotSeenIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val isPrivateLocked = profile.privateAccount && !isOwnProfile && !isFollowing
    val liveStories = remember(activeStories, nowMs, isPrivateLocked) {
        if (isPrivateLocked) emptyList()
        else activeStories.filter { it.expiresAtMs > nowMs && !it.archived }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    }
    val profileRingState = remember(liveStories, seenStoryIds) {
        when {
            liveStories.isEmpty() -> StoryRingState.NONE
            liveStories.any { it.id !in seenStoryIds } -> StoryRingState.UNSEEN
            else -> StoryRingState.SEEN
        }
    }
    val combinedGrid = remember(posts, reels) { mergeProfileGrid(posts, reels) }

    val canMessage = !isOwnProfile && !isBlocked && (profile.messagePrivacy == "everyone" || isFollowing)
    val bioUrls = remember(profile.bio) { UrlPattern.findAll(profile.bio).map { it.value }.toList() }

    val shareProfileAction: () -> Unit = {
        val shareText = "Check out ${profile.displayName} (@${profile.username}) on Indian Instagram!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, strings.shareProfile)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        // Screenshot 4 Top Bar: '+' or Back left, bold username dropdown, Admin + Menu right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = onBg)
                    }
                } else if (isOwnProfile) {
                    IconButton(onClick = onOpenCreatePost, modifier = Modifier.testTag("profile_create_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = strings.createPost, tint = onBg, modifier = Modifier.size(28.dp))
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable(enabled = isOwnProfile) { showSettingsDialog = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (profile.privateAccount) {
                    Icon(Icons.Rounded.Lock, contentDescription = strings.privateAccount, tint = onBg, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = profile.username.ifBlank { profile.displayName },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    ),
                    color = onBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile.verified) {
                    Spacer(Modifier.width(5.dp))
                    VerifiedBadge()
                }
                if (isOwnProfile) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = onBg, modifier = Modifier.size(20.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isOwnProfile && isAdmin) {
                    IconButton(onClick = onOpenAdmin, modifier = Modifier.testTag("open_admin_button")) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = strings.adminDashboard, tint = SaffronPrimary)
                    }
                }
                if (isOwnProfile) {
                    IconButton(
                        onClick = { showArchiveSheet = true },
                        modifier = Modifier.testTag("profile_archive_button")
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = "Story & Post Archive",
                            tint = onBg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("profile_settings_button")) {
                        Icon(Icons.Rounded.Menu, contentDescription = strings.settings, tint = onBg, modifier = Modifier.size(26.dp))
                    }
                } else {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = onBg)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(strings.report) },
                                onClick = { menuOpen = false; onReportUser() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isBlocked) strings.unblock else strings.block) },
                                onClick = { menuOpen = false; onToggleBlock() }
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .background(pageBg),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                // Avatar + Display Name + 3 Stat Columns (Screenshot 4)
                item(key = "profile_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                StoryCircleAvatar(
                                    imageUrl = profile.avatarUrl,
                                    displayName = profile.displayName,
                                    size = 82.dp,
                                    ringState = profileRingState,
                                    ringGapColor = pageBg,
                                    onClick = {
                                        when {
                                            liveStories.isNotEmpty() -> {
                                                snapshotSeenIds = seenStoryIds
                                                storyViewerStack = liveStories
                                            }
                                            isOwnProfile -> onOpenCreateStory()
                                        }
                                    }
                                )
                                if (isOwnProfile) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(onBg)
                                            .border(2.dp, pageBg, CircleShape)
                                            .clickable(onClick = onOpenCreateStory)
                                            .testTag("profile_add_story_badge"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = strings.addStory, tint = pageBg, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Spacer(Modifier.width(20.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = onBg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val totalPublished = maxOf(profile.postsCount, (posts.size + reels.size).toLong())
                                    ProfileStatColumn(formatCompactCount(totalPublished), strings.posts.lowercase(), onBg, muted)
                                    ProfileStatColumn(
                                        count = formatCompactCount(profile.followersCount),
                                        label = strings.followers.lowercase(),
                                        onBg = onBg,
                                        muted = muted,
                                        testTag = "profile_followers_stat",
                                        onClick = { followListTab = 0 }
                                    )
                                    ProfileStatColumn(
                                        count = formatCompactCount(profile.followingCount),
                                        label = strings.following.lowercase(),
                                        onBg = onBg,
                                        muted = muted,
                                        testTag = "profile_following_stat",
                                        onClick = { followListTab = 1 }
                                    )
                                }
                            }
                        }

                        // Suspended badge if applicable
                        if (profile.suspended) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    strings.suspendedBadge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        // Bio + clickable profile links
                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                                color = onBg
                            )
                        }
                        if (bioUrls.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                bioUrls.forEach { url ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = "Open link",
                                            tint = if (isDark) Color(0xFF93C5FD) else LinkBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = url.removePrefix("https://").removePrefix("http://"),
                                            color = if (isDark) Color(0xFF93C5FD) else LinkBlue,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Screenshot 4 "Your dashboard" compact card -> opens Earn Dashboard
                        if (isOwnProfile) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = softBtnBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenEarnDashboard)
                                    .testTag("open_earn_dashboard_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Earn Dashboard",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                            color = onBg
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (profile.monetizationActive) {
                                                "Monetization Active · Add, Shopping, Sell & Share"
                                            } else {
                                                "Locked · 1K Followers & 5L Valid Views (90d)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = muted
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (profile.monetizationActive) Color(0xFF10B981) else StoryPink
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (!profile.monetizationActive) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Locked",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = if (profile.monetizationActive) "Active" else "Locked",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons Row (Screenshot 4: twin Edit profile + Share profile)
                        if (isOwnProfile) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = softBtnBg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_profile_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.editProfile,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = onBg
                                        )
                                    }
                                }
                                Surface(
                                    onClick = shareProfileAction,
                                    shape = RoundedCornerShape(10.dp),
                                    color = softBtnBg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_profile_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.shareProfile,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = onBg
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (isFollowing) Modifier.background(softBtnBg)
                                            else Modifier.background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatPurple)))
                                        )
                                        .clickable(onClick = onToggleFollow)
                                        .padding(vertical = 10.dp)
                                        .testTag("follow_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isFollowing) strings.following else strings.follow,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFollowing) onBg else Color.White
                                    )
                                }
                                Surface(
                                    onClick = { if (canMessage) onMessageClick() },
                                    enabled = canMessage,
                                    shape = RoundedCornerShape(10.dp),
                                    color = softBtnBg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("message_creator_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (canMessage) strings.messages else strings.followToDm,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (canMessage) onBg else muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Story Highlights Horizontal Strip (Screenshot 4) — hidden for unfollowed private accounts
                if (!isPrivateLocked) {
                    item(key = "story_highlights") {
                        ProfileHighlightsSection(
                            ownerKey = profile.userId,
                            isOwnProfile = isOwnProfile,
                            onBg = onBg,
                            muted = muted,
                            storyHighlights = highlights,
                            onOpenStoryHighlight = { storyViewerStack = listOf(it) }
                        )
                    }
                }

                // 4-Icon Tab Bar with underline (Screenshot 4: Grid | Reels | Saved | Tagged)
                item(key = "profile_tabs") {
                    val tabItems: List<Pair<ImageVector, String>> = if (isOwnProfile) {
                        listOf(
                            Icons.Rounded.GridOn to strings.posts,
                            Icons.Outlined.VideoLibrary to strings.reels,
                            Icons.Outlined.BookmarkBorder to strings.saved,
                            Icons.Outlined.AccountBox to strings.tagged
                        )
                    } else {
                        listOf(
                            Icons.Rounded.GridOn to strings.posts,
                            Icons.Outlined.VideoLibrary to strings.reels,
                            Icons.Outlined.AccountBox to strings.tagged
                        )
                    }
                    val safeIdx = selectedTab.coerceIn(0, tabItems.lastIndex)
                    Column {
                        HorizontalDivider(thickness = 0.6.dp, color = hairline)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            tabItems.forEachIndexed { idx, (icon, label) ->
                                val active = safeIdx == idx
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTab = idx }
                                        .testTag("profile_tab_$idx"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (active) onBg else muted,
                                        modifier = Modifier
                                            .padding(vertical = 12.dp)
                                            .size(24.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(if (active) onBg else Color.Transparent)
                                    )
                                }
                            }
                        }
                    }
                }

                // Tab Grid Content (tight 2dp Screenshot 4 grid spacing!)
                item(key = "profile_tab_body") {
                    val isPrivateLocked = profile.privateAccount && !isOwnProfile && !isFollowing
                    if (isPrivateLocked) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(38.dp), tint = onBg)
                            Text("This account is private", style = MaterialTheme.typography.titleMedium, color = onBg)
                            Text("Follow @${profile.username} to view their posts and reels.", style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                    } else {
                        val isReelsTab = selectedTab == 1
                        val isSavedTab = isOwnProfile && selectedTab == 2
                        val isTaggedTab = (isOwnProfile && selectedTab == 3) || (!isOwnProfile && selectedTab == 2)

                        when {
                            isReelsTab -> {
                                if (reels.isEmpty()) {
                                    EmptyProfileTabNote(strings.noReelsYet, muted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                                        reels.chunked(3).forEach { rowItems ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                rowItems.forEach { reel ->
                                                    var showReelMenu by remember(reel.id) { mutableStateOf(false) }
                                                    var showDeleteConfirm by remember(reel.id) { mutableStateOf(false) }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .aspectRatio(9f / 16f)
                                                            .background(Color(0xFF18181B))
                                                            .clickable { onOpenReel(reel.id) }
                                                            .testTag("profile_reel_tile_${reel.id}")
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
                                                                    .background(Brush.verticalGradient(listOf(StoryPurple, ChatPink))),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.PlayArrow,
                                                                    contentDescription = "Reel video",
                                                                    tint = Color.White.copy(alpha = 0.92f),
                                                                    modifier = Modifier.size(38.dp)
                                                                )
                                                            }
                                                        }

                                                        // Status badge for non-public / trial / scheduled reels
                                                        val badge = when {
                                                            reel.isTrialReel -> "Trial"
                                                            reel.scheduledAtMs > System.currentTimeMillis() -> "Sched"
                                                            reel.visibility == "followers" -> "Followers"
                                                            else -> null
                                                        }
                                                        if (badge != null) {
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = Color.Black.copy(alpha = 0.68f),
                                                                modifier = Modifier
                                                                    .align(Alignment.TopStart)
                                                                    .padding(5.dp)
                                                            ) {
                                                                Text(
                                                                    badge,
                                                                    color = Color(0xFFFDE047),
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }

                                                        if (isOwnProfile) {
                                                            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                                                IconButton(onClick = { showReelMenu = true }) {
                                                                    Icon(
                                                                        Icons.Rounded.MoreVert,
                                                                        contentDescription = "Reel options",
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                                DropdownMenu(
                                                                    expanded = showReelMenu,
                                                                    onDismissRequest = { showReelMenu = false }
                                                                ) {
                                                                    DropdownMenuItem(
                                                                        text = { Text("Edit Reel") },
                                                                        onClick = {
                                                                            showReelMenu = false
                                                                            onEditReel(reel)
                                                                        }
                                                                    )
                                                                    DropdownMenuItem(
                                                                        text = { Text("Delete Reel", color = Color(0xFFDC2626)) },
                                                                        onClick = {
                                                                            showReelMenu = false
                                                                            showDeleteConfirm = true
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        Column(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomStart)
                                                                .fillMaxWidth()
                                                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                                                .padding(horizontal = 6.dp, vertical = 5.dp),
                                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                                        ) {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                                Text(
                                                                    text = formatCompactCount(reel.viewsCount),
                                                                    color = Color.White,
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                                                )
                                                            }
                                                            val metaText = buildString {
                                                                if (!reel.hideLikeCount || isOwnProfile) append("♥${formatCompactCount(reel.likesCount)} ")
                                                                append("💬${formatCompactCount(reel.commentsCount)}")
                                                                if (!reel.hideShareCount || isOwnProfile) append(" ↗${formatCompactCount(reel.sharesCount)}")
                                                            }
                                                            Text(
                                                                text = metaText.trim(),
                                                                color = Color.White.copy(alpha = 0.85f),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    if (showDeleteConfirm) {
                                                        AlertDialog(
                                                            onDismissRequest = { showDeleteConfirm = false },
                                                            title = { Text("Delete Reel?") },
                                                            text = { Text("यह Reel हमेशा के लिए हटा दी जाएगी।") },
                                                            confirmButton = {
                                                                Button(
                                                                    onClick = {
                                                                        showDeleteConfirm = false
                                                                        onDeleteReel(reel.id)
                                                                    },
                                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                                                ) { Text("Delete") }
                                                            },
                                                            dismissButton = {
                                                                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                                                            }
                                                        )
                                                    }
                                                }
                                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                            !isSavedTab && !isTaggedTab -> {
                                // Main Profile Posts Grid: shows BOTH Photo/Video Posts AND Reels newest-first!
                                if (combinedGrid.isEmpty()) {
                                    EmptyProfileTabNote("No posts or reels published yet.", muted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                                        combinedGrid.chunked(3).forEach { rowItems ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                rowItems.forEach { entry ->
                                                    when (entry) {
                                                        is ProfileGridEntry.PostEntry -> {
                                                            val post = entry.post
                                                            ProfilePostGridTile(
                                                                post = post,
                                                                isDark = isDark,
                                                                modifier = Modifier.weight(1f),
                                                                onClick = { selectedPost = post }
                                                            )
                                                        }
                                                        is ProfileGridEntry.ReelEntry -> {
                                                            val reel = entry.reel
                                                            Box(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .aspectRatio(1f)
                                                                    .background(Color(0xFF18181B))
                                                                    .clickable { onOpenReel(reel.id) }
                                                                    .testTag("profile_grid_reel_tile_${reel.id}"),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                if (reel.thumbnailUrl.startsWith("https://")) {
                                                                    AsyncImage(
                                                                        model = reel.thumbnailUrl,
                                                                        contentDescription = reel.caption.ifBlank { "Reel" },
                                                                        modifier = Modifier.fillMaxSize(),
                                                                        contentScale = ContentScale.Crop
                                                                    )
                                                                } else {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxSize()
                                                                            .background(Brush.linearGradient(listOf(StoryPurple, StoryPink, ChatBlue))),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Rounded.PlayArrow,
                                                                            contentDescription = "Reel",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(34.dp)
                                                                        )
                                                                    }
                                                                }
                                                                // Crisp Reel Play Icon badge (top-right)
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = Color.Black.copy(alpha = 0.55f),
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopEnd)
                                                                        .padding(6.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.PlayArrow,
                                                                        contentDescription = "Reel video",
                                                                        tint = Color.White,
                                                                        modifier = Modifier
                                                                            .padding(3.dp)
                                                                            .size(16.dp)
                                                                    )
                                                                }
                                                                // View count footer
                                                                Row(
                                                                    modifier = Modifier
                                                                        .align(Alignment.BottomStart)
                                                                        .fillMaxWidth()
                                                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000))))
                                                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.PlayArrow,
                                                                        contentDescription = null,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(13.dp)
                                                                    )
                                                                    Text(
                                                                        text = formatCompactCount(reel.viewsCount),
                                                                        color = Color.White,
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                val gridPosts = if (isSavedTab) savedPosts else taggedPosts
                                if (gridPosts.isEmpty()) {
                                    val msg = if (isSavedTab) "Saved posts appear here." else "Posts mentioning @${profile.username} appear here."
                                    EmptyProfileTabNote(msg, muted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                                        gridPosts.chunked(3).forEach { rowItems ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                rowItems.forEach { post ->
                                                    ProfilePostGridTile(
                                                        post = post,
                                                        isDark = isDark,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = { selectedPost = post }
                                                    )
                                                }
                                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    storyViewerStack?.let { stack ->
        MultiStoryViewerDialog(
            stories = stack,
            currentUserId = currentUserId,
            likedKeys = likedKeys,
            previouslySeenIds = snapshotSeenIds,
            onMarkSeen = { sid ->
                seenStoryIds = seenStore.markSeen(currentUserId, sid)
            },
            onRecordStoryView = onRecordStoryView,
            observeStoryViews = observeStoryViews,
            onDismiss = { storyViewerStack = null },
            onReact = onReactStory,
            onArchive = { s ->
                onArchiveStory(s.id)
                storyViewerStack = null
            },
            onDelete = { s ->
                onDeleteStory(s.id)
                storyViewerStack = null
            }
        )
    }

    selectedPost?.let { post ->
        FullPostViewerDialog(
            post = post,
            isMine = post.authorId == currentUserId,
            isLiked = "post:${post.id}" in likedKeys,
            isSaved = post.id in savedPostIds,
            onDismiss = { selectedPost = null },
            onLike = { onLikePost(post) },
            onComment = { onCommentPost(post) },
            onSave = { onSavePost(post.id) },
            onShare = { onSharePost(post) },
            onArchive = {
                onArchivePost(post.id)
                selectedPost = null
            },
            onDelete = {
                onDeletePost(post.id)
                selectedPost = null
            }
        )
    }

    if (showArchiveSheet && isOwnProfile) {
        ProfileArchiveSheet(
            archivedStories = archivedStories,
            archivedPosts = archivedPosts,
            onDismiss = { showArchiveSheet = false },
            onOpenArchivedStory = { s ->
                showArchiveSheet = false
                storyViewerStack = listOf(s)
            },
            onRestoreStory = onRestoreStory,
            onDeleteStory = onDeleteStory,
            onRestorePost = onRestorePost,
            onDeletePost = onDeletePost
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.displayName) }
        var bio by remember { mutableStateOf(profile.bio) }
        var avatar by remember { mutableStateOf(profile.avatarUrl) }
        var cover by remember { mutableStateOf(profile.coverUrl) }
        var pickedAvatarUri by remember { mutableStateOf<Uri?>(null) }
        var pickedCoverUri by remember { mutableStateOf<Uri?>(null) }
        var uploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }
        var uploadingLabel by remember { mutableStateOf("") }
        val storageRepo = remember(context) { StorageRepository(context.applicationContext) }
        val scope = rememberCoroutineScope()

        val startUpload: (Uri, String, (String) -> Unit) -> Unit = { uri, label, onSuccessUrl ->
            uploadingLabel = label
            scope.launch {
                storageRepo.uploadMediaResumable(uri, folder = "profile", isVideo = false).collect { st ->
                    uploadState = st
                    if (st is UploadProgressState.Success) {
                        onSuccessUrl(st.downloadUrl)
                    }
                }
            }
        }

        val avatarPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                pickedAvatarUri = uri
                startUpload(uri, "Profile Photo") { url -> avatar = url }
            }
        }

        val coverPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                pickedCoverUri = uri
                startUpload(uri, "Cover Photo") { url -> cover = url }
            }
        }

        val isUploading = uploadState is UploadProgressState.Uploading

        AlertDialog(
            onDismissRequest = {
                if (!isUploading) {
                    showEditDialog = false
                }
            },
            title = { Text(strings.editProfile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UserAvatar(
                            imageUrl = pickedAvatarUri?.toString() ?: avatar,
                            displayName = name.ifBlank { profile.displayName },
                            size = 56.dp,
                            showStoryRing = true
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = !isUploading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("edit_profile_pick_avatar")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Profile Photo")
                            }
                            TextButton(
                                onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = !isUploading
                            ) {
                                Text("Choose Cover Photo")
                            }
                        }
                    }

                    when (val st = uploadState) {
                        is UploadProgressState.Uploading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Uploading $uploadingLabel… ${st.percent}%", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { st.percent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                        is UploadProgressState.Success -> {
                            Text("$uploadingLabel uploaded! Tap Save to update profile.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF10B981))
                        }
                        is UploadProgressState.Error -> {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    val retryUri = if (uploadingLabel == "Cover Photo") pickedCoverUri else pickedAvatarUri
                                    if (retryUri != null) {
                                        TextButton(onClick = {
                                            startUpload(retryUri, uploadingLabel) { url ->
                                                if (uploadingLabel == "Cover Photo") cover = url else avatar = url
                                            }
                                        }) { Text("Retry") }
                                    }
                                }
                            }
                        }
                        else -> {}
                    }

                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text(strings.displayNameLabel) }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(280) }, label = { Text("${strings.bioLabel} (supports https:// links)") }, maxLines = 4)
                    OutlinedTextField(value = avatar, onValueChange = { avatar = it }, label = { Text("Avatar HTTPS URL (optional)") }, singleLine = true)
                    OutlinedTextField(value = cover, onValueChange = { cover = it }, label = { Text("Cover HTTPS URL (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUploading,
                    onClick = {
                        onEditProfile(name, bio, avatar, cover)
                        showEditDialog = false
                    },
                    modifier = Modifier.testTag("edit_profile_save_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUploading,
                    onClick = { showEditDialog = false }
                ) { Text(strings.cancel) }
            }
        )
    }

    if (showSettingsDialog) {
        var privateAcc by remember { mutableStateOf(myPrivate?.privateAccount ?: profile.privateAccount) }
        var msgPrivacy by remember { mutableStateOf(myPrivate?.messagePrivacy ?: profile.messagePrivacy) }
        var lang by remember { mutableStateOf(currentLanguage) }
        var theme by remember { mutableStateOf(currentTheme) }
        var nLikes by remember { mutableStateOf(myPrivate?.notifyLikes ?: true) }
        var nComments by remember { mutableStateOf(myPrivate?.notifyComments ?: true) }
        var nFollows by remember { mutableStateOf(myPrivate?.notifyFollows ?: true) }
        var nMessages by remember { mutableStateOf(myPrivate?.notifyMessages ?: true) }

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(strings.settings) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(strings.themeMode, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AppThemeMode.LIGHT to strings.light, AppThemeMode.DARK to strings.dark, AppThemeMode.SYSTEM to strings.system).forEach { (m, label) ->
                            FilterChip(selected = theme == m, onClick = { theme = m }, label = { Text(label) })
                        }
                    }

                    Text(strings.language, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(selected = lang == l, onClick = { lang = l }, label = { Text(l.nativeName) })
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.privateAccount, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = privateAcc, onCheckedChange = { privateAcc = it })
                    }

                    Text(strings.messagePrivacy, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = msgPrivacy == "following",
                            onClick = { msgPrivacy = "following" },
                            label = { Text(strings.messagePrivacyFollowingOnly) }
                        )
                        FilterChip(
                            selected = msgPrivacy == "everyone",
                            onClick = { msgPrivacy = "everyone" },
                            label = { Text(strings.messagePrivacyEveryone) }
                        )
                    }

                    Text(strings.notifications, style = MaterialTheme.typography.titleSmall)
                    ToggleLine("Likes", nLikes) { nLikes = it }
                    ToggleLine("Comments", nComments) { nComments = it }
                    ToggleLine("Followers", nFollows) { nFollows = it }
                    ToggleLine("Messages", nMessages) { nMessages = it }

                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.signOut)
                    }
                    TextButton(
                        onClick = { showSettingsDialog = false; showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.deleteAccountData, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSavePreferences(privateAcc, msgPrivacy, lang, theme, nLikes, nComments, nFollows, nMessages)
                    showSettingsDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteAccountData) },
            text = { Text("This permanently deletes your profile, username reservation, and private preferences from Cloud Firestore.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    }
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) } }
        )
    }
    if (followListTab != null) {
        FollowListSheet(
            targetProfile = profile,
            initialTab = followListTab ?: 0,
            currentUserId = currentUserId,
            profilesById = profilesById,
            myFollowingIds = followingIds,
            isPrivateLocked = isPrivateLocked,
            observeFollowers = observeFollowers,
            observeFollowingForUser = observeFollowingForUser,
            onOpenProfile = onOpenProfile,
            onToggleFollowUser = onToggleFollowUser,
            onDismiss = { followListTab = null }
        )
    }
}

@Composable
private fun ProfileStatColumn(
    count: String,
    label: String,
    onBg: Color,
    muted: Color,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                } else Modifier
            )
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            ),
            color = onBg
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = muted
        )
    }
}

@Composable
private fun EmptyProfileTabNote(text: String, muted: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 42.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = muted)
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

sealed interface ProfileGridEntry {
    val timestampMs: Long

    data class PostEntry(val post: Post, override val timestampMs: Long) : ProfileGridEntry
    data class ReelEntry(val reel: Reel, override val timestampMs: Long) : ProfileGridEntry
}

/**
 * Pure helper merging photo/video Posts and Reels into a single Profile main grid,
 * sorted strictly newest-first by creation timestamp.
 */
fun mergeProfileGrid(posts: List<Post>, reels: List<Reel>): List<ProfileGridEntry> {
    val postEntries = posts.map { p ->
        ProfileGridEntry.PostEntry(p, p.createdAt?.toDate()?.time ?: 0L)
    }
    val reelEntries = reels.map { r ->
        ProfileGridEntry.ReelEntry(r, r.createdAt?.toDate()?.time ?: 0L)
    }
    return (postEntries + reelEntries).sortedByDescending { it.timestampMs }
}

@Composable
private fun ProfilePostGridTile(
    post: Post,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isVideo = post.mediaType == "video"
    val isCarousel = post.mediaUrls.size > 1
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(if (isDark) Color(0xFF1A1E22) else Color(0xFFF3F4F6))
            .clickable(onClick = onClick)
            .testTag("profile_post_tile_${post.id}"),
        contentAlignment = Alignment.Center
    ) {
        when {
            isVideo && post.mediaUrl.startsWith("https://") -> {
                // coil-compose does not decode .mp4 frames; show a crisp video tile with Play icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF1F2937), Color(0xFF374151), StoryPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Video post",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                        if (post.caption.isNotBlank()) {
                            Text(
                                text = post.caption,
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
            post.mediaUrl.startsWith("https://") -> {
                AsyncImage(
                    model = post.mediaUrl,
                    contentDescription = post.caption,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (isCarousel) {
                    Icon(
                        imageVector = Icons.Rounded.Collections,
                        contentDescription = "Carousel",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatBlue)))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = post.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (post.musicTitle.isNotBlank()) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Has song",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(16.dp)
            )
        }
    }
}

