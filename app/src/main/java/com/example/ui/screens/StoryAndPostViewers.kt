package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.formatRelativeTime
import com.example.data.model.Post
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.ui.components.StoryDrawOverlay
import com.example.ui.components.UserAvatar
import com.example.ui.components.findStoryEffect
import com.example.ui.components.formatCompactCount
import com.example.ui.components.parseSafeColor
import com.example.ui.components.storyColorFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import com.example.ui.theme.StoryYellow
import kotlinx.coroutines.delay

/**
 * Full-screen Instagram-style multi-story viewer supporting:
 * - Segmented progress bars per user story stack
 * - Tap left/right navigation
 * - Visual Effects, Canvas Draw strokes, Text colors, Sticker, Mention & Music playback
 * - Immediate onMarkSeen callback so Story rings switch from colorful to muted gray
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiStoryViewerDialog(
    stories: List<Story>,
    initialIndex: Int = 0,
    currentUserId: String,
    likedKeys: Set<String>,
    previouslySeenIds: Set<String> = emptySet(),
    onMarkSeen: (String) -> Unit,
    onRecordStoryView: (Story) -> Unit = {},
    observeStoryViews: (storyId: String, storyAuthorId: String) -> Flow<List<StoryView>> = { _, _ -> emptyFlow() },
    onDismiss: () -> Unit,
    onReact: (Story) -> Unit,
    onArchive: (Story) -> Unit = {},
    onDelete: (Story) -> Unit
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }
    val strings = LocalAppStrings.current
    var currentIndex by remember(stories.map { it.id }) {
        mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex))
    }
    val story = stories[currentIndex.coerceIn(0, stories.lastIndex)]
    val isMine = story.authorId == currentUserId
    val isLiked = "story:${story.id}" in likedKeys
    val isVideoStory = story.mediaType == "video" ||
        story.mediaUrl.lowercase().let { it.contains(".mp4") || it.contains(".webm") || it.contains(".mov") }
    val effectPreset = findStoryEffect(story.effect)

    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var audioPlayer by remember(story.id) { mutableStateOf<MediaPlayer?>(null) }
    var showViewersSheet by remember(story.id) { mutableStateOf(false) }

    val viewers by remember(story.id, isMine) {
        if (isMine) observeStoryViews(story.id, story.authorId) else emptyFlow()
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    // Mark story seen locally AND record real Firestore view for non-owners
    LaunchedEffect(story.id) {
        onMarkSeen(story.id)
        if (!isMine) onRecordStoryView(story)
    }

    DisposableEffect(story.id) {
        if (story.musicAudioUrl.startsWith("https://") && !isVideoStory) {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(story.musicAudioUrl)
                    setOnPreparedListener { start() }
                    prepareAsync()
                    audioPlayer = this
                }
            }
        }
        onDispose {
            runCatching { audioPlayer?.stop(); audioPlayer?.release() }
            audioPlayer = null
        }
    }

    LaunchedEffect(story.id, currentIndex, showViewersSheet) {
        if (showViewersSheet) return@LaunchedEffect
        val totalMs = if (isVideoStory) 15_000L else 6_000L
        val step = 60L
        var elapsed = (progress * totalMs).toLong()
        while (elapsed < totalMs) {
            delay(step)
            elapsed += step
            progress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
        }
        if (currentIndex < stories.lastIndex) {
            currentIndex++
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Media Layer with saved Effect
            if (isVideoStory && story.mediaUrl.startsWith("https://")) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(story.mediaUrl))
                            setOnPreparedListener { mp -> mp.isLooping = true; start() }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (story.mediaUrl.startsWith("https://")) {
                AsyncImage(
                    model = story.mediaUrl,
                    contentDescription = story.caption,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    colorFilter = storyColorFilter(story.effect)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(StoryYellow, StoryPink, StoryPurple)))
                )
            }

            if (effectPreset.tintOverlay != Color.Transparent) {
                Box(modifier = Modifier.fillMaxSize().background(effectPreset.tintOverlay))
            }

            // Saved Freehand Draw Strokes
            StoryDrawOverlay(drawData = story.drawData, modifier = Modifier.fillMaxSize())

            // Tap left/right zones for prev/next navigation
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxSize()
                        .pointerInput(currentIndex) {
                            detectTapGestures {
                                if (currentIndex > 0) currentIndex-- else progress = 0f
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxSize()
                        .pointerInput(currentIndex, stories.size) {
                            detectTapGestures {
                                if (currentIndex < stories.lastIndex) currentIndex++ else onDismiss()
                            }
                        }
                )
            }

            // Scrim for top/bottom readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x99000000), Color.Transparent, Color.Transparent, Color(0xCC000000))
                        )
                    )
            )

            // Center Sticker + Mention
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (story.stickerText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.92f),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = story.stickerText,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF0E1210),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
                if (story.mention.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StoryPink.copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = "@${story.mention.removePrefix("@")}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Top Chrome + Bottom Caption & Actions
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Segmented Progress Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stories.forEachIndexed { idx, _ ->
                            val segProgress = when {
                                idx < currentIndex -> 1f
                                idx == currentIndex -> progress
                                else -> 0f
                            }
                            LinearProgressIndicator(
                                progress = { segProgress },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(story.authorAvatarUrl, story.authorDisplayName, size = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    "@${story.authorUsername}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                val hoursLeft = ((story.expiresAtMs - System.currentTimeMillis()) / 3_600_000L)
                                val sub = when {
                                    story.expiresAtMs <= System.currentTimeMillis() -> "Expired · In Archive"
                                    hoursLeft > 0L -> "${hoursLeft}h left · ${strings.storyExpiresIn}"
                                    else -> "Expiring soon"
                                }
                                val isAlreadyViewed = story.id in previouslySeenIds
                                Text(
                                    text = if (isAlreadyViewed) "$sub · Viewed ✓" else sub,
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Row {
                            if (isMine && !story.archived && story.expiresAtMs > System.currentTimeMillis()) {
                                IconButton(onClick = { onArchive(story); onDismiss() }) {
                                    Icon(Icons.Rounded.Archive, contentDescription = "Archive story", tint = Color.White)
                                }
                            }
                            if (isMine) {
                                IconButton(onClick = { onDelete(story); onDismiss() }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = Color.White)
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close story", tint = Color.White)
                            }
                        }
                    }

                    if (story.musicTitle.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.58f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append(story.musicTitle)
                                        if (story.musicArtist.isNotBlank()) append(" · ${story.musicArtist}")
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (story.caption.isNotBlank()) {
                        Text(
                            text = story.caption,
                            color = parseSafeColor(story.textColorHex),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Start
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onReact(story) }) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = strings.like,
                                    tint = if (isLiked) StoryPink else Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                "${story.reactionsCount} reactions",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (isMine) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.58f),
                                modifier = Modifier
                                    .clickable { showViewersSheet = true }
                                    .testTag("story_viewers_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = "Story viewers",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${viewers.size} ${if (viewers.size == 1) "view" else "views"}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showViewersSheet && isMine) {
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Story Viewers (${viewers.size})",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = { showViewersSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close viewers")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (viewers.isEmpty()) {
                    Text(
                        text = "अभी तक किसी ने आपकी यह Story नहीं देखी है।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(viewers, key = { it.id.ifBlank { "${it.storyId}_${it.viewerId}" } }) { viewer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatar(
                                    imageUrl = viewer.viewerAvatarUrl,
                                    displayName = viewer.viewerDisplayName.ifBlank { viewer.viewerUsername },
                                    size = 42.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${viewer.viewerUsername}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (viewer.viewerDisplayName.isNotBlank()) {
                                        Text(
                                            text = viewer.viewerDisplayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val viewedMs = viewer.viewedAt?.toDate()?.time ?: System.currentTimeMillis()
                                Text(
                                    text = formatRelativeTime(viewedMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Instagram-style Post Viewer opened from Profile Posts, Saved, or Tagged grids.
 */
@Composable
fun FullPostViewerDialog(
    post: Post,
    isMine: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onArchive: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isVideo = post.mediaType == "video" ||
        post.mediaUrl.lowercase().let { it.contains(".mp4") || it.contains(".webm") || it.contains(".mov") }
    var videoPlaying by remember(post.id) { mutableStateOf(false) }
    var songPlaying by remember(post.id) { mutableStateOf(false) }
    var songPlayer by remember(post.id) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(post.id) {
        onDispose {
            runCatching { songPlayer?.stop(); songPlayer?.release() }
            songPlayer = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(post.authorAvatarUrl, post.authorDisplayName, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "@${post.authorUsername}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (post.location.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StoryPink, modifier = Modifier.size(12.dp))
                                    Text(post.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Row {
                        if (isMine) {
                            IconButton(onClick = { onArchive(); onDismiss() }) {
                                Icon(Icons.Rounded.Archive, contentDescription = "Archive post")
                            }
                            IconButton(onClick = { onDelete(); onDismiss() }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    val carouselUrls = remember(post.mediaUrls, post.mediaUrl) {
                        post.mediaUrls.filter { it.startsWith("https://") }
                            .ifEmpty { listOfNotNull(post.mediaUrl.takeIf { it.startsWith("https://") }) }
                    }
                    if (carouselUrls.size > 1) {
                        val pagerState = rememberPagerState(pageCount = { carouselUrls.size })
                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { idx ->
                                AsyncImage(
                                    model = carouselUrls[idx],
                                    contentDescription = "Photo ${idx + 1}",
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
                                    "${pagerState.currentPage + 1}/${carouselUrls.size}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else if (post.mediaUrl.startsWith("https://")) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(Color.Black)
                                .clickable { if (isVideo) videoPlaying = !videoPlaying },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isVideo && videoPlaying) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setVideoURI(Uri.parse(post.mediaUrl))
                                            setOnPreparedListener { mp -> mp.isLooping = true; start() }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                AsyncImage(
                                    model = post.mediaUrl,
                                    contentDescription = post.caption,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (isVideo) {
                                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.padding(14.dp).size(36.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple)))
                                .padding(28.dp)
                        ) {
                            Text(post.caption, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }

                    // Song Pill with Play/Pause audio preview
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
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (songPlaying) Icons.Rounded.Pause else Icons.Rounded.MusicNote,
                                    contentDescription = "Song",
                                    tint = StoryPink,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append(post.musicTitle)
                                        if (post.musicArtist.isNotBlank()) append(" · ${post.musicArtist}")
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Action Bar
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onLike) {
                            Icon(
                                if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = strings.like,
                                tint = if (isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(formatCompactCount(post.likesCount), style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = onComment) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = strings.comment)
                        }
                        Text(formatCompactCount(post.commentsCount), style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = onShare) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = strings.share)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onSave) {
                            Icon(
                                if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = strings.save
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (post.caption.isNotBlank()) {
                            Text(post.caption, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (post.taggedPeople.isNotEmpty()) {
                            Text(
                                text = "Tagged: " + post.taggedPeople.joinToString(", ") { "@$it" },
                                style = MaterialTheme.typography.labelMedium,
                                color = StoryPink
                            )
                        }
                        if (post.hashtags.isNotEmpty()) {
                            Text(
                                text = post.hashtags.joinToString(" ") { "#$it" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val ts = post.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        Text(formatRelativeTime(ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/**
 * Owner's Story Archive (expired >24h & manually archived stories) and Post Archive
 * (archived posts with Restore to Profile + Delete).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileArchiveSheet(
    archivedStories: List<Story>,
    archivedPosts: List<Post>,
    onDismiss: () -> Unit,
    onOpenArchivedStory: (Story) -> Unit,
    onRestoreStory: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onRestorePost: (String) -> Unit,
    onDeletePost: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) } // 0=Story Archive, 1=Post Archive
    val now = System.currentTimeMillis()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = StoryPink)
                    Text(
                        "Archive",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { tab = 0 },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tab == 0) StoryPink else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (tab == 0) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f).testTag("archive_tab_stories")
                ) {
                    Text("Stories (${archivedStories.size})")
                }
                Button(
                    onClick = { tab = 1 },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tab == 1) StoryPink else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (tab == 1) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f).testTag("archive_tab_posts")
                ) {
                    Text("Posts (${archivedPosts.size})")
                }
            }

            if (tab == 0) {
                if (archivedStories.isEmpty()) {
                    Text(
                        "आपकी पुरानी या Expire हुई Stories यहाँ सुरक्षित दिखाई देंगी।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.height(360.dp)
                    ) {
                        items(archivedStories, key = { it.id }) { st ->
                            val isExpired = st.expiresAtMs <= now
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenArchivedStory(st) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(listOf(StoryPurple, StoryPink))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (st.mediaUrl.startsWith("https://")) {
                                            AsyncImage(
                                                model = st.mediaUrl,
                                                contentDescription = st.caption,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        if (st.mediaType == "video") {
                                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            st.caption.ifBlank { st.stickerText.ifBlank { "Story" } },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isExpired) "Expired (24h completed)" else "Manually Archived",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (st.musicTitle.isNotBlank()) {
                                            Text("♫ ${st.musicTitle}", style = MaterialTheme.typography.labelSmall, color = StoryPink, maxLines = 1)
                                        }
                                    }
                                    if (!isExpired && st.archived) {
                                        IconButton(onClick = { onRestoreStory(st.id) }) {
                                            Icon(Icons.Rounded.Restore, contentDescription = "Restore story")
                                        }
                                    }
                                    IconButton(onClick = { onDeleteStory(st.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete story", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (archivedPosts.isEmpty()) {
                    Text(
                        "कोई Archived Post नहीं है। Post के ⋮ मेन्यू से Archive किया जा सकता है।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.height(360.dp)
                    ) {
                        items(archivedPosts, key = { it.id }) { p ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (p.mediaUrl.startsWith("https://")) {
                                            AsyncImage(
                                                model = p.mediaUrl,
                                                contentDescription = p.caption,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            p.caption.ifBlank { "Archived Post" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (p.musicTitle.isNotBlank()) {
                                            Text("♫ ${p.musicTitle}", style = MaterialTheme.typography.labelSmall, color = StoryPink, maxLines = 1)
                                        }
                                    }
                                    OutlinedButton(onClick = { onRestorePost(p.id) }) {
                                        Text("Restore")
                                    }
                                    IconButton(onClick = { onDeletePost(p.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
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
