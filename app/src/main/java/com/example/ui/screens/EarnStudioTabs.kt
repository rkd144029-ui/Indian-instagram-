package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppNotification
import com.example.data.model.ContentViewRecord
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalIsDarkTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal val StudioBlue = Color(0xFF065FD4)
internal val StudioBlueTint = Color(0xFFEAF2FE)
internal val StudioGreen = Color(0xFF059669)
internal val StudioGreenTint = Color(0xFFECFDF5)
internal val StudioAmber = Color(0xFFD97706)
internal val StudioAmberTint = Color(0xFFFEF3C7)
internal val StudioRed = Color(0xFFDC2626)
internal val StudioRedTint = Color(0xFFFEE2E2)
internal val StudioInk = Color(0xFF0F0F0F)
internal val StudioMuted = Color(0xFF606060)
internal val StudioBorder = Color(0xFFE5E7EB)
internal val StudioSoftBg = Color(0xFFF8F9FA)

@Composable
internal fun StudioDashboardTab(
    myProfile: UserProfile,
    myPosts: List<Post>,
    myReels: List<Reel>,
    validViews90d: Long,
    onCreateContent: () -> Unit,
    onOpenEarnTab: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    val totalLikes = remember(myPosts, myReels) {
        myPosts.sumOf { it.likesCount } + myReels.sumOf { it.likesCount }
    }
    val totalComments = remember(myPosts, myReels) {
        myPosts.sumOf { it.commentsCount } + myReels.sumOf { it.commentsCount }
    }
    val latestPost = remember(myPosts) { myPosts.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "studio_profile_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        UserAvatar(myProfile.avatarUrl, myProfile.displayName, size = 54.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = myProfile.displayName.ifBlank { myProfile.username },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = onBg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatIndianNumber(myProfile.followersCount)} followers",
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        }
                    }
                    Button(
                        onClick = onCreateContent,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isDark) StudioBlue else StudioInk),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("studio_dashboard_create_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            item(key = "studio_analytics_snapshot") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Creator analytics",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = onBg
                            )
                            Text(
                                text = "Last 90 days",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioStatTile(
                                label = "Valid Views",
                                value = formatIndianNumber(validViews90d),
                                icon = Icons.Rounded.Visibility,
                                modifier = Modifier.weight(1f)
                            )
                            StudioStatTile(
                                label = "Followers",
                                value = formatIndianNumber(myProfile.followersCount),
                                icon = Icons.Rounded.PersonAdd,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioStatTile(
                                label = "Total Likes",
                                value = formatIndianNumber(totalLikes),
                                icon = Icons.Outlined.FavoriteBorder,
                                modifier = Modifier.weight(1f)
                            )
                            StudioStatTile(
                                label = "Comments",
                                value = formatIndianNumber(totalComments),
                                icon = Icons.Outlined.ChatBubbleOutline,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "studio_latest_content") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Latest published content",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = onBg
                        )
                        if (latestPost != null) {
                            val thumb = latestPost.mediaUrls.firstOrNull { it.startsWith("https://") }
                                ?: latestPost.mediaUrl.takeIf { it.startsWith("https://") }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isDark) Color(0xFF1F2429) else StudioSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = "Latest post thumbnail",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = muted)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = latestPost.caption.ifBlank { "Untitled post" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = onBg,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatIndianNumber(latestPost.likesCount)} likes  •  ${formatIndianNumber(latestPost.commentsCount)} comments  •  ${formatIndianNumber(latestPost.sharesCount)} shares",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = muted
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "You haven't published any posts yet. Upload a post or reel to start growing your 90-day views.",
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        }
                    }
                }
            }

            item(key = "studio_eligibility_shortcut") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else StudioBlueTint,
                    modifier = Modifier.fillMaxWidth().border(1.dp, if (isDark) Color(0xFF2B3137) else Color(0xFFBFDBFE), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (myProfile.monetizationActive) "Monetization is Active" else "Track Eligibility Progress",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isDark) onBg else StudioBlue
                            )
                            Text(
                                text = if (myProfile.monetizationActive) {
                                    "Add, Shopping, Sell & Share are unlocked."
                                } else {
                                    "Target: 1,000 Followers & 5,00,000 Valid Views (90d)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenEarnTab,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                            modifier = Modifier.testTag("studio_go_earn_button")
                        ) {
                            Text("Earn", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
internal fun StudioContentTab(
    myPosts: List<Post>,
    myReels: List<Reel>,
    onDeletePost: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onCreateContent: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    var filter by remember { mutableIntStateOf(0) } // 0=All, 1=Posts, 2=Reels

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "content_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Content",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = onBg
                    )
                    Button(
                        onClick = onCreateContent,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            item(key = "content_filters") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == 0,
                        onClick = { filter = 0 },
                        label = { Text("All (${myPosts.size + myReels.size})") }
                    )
                    FilterChip(
                        selected = filter == 1,
                        onClick = { filter = 1 },
                        label = { Text("Posts (${myPosts.size})") }
                    )
                    FilterChip(
                        selected = filter == 2,
                        onClick = { filter = 2 },
                        label = { Text("Reels (${myReels.size})") }
                    )
                }
            }

            val showPosts = filter == 0 || filter == 1
            val showReels = filter == 0 || filter == 2

            if ((showPosts && myPosts.isEmpty()) && (showReels && myReels.isEmpty()) ||
                (filter == 1 && myPosts.isEmpty()) ||
                (filter == 2 && myReels.isEmpty())
            ) {
                item(key = "empty_content") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = muted, modifier = Modifier.size(40.dp))
                            Text("No content uploaded yet", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = onBg)
                            Text("Upload original Posts and Reels to earn unique 90-day Valid Views.", style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                    }
                }
            }

            if (showPosts) {
                items(myPosts, key = { "post_${it.id}" }) { post ->
                    val thumb = post.mediaUrls.firstOrNull { it.startsWith("https://") }
                        ?: post.mediaUrl.takeIf { it.startsWith("https://") }
                    StudioContentRow(
                        typeLabel = if (post.mediaType == "video") "Video Post" else "Post",
                        caption = post.caption.ifBlank { "Untitled post" },
                        thumbUrl = thumb,
                        isVideo = post.mediaType == "video",
                        likes = post.likesCount,
                        comments = post.commentsCount,
                        shares = post.sharesCount,
                        dateMs = post.createdAt?.toDate()?.time ?: 0L,
                        onDelete = { onDeletePost(post.id) }
                    )
                }
            }

            if (showReels) {
                items(myReels, key = { "reel_${it.id}" }) { reel ->
                    StudioContentRow(
                        typeLabel = "Reel",
                        caption = reel.caption.ifBlank { "Untitled reel" },
                        thumbUrl = reel.thumbnailUrl.takeIf { it.startsWith("https://") },
                        isVideo = true,
                        likes = reel.likesCount,
                        comments = reel.commentsCount,
                        shares = reel.sharesCount,
                        dateMs = reel.createdAt?.toDate()?.time ?: 0L,
                        onDelete = { onDeleteReel(reel.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StudioContentRow(
    typeLabel: String,
    caption: String,
    thumbUrl: String?,
    isVideo: Boolean,
    likes: Long,
    comments: Long,
    shares: Long,
    dateMs: Long,
    onDelete: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder
    val dateLabel = remember(dateMs) {
        if (dateMs > 0L) SimpleDateFormat("dd MMM yyyy", Locale("en", "IN")).format(Date(dateMs)) else "Recent"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) Color(0xFF1F2429) else StudioSoftBg),
                contentAlignment = Alignment.Center
            ) {
                if (thumbUrl != null) {
                    AsyncImage(model = thumbUrl, contentDescription = caption, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(
                        if (isVideo) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(caption, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$typeLabel  •  $dateLabel", style = MaterialTheme.typography.labelSmall, color = muted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("♥ ${formatIndianNumber(likes)}", style = MaterialTheme.typography.labelSmall, color = muted)
                    Text("💬 ${formatIndianNumber(comments)}", style = MaterialTheme.typography.labelSmall, color = muted)
                    Text("↗ ${formatIndianNumber(shares)}", style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete $typeLabel", tint = muted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun StudioAnalyticsTab(
    myProfile: UserProfile,
    myPosts: List<Post>,
    myReels: List<Reel>,
    validViewRecords: List<ContentViewRecord>,
    lastUpdatedMs: Long
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    val postViewsCount = remember(validViewRecords) { validViewRecords.count { it.contentType == "post" }.toLong() }
    val reelViewsCount = remember(validViewRecords) { validViewRecords.count { it.contentType == "reel" }.toLong() }
    val totalShares = remember(myPosts, myReels) {
        myPosts.sumOf { it.sharesCount } + myReels.sumOf { it.sharesCount }
    }
    val totalLikes = remember(myPosts, myReels) {
        myPosts.sumOf { it.likesCount } + myReels.sumOf { it.likesCount }
    }

    // Real 7-day bucket counts directly from Firestore valid view timestamps
    val sevenDayBuckets = remember(validViewRecords) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStartMs = cal.timeInMillis
        val dayMs = 24L * 60L * 60L * 1000L
        val fmt = SimpleDateFormat("EEE", Locale("en", "IN"))
        (6 downTo 0).map { daysAgo ->
            val start = todayStartMs - daysAgo * dayMs
            val end = start + dayMs
            val count = validViewRecords.count { rec ->
                val ts = rec.createdAt?.toDate()?.time ?: 0L
                ts in start until end
            }
            fmt.format(Date(start)) to count
        }
    }
    val maxBucket = remember(sevenDayBuckets) { (sevenDayBuckets.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1) }
    val updatedText = remember(lastUpdatedMs) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date(lastUpdatedMs))
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "analytics_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Analytics", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = onBg)
                    Text("Real-time Firestore data • Updated $updatedText", style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }

            item(key = "analytics_overview_grid") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioStatTile(
                        label = "Valid Views (90d)",
                        value = formatIndianNumber(validViewRecords.size.toLong()),
                        icon = Icons.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                    StudioStatTile(
                        label = "Followers",
                        value = formatIndianNumber(myProfile.followersCount),
                        icon = Icons.Rounded.PersonAdd,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "analytics_7day_chart") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Last 7 days valid views", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = onBg)
                        if (validViewRecords.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = muted, modifier = Modifier.size(34.dp))
                                    Text("No valid views recorded yet", style = MaterialTheme.typography.bodySmall, color = muted)
                                }
                            }
                        } else {
                            val trackColor = if (isDark) Color(0xFF2B3137) else StudioSoftBg
                            Canvas(
                                modifier = Modifier.fillMaxWidth().height(140.dp)
                            ) {
                                val barCount = sevenDayBuckets.size
                                val slotW = size.width / barCount
                                val barW = slotW * 0.54f
                                sevenDayBuckets.forEachIndexed { i, (_, count) ->
                                    val x = i * slotW + (slotW - barW) / 2f
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                    val frac = count.toFloat() / maxBucket.toFloat()
                                    val barH = (size.height * frac).coerceAtLeast(if (count > 0) 6.dp.toPx() else 0f)
                                    if (barH > 0f) {
                                        drawRoundRect(
                                            color = StudioBlue,
                                            topLeft = Offset(x, size.height - barH),
                                            size = Size(barW, barH),
                                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                sevenDayBuckets.forEach { (day, count) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(count.toString(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = onBg)
                                        Text(day, style = MaterialTheme.typography.labelSmall, color = muted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "analytics_breakdown") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Content breakdown (90 days)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = onBg)
                        BreakdownRow("Post valid views", formatIndianNumber(postViewsCount))
                        HorizontalDivider(thickness = 0.6.dp, color = border)
                        BreakdownRow("Reel valid views", formatIndianNumber(reelViewsCount))
                        HorizontalDivider(thickness = 0.6.dp, color = border)
                        BreakdownRow("Total likes received", formatIndianNumber(totalLikes))
                        HorizontalDivider(thickness = 0.6.dp, color = border)
                        BreakdownRow("Total shares", formatIndianNumber(totalShares))
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
internal fun StudioCommunityTab(
    notifications: List<AppNotification>,
    myProfile: UserProfile
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    val communityAlerts = remember(notifications) {
        notifications.filter { it.type in setOf("comment", "follow", "like", "mention", "system") }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "community_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Community", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = onBg)
                    Text("${formatIndianNumber(myProfile.followersCount)} followers  •  Recent comments & activity", style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }

            if (communityAlerts.isEmpty()) {
                item(key = "empty_community") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Forum, contentDescription = null, tint = muted, modifier = Modifier.size(40.dp))
                            Text("No community activity yet", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = onBg)
                            Text("Comments, new followers, likes, and monetization updates will appear here live.", style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                    }
                }
            } else {
                items(communityAlerts, key = { it.id }) { notif ->
                    val ts = notif.createdAt?.toDate()?.time ?: 0L
                    val timeLabel = remember(ts) {
                        if (ts > 0L) SimpleDateFormat("dd MMM, hh:mm a", Locale("en", "IN")).format(Date(ts)) else "Just now"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (notif.type == "system") StudioGreenTint else StudioBlueTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (notif.type) {
                                        "comment" -> Icons.Outlined.ChatBubbleOutline
                                        "follow" -> Icons.Rounded.PersonAdd
                                        "like" -> Icons.Outlined.FavoriteBorder
                                        "system" -> Icons.Rounded.TrendingUp
                                        else -> Icons.Outlined.Share
                                    },
                                    contentDescription = notif.type,
                                    tint = if (notif.type == "system") StudioGreen else StudioBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = onBg
                                )
                                Text(
                                    text = "@${notif.actorUsername}  •  $timeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = muted
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StudioStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainer else StudioSoftBg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = onBg
            )
        }
    }
}

@Composable
private fun BreakdownRow(label: String, value: String) {
    val isDark = LocalIsDarkTheme.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk)
    }
}
