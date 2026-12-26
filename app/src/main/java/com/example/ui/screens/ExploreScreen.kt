package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.normalizeSearchQuery
import com.example.data.local.SearchHistoryStore
import com.example.data.model.Hashtag
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.FollowActionButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.LocalIsDarkTheme

private enum class ExploreTab(val labelEn: String, val labelHi: String) {
    ACCOUNTS("Accounts", "अकाउंट्स"),
    TAGS("Tags", "टैग्स"),
    POSTS("Posts", "पोस्ट")
}

@Composable
fun ExploreScreen(
    myUserId: String,
    profilesState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    hashtagsState: UiState<List<Hashtag>>,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    searchQuery: String,
    searchState: UiState<List<UserProfile>>,
    searchHasMore: Boolean,
    searchLoadingMore: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onLoadMoreSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isHindi = strings.navExplore == "खोजें"
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val historyStore = remember(context) { SearchHistoryStore(context) }

    var activeTab by remember { mutableStateOf(ExploreTab.ACCOUNTS) }
    var recentQueries by remember(myUserId) { mutableStateOf(historyStore.loadRecentQueries(myUserId)) }
    var recentAccounts by remember(myUserId) { mutableStateOf(historyStore.loadRecentAccounts(myUserId)) }

    // Fetch first global page of suggested accounts when screen opens with empty query
    LaunchedEffect(Unit) {
        if (searchQuery.isBlank() && (searchState as? UiState.Success)?.data.isNullOrEmpty()) {
            onSearchQueryChange("")
        }
    }

    val normalized = normalizeSearchQuery(searchQuery)

    // Combine real Firestore search results + filter out mutually blocked users
    val cachedProfiles = ((profilesState as? UiState.Success)?.data ?: emptyList())
        .filter { it.userId !in blockedIds }
    val liveSearchAccounts = ((searchState as? UiState.Success)?.data ?: emptyList())
        .filter { it.userId !in blockedIds }

    // Use real global results directly; when query is blank and global search hasn't loaded yet, show live Firestore suggested profiles
    val displayedSuggested = if (liveSearchAccounts.isNotEmpty()) liveSearchAccounts else cachedProfiles

    val allTags = (hashtagsState as? UiState.Success)?.data ?: emptyList()
    val matchedTags = allTags.filter {
        normalized.isBlank() || it.tag.contains(normalized)
    }

    // Dynamic search suggestions based on real accounts & hashtags
    val suggestionTerms = remember(normalized, cachedProfiles, allTags) {
        if (normalized.isBlank()) emptyList()
        else buildSet {
            cachedProfiles.forEach { p ->
                if (p.username.contains(normalized) && p.username != normalized) add(p.username)
                val dn = p.displayName.lowercase()
                if (dn.contains(normalized) && dn != normalized) add(p.displayName)
            }
            allTags.forEach { t ->
                if (t.tag.contains(normalized)) add("#${t.tag}")
            }
        }.take(8).toList()
    }

    val allPosts = ((postsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.authorId !in blockedIds }
    val matchedPosts = allPosts.filter { post ->
        normalized.isBlank() ||
            post.caption.lowercase().contains(normalized) ||
            post.hashtags.any { it.contains(normalized) } ||
            post.authorUsername.lowercase().contains(normalized) ||
            post.authorDisplayName.lowercase().contains(normalized)
    }.sortedByDescending { it.likesCount }

    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val fieldBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFF1F3F6)
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2)
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        // Header + Instagram-style search bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = strings.navExplore,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = onBg
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { value ->
                    onSearchQueryChange(value)
                    if (value.trim().startsWith("#")) {
                        activeTab = ExploreTab.TAGS
                    } else if (activeTab == ExploreTab.TAGS && !value.trim().startsWith("#")) {
                        activeTab = ExploreTab.ACCOUNTS
                    }
                },
                placeholder = {
                    Text(
                        text = if (isHindi) "यूज़रनेम या नाम सर्च करें..." else "Search username or display name...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = muted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isHindi) "सर्च" else "Search",
                        tint = muted
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onClearSearch()
                                focusManager.clearFocus()
                            },
                            modifier = Modifier.testTag("explore_clear_search_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isHindi) "सर्च साफ़ करें" else "Clear search",
                                tint = muted
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (searchQuery.trim().length >= 2) {
                            recentQueries = historyStore.addRecentQuery(myUserId, searchQuery.trim())
                        }
                        onSearchQueryChange(searchQuery)
                        focusManager.clearFocus()
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = fieldBg,
                    unfocusedContainerColor = fieldBg,
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        // Clean Instagram-style category tabs (Accounts | Tags | Posts)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            ExploreTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { activeTab = tab }
                        .testTag("explore_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isHindi) tab.labelHi else tab.labelEn,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) onBg else muted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) onBg else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = hairline)

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Live Search Suggestions bar while typing
                if (normalized.isNotEmpty() && suggestionTerms.isNotEmpty() && activeTab == ExploreTab.ACCOUNTS) {
                    item(key = "suggestions_strip") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(suggestionTerms, key = { "sug_$it" }) { term ->
                                AssistChip(
                                    onClick = {
                                        if (term.startsWith("#")) {
                                            activeTab = ExploreTab.TAGS
                                            onSearchQueryChange(term)
                                        } else {
                                            recentQueries = historyStore.addRecentQuery(myUserId, term)
                                            onSearchQueryChange(term)
                                        }
                                    },
                                    label = { Text(term, maxLines = 1) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (term.startsWith("#")) Icons.Rounded.Tag else Icons.Rounded.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                when (activeTab) {
                    ExploreTab.ACCOUNTS -> {
                        if (normalized.isEmpty()) {
                            // Recent Searches section (queries + visited accounts)
                            val filteredRecentAccounts = recentAccounts.filter { it.userId !in blockedIds }
                            if (recentQueries.isNotEmpty() || filteredRecentAccounts.isNotEmpty()) {
                                item(key = "recent_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isHindi) "हाल की खोज (Recent)" else "Recent",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = onBg
                                        )
                                        TextButton(
                                            onClick = {
                                                historyStore.clearAll(myUserId)
                                                recentQueries = emptyList()
                                                recentAccounts = emptyList()
                                            },
                                            modifier = Modifier.testTag("explore_clear_history_btn")
                                        ) {
                                            Text(
                                                text = if (isHindi) "सब हटाएं" else "Clear all",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                if (recentQueries.isNotEmpty()) {
                                    item(key = "recent_queries_row") {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(recentQueries, key = { "rq_$it" }) { rq ->
                                                Surface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    color = fieldBg,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onSearchQueryChange(rq) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.History,
                                                            contentDescription = null,
                                                            tint = muted,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = rq,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = onBg,
                                                            maxLines = 1
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                recentQueries = historyStore.removeRecentQuery(myUserId, rq)
                                                            }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Close,
                                                                contentDescription = if (isHindi) "हटाएं" else "Remove",
                                                                tint = muted,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                items(filteredRecentAccounts, key = { "ra_${it.userId}" }) { recent ->
                                    val profile = recent.toUserProfile()
                                    InstagramAccountRow(
                                        creator = profile,
                                        isOwnAccount = profile.userId == myUserId,
                                        isFollowing = profile.userId in followingIds,
                                        followersLabel = strings.followers,
                                        followingLabel = strings.following,
                                        showRemoveButton = true,
                                        onRemoveClick = {
                                            recentAccounts = historyStore.removeRecentAccount(myUserId, profile.userId)
                                        },
                                        onToggleFollow = { onToggleFollow(profile.userId) },
                                        onOpenProfile = {
                                            recentAccounts = historyStore.addRecentAccount(myUserId, profile)
                                            onOpenProfile(profile.userId)
                                        }
                                    )
                                }

                                item(key = "recent_divider") {
                                    HorizontalDivider(
                                        thickness = 0.6.dp,
                                        color = hairline,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }

                            // Suggested Accounts section
                            item(key = "suggested_header") {
                                Text(
                                    text = if (isHindi) "सुझाए गए अकाउंट्स" else "Suggested accounts",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = onBg,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }

                            if (searchState is UiState.Loading && displayedSuggested.isEmpty()) {
                                item(key = "suggested_loading") {
                                    SearchLoadingBlock(isHindi = isHindi)
                                }
                            } else if (displayedSuggested.isEmpty()) {
                                item(key = "suggested_empty") {
                                    NoAccountFoundBlock(isHindi = isHindi, hasQuery = false)
                                }
                            } else {
                                items(displayedSuggested, key = { "sug_acc_${it.userId}" }) { creator ->
                                    InstagramAccountRow(
                                        creator = creator,
                                        isOwnAccount = creator.userId == myUserId,
                                        isFollowing = creator.userId in followingIds,
                                        followersLabel = strings.followers,
                                        followingLabel = strings.following,
                                        onToggleFollow = { onToggleFollow(creator.userId) },
                                        onOpenProfile = {
                                            recentAccounts = historyStore.addRecentAccount(myUserId, creator)
                                            onOpenProfile(creator.userId)
                                        }
                                    )
                                }
                            }
                        } else {
                            // Active Global Search results
                            when (searchState) {
                                is UiState.Loading -> {
                                    item(key = "search_loading") {
                                        SearchLoadingBlock(isHindi = isHindi)
                                    }
                                }
                                is UiState.Error -> {
                                    item(key = "search_error") {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = searchState.message,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    textAlign = TextAlign.Center
                                                )
                                                OutlinedButton(onClick = { onSearchQueryChange(searchQuery) }) {
                                                    Text(if (isHindi) "दोबारा कोशिश करें" else "Retry")
                                                }
                                            }
                                        }
                                    }
                                }
                                is UiState.Success -> {
                                    if (liveSearchAccounts.isEmpty()) {
                                        item(key = "search_empty") {
                                            NoAccountFoundBlock(
                                                isHindi = isHindi,
                                                hasQuery = true,
                                                query = searchQuery.trim()
                                            )
                                        }
                                    } else {
                                        item(key = "search_count_header") {
                                            Text(
                                                text = if (isHindi) {
                                                    "${liveSearchAccounts.size} अकाउंट मिले"
                                                } else {
                                                    "${liveSearchAccounts.size} accounts found"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = muted,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                            )
                                        }
                                        items(liveSearchAccounts, key = { "res_${it.userId}" }) { creator ->
                                            InstagramAccountRow(
                                                creator = creator,
                                                isOwnAccount = creator.userId == myUserId,
                                                isFollowing = creator.userId in followingIds,
                                                followersLabel = strings.followers,
                                                followingLabel = strings.following,
                                                onToggleFollow = { onToggleFollow(creator.userId) },
                                                onOpenProfile = {
                                                    if (searchQuery.trim().length >= 2) {
                                                        recentQueries = historyStore.addRecentQuery(myUserId, searchQuery.trim())
                                                    }
                                                    recentAccounts = historyStore.addRecentAccount(myUserId, creator)
                                                    onOpenProfile(creator.userId)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Load More Pagination
                        item(key = "load_more_footer") {
                            androidx.compose.animation.AnimatedVisibility(visible = searchHasMore && searchState is UiState.Success) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = onLoadMoreSearch,
                                        enabled = !searchLoadingMore,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("explore_load_more_btn")
                                    ) {
                                        if (searchLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = if (isHindi) "और अकाउंट दिखाएं" else "Load more accounts"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ExploreTab.TAGS -> {
                        if (matchedTags.isEmpty()) {
                            item(key = "tags_empty") {
                                Text(
                                    text = if (isHindi) "कोई हैशटैग नहीं मिला।" else "No hashtags match your search.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = muted,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            items(matchedTags, key = { "tag_${it.tag}" }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSearchQueryChange("#${item.tag}")
                                            activeTab = ExploreTab.POSTS
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, hairline, CircleShape)
                                            .background(fieldBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tag,
                                            contentDescription = null,
                                            tint = onBg,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "#${item.tag}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = onBg
                                        )
                                        Text(
                                            text = "${formatCompactCount(item.postsCount)} ${strings.posts.lowercase()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = muted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ExploreTab.POSTS -> {
                        val rows = matchedPosts.chunked(2)
                        if (rows.isEmpty()) {
                            item(key = "posts_empty") {
                                Text(
                                    text = if (isHindi) "कोई पोस्ट नहीं मिली।" else "Trending posts will appear here as creators share moments.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = muted,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            items(rows.size, key = { "post_row_$it" }) { rowIndex ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rows[rowIndex].forEach { post ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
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
                                                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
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
                    }
                }

                item(key = "bottom_spacer") { Spacer(Modifier.height(84.dp)) }
            }
        }
    }
}

@Composable
private fun InstagramAccountRow(
    creator: UserProfile,
    isOwnAccount: Boolean,
    isFollowing: Boolean,
    followersLabel: String,
    followingLabel: String,
    showRemoveButton: Boolean = false,
    onRemoveClick: () -> Unit = {},
    onToggleFollow: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("account_row_${creator.username}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            imageUrl = creator.avatarUrl,
            displayName = creator.displayName,
            size = 54.dp,
            showStoryRing = creator.verified
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = creator.username,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = onBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (creator.verified) {
                    VerifiedBadge()
                }
                if (creator.privateAccount) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Private account",
                        tint = muted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = creator.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatCompactCount(creator.followersCount)} ${followersLabel.lowercase()} · ${formatCompactCount(creator.followingCount)} ${followingLabel.lowercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (showRemoveButton) {
            IconButton(onClick = onRemoveClick) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove from recent",
                    tint = muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else if (!isOwnAccount) {
            FollowActionButton(
                isFollowing = isFollowing,
                onClick = onToggleFollow
            )
        }
    }
}

@Composable
private fun SearchLoadingBlock(isHindi: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.6.dp
        )
        Text(
            text = if (isHindi) "अकाउंट खोजे जा रहे हैं..." else "Searching accounts...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NoAccountFoundBlock(
    isHindi: Boolean,
    hasQuery: Boolean,
    query: String = ""
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PersonSearch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = if (isHindi) "कोई अकाउंट नहीं मिला" else "No account found",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (hasQuery) {
                if (isHindi) "\"$query\" से मिलता कोई रजिस्टर्ड अकाउंट नहीं मिला।"
                else "No registered account matched \"$query\"."
            } else {
                if (isHindi) "नए यूज़र रजिस्टर होते ही यहाँ दिखाई देंगे।"
                else "Registered accounts will appear here automatically."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
