package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.Hashtag
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.FollowActionButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalIsDarkTheme

@Composable
fun ExploreScreen(
    myUserId: String,
    profilesState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    hashtagsState: UiState<List<Hashtag>>,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    onToggleFollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    val normalized = query.trim().lowercase().removePrefix("#")

    val allProfiles = ((profilesState as? UiState.Success)?.data ?: emptyList())
        .filter { it.userId !in blockedIds }
    val matchedCreators = allProfiles.filter {
        normalized.isBlank() ||
            it.username.lowercase().contains(normalized) ||
            it.displayName.lowercase().contains(normalized)
    }

    val allTags = (hashtagsState as? UiState.Success)?.data ?: emptyList()
    val matchedTags = allTags.filter {
        normalized.isBlank() || it.tag.contains(normalized)
    }

    val allPosts = ((postsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.authorId !in blockedIds }
    val matchedPosts = allPosts.filter { post ->
        normalized.isBlank() ||
            post.caption.lowercase().contains(normalized) ||
            post.hashtags.any { it.contains(normalized) } ||
            post.authorUsername.lowercase().contains(normalized)
    }.sortedByDescending { it.likesCount }

    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2)

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                strings.navExplore,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("explore_search_input")
            )
        }
        HorizontalDivider(thickness = 0.6.dp, color = hairline)

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (matchedTags.isNotEmpty()) {
                    item(key = "tags_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.trendingTags, style = MaterialTheme.typography.titleLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(matchedTags, key = { it.tag }) { item ->
                                    AssistChip(
                                        onClick = { query = "#${item.tag}" },
                                        label = { Text("#${item.tag} (${item.postsCount})") },
                                        leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "creators_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.discoverCreators, style = MaterialTheme.typography.titleLarge)
                        if (matchedCreators.isEmpty()) {
                            Text(
                                "No creators match your search yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            matchedCreators.take(12).forEach { creator ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenProfile(creator.userId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(creator.avatarUrl, creator.displayName, size = 48.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    creator.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (creator.verified) {
                                                    Spacer(Modifier.width(4.dp))
                                                    VerifiedBadge()
                                                }
                                            }
                                            Text(
                                                "@${creator.username} · ${creator.followersCount} ${strings.followers}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (creator.userId != myUserId) {
                                            FollowActionButton(
                                                isFollowing = creator.userId in followingIds,
                                                onClick = { onToggleFollow(creator.userId) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "popular_header") {
                    Text(strings.popularPosts, style = MaterialTheme.typography.titleLarge)
                }

                val rows = matchedPosts.chunked(2)
                if (rows.isEmpty()) {
                    item {
                        Text(
                            "Trending posts will appear here as creators share moments.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(rows.size) { rowIndex ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rows[rowIndex].forEach { post ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenProfile(post.authorId) }
                                ) {
                                    Column {
                                        if (post.mediaUrl.startsWith("https://")) {
                                            AsyncImage(
                                                model = post.mediaUrl,
                                                contentDescription = post.caption,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                    .padding(12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    post.caption,
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            "@${post.authorUsername}",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (rows[rowIndex].size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}
