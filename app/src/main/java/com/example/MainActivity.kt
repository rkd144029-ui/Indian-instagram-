package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.data.auth.AccountStore
import com.example.data.auth.authStateFlow
import com.example.data.auth.performSignOut
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ContentRepository
import com.example.data.repository.MonetizationRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.SocialOpsRepository
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.ReportBottomSheet
import com.example.ui.components.UserAvatar
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateContentSheet
import com.example.ui.screens.CreateMenuPopup
import com.example.ui.screens.EarnDashboardScreen
import com.example.ui.screens.EditReelDialog
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LiveStreamSetupDialog
import com.example.ui.screens.LocalHomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.ReelEditorFlow
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.StoryComposerSheet
import com.example.ui.screens.formatIndianNumber
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.IndianInstagramTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SaffronPrimary
import com.example.ui.viewmodel.SocialViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MainTab(
    val selectedIcon: ImageVector?,
    val unselectedIcon: ImageVector?,
    val tag: String
) {
    HOME(Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    REELS(Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircleOutline, "nav_reels"),
    MESSAGES(Icons.AutoMirrored.Rounded.Send, Icons.AutoMirrored.Outlined.Send, "nav_messages"),
    SEARCH(Icons.Rounded.Search, Icons.Outlined.Search, "nav_explore"),
    EARN(Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium, "nav_earn"),
    PROFILE(null, null, "nav_profile")
}

private data class CommentTarget(val targetType: String, val targetId: String, val ownerId: String)
private data class ReportTarget(val targetType: String, val targetId: String, val label: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IndianInstagramAppRoot()
        }
    }
}

@Composable
private fun IndianInstagramAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { UserPreferences(context.applicationContext) }
    val accountStore = remember(context) { AccountStore(context.applicationContext) }
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.LIGHT)
    val language by prefs.language.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val localSession by accountStore.activeSession.collectAsStateWithLifecycle(initialValue = null)
    val hasRegisteredAccounts by accountStore.hasRegisteredAccounts.collectAsStateWithLifecycle(initialValue = false)
    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
        IndianInstagramTheme(
            themeMode = themeMode,
            isHindi = language == AppLanguage.HINDI
        ) {
            val user = authUser
            val activeLocal = localSession
            when {
                user != null -> {
                    key(user.uid) {
                        AuthenticatedAppShell(
                            currentUserId = user.uid,
                            displayNameHint = activeLocal?.fullName?.takeIf { it.isNotBlank() } ?: user.displayName.orEmpty(),
                            photoUrlHint = user.photoUrl?.toString().orEmpty(),
                            themeMode = themeMode,
                            language = language,
                            onSetThemeMode = { mode -> scope.launch { prefs.setThemeMode(mode) } },
                            onSetLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } }
                        )
                    }
                }
                activeLocal != null -> {
                    LocalHomeScreen(
                        session = activeLocal,
                        language = language,
                        themeMode = themeMode,
                        onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onSelectThemeMode = { mode -> scope.launch { prefs.setThemeMode(mode) } },
                        onUpdateLocalProfile = { fullName, bio, avatarUri ->
                            scope.launch { accountStore.updateLocalProfile(fullName, bio, avatarUri) }
                        },
                        onGoogleConnected = { /* Firebase AuthStateListener routes to live cloud shell */ },
                        onLogout = { scope.launch { accountStore.logout() } }
                    )
                }
                else -> {
                    AuthScreen(
                        language = language,
                        accountStore = accountStore,
                        hasRegisteredAccounts = hasRegisteredAccounts,
                        onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onLocalAuthSuccess = { /* AccountStore activeSession Flow navigates straight to Home */ },
                        onGoogleAuthSuccess = { /* Firebase AuthStateListener drives navigation */ }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    displayNameHint: String,
    photoUrlHint: String,
    themeMode: AppThemeMode,
    language: AppLanguage,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalAppStrings.current

    val vm: SocialViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialViewModel(
                    profileRepo = ProfileRepository(db),
                    contentRepo = ContentRepository(db),
                    opsRepo = SocialOpsRepository(db),
                    notesRepo = NotesRepository(db),
                    monetizationRepo = MonetizationRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val myProfileState by vm.myProfileState.collectAsStateWithLifecycle()
    val myPrivateState by vm.myPrivateState.collectAsStateWithLifecycle()
    val profilesState by vm.profilesState.collectAsStateWithLifecycle()
    val postsState by vm.postsState.collectAsStateWithLifecycle()
    val reelsState by vm.reelsState.collectAsStateWithLifecycle()
    val storiesState by vm.storiesState.collectAsStateWithLifecycle()
    val myStoriesState by vm.myStoriesState.collectAsStateWithLifecycle()
    val hashtagsState by vm.hashtagsState.collectAsStateWithLifecycle()
    val followingIds by vm.followingIds.collectAsStateWithLifecycle()
    val blockedIds by vm.blockedIds.collectAsStateWithLifecycle()
    val allHiddenBlockedIds by vm.allHiddenBlockedIds.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val searchHasMore by vm.searchHasMore.collectAsStateWithLifecycle()
    val searchLoadingMore by vm.searchLoadingMore.collectAsStateWithLifecycle()
    val likedKeys by vm.likedKeys.collectAsStateWithLifecycle()
    val savedPostIds by vm.savedPostIds.collectAsStateWithLifecycle()
    val savedReelIds by vm.savedReelIds.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val notesState by vm.notesState.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val adminReports by vm.adminReports.collectAsStateWithLifecycle()
    val adminLogs by vm.adminLogs.collectAsStateWithLifecycle()
    val adminMonetizationApps by vm.adminMonetizationApps.collectAsStateWithLifecycle()
    val validViews90d by vm.validViews90d.collectAsStateWithLifecycle()
    val validViews90dRecords by vm.validViews90dRecords.collectAsStateWithLifecycle()
    val validViewsLastUpdatedMs by vm.validViewsLastUpdatedMs.collectAsStateWithLifecycle()
    val myMonetizationApp by vm.myMonetizationApp.collectAsStateWithLifecycle()
    val productsState by vm.productsState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentProfileLoaded = (myProfileState as? UiState.Success)?.data != null
    DisposableEffect(lifecycleOwner, currentProfileLoaded) {
        if (!currentProfileLoaded) return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.updatePresence(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> vm.updatePresence(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        vm.updatePresence(true)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.updatePresence(false)
        }
    }

    LaunchedEffect(currentProfileLoaded) {
        if (!currentProfileLoaded) return@LaunchedEffect
        while (true) {
            vm.updatePresence(true)
            delay(60_000L)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.toast.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val doSignOut: () -> Unit = {
        performSignOut(credentialManager = credentialManager, scope = scope)
    }

    when (val state = myProfileState) {
        is UiState.Loading -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        is UiState.Error -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(24.dp)) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        is UiState.Success -> {
            val myProfile = state.data
            if (myProfile == null) {
                ProfileSetupScreen(
                    suggestedName = displayNameHint,
                    suggestedAvatarUrl = photoUrlHint,
                    language = language,
                    isBusy = isBusy,
                    onSubmit = { handle, name, bio, avatar ->
                        vm.setupProfile(handle, name, bio, avatar, language.code)
                    },
                    onSignOut = doSignOut
                )
            } else {
                var selectedTab by remember { mutableStateOf(MainTab.HOME) }
                var viewingPeerId by remember { mutableStateOf<String?>(null) }
                var showNotifications by remember { mutableStateOf(false) }
                var showAdmin by remember { mutableStateOf(false) }
                var showCreateMenu by remember { mutableStateOf(false) }
                var showLiveSetup by remember { mutableStateOf(false) }
                var activeChatPeerId by remember { mutableStateOf<String?>(null) }
                var reelsFullScreen by remember { mutableStateOf(false) }
                var showComposer by remember { mutableStateOf(false) }
                var showStoryComposer by remember { mutableStateOf(false) }
                var composerTab by remember { mutableIntStateOf(0) }
                var showReelEditor by remember { mutableStateOf(false) }
                var selectedReelId by remember { mutableStateOf<String?>(null) }
                var editingReel by remember { mutableStateOf<Reel?>(null) }
                var commentTarget by remember { mutableStateOf<CommentTarget?>(null) }
                var reportTarget by remember { mutableStateOf<ReportTarget?>(null) }

                val selectMainTab: (MainTab) -> Unit = { tab ->
                    selectedTab = tab
                    viewingPeerId = null
                    showNotifications = false
                    showAdmin = false
                    reelsFullScreen = false
                    if (tab != MainTab.REELS) {
                        selectedReelId = null
                    }
                    if (tab != MainTab.MESSAGES) {
                        activeChatPeerId = null
                    }
                }

                val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
                val profilesById = remember(allProfiles, myProfile) {
                    allProfiles.associateBy { it.userId } + (myProfile.userId to myProfile)
                }
                val onlineUserIds = remember(allProfiles) {
                    allProfiles.filter { it.onlineNow && it.showActivityStatus }.map { it.userId }.toSet()
                }
                val privateAccountUserIds = remember(allProfiles) {
                    allProfiles.filter { it.privateAccount }.map { it.userId }.toSet()
                }
                val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
                val allReels = (reelsState as? UiState.Success)?.data ?: emptyList()
                val allStories = (storiesState as? UiState.Success)?.data ?: emptyList()
                val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
                val unreadCount = notifications.count { !it.read }
                val isDark = LocalIsDarkTheme.current
                val inChatDetail = selectedTab == MainTab.MESSAGES && activeChatPeerId != null
                val barIsDark = isDark || selectedTab == MainTab.REELS
                val barBg = if (selectedTab == MainTab.REELS) Color.Black else if (isDark) MaterialTheme.colorScheme.surface else Color.White
                val barIconColor = if (barIsDark) Color.White else Color(0xFF0E1210)
                val barDivider = if (barIsDark) Color(0xFF1F2421) else Color(0xFFECEEF2)

                val tabLabel: (MainTab) -> String = {
                    when (it) {
                        MainTab.HOME -> strings.navHome
                        MainTab.REELS -> strings.navReels
                        MainTab.MESSAGES -> strings.navMessages
                        MainTab.SEARCH -> strings.navExplore
                        MainTab.EARN -> "Earn"
                        MainTab.PROFILE -> strings.navProfile
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 700.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = if (selectedTab == MainTab.REELS) Color.Black else MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail && !showNotifications && !showAdmin && viewingPeerId == null && !inChatDetail && !reelsFullScreen && selectedTab != MainTab.EARN) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(barBg)
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    HorizontalDivider(thickness = 0.7.dp, color = barDivider)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp),
                                        horizontalArrangement = Arrangement.SpaceAround,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = selectedTab == tab
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .clickable { selectMainTab(tab) }
                                                    .testTag(tab.tag),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (tab == MainTab.PROFILE) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .border(
                                                                width = if (selected) 2.dp else 0.dp,
                                                                color = if (selected) barIconColor else Color.Transparent,
                                                                shape = CircleShape
                                                            )
                                                            .padding(2.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        UserAvatar(
                                                            imageUrl = myProfile.avatarUrl,
                                                            displayName = myProfile.displayName,
                                                            size = 26.dp
                                                        )
                                                    }
                                                } else {
                                                    val icon = if (selected) tab.selectedIcon!! else tab.unselectedIcon!!
                                                    val tint = when {
                                                        tab == MainTab.EARN && selected -> SaffronPrimary
                                                        tab == MainTab.EARN -> SaffronPrimary.copy(alpha = 0.8f)
                                                        selected -> barIconColor
                                                        else -> barIconColor.copy(alpha = 0.72f)
                                                    }
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = tabLabel(tab),
                                                        tint = tint,
                                                        modifier = Modifier.size(if (selected) 28.dp else 25.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail && !showNotifications && !showAdmin && viewingPeerId == null && !reelsFullScreen && selectedTab != MainTab.EARN) {
                                NavigationRail(
                                    containerColor = barBg,
                                    modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    Spacer(Modifier.height(12.dp))
                                    BrandLogoMark(size = 36.dp)
                                    Spacer(Modifier.height(16.dp))
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { selectMainTab(tab) },
                                            icon = {
                                                if (tab == MainTab.PROFILE) {
                                                    UserAvatar(
                                                        imageUrl = myProfile.avatarUrl,
                                                        displayName = myProfile.displayName,
                                                        size = 26.dp,
                                                        showStoryRing = selected
                                                    )
                                                } else {
                                                    val icon = if (selected) tab.selectedIcon!! else tab.unselectedIcon!!
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = tabLabel(tab),
                                                        tint = if (tab == MainTab.EARN) SaffronPrimary else if (selected) barIconColor else barIconColor.copy(alpha = 0.65f)
                                                    )
                                                }
                                            },
                                            label = { Text(tabLabel(tab), color = barIconColor) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when {
                                    showAdmin && isAdmin -> {
                                        AdminDashboardScreen(
                                            profiles = allProfiles,
                                            posts = allPosts,
                                            reels = allReels,
                                            reports = adminReports,
                                            logs = adminLogs,
                                            monetizationApps = adminMonetizationApps,
                                            onBack = { showAdmin = false },
                                            onResolveReport = vm::adminResolveReport,
                                            onSetSuspended = vm::adminSetSuspended,
                                            onModerateContent = vm::adminModerateContent,
                                            onReviewMonetization = vm::adminReviewMonetization
                                        )
                                    }
                                    showNotifications -> {
                                        NotificationsScreen(
                                            notificationsState = notificationsState,
                                            onBack = { showNotifications = false },
                                            onMarkRead = vm::markNotificationRead
                                        )
                                    }
                                    viewingPeerId != null -> {
                                        val peerId = viewingPeerId!!
                                        val livePeer by remember(peerId) { vm.observeProfile(peerId) }
                                            .collectAsStateWithLifecycle(initialValue = profilesById[peerId])
                                        val peer = livePeer
                                        val blockedByPeer = peerId in allHiddenBlockedIds && peerId !in blockedIds
                                        if (blockedByPeer) {
                                            Box(
                                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Text(
                                                        "This profile is not available.",
                                                        style = MaterialTheme.typography.titleMedium
                                                    )
                                                    TextButton(onClick = { viewingPeerId = null }) {
                                                        Text("Go back")
                                                    }
                                                }
                                            }
                                        } else if (peer != null) {
                                            val peerPosts by remember(peer.userId) { vm.observeUserPosts(peer.userId) }
                                                .collectAsStateWithLifecycle(initialValue = emptyList())
                                            val peerReels by remember(peer.userId, myProfile.userId) {
                                                vm.observeUserReels(peer.userId, includePrivate = peer.userId == myProfile.userId)
                                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                                            val peerTagged = allPosts.filter {
                                                it.taggedPeople.any { t -> t.equals(peer.username, ignoreCase = true) } ||
                                                    it.caption.contains("@${peer.username}", ignoreCase = true)
                                            }
                                            val nowMs = System.currentTimeMillis()
                                            val peerHighlights = allStories.filter {
                                                it.authorId == peer.userId && it.expiresAtMs > nowMs && !it.archived
                                            }
                                            val isPeerMe = peer.userId == myProfile.userId
                                            val peerMyAllStories = (myStoriesState as? UiState.Success)?.data ?: emptyList()
                                            val peerArchivedStories = if (isPeerMe) {
                                                peerMyAllStories.filter { it.expiresAtMs <= nowMs || it.archived }
                                            } else emptyList()
                                            ProfileScreen(
                                                profile = peer,
                                                isOwnProfile = isPeerMe,
                                                myPrivate = null,
                                                posts = peerPosts,
                                                reels = peerReels,
                                                savedPosts = emptyList(),
                                                taggedPosts = peerTagged,
                                                highlights = peerHighlights,
                                                activeStories = peerHighlights,
                                                archivedStories = peerArchivedStories,
                                                currentUserId = myProfile.userId,
                                                likedKeys = likedKeys,
                                                savedPostIds = savedPostIds,
                                                isFollowing = peer.userId in followingIds,
                                                isBlocked = peer.userId in blockedIds,
                                                isAdmin = false,
                                                currentTheme = themeMode,
                                                currentLanguage = language,
                                                showBackButton = true,
                                                onBack = { viewingPeerId = null },
                                                onOpenCreatePost = { showCreateMenu = true },
                                                onOpenCreateStory = { showStoryComposer = true },
                                                onOpenReels = { selectedReelId = null; viewingPeerId = null; selectedTab = MainTab.REELS },
                                                onOpenReel = { rid -> selectedReelId = rid; viewingPeerId = null; selectedTab = MainTab.REELS },
                                                onEditReel = { r -> editingReel = r },
                                                onDeleteReel = vm::deleteReel,
                                                onLikePost = { p -> vm.toggleLike("post", p.id, p.authorId) },
                                                onSavePost = vm::toggleSavePost,
                                                onCommentPost = { p -> commentTarget = CommentTarget("post", p.id, p.authorId) },
                                                onSharePost = { p -> vm.shareItem("post", p.id) },
                                                onArchivePost = { id -> vm.setPostArchived(id, true) },
                                                onRestorePost = { id -> vm.setPostArchived(id, false) },
                                                onDeletePost = vm::deletePost,
                                                onReactStory = { s -> vm.toggleLike("story", s.id, s.authorId) },
                                                onArchiveStory = { id -> vm.setStoryArchived(id, true) },
                                                onRestoreStory = { id -> vm.setStoryArchived(id, false) },
                                                onDeleteStory = vm::deleteStory,
                                                onRecordStoryView = vm::recordStoryView,
                                                observeStoryViews = vm::observeStoryViews,
                                                profilesById = profilesById,
                                                followingIds = followingIds,
                                                observeFollowers = vm::observeFollowers,
                                                observeFollowingForUser = vm::observeFollowingForUser,
                                                onOpenProfile = { uid ->
                                                    if (uid == myProfile.userId) {
                                                        viewingPeerId = null
                                                        selectedTab = MainTab.PROFILE
                                                    } else {
                                                        viewingPeerId = uid
                                                    }
                                                },
                                                onToggleFollowUser = vm::toggleFollow,
                                                onToggleFollow = { vm.toggleFollow(peer.userId) },
                                                onToggleBlock = { vm.toggleBlock(peer.userId) },
                                                onMessageClick = {
                                                    activeChatPeerId = peer.userId
                                                    viewingPeerId = null
                                                    selectedTab = MainTab.MESSAGES
                                                },
                                                onReportUser = {
                                                    reportTarget = ReportTarget("user", peer.userId, "@${peer.username}")
                                                },
                                                onEditProfile = { _, _, _, _ -> },
                                                onSavePreferences = { _, _, _, _, _, _, _, _ -> },
                                                onOpenAdmin = {},
                                                onSignOut = doSignOut,
                                                onDeleteAccountData = {}
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }
                                    }
                                    else -> when (selectedTab) {
                                        MainTab.HOME -> HomeFeedScreen(
                                            myProfile = myProfile,
                                            postsState = postsState,
                                            reelsState = reelsState,
                                            storiesState = storiesState,
                                            followingIds = followingIds,
                                            blockedIds = allHiddenBlockedIds,
                                            privateAccountUserIds = privateAccountUserIds,
                                            likedKeys = likedKeys,
                                            savedPostIds = savedPostIds,
                                            unreadNotifications = unreadCount,
                                            onOpenNotifications = { showNotifications = true },
                                            onOpenCreateStory = { showStoryComposer = true },
                                            onOpenCreatePost = { showCreateMenu = true },
                                            onOpenProfile = { uid ->
                                                if (uid == myProfile.userId) selectedTab = MainTab.PROFILE
                                                else viewingPeerId = uid
                                            },
                                            onOpenReel = { rid ->
                                                selectedReelId = rid
                                                selectedTab = MainTab.REELS
                                            },
                                            onOpenComments = { post ->
                                                commentTarget = CommentTarget("post", post.id, post.authorId)
                                            },
                                            onOpenReport = { t, id, label -> reportTarget = ReportTarget(t, id, label) },
                                            onToggleLikePost = { post -> vm.toggleLike("post", post.id, post.authorId) },
                                            onToggleSavePost = vm::toggleSavePost,
                                            onToggleFollowUser = vm::toggleFollow,
                                            onSharePost = { post -> vm.shareItem("post", post.id) },
                                            onArchivePost = { id -> vm.setPostArchived(id, true) },
                                            onDeletePost = vm::deletePost,
                                            onBlockUser = vm::toggleBlock,
                                            onReactStory = { s -> vm.toggleLike("story", s.id, s.authorId) },
                                            onArchiveStory = { id -> vm.setStoryArchived(id, true) },
                                            onDeleteStory = vm::deleteStory,
                                            onRecordStoryView = vm::recordStoryView,
                                            observeStoryViews = vm::observeStoryViews,
                                            onRecordValidView = { post -> vm.recordValidView("post", post.id, post.authorId) },
                                            onlineUserIds = onlineUserIds
                                        )
                                        MainTab.REELS -> {
                                            val myPrivateReels by remember(myProfile.userId) {
                                                vm.observeUserReels(myProfile.userId, includePrivate = true)
                                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                                            val mergedReelsState = remember(reelsState, myPrivateReels) {
                                                when (reelsState) {
                                                    is UiState.Success -> {
                                                        val byId = LinkedHashMap<String, Reel>()
                                                        myPrivateReels.forEach { byId[it.id] = it }
                                                        (reelsState as UiState.Success).data.forEach { byId.putIfAbsent(it.id, it) }
                                                        UiState.Success(byId.values.toList())
                                                    }
                                                    else -> reelsState
                                                }
                                            }
                                            ReelsScreen(
                                                myUserId = myProfile.userId,
                                                reelsState = mergedReelsState,
                                                followingIds = followingIds,
                                                blockedIds = allHiddenBlockedIds,
                                                likedKeys = likedKeys,
                                                savedReelIds = savedReelIds,
                                                initialReelId = selectedReelId,
                                                isFullScreen = reelsFullScreen,
                                                onToggleFullScreen = { reelsFullScreen = !reelsFullScreen },
                                                onCreateReel = { showReelEditor = true },
                                                onOpenProfile = { uid ->
                                                    if (uid == myProfile.userId) selectedTab = MainTab.PROFILE
                                                    else viewingPeerId = uid
                                                },
                                                onToggleFollow = vm::toggleFollow,
                                                onToggleLike = { r -> vm.toggleLike("reel", r.id, r.authorId) },
                                                onToggleSave = { r -> vm.toggleSaveReel(r.id) },
                                                onOpenComments = { r ->
                                                    commentTarget = CommentTarget("reel", r.id, r.authorId)
                                                },
                                                onShare = { r -> vm.shareItem("reel", r.id) },
                                                onReport = { r -> reportTarget = ReportTarget("reel", r.id, "reel by @${r.authorUsername}") },
                                                onEditReel = { r -> editingReel = r },
                                                onDelete = vm::deleteReel,
                                                onRecordValidView = { r -> vm.recordValidView("reel", r.id, r.authorId) }
                                            )
                                        }
                                        MainTab.MESSAGES -> MessagesScreen(
                                            myUserId = myProfile.userId,
                                            conversationsState = conversationsState,
                                            profilesById = profilesById,
                                            notesState = notesState,
                                            showMyActivityStatus = myProfile.showActivityStatus,
                                            onToggleActivityStatus = vm::setActivityStatusVisible,
                                            onPublishNote = vm::publishNote,
                                            onDeleteNote = vm::deleteMyNote,
                                            activePeerId = activeChatPeerId,
                                            onSelectPeer = { activeChatPeerId = it },
                                            observeMessages = vm::observeMessages,
                                            onSendMessage = { peerId, text, img -> vm.sendMessage(peerId, text, img) },
                                            onMarkRead = vm::markMessageRead,
                                            onReportPeer = { pid -> reportTarget = ReportTarget("user", pid, "user") }
                                        )
                                        MainTab.SEARCH -> ExploreScreen(
                                            myUserId = myProfile.userId,
                                            profilesState = profilesState,
                                            postsState = postsState,
                                            hashtagsState = hashtagsState,
                                            followingIds = followingIds,
                                            blockedIds = allHiddenBlockedIds,
                                            searchQuery = searchQuery,
                                            searchState = searchState,
                                            searchHasMore = searchHasMore,
                                            searchLoadingMore = searchLoadingMore,
                                            onSearchQueryChange = vm::searchPeople,
                                            onLoadMoreSearch = vm::loadMoreSearchResults,
                                            onClearSearch = vm::clearSearch,
                                            onToggleFollow = vm::toggleFollow,
                                            onOpenProfile = { uid ->
                                                if (uid == myProfile.userId) selectedTab = MainTab.PROFILE
                                                else viewingPeerId = uid
                                            }
                                        )
                                        MainTab.EARN -> {
                                            val myPosts by remember(myProfile.userId) { vm.observeUserPosts(myProfile.userId) }
                                                .collectAsStateWithLifecycle(initialValue = emptyList())
                                            val myReels by remember(myProfile.userId) {
                                                vm.observeUserReels(myProfile.userId, includePrivate = true)
                                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                                            EarnDashboardScreen(
                                                myProfile = myProfile,
                                                validViews90d = validViews90d,
                                                validViewRecords = validViews90dRecords,
                                                lastUpdatedMs = validViewsLastUpdatedMs,
                                                myPosts = myPosts,
                                                myReels = myReels,
                                                notifications = notifications,
                                                myApplication = myMonetizationApp,
                                                productsState = productsState,
                                                isBusy = isBusy,
                                                onBack = { selectedTab = MainTab.HOME },
                                                onApplyMonetization = vm::applyForMonetization,
                                                onOpenAddContent = { showCreateMenu = true },
                                                onDeletePost = vm::deletePost,
                                                onDeleteReel = vm::deleteReel,
                                                onBuyInquiry = { product ->
                                                    val inquiryText = "[product_inquiry] Hi! Mujhe '${product.title}' (₹${formatIndianNumber(product.priceInr)}) order karna hai."
                                                    vm.sendMessage(
                                                        peerId = product.sellerId,
                                                        text = inquiryText,
                                                        imageUrl = product.imageUrl
                                                    ) {
                                                        activeChatPeerId = product.sellerId
                                                        selectedTab = MainTab.MESSAGES
                                                    }
                                                },
                                                onCreateProduct = vm::createProduct,
                                                onShareProduct = { p -> vm.shareProduct(p.id) },
                                                onDeleteProduct = vm::deleteProduct
                                            )
                                        }
                                        MainTab.PROFILE -> {
                                            val allMyPosts by remember(myProfile.userId) {
                                                vm.observeUserPosts(myProfile.userId, includeArchived = true)
                                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                                            val myPosts = remember(allMyPosts) { allMyPosts.filter { !it.archived } }
                                            val myArchivedPosts = remember(allMyPosts) { allMyPosts.filter { it.archived } }
                                            val myReels by remember(myProfile.userId) {
                                                vm.observeUserReels(myProfile.userId, includePrivate = true)
                                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                                            val saved = allPosts.filter { it.id in savedPostIds }
                                            val myTagged = allPosts.filter {
                                                it.taggedPeople.any { t -> t.equals(myProfile.username, ignoreCase = true) } ||
                                                    it.caption.contains("@${myProfile.username}", ignoreCase = true)
                                            }
                                            val nowMs = System.currentTimeMillis()
                                            val myAllStories = (myStoriesState as? UiState.Success)?.data ?: emptyList()
                                            val myActiveStories = remember(myAllStories, nowMs) {
                                                myAllStories.filter { it.expiresAtMs > nowMs && !it.archived }
                                            }
                                            val myArchivedStories = remember(myAllStories, nowMs) {
                                                myAllStories.filter { it.expiresAtMs <= nowMs || it.archived }
                                            }
                                            val myPriv = (myPrivateState as? UiState.Success)?.data
                                            ProfileScreen(
                                                profile = myProfile,
                                                isOwnProfile = true,
                                                myPrivate = myPriv,
                                                posts = myPosts,
                                                reels = myReels,
                                                savedPosts = saved,
                                                taggedPosts = myTagged,
                                                highlights = myActiveStories,
                                                activeStories = myActiveStories,
                                                archivedStories = myArchivedStories,
                                                archivedPosts = myArchivedPosts,
                                                currentUserId = myProfile.userId,
                                                likedKeys = likedKeys,
                                                savedPostIds = savedPostIds,
                                                isFollowing = false,
                                                isBlocked = false,
                                                isAdmin = isAdmin,
                                                currentTheme = themeMode,
                                                currentLanguage = language,
                                                onOpenCreatePost = { showCreateMenu = true },
                                                onOpenCreateStory = { showStoryComposer = true },
                                                onOpenReels = { selectedReelId = null; selectedTab = MainTab.REELS },
                                                onOpenReel = { rid -> selectedReelId = rid; selectedTab = MainTab.REELS },
                                                onEditReel = { r -> editingReel = r },
                                                onDeleteReel = vm::deleteReel,
                                                onLikePost = { p -> vm.toggleLike("post", p.id, p.authorId) },
                                                onSavePost = vm::toggleSavePost,
                                                onCommentPost = { p -> commentTarget = CommentTarget("post", p.id, p.authorId) },
                                                onSharePost = { p -> vm.shareItem("post", p.id) },
                                                onArchivePost = { id -> vm.setPostArchived(id, true) },
                                                onRestorePost = { id -> vm.setPostArchived(id, false) },
                                                onDeletePost = vm::deletePost,
                                                onReactStory = { s -> vm.toggleLike("story", s.id, s.authorId) },
                                                onArchiveStory = { id -> vm.setStoryArchived(id, true) },
                                                onRestoreStory = { id -> vm.setStoryArchived(id, false) },
                                                onDeleteStory = vm::deleteStory,
                                                onRecordStoryView = vm::recordStoryView,
                                                observeStoryViews = vm::observeStoryViews,
                                                profilesById = profilesById,
                                                followingIds = followingIds,
                                                observeFollowers = vm::observeFollowers,
                                                observeFollowingForUser = vm::observeFollowingForUser,
                                                onOpenProfile = { uid ->
                                                    if (uid == myProfile.userId) selectedTab = MainTab.PROFILE
                                                    else viewingPeerId = uid
                                                },
                                                onToggleFollowUser = vm::toggleFollow,
                                                onToggleFollow = {},
                                                onToggleBlock = {},
                                                onMessageClick = {},
                                                onReportUser = {},
                                                onEditProfile = vm::updateProfile,
                                                onSavePreferences = { priv, msgPriv, lang, theme, nL, nC, nF, nM ->
                                                    onSetThemeMode(theme)
                                                    onSetLanguage(lang)
                                                    vm.updatePrivacyAndNotifications(priv, msgPriv, lang.code, nL, nC, nF, nM)
                                                },
                                                onOpenAdmin = { showAdmin = true },
                                                onOpenEarnDashboard = { selectedTab = MainTab.EARN },
                                                onSignOut = doSignOut,
                                                onDeleteAccountData = {
                                                    vm.deleteMyProfileData(myProfile.username) { doSignOut() }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showCreateMenu) {
                    CreateMenuPopup(
                        onDismiss = { showCreateMenu = false },
                        onSelectReel = { showReelEditor = true },
                        onSelectPost = { composerTab = 0; showComposer = true },
                        onSelectStory = { showStoryComposer = true },
                        onSelectLive = { showLiveSetup = true }
                    )
                }

                if (showLiveSetup) {
                    LiveStreamSetupDialog(onDismiss = { showLiveSetup = false })
                }

                if (showReelEditor) {
                    ReelEditorFlow(
                        ownerKey = myProfile.userId,
                        isLocalMode = false,
                        onDismiss = { showReelEditor = false },
                        onPublishedCloud = { caption, videoUrl, thumbUrl, tags, visibility, extras, shareStory ->
                            vm.publishReelFull(caption, videoUrl, thumbUrl, tags, visibility, extras, shareStory)
                        }
                    )
                }

                editingReel?.let { target ->
                    EditReelDialog(
                        reel = target,
                        onDismiss = { editingReel = null },
                        onSave = { caption, tags, visibility, location, hideLikes, hideShares, allowDownloads, allowTemplate ->
                            vm.updateReel(
                                reelId = target.id,
                                caption = caption,
                                hashtags = tags,
                                visibility = visibility,
                                location = location,
                                hideLikeCount = hideLikes,
                                hideShareCount = hideShares,
                                allowDownloads = allowDownloads,
                                allowTemplate = allowTemplate
                            )
                        }
                    )
                }

                if (showStoryComposer) {
                    StoryComposerSheet(
                        onDismiss = { showStoryComposer = false },
                        onPublishStory = { caption, mediaUrl, audience, mediaType, sticker, musicTitle, musicArtist, musicUrl, mention, effect, drawData, textColorHex ->
                            vm.createStory(
                                caption = caption,
                                mediaUrl = mediaUrl,
                                audience = audience,
                                mediaType = mediaType,
                                stickerText = sticker,
                                musicTitle = musicTitle,
                                musicArtist = musicArtist,
                                musicAudioUrl = musicUrl,
                                mention = mention,
                                effect = effect,
                                drawData = drawData,
                                textColorHex = textColorHex
                            )
                        },
                        onPublishStoryAwait = vm::createStoryAwait
                    )
                }

                if (showComposer) {
                    CreateContentSheet(
                        initialTab = composerTab,
                        onDismiss = { showComposer = false },
                        onPublishPost = { caption, mediaUrl, tags, visibility, mediaUrls, location, taggedPeople, musicTitle, musicArtist, musicUrl ->
                            vm.createPost(
                                caption = caption,
                                mediaUrl = mediaUrl,
                                hashtags = tags,
                                visibility = visibility,
                                mediaUrls = mediaUrls,
                                location = location,
                                taggedPeople = taggedPeople,
                                musicTitle = musicTitle,
                                musicArtist = musicArtist,
                                musicAudioUrl = musicUrl
                            )
                        },
                        onPublishReel = vm::createReel,
                        onPublishStory = { caption, mediaUrl, audience, mediaType, sticker, musicTitle, musicArtist, musicUrl ->
                            vm.createStory(
                                caption = caption,
                                mediaUrl = mediaUrl,
                                audience = audience,
                                mediaType = mediaType,
                                stickerText = sticker,
                                musicTitle = musicTitle,
                                musicArtist = musicArtist,
                                musicAudioUrl = musicUrl
                            )
                        },
                        onPublishPostAwait = vm::createPostAwait,
                        onPublishStoryAwait = { caption, mediaUrl, audience, mediaType, sticker, musicTitle, musicArtist, musicUrl, clientStoryId ->
                            vm.createStoryAwait(
                                caption = caption,
                                mediaUrl = mediaUrl,
                                audience = audience,
                                mediaType = mediaType,
                                stickerText = sticker,
                                musicTitle = musicTitle,
                                musicArtist = musicArtist,
                                musicAudioUrl = musicUrl,
                                clientStoryId = clientStoryId
                            )
                        }
                    )
                }

                commentTarget?.let { ct ->
                    val comments by remember(ct) { vm.observeComments(ct.targetType, ct.targetId) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    CommentsBottomSheet(
                        comments = comments,
                        onDismiss = { commentTarget = null },
                        onSubmit = { text, parentId ->
                            vm.addComment(ct.targetType, ct.targetId, ct.ownerId, text, parentId)
                        }
                    )
                }

                reportTarget?.let { rt ->
                    ReportBottomSheet(
                        targetLabel = rt.label,
                        onDismiss = { reportTarget = null },
                        onSubmit = { reason, details ->
                            vm.submitReport(rt.targetType, rt.targetId, reason, details)
                            reportTarget = null
                        }
                    )
                }
            }
        }
    }
}
