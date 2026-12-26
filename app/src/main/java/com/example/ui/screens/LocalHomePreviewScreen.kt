package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.auth.AccountSession
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.LaunchedEffect
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.local.ReelDraftStore
import com.example.data.local.SavedReelEntry
import com.example.data.storage.StorageRepository
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.ProfileHighlightsSection
import com.example.ui.components.UserAvatar
import com.example.ui.components.storyRingBrush
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple

/**
 * Distinct 5-tab Home shell shown after Username + Password Login / Create Account.
 * Never issues unauthenticated Firestore queries; keeps zero-trust security rules intact,
 * provides real local media preview (Gallery Photo/Video + Camera Photo/Video),
 * real local profile editing (Name, Bio, Avatar), and one-tap Google Sign-In for live cloud sync.
 */
@Composable
fun LocalHomeScreen(
    session: AccountSession,
    language: AppLanguage,
    themeMode: AppThemeMode,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onUpdateLocalProfile: (fullName: String, bio: String, avatarUri: String) -> Unit,
    onGoogleConnected: () -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isDark = LocalIsDarkTheme.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showNotificationsPanel by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showLiveSetup by remember { mutableStateOf(false) }
    var isReelsFullScreen by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val ownerKey = "local_${session.username}"
    val reelStore = remember(context) { ReelDraftStore(context) }
    var savedReels by remember(ownerKey) { mutableStateOf(reelStore.loadAll(ownerKey, isDraft = false)) }
    var showReelEditor by remember { mutableStateOf(false) }
    var editorInitialVideoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedLocalReelId by remember { mutableStateOf<String?>(null) }

    // Real local media preview state for testing/previewing picked photos before connecting cloud
    var previewMediaUri by remember { mutableStateOf<Uri?>(null) }
    var previewIsVideo by remember { mutableStateOf(false) }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }

    val startGoogleConnect: () -> Unit = {
        authError = null
        isConnecting = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isConnecting = false
                onGoogleConnected()
            },
            onAuthError = { msg ->
                isConnecting = false
                authError = msg
            },
            onAuthCancelled = { isConnecting = false }
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewMediaUri = uri
            previewIsVideo = false
            selectedTab = 0
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            editorInitialVideoUri = uri
            showReelEditor = true
        }
    }

    val cameraPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        if (saved && pendingCameraPhotoUri != null) {
            previewMediaUri = pendingCameraPhotoUri
            previewIsVideo = false
            selectedTab = 0
        }
    }

    val cameraVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { saved ->
        if (saved && pendingCameraVideoUri != null) {
            editorInitialVideoUri = pendingCameraVideoUri
            showReelEditor = true
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateLocalProfile(session.fullName, session.bio, uri.toString())
        }
    }

    val launchCameraPhoto: () -> Unit = {
        val uri = StorageRepository.createCameraPhotoUri(context)
        pendingCameraPhotoUri = uri
        runCatching { cameraPhotoLauncher.launch(uri) }
    }

    val launchCameraVideo: () -> Unit = {
        val uri = StorageRepository.createCameraVideoUri(context)
        pendingCameraVideoUri = uri
        runCatching { cameraVideoLauncher.launch(uri) }
    }

    val switchTab: (Int) -> Unit = { idx ->
        selectedTab = idx
        showNotificationsPanel = false
        isReelsFullScreen = false
    }

    if (isReelsFullScreen) {
        BackHandler { isReelsFullScreen = false }
    }
    if (showNotificationsPanel) {
        BackHandler { showNotificationsPanel = false }
    }

    val barIsDark = isDark || selectedTab == 1
    val barBg = if (selectedTab == 1) Color.Black else if (isDark) MaterialTheme.colorScheme.surface else Color.White
    val barIconColor = if (barIsDark) Color.White else Color(0xFF0E1210)
    val barDivider = if (barIsDark) Color(0xFF1F2421) else Color(0xFFECEEF2)
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White

    val tabMeta = listOf(
        Triple(strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
        Triple(strings.navReels, Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircleOutline),
        Triple(strings.navMessages, Icons.AutoMirrored.Rounded.Send, Icons.AutoMirrored.Outlined.Send),
        Triple(strings.navExplore, Icons.Rounded.Search, Icons.Outlined.Search),
        Triple("Earn", Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium),
        Triple(strings.navProfile, Icons.Rounded.Home, Icons.Outlined.Home)
    )
    val tabTags = listOf("local_nav_home", "local_nav_reels", "local_nav_messages", "local_nav_explore", "local_nav_earn", "local_nav_profile")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = if (selectedTab == 1 && !showNotificationsPanel) Color.Black else pageBg,
            bottomBar = {
                if (!useRail && !showNotificationsPanel && !isReelsFullScreen && selectedTab != 4) {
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
                            tabMeta.forEachIndexed { idx, (label, filled, outlined) ->
                                val selected = selectedTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { switchTab(idx) }
                                        .testTag(tabTags[idx]),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (idx == 5) {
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
                                                imageUrl = session.avatarUri,
                                                displayName = session.fullName,
                                                size = 26.dp
                                            )
                                        }
                                    } else {
                                        val iconTint = when {
                                            idx == 4 && selected -> SaffronPrimary
                                            idx == 4 -> SaffronPrimary.copy(alpha = 0.8f)
                                            selected -> barIconColor
                                            else -> barIconColor.copy(alpha = 0.7f)
                                        }
                                        Icon(
                                            imageVector = if (selected) filled else outlined,
                                            contentDescription = label,
                                            tint = iconTint,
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
                if (useRail && !showNotificationsPanel && !isReelsFullScreen && selectedTab != 4) {
                    NavigationRail(
                        containerColor = barBg,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(Modifier.height(12.dp))
                        BrandLogoMark(size = 36.dp)
                        Spacer(Modifier.height(16.dp))
                        tabMeta.forEachIndexed { idx, (label, filled, outlined) ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { switchTab(idx) },
                                icon = {
                                    if (idx == 5) {
                                        UserAvatar(
                                            imageUrl = session.avatarUri,
                                            displayName = session.fullName,
                                            size = 26.dp,
                                            showStoryRing = selected
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (selected) filled else outlined,
                                            contentDescription = label,
                                            tint = if (idx == 4) SaffronPrimary else if (selected) barIconColor else barIconColor.copy(alpha = 0.65f)
                                        )
                                    }
                                },
                                label = { Text(label, color = barIconColor) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showNotificationsPanel) {
                        LocalNotificationsPane(
                            onBack = { showNotificationsPanel = false },
                            isConnecting = isConnecting,
                            authError = authError,
                            onConnectGoogle = startGoogleConnect
                        )
                    } else {
                        when (selectedTab) {
                            0 -> LocalHomeFeedPane(
                                session = session,
                                previewUri = if (!previewIsVideo) previewMediaUri else null,
                                onOpenCreateMenu = { showCreateMenu = true },
                                onOpenNotifications = { showNotificationsPanel = true },
                                onClearPreview = { previewMediaUri = null }
                            )
                            1 -> LocalReelsPane(
                                savedReels = savedReels,
                                initialReelId = selectedLocalReelId,
                                isFullScreen = isReelsFullScreen,
                                onToggleFullScreen = { isReelsFullScreen = !isReelsFullScreen },
                                onOpenReelEditor = {
                                    editorInitialVideoUri = null
                                    showReelEditor = true
                                },
                                onRecordVideo = launchCameraVideo,
                                onDeleteReel = { id ->
                                    savedReels = reelStore.deleteEntry(ownerKey, isDraft = false, id = id)
                                },
                                onToggleLike = { entry ->
                                    val bumped = entry.copy(likesCount = if (entry.likesCount > 0L) entry.likesCount - 1L else 1L)
                                    savedReels = reelStore.updateMetadata(ownerKey, isDraft = false, bumped)
                                },
                                onRecordView = { entry ->
                                    savedReels = reelStore.updateMetadata(ownerKey, isDraft = false, entry.copy(viewsCount = entry.viewsCount + 1L))
                                }
                            )
                            2 -> LocalMessagesPane(session = session)
                            3 -> LocalExplorePane()
                            4 -> LocalEarnLockedPane(
                                session = session,
                                onBack = { switchTab(0) },
                                onOpenCreate = { showCreateMenu = true }
                            )
                            5 -> LocalProfilePane(
                                session = session,
                                savedReels = savedReels,
                                language = language,
                                themeMode = themeMode,
                                isConnecting = isConnecting,
                                authError = authError,
                                onPickAvatar = {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onSelectLanguage = onSelectLanguage,
                                onSelectThemeMode = onSelectThemeMode,
                                onUpdateProfile = onUpdateLocalProfile,
                                onOpenUploadVideo = {
                                    editorInitialVideoUri = null
                                    showReelEditor = true
                                },
                                onOpenUploadPhoto = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onOpenReel = { id ->
                                    selectedLocalReelId = id
                                    switchTab(1)
                                },
                                onDeleteReel = { id ->
                                    savedReels = reelStore.deleteEntry(ownerKey, isDraft = false, id = id)
                                },
                                onConnectGoogle = startGoogleConnect,
                                onLogout = onLogout
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateMenu) {
        CreateMenuPopup(
            onDismiss = { showCreateMenu = false },
            onSelectReel = {
                editorInitialVideoUri = null
                showReelEditor = true
            },
            onSelectPost = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectStory = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectLive = {
                showLiveSetup = true
            }
        )
    }

    if (showReelEditor) {
        ReelEditorFlow(
            ownerKey = ownerKey,
            isLocalMode = true,
            initialVideoUri = editorInitialVideoUri,
            onDismiss = {
                showReelEditor = false
                editorInitialVideoUri = null
            },
            onSavedLocalReel = { entry ->
                savedReels = reelStore.loadAll(ownerKey, isDraft = false)
                selectedLocalReelId = entry.id
                switchTab(1)
            }
        )
    }

    if (showLiveSetup) {
        LiveStreamSetupDialog(onDismiss = { showLiveSetup = false })
    }
}

@Composable
private fun LocalHomeFeedPane(
    session: AccountSession,
    previewUri: Uri?,
    onOpenCreateMenu: () -> Unit,
    onOpenNotifications: () -> Unit,
    onClearPreview: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        // Instagram-style centered header: '+' left | "Indian" Black + "Instagram" Pink-Purple Gradient | Heart right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenCreateMenu, modifier = Modifier.testTag("local_home_add_button")) {
                Icon(Icons.Rounded.Add, contentDescription = strings.createPost, tint = onBg, modifier = Modifier.size(28.dp))
            }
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
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp, letterSpacing = (-0.5).sp)
            )
            IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("local_home_notif_button")) {
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = strings.notifications, tint = onBg, modifier = Modifier.size(26.dp))
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2))

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Stories Row ("Your story" first with Gradient Ring & Plus badge)
                item(key = "local_stories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "your_story") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(74.dp).clickable(onClick = onOpenCreateMenu)
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    UserAvatar(
                                        imageUrl = session.avatarUri,
                                        displayName = session.fullName,
                                        size = 64.dp,
                                        showStoryRing = true
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(onBg)
                                            .border(2.dp, pageBg, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = strings.addStory, tint = pageBg, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(strings.addStory, style = MaterialTheme.typography.labelSmall, color = onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFF0F1F5))
                }

                // Local picked photo preview card (only visible when user picked a photo)
                if (previewUri != null) {
                    item(key = "local_photo_preview") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Selected Photo Preview", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    TextButton(onClick = onClearPreview) { Text("Clear") }
                                }
                                AsyncImage(
                                    model = previewUri,
                                    contentDescription = "Selected photo preview",
                                    modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                // Clean Home Empty Feed Banner (no Create & Upload or Connect Google cards!)
                item(key = "home_studio_banner") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_feed_1797761944171),
                            contentDescription = "Indian Instagram feed",
                            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            "${strings.welcomeBackTitle}, ${session.fullName} (@${session.username})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = onBg
                        )
                        Text(
                            "Tap '+' above to create a Reel, Post, Story, or Live Setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalReelsPane(
    savedReels: List<SavedReelEntry>,
    initialReelId: String?,
    isFullScreen: Boolean,
    onToggleFullScreen: () -> Unit,
    onOpenReelEditor: () -> Unit,
    onRecordVideo: () -> Unit,
    onDeleteReel: (String) -> Unit,
    onToggleLike: (SavedReelEntry) -> Unit,
    onRecordView: (SavedReelEntry) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (savedReels.isNotEmpty()) {
            val pagerState = rememberPagerState(pageCount = { savedReels.size })
            LaunchedEffect(initialReelId, savedReels) {
                if (!initialReelId.isNullOrBlank()) {
                    val idx = savedReels.indexOfFirst { it.id == initialReelId }
                    if (idx >= 0) pagerState.scrollToPage(idx)
                }
            }
            VerticalPager(
                state = pagerState,
                key = { idx -> savedReels[idx].id },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = savedReels[page]
                val isActive = pagerState.currentPage == page
                var isPlaying by remember(reel.id) { mutableStateOf(true) }
                var videoViewRef by remember(reel.id) { mutableStateOf<VideoView?>(null) }

                LaunchedEffect(isActive, reel.id) {
                    if (isActive) {
                        kotlinx.coroutines.delay(1500L)
                        onRecordView(reel)
                    }
                }
                LaunchedEffect(isActive, isPlaying, videoViewRef) {
                    runCatching {
                        if (isActive && isPlaying) videoViewRef?.start() else videoViewRef?.pause()
                    }
                }
                DisposableEffect(reel.id) {
                    onDispose {
                        runCatching { videoViewRef?.stopPlayback() }
                        videoViewRef = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val videoFile = reel.videoFile
                    if (videoFile != null) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.fromFile(videoFile))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        if (reel.trimStartMs > 0L) seekTo(reel.trimStartMs.toInt())
                                        if (isActive && isPlaying) start()
                                    }
                                    videoViewRef = this
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    isPlaying = !isPlaying
                                    runCatching {
                                        if (isPlaying) videoViewRef?.start() else videoViewRef?.pause()
                                    }
                                }
                        )
                    }
                    if (!isPlaying) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.Center)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.padding(14.dp).size(36.dp))
                        }
                    }
                    if (reel.overlayText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp, start = 24.dp, end = 24.dp)
                        ) {
                            Text(reel.overlayText, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.padding(10.dp))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))))
                            .padding(start = 14.dp, end = 6.dp, bottom = 18.dp, top = 28.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(14.dp))
                                Text(reel.audioTitle.ifBlank { "Original audio" }, color = Color.White, style = MaterialTheme.typography.labelSmall)
                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                                Text("${reel.viewsCount}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            if (reel.stickerText.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(50), color = StoryPink) {
                                    Text(reel.stickerText, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                            }
                            if (reel.caption.isNotBlank()) {
                                Text(reel.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                            }
                            if (reel.hashtags.isNotBlank()) {
                                Text(reel.hashtags, color = Color(0xFFFDE047), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { onToggleLike(reel) }) {
                                Icon(
                                    if (reel.likesCount > 0L) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = if (reel.likesCount > 0L) Color(0xFFFF2D55) else Color.White
                                )
                            }
                            if (!reel.hideLikeCount) {
                                Text("${reel.likesCount}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { shareReelExternal(context, null, reel.caption, "") }) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Share", tint = Color.White)
                            }
                            IconButton(onClick = { onDeleteReel(reel.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Reel", tint = Color(0xFFFCA5A5))
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 420.dp)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
                Text(strings.navReels, color = Color.White, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Upload & edit Reels permanently on your Profile with Music, Trim, Text, Voiceover, Cover & Drafts.",
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenReelEditor,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                        modifier = Modifier.weight(1f).testTag("local_reels_pick_video_button")
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Reel", color = Color.White, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRecordVideo,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera", color = Color.White, maxLines = 1)
                    }
                }
            }
        }

        // Top Reels Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenReelEditor) {
                Icon(Icons.Rounded.Add, contentDescription = strings.createReel, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(strings.navReels, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                Text(strings.friendsTab, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onToggleFullScreen) {
                Icon(
                    imageVector = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = if (isFullScreen) "Exit full screen" else "Full screen",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun LocalMessagesPane(
    session: AccountSession
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    var search by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = session.username,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    brush = Brush.linearGradient(listOf(ChatBlue, ChatPurple, ChatPink))
                )
            )
            Text(strings.navMessages, style = MaterialTheme.typography.labelLarge, color = onBg.copy(alpha = 0.65f))
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("local_messages_search")
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2))
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ChatBlue, ChatPurple, ChatPink))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Text("Messages Inbox", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = onBg)
                Text(
                    "Your conversations, Notes & Online Friends appear here when active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onBg.copy(alpha = 0.68f)
                )
            }
        }
    }
}

@Composable
private fun LocalExplorePane() {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    var query by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(strings.navExplore, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = onBg)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("local_explore_search")
            )
        }
        HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2))
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(SaffronPrimary, StoryPink, EmeraldBright))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Text("Explore & Search", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = onBg)
                Text(
                    "Sign in with Google to search all real registered accounts globally by username or display name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onBg.copy(alpha = 0.68f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LocalEarnLockedPane(
    session: AccountSession,
    onBack: () -> Unit,
    onOpenCreate: () -> Unit
) {
    val previewProfile = remember(session) {
        com.example.data.model.UserProfile(
            userId = "local_${session.username}",
            username = session.username,
            displayName = session.fullName.ifBlank { session.username },
            avatarUrl = session.avatarUri,
            followersCount = 0L,
            monetizationActive = false
        )
    }
    EarnDashboardScreen(
        myProfile = previewProfile,
        validViews90d = 0L,
        myApplication = null,
        productsState = com.example.data.model.UiState.Success(emptyList()),
        isBusy = false,
        onBack = onBack,
        onApplyMonetization = {},
        onOpenAddContent = onOpenCreate,
        onBuyInquiry = {},
        onCreateProduct = { _, _, _, _, _ -> },
        onShareProduct = {},
        onDeleteProduct = {}
    )
}

@Composable
private fun LocalProfilePane(
    session: AccountSession,
    savedReels: List<SavedReelEntry>,
    language: AppLanguage,
    themeMode: AppThemeMode,
    isConnecting: Boolean,
    authError: String?,
    onPickAvatar: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onUpdateProfile: (fullName: String, bio: String, avatarUri: String) -> Unit,
    onOpenUploadVideo: () -> Unit,
    onOpenUploadPhoto: () -> Unit,
    onOpenReel: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onConnectGoogle: () -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val softBtnBg = if (isDark) Color(0xFF1E2328) else Color(0xFFF0F2F5)
    val hairline = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2)

    var selectedGridTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        // Screenshot 4 Profile Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenUploadPhoto) {
                Icon(Icons.Rounded.Add, contentDescription = strings.createPost, tint = onBg, modifier = Modifier.size(28.dp))
            }
            Text(
                text = session.username,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
                color = onBg
            )
            IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("local_profile_settings_button")) {
                Icon(Icons.Rounded.Menu, contentDescription = strings.settings, tint = onBg, modifier = Modifier.size(26.dp))
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item(key = "header") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                UserAvatar(
                                    imageUrl = session.avatarUri,
                                    displayName = session.fullName,
                                    size = 86.dp,
                                    showStoryRing = true,
                                    onClick = onPickAvatar
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(onBg)
                                        .border(2.dp, pageBg, CircleShape)
                                        .clickable(onClick = onPickAvatar),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Change profile photo", tint = pageBg, modifier = Modifier.size(14.dp))
                                }
                            }
                            Spacer(Modifier.width(20.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(session.fullName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = onBg)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    LocalStat("${savedReels.size}", strings.reels.lowercase(), onBg, muted)
                                    LocalStat("0", strings.followers.lowercase(), onBg, muted)
                                    LocalStat("0", strings.following.lowercase(), onBg, muted)
                                }
                            }
                        }

                        if (session.bio.isNotBlank()) {
                            Text(session.bio, style = MaterialTheme.typography.bodyMedium, color = onBg)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = softBtnBg,
                                modifier = Modifier.weight(1f).testTag("local_edit_profile_button")
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(strings.editProfile, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = onBg)
                                }
                            }
                            Surface(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Check out ${session.fullName} (@${session.username}) on Indian Instagram!")
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, strings.shareProfile)) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = softBtnBg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(strings.shareProfile, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = onBg)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenUploadPhoto, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Photo")
                            }
                            Button(
                                onClick = onOpenUploadVideo,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Video", color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }

                // Instagram-style Persistent Story Highlights Strip (+ New + saved circular highlights)
                item(key = "story_highlights") {
                    ProfileHighlightsSection(
                        ownerKey = "local_${session.username}",
                        isOwnProfile = true,
                        onBg = onBg,
                        muted = muted
                    )
                }

                // 4-icon grid tab bar
                item(key = "grid_tabs") {
                    val icons = listOf(
                        Icons.Rounded.GridOn to strings.posts,
                        Icons.Outlined.VideoLibrary to strings.reels,
                        Icons.Outlined.BookmarkBorder to strings.saved,
                        Icons.Outlined.AccountBox to strings.tagged
                    )
                    Column {
                        HorizontalDivider(thickness = 0.6.dp, color = hairline)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            icons.forEachIndexed { idx, (icon, label) ->
                                val active = selectedGridTab == idx
                                Column(
                                    modifier = Modifier.weight(1f).clickable { selectedGridTab = idx },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(icon, contentDescription = label, tint = if (active) onBg else muted, modifier = Modifier.padding(vertical = 12.dp).size(24.dp))
                                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (active) onBg else Color.Transparent))
                                }
                            }
                        }
                    }
                }

                item(key = "grid_empty_state") {
                    if (selectedGridTab == 1 && savedReels.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            savedReels.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    rowItems.forEach { reel ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(9f / 16f)
                                                .background(Color(0xFF18181B))
                                                .clickable { onOpenReel(reel.id) }
                                        ) {
                                            val cov = reel.coverFile
                                            if (cov != null) {
                                                AsyncImage(
                                                    model = cov,
                                                    contentDescription = reel.caption,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Brush.verticalGradient(listOf(StoryPurple, ChatPink)))
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteReel(reel.id) },
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete Reel",
                                                    tint = Color(0xFFFCA5A5),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                                    .padding(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                Text("${reel.viewsCount}", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        val (emptyIcon, emptyTitle, emptySubtitle) = when (selectedGridTab) {
                            1 -> Triple(Icons.Outlined.VideoLibrary, "No Reels yet", "Tap Upload Video above to share your first reel.")
                            2 -> Triple(Icons.Outlined.BookmarkBorder, "No Saved posts", "Posts you save will show up here.")
                            3 -> Triple(Icons.Outlined.AccountBox, "Photos of you", "When people tag you in photos, they will appear here.")
                            else -> Triple(Icons.Rounded.PhotoLibrary, "Share Photos", "When you share photos, they will appear on your profile.")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 42.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .border(1.4.dp, onBg.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(emptyIcon, contentDescription = null, tint = onBg, modifier = Modifier.size(28.dp))
                            }
                            Text(
                                text = emptyTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = onBg
                            )
                            Text(
                                text = emptySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(session.fullName) }
        var bio by remember { mutableStateOf(session.bio) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UserAvatar(session.avatarUri, name.ifBlank { session.fullName }, size = 56.dp, showStoryRing = true)
                        OutlinedButton(onClick = onPickAvatar, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Photo")
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text(strings.displayNameLabel) }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(280) }, label = { Text(strings.bioLabel) }, maxLines = 4)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(name.trim().ifBlank { session.fullName }, bio.trim(), session.avatarUri)
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(strings.settings) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(strings.themeMode, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AppThemeMode.LIGHT to strings.light, AppThemeMode.DARK to strings.dark, AppThemeMode.SYSTEM to strings.system).forEach { (m, label) ->
                            FilterChip(selected = themeMode == m, onClick = { onSelectThemeMode(m) }, label = { Text(label) })
                        }
                    }
                    Text(strings.language, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(selected = language == l, onClick = { onSelectLanguage(l) }, label = { Text(l.nativeName) })
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsDialog = false
                            onLogout()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("local_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOut)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun LocalNotificationsPane(
    onBack: () -> Unit,
    isConnecting: Boolean,
    authError: String?,
    onConnectGoogle: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(strings.notifications, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        }
        HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFECEEF2))
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = StoryPink, modifier = Modifier.size(48.dp))
                Text(strings.noNotificationsYet, style = MaterialTheme.typography.titleMedium)
                CloudConnectGradientCard(
                    title = "Live Activity Alerts",
                    body = "Likes, comments, replies, follows, and messages will appear here in real time after connecting Google Sign-In.",
                    buttonLabel = strings.connectGoogleButton,
                    isConnecting = isConnecting,
                    authError = authError,
                    onConnect = onConnectGoogle
                )
            }
        }
    }
}

@Composable
private fun CloudConnectGradientCard(
    title: String,
    body: String,
    buttonLabel: String,
    isConnecting: Boolean,
    authError: String?,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(SaffronPrimary, StoryPink, EmeraldBright)))
            .padding(2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = SaffronPrimary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (authError != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Button(
                onClick = onConnect,
                enabled = !isConnecting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_connect_google_button")
            ) {
                if (isConnecting) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Text(buttonLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
            }
        }
    }
}

@Composable
private fun LocalStat(count: String, label: String, onBg: Color, muted: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(count, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = onBg)
        Text(label, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}
