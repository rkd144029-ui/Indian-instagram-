package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.FollowRecord
import com.example.data.model.UserProfile
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListSheet(
    targetProfile: UserProfile,
    initialTab: Int,
    currentUserId: String,
    profilesById: Map<String, UserProfile>,
    myFollowingIds: Set<String>,
    isPrivateLocked: Boolean,
    observeFollowers: (String) -> Flow<List<FollowRecord>>,
    observeFollowingForUser: (String) -> Flow<List<FollowRecord>>,
    onOpenProfile: (String) -> Unit,
    onToggleFollowUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val softBtnBg = if (isDark) Color(0xFF1E2328) else Color(0xFFF0F2F5)
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2)

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var filterQuery by remember { mutableStateOf("") }

    val followersRecords by remember(targetProfile.userId) {
        observeFollowers(targetProfile.userId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val followingRecords by remember(targetProfile.userId) {
        observeFollowingForUser(targetProfile.userId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val followerProfiles = remember(followersRecords, profilesById) {
        followersRecords.mapNotNull { rec ->
            profilesById[rec.followerId]
        }.distinctBy { it.userId }
    }

    val followingProfiles = remember(followingRecords, profilesById) {
        followingRecords.mapNotNull { rec ->
            profilesById[rec.followingId]
        }.distinctBy { it.userId }
    }

    val displayed = remember(selectedTab, followerProfiles, followingProfiles, filterQuery) {
        val base = if (selectedTab == 0) followerProfiles else followingProfiles
        val q = filterQuery.trim().removePrefix("@").lowercase()
        if (q.isEmpty()) base
        else base.filter {
            it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 600.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "@${targetProfile.username}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = onBg,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    "${followerProfiles.size} ${strings.followers}",
                    "${followingProfiles.size} ${strings.following}"
                )
                tabs.forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { selectedTab = idx }
                            .testTag(if (idx == 0) "follow_list_tab_followers" else "follow_list_tab_following"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) onBg else muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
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
            HorizontalDivider(thickness = 0.6.dp, color = hairline)

            if (isPrivateLocked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(36.dp), tint = onBg)
                    Text("This account is private", style = MaterialTheme.typography.titleMedium, color = onBg)
                    Text(
                        "Follow @${targetProfile.username} to view their followers and following.",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
            } else {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Search users") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("follow_list_search_input")
                )

                if (displayed.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                filterQuery.isNotBlank() -> "No matching accounts."
                                selectedTab == 0 -> "No followers yet."
                                else -> "Not following anyone yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        items(displayed, key = { it.userId }) { user ->
                            val isMe = user.userId == currentUserId
                            val isFollowingUser = user.userId in myFollowingIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onDismiss()
                                        onOpenProfile(user.userId)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("follow_list_row_${user.username}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    imageUrl = user.avatarUrl,
                                    displayName = user.displayName,
                                    size = 46.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.username,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = onBg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (user.verified) {
                                            Spacer(Modifier.width(4.dp))
                                            VerifiedBadge()
                                        }
                                    }
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isMe) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = { onToggleFollowUser(user.userId) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .then(
                                                if (isFollowingUser) Modifier.background(softBtnBg)
                                                else Modifier.background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatPurple)))
                                            )
                                            .testTag("follow_list_btn_${user.username}")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (isFollowingUser) strings.following else strings.follow,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (isFollowingUser) onBg else Color.White,
                                                maxLines = 1
                                            )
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
