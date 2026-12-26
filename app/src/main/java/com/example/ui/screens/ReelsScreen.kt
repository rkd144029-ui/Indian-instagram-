package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import kotlinx.coroutines.delay

@Composable
fun ReelsScreen(
    myUserId: String,
    reelsState: UiState<List<Reel>>,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    likedKeys: Set<String>,
    savedReelIds: Set<String>,
    initialReelId: String? = null,
    isFullScreen: Boolean = false,
    onToggleFullScreen: () -> Unit = {},
    onCreateReel: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onToggleLike: (Reel) -> Unit,
    onToggleSave: (Reel) -> Unit,
    onOpenComments: (Reel) -> Unit,
    onShare: (Reel) -> Unit,
    onReport: (Reel) -> Unit,
    onEditReel: (Reel) -> Unit = {},
    onDelete: (String) -> Unit,
    onRecordValidView: (Reel) -> Unit = {}
) {
    if (isFullScreen) {
        BackHandler(onBack = onToggleFullScreen)
    }
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Reels, 1 = Friends
    var isMuted by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val allReels = ((reelsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.authorId !in blockedIds }
        val friendPreviewReels = remember(allReels, followingIds) {
            allReels.filter { it.authorId in followingIds }.distinctBy { it.authorId }.take(3)
        }
        val displayedReels = remember(allReels, selectedTab, followingIds, myUserId) {
            if (selectedTab == 1) {
                allReels.filter { it.authorId in followingIds || it.authorId == myUserId }
            } else {
                allReels
            }
        }

        when (reelsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = StoryPink
                )
            }
            is UiState.Error -> {
                Text(
                    text = reelsState.message,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            }
            is UiState.Success -> {
                if (displayedReels.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Text(
                            text = if (selectedTab == 1) "Follow creators to see Friends reels here" else strings.noReelsYet,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onCreateReel,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StoryPink)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.createReel, color = Color.White)
                        }
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { displayedReels.size })
                    LaunchedEffect(initialReelId, displayedReels) {
                        if (!initialReelId.isNullOrBlank()) {
                            val idx = displayedReels.indexOfFirst { it.id == initialReelId }
                            if (idx >= 0) pagerState.scrollToPage(idx)
                        }
                    }
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { index -> "${selectedTab}_${displayedReels[index].id}" },
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val reel = displayedReels[page]
                        val isActivePage = pagerState.currentPage == page
                        val isLiked = "reel:${reel.id}" in likedKeys
                        val isSaved = reel.id in savedReelIds
                        val isMine = reel.authorId == myUserId
                        val isFollowing = reel.authorId in followingIds

                        ReelPageItem(
                            reel = reel,
                            isActivePage = isActivePage,
                            isMuted = isMuted,
                            isFullScreen = isFullScreen,
                            isLiked = isLiked,
                            isSaved = isSaved,
                            isMine = isMine,
                            isFollowing = isFollowing,
                            onToggleMute = { isMuted = !isMuted },
                            onToggleFullScreen = onToggleFullScreen,
                            onOpenProfile = { onOpenProfile(reel.authorId) },
                            onToggleFollow = { onToggleFollow(reel.authorId) },
                            onToggleLike = { onToggleLike(reel) },
                            onToggleSave = { onToggleSave(reel) },
                            onOpenComments = { onOpenComments(reel) },
                            onShare = {
                                onShare(reel)
                                shareReelExternal(context, null, reel.caption, reel.videoUrl)
                            },
                            onDownload = { downloadReelVideo(context, reel) },
                            onEdit = { onEditReel(reel) },
                            onSecondaryAction = {
                                if (isMine) onDelete(reel.id) else onReport(reel)
                            },
                            onRecordValidView = { onRecordValidView(reel) }
                        )
                    }
                }
            }
        }

        // Screenshot 2 Top Overlay: '+' left, centered "Reels" | "Friends" with overlapping avatars, Mute right
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))
                )
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onCreateReel,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("reels_create_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.createReel,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Text(
                    text = strings.navReels,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = if (selectedTab == 0) FontWeight.ExtraBold else FontWeight.Medium,
                        fontSize = 20.sp
                    ),
                    color = if (selectedTab == 0) Color.White else Color.White.copy(alpha = 0.62f),
                    modifier = Modifier
                        .clickable { selectedTab = 0 }
                        .padding(vertical = 8.dp)
                        .testTag("reels_tab_all")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { selectedTab = 1 }
                        .padding(vertical = 8.dp)
                        .testTag("reels_tab_friends")
                ) {
                    Text(
                        text = strings.friendsTab,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = if (selectedTab == 1) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 20.sp
                        ),
                        color = if (selectedTab == 1) Color.White else Color.White.copy(alpha = 0.62f)
                    )
                    if (friendPreviewReels.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.width((20 + (friendPreviewReels.size - 1) * 14).dp).height(24.dp)) {
                            friendPreviewReels.forEachIndexed { idx, fr ->
                                Box(
                                    modifier = Modifier
                                        .offset(x = (idx * 14).dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, Color.Black, CircleShape)
                                ) {
                                    UserAvatar(
                                        imageUrl = fr.authorAvatarUrl,
                                        displayName = fr.authorDisplayName,
                                        size = 22.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier.testTag("reels_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onToggleFullScreen,
                    modifier = Modifier.testTag("reels_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullScreen) "Exit full screen" else "Full screen",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelPageItem(
    reel: Reel,
    isActivePage: Boolean,
    isMuted: Boolean,
    isFullScreen: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isMine: Boolean,
    isFollowing: Boolean,
    onToggleMute: () -> Unit,
    onToggleFullScreen: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onEdit: () -> Unit,
    onSecondaryAction: () -> Unit,
    onRecordValidView: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var pausedByUser by remember(reel.id) { mutableStateOf(false) }
    var showPlayIndicator by remember { mutableStateOf(false) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember(reel.id) { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember(reel.id) { mutableStateOf<VideoView?>(null) }
    var isVideoPrepared by remember(reel.id) { mutableStateOf(false) }
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.16f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "reelHeartScale"
    )

    LaunchedEffect(isMuted, mediaPlayerRef) {
        val vol = if (isMuted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    LaunchedEffect(isActivePage, pausedByUser, videoViewRef, isVideoPrepared) {
        val vv = videoViewRef ?: return@LaunchedEffect
        if (!isVideoPrepared) return@LaunchedEffect
        runCatching {
            if (isActivePage && !pausedByUser) vv.start() else vv.pause()
        }
    }

    // Genuine valid view tracking: only count after watching actively for 2s (and never self-views)
    LaunchedEffect(isActivePage, reel.id, isMine, pausedByUser) {
        if (isActivePage && !isMine && !pausedByUser) {
            delay(2000L)
            onRecordValidView()
        }
    }

    LaunchedEffect(showPlayIndicator) {
        if (showPlayIndicator) {
            delay(700)
            showPlayIndicator = false
        }
    }
    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(750)
            showDoubleTapHeart = false
        }
    }

    DisposableEffect(reel.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(reel.id, isLiked) {
                detectTapGestures(
                    onTap = {
                        pausedByUser = !pausedByUser
                        showPlayIndicator = true
                    },
                    onDoubleTap = {
                        if (!isLiked) onToggleLike()
                        showDoubleTapHeart = true
                    }
                )
            }
    ) {
        // Video background layer
        if (reel.videoUrl.startsWith("https://")) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(reel.videoUrl))
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            mp.isLooping = true
                            val vol = if (isMuted) 0f else 1f
                            mp.setVolume(vol, vol)
                            isVideoPrepared = true
                            if (isActivePage && !pausedByUser) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            isVideoPrepared = false
                            true
                        }
                        videoViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Thumbnail fallback while buffering or if video URL is image/unavailable
        if (!isVideoPrepared) {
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
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1F1135), Color.Black, Color(0xFF2F0E21))
                            )
                        )
                )
            }
            if (reel.videoUrl.startsWith("https://") && isActivePage && !pausedByUser) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.7f),
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                )
            }
        }

        // Center Play/Pause feedback badge
        AnimatedVisibility(
            visible = showPlayIndicator || (pausedByUser && isActivePage),
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Icon(
                    imageVector = if (pausedByUser) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (pausedByUser) "Play" else "Pause",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(18.dp)
                        .size(40.dp)
                )
            }
        }

        // On-video edited Text Overlay
        if (reel.overlayText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp, start = 24.dp, end = 24.dp)
            ) {
                Text(
                    text = reel.overlayText,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(96.dp)
            )
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1f to Color(0xE0000000)
                    )
                )
        )

        // Screenshot 2 bottom-left info & right action rail
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, bottom = 20.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(onClick = onOpenProfile)
                    ) {
                        UserAvatar(
                            imageUrl = reel.authorAvatarUrl,
                            displayName = reel.authorDisplayName,
                            size = 38.dp,
                            showStoryRing = true
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = reel.authorUsername,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable(onClick = onToggleMute)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (reel.audioTitle.isNotBlank()) reel.audioTitle else "Original audio · ${reel.authorDisplayName}",
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (!isMine) {
                        Surface(
                            onClick = onToggleFollow,
                            shape = RoundedCornerShape(8.dp),
                            color = if (isFollowing) Color.White.copy(alpha = 0.2f) else Color.Transparent,
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("reel_follow_button")
                        ) {
                            Text(
                                text = if (isFollowing) strings.following else strings.follow,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Metadata badges row: Views, Location, AI Label, Trial, Ad Label
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(formatCompactCount(reel.viewsCount), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                    }
                    if (reel.location.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(13.dp))
                            Text(reel.location, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    if (reel.isAiGenerated) {
                        Surface(shape = RoundedCornerShape(6.dp), color = Color(0x993B82F6)) {
                            Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("AI Info", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                            }
                        }
                    }
                    if (reel.isTrialReel) {
                        Surface(shape = RoundedCornerShape(6.dp), color = StoryPurple.copy(alpha = 0.85f)) {
                            Text("Trial", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }

                if (reel.stickerText.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(50), color = StoryPink.copy(alpha = 0.88f)) {
                        Text(reel.stickerText, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                }

                if (reel.overlayCaption.isNotBlank()) {
                    Text(
                        text = reel.overlayCaption,
                        color = Color(0xFFFDE047),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (reel.pollQuestion.isNotBlank()) {
                    var votedIdx by remember(reel.id) { mutableIntStateOf(-1) }
                    Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.62f)) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Poll: ${reel.pollQuestion}", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                reel.pollOptions.take(2).forEachIndexed { idx, opt ->
                                    Surface(
                                        onClick = { votedIdx = idx },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (votedIdx == idx) StoryPink else Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(opt, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (reel.productTitle.isNotBlank()) {
                    val context = LocalContext.current
                    Surface(
                        onClick = {
                            if (reel.productLink.startsWith("https://")) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(reel.productLink))) }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCC111827)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = buildString {
                                    append(reel.productTitle)
                                    if (reel.productPriceInr > 0L) append(" · ₹${reel.productPriceInr}")
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (reel.caption.isNotBlank()) {
                    Text(
                        text = reel.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (reel.hashtags.isNotEmpty()) {
                    Text(
                        text = reel.hashtags.joinToString(" ") { "#$it" },
                        color = Color(0xFFFDE047),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right Action Rail (Like, Comment, Share, Save, Download, Edit/Delete/Report)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ReelRailButton(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    tint = if (isLiked) Color(0xFFFF2D55) else Color.White,
                    label = if (reel.hideLikeCount && !isMine) "" else formatCompactCount(reel.likesCount),
                    contentDescription = strings.like,
                    scale = heartScale,
                    onClick = onToggleLike
                )
                ReelRailButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    tint = Color.White,
                    label = formatCompactCount(reel.commentsCount),
                    contentDescription = strings.comment,
                    onClick = onOpenComments
                )
                ReelRailButton(
                    icon = Icons.AutoMirrored.Outlined.Send,
                    tint = Color.White,
                    label = if (reel.hideShareCount && !isMine) "" else formatCompactCount(reel.sharesCount),
                    contentDescription = strings.share,
                    onClick = onShare
                )
                ReelRailButton(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    tint = if (isSaved) Color(0xFFFCAF45) else Color.White,
                    label = "",
                    contentDescription = if (isSaved) strings.saved else strings.save,
                    onClick = onToggleSave
                )
                if (reel.allowDownloads || isMine) {
                    ReelRailButton(
                        icon = Icons.Rounded.Download,
                        tint = Color.White,
                        label = "",
                        contentDescription = "Download Reel",
                        onClick = onDownload
                    )
                }
                if (isMine) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit Reel",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                IconButton(onClick = onSecondaryAction) {
                    Icon(
                        imageVector = if (isMine) Icons.Rounded.DeleteOutline else Icons.Rounded.Flag,
                        contentDescription = if (isMine) strings.delete else strings.report,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelRailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    scale: Float = 1f,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(28.dp)
                    .scale(scale)
            )
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
fun EditReelDialog(
    reel: Reel,
    onDismiss: () -> Unit,
    onSave: (
        caption: String,
        hashtags: String,
        visibility: String,
        location: String,
        hideLikeCount: Boolean,
        hideShareCount: Boolean,
        allowDownloads: Boolean,
        allowTemplate: Boolean
    ) -> Unit
) {
    var caption by remember(reel.id) { mutableStateOf(reel.caption) }
    var hashtags by remember(reel.id) { mutableStateOf(reel.hashtags.joinToString(" ") { "#$it" }) }
    var location by remember(reel.id) { mutableStateOf(reel.location) }
    var visibility by remember(reel.id) { mutableStateOf(reel.visibility) }
    var hideLikes by remember(reel.id) { mutableStateOf(reel.hideLikeCount) }
    var hideShares by remember(reel.id) { mutableStateOf(reel.hideShareCount) }
    var allowDownloads by remember(reel.id) { mutableStateOf(reel.allowDownloads) }
    var allowTemplate by remember(reel.id) { mutableStateOf(reel.allowTemplate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Reel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(600) },
                    label = { Text("Caption") },
                    maxLines = 3
                )
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = { hashtags = it.take(200) },
                    label = { Text("Hashtags") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(100) },
                    label = { Text("Location") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        label = { Text("Everyone") }
                    )
                    FilterChip(
                        selected = visibility == "followers",
                        onClick = { visibility = "followers" },
                        label = { Text("Followers") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide Like Count", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = hideLikes, onCheckedChange = { hideLikes = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide Share Count", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = hideShares, onCheckedChange = { hideShares = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Downloads", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = allowDownloads, onCheckedChange = { allowDownloads = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Template Use", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = allowTemplate, onCheckedChange = { allowTemplate = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(caption, hashtags, visibility, location, hideLikes, hideShares, allowDownloads, allowTemplate)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
