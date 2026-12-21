package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.conversationIdFor
import com.example.data.firestore.formatRelativeTime
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserNote
import com.example.data.model.UserProfile
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatIndigo
import com.example.ui.theme.ChatMagenta
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.ChatViolet
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.OnlineGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val ChatQuickEmojis = listOf(
    "😍", "❤️", "😂", "🔥", "🙏", "🇮🇳",
    "✨", "😎", "🥳", "👍", "💯", "🙌",
    "😊", "🥰", "🤩", "👏", "🎉", "💐",
    "🌟", "💫", "😢", "🤝", "🎵", "📸"
)

private val OutgoingBubbleGradients = listOf(
    listOf(Color(0xFFC026D3), Color(0xFF9333EA)),
    listOf(Color(0xFFA855F7), Color(0xFFEC4899)),
    listOf(Color(0xFF7C3AED), Color(0xFF4F46E5)),
    listOf(Color(0xFF6366F1), Color(0xFF3B82F6))
)

@Composable
fun MessagesScreen(
    myUserId: String,
    conversationsState: UiState<List<Conversation>>,
    profilesById: Map<String, UserProfile>,
    notesState: UiState<List<UserNote>> = UiState.Success(emptyList()),
    showMyActivityStatus: Boolean = true,
    onToggleActivityStatus: (Boolean) -> Unit = {},
    onPublishNote: (text: String, emoji: String, songTitle: String, songArtist: String, songAudioUrl: String) -> Unit = { _, _, _, _, _ -> },
    onDeleteNote: () -> Unit = {},
    activePeerId: String?,
    onSelectPeer: (String?) -> Unit,
    observeMessages: (conversationId: String) -> Flow<List<ChatMessage>>,
    onSendMessage: (peerId: String, text: String, imageUrl: String) -> Unit,
    onMarkRead: (conversationId: String, messageId: String) -> Unit,
    onReportPeer: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val softSurface = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFF3F4F8)

    if (activePeerId != null) {
        val convId = conversationIdFor(myUserId, activePeerId)
        val peer = profilesById[activePeerId]
        val messages by remember(convId) { observeMessages(convId) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        ChatDetailPane(
            myUserId = myUserId,
            conversationId = convId,
            peer = peer,
            peerId = activePeerId,
            messages = messages,
            onBack = { onSelectPeer(null) },
            onSend = { text, img -> onSendMessage(activePeerId, text, img) },
            onMarkRead = onMarkRead,
            onReport = { onReportPeer(activePeerId) }
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var showOnlineSheet by remember { mutableStateOf(false) }
    var showNoteComposer by remember { mutableStateOf(false) }
    var viewingNote by remember { mutableStateOf<UserNote?>(null) }

    val myProfile = profilesById[myUserId]
    val allOtherProfiles = remember(profilesById, myUserId) {
        profilesById.values.filter { it.userId != myUserId && !it.suspended }
    }
    val onlineFriends = remember(allOtherProfiles) {
        allOtherProfiles.filter { presenceFor(it).isOnline }
    }
    val recentFriends = remember(allOtherProfiles) {
        allOtherProfiles.filter { !presenceFor(it).isOnline }
            .sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
    }

    val allActiveNotes = (notesState as? UiState.Success)?.data ?: emptyList()
    val myNote = remember(allActiveNotes, myUserId) {
        allActiveNotes.firstOrNull { it.userId == myUserId }
    }
    val friendNotes = remember(allActiveNotes, myUserId) {
        allActiveNotes.filter { it.userId != myUserId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.messages,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    brush = Brush.linearGradient(listOf(ChatPurple, ChatPink, ChatBlue))
                )
            )
            Surface(
                onClick = { showOnlineSheet = true },
                shape = RoundedCornerShape(50),
                color = if (onlineFriends.isNotEmpty()) OnlineGreen.copy(alpha = 0.14f) else softSurface,
                modifier = Modifier.testTag("online_friends_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (showMyActivityStatus) OnlineGreen else muted)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (onlineFriends.isNotEmpty()) "${onlineFriends.size} Online" else if (showMyActivityStatus) "0 Online" else "Hidden",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = onBg
                    )
                }
            }
        }

        // Search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(softSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = strings.searchPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = onBg),
                    cursorBrush = SolidColor(ChatPurple),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { searchQuery = "" }
                )
            }
        }

        // Instagram Notes + Online Friends Real-Time Tray
        NotesAndOnlineStrip(
            myProfile = myProfile,
            myNote = myNote,
            friendNotes = if (searchQuery.isBlank()) friendNotes else friendNotes.filter {
                it.displayName.contains(searchQuery, ignoreCase = true) ||
                    it.username.contains(searchQuery, ignoreCase = true) ||
                    it.text.contains(searchQuery, ignoreCase = true) ||
                    it.songTitle.contains(searchQuery, ignoreCase = true)
            },
            onlineFriends = if (searchQuery.isBlank()) onlineFriends else onlineFriends.filter {
                it.displayName.contains(searchQuery, ignoreCase = true) ||
                    it.username.contains(searchQuery, ignoreCase = true)
            },
            profilesById = profilesById,
            onClickMyNote = {
                if (myNote != null) viewingNote = myNote else showNoteComposer = true
            },
            onClickFriendNote = { viewingNote = it },
            onClickOnlinePeer = { onSelectPeer(it) }
        )

        HorizontalDivider(thickness = 0.6.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFF0F1F5))

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (conversationsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.loading, color = muted)
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(conversationsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filteredConvs = conversationsState.data.filter { conv ->
                        if (searchQuery.isBlank()) true
                        else {
                            val pid = conv.participantIds.firstOrNull { it != myUserId } ?: return@filter false
                            val p = profilesById[pid]
                            (p?.displayName?.contains(searchQuery, ignoreCase = true) == true) ||
                                (p?.username?.contains(searchQuery, ignoreCase = true) == true) ||
                                conv.lastMessage.contains(searchQuery, ignoreCase = true)
                        }
                    }
                    if (filteredConvs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(ChatPurple, ChatPink, ChatBlue))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(30.dp), tint = Color.White)
                            }
                            Text(
                                text = strings.noMessagesYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = muted
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            items(filteredConvs, key = { it.id }) { conv ->
                                val peerId = conv.participantIds.firstOrNull { it != myUserId } ?: return@items
                                val peer = profilesById[peerId]
                                val peerPresence = presenceFor(peer)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectPeer(peerId) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        UserAvatar(
                                            imageUrl = peer?.avatarUrl.orEmpty(),
                                            displayName = peer?.displayName ?: "Creator",
                                            size = 54.dp
                                        )
                                        if (peerPresence.isOnline) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(OnlineGreen)
                                                    .border(2.dp, pageBg, CircleShape)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = peer?.displayName ?: "Creator",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = onBg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatMessagePreview(conv.lastMessage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val ts = conv.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (peerPresence.isOnline) "Active now" else formatRelativeTime(ts),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (peerPresence.isOnline) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (peerPresence.isOnline) OnlineGreen else muted
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (peerPresence.isOnline) OnlineGreen else ChatPurple)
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

    if (showOnlineSheet) {
        OnlineFriendsSheet(
            onlineFriends = onlineFriends,
            recentFriends = recentFriends,
            showMyActivityStatus = showMyActivityStatus,
            onToggleMyActivityStatus = onToggleActivityStatus,
            onSelectFriend = { onSelectPeer(it) },
            onDismiss = { showOnlineSheet = false }
        )
    }

    if (showNoteComposer) {
        NoteComposerSheet(
            existingNote = myNote,
            onDismiss = { showNoteComposer = false },
            onPublish = onPublishNote,
            onDelete = onDeleteNote
        )
    }

    viewingNote?.let { activeNote ->
        val noteOwnerProfile = profilesById[activeNote.userId]
        NoteViewerSheet(
            note = activeNote,
            isOwnNote = activeNote.userId == myUserId,
            presence = presenceFor(noteOwnerProfile),
            onDismiss = { viewingNote = null },
            onEditOwnNote = { showNoteComposer = true },
            onDeleteOwnNote = onDeleteNote,
            onReply = { replyText ->
                val summary = listOf(activeNote.emoji, activeNote.text, activeNote.songTitle.takeIf { it.isNotBlank() }?.let { "🎵 $it" }.orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .take(80)
                onSendMessage(activeNote.userId, "[note_reply] \"$summary\"\n$replyText", "")
                onSelectPeer(activeNote.userId)
            }
        )
    }
}

private fun formatMessagePreview(raw: String): String = when {
    raw.startsWith("[voice:") -> "Voice message"
    raw.startsWith("[video]") -> "Video message"
    raw.startsWith("[note_reply]") -> "Replied to your note"
    else -> raw
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatDetailPane(
    myUserId: String,
    conversationId: String,
    peer: UserProfile?,
    peerId: String,
    messages: List<ChatMessage>,
    onBack: () -> Unit,
    onSend: (text: String, imageUrl: String) -> Unit,
    onMarkRead: (conversationId: String, messageId: String) -> Unit,
    onReport: () -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val incomingBg = if (isDark) Color(0xFF23282E) else Color(0xFFF1F2F6)
    val pillBg = if (isDark) Color(0xFF1E2228) else Color(0xFFF2F3F7)

    var draft by remember { mutableStateOf("") }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var attachmentImageUrl by remember { mutableStateOf("") }
    var attachmentVideoUrl by remember { mutableStateOf("") }
    var localPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var localPreviewIsVideo by remember { mutableStateOf(false) }
    var chatUploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }
    val storageRepo = remember(context) { StorageRepository(context.applicationContext) }
    val chatScope = rememberCoroutineScope()

    // Voice recording & playback state
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var currentRecordingPath by remember { mutableStateOf<String?>(null) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    val localVoiceFiles = remember { mutableStateMapOf<String, String>() }
    var playingVoiceKey by remember { mutableStateOf<String?>(null) }
    var voicePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val listState = rememberLazyListState()

    val startRecording: () -> Unit = {
        runCatching {
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorderRef = mr
            currentRecordingPath = outFile.absolutePath
            recordSeconds = 0
            isRecording = true
        }
    }

    val stopAndSendRecording: () -> Unit = {
        val durationSec = recordSeconds.coerceAtLeast(1)
        val path = currentRecordingPath
        runCatching {
            recorderRef?.stop()
            recorderRef?.release()
        }
        recorderRef = null
        isRecording = false
        val formatted = String.format(Locale.US, "0:%02d", durationSec.coerceAtMost(59))
        val tag = "[voice:$formatted]"
        if (path != null) {
            localVoiceFiles[tag] = path
        }
        onSend(tag, "")
        recordSeconds = 0
    }

    val cancelRecording: () -> Unit = {
        runCatching {
            recorderRef?.stop()
            recorderRef?.release()
        }
        recorderRef = null
        isRecording = false
        recordSeconds = 0
        currentRecordingPath?.let { runCatching { File(it).delete() } }
        currentRecordingPath = null
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000)
            recordSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorderRef?.release() }
            runCatching { voicePlayer?.release() }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            localPreviewUri = uri
            localPreviewIsVideo = mime.startsWith("video/")
            chatUploadState = UploadProgressState.Idle
            showAttachSheet = true
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            showAttachSheet = true
        }
    }

    LaunchedEffect(messages.size) {
        messages.filter { it.senderId != myUserId && !it.read && it.id.isNotBlank() }.forEach { msg ->
            onMarkRead(conversationId, msg.id)
        }
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val lastMineReadIndex = remember(messages, myUserId) {
        messages.indexOfLast { it.senderId == myUserId && it.read }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        // Screenshot 3 Chat Top Header: Back, Avatar w/ green dot, Gradient Name + Active status, actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = onBg)
            }
            val headerPresence = presenceFor(peer)
            Box(contentAlignment = Alignment.BottomEnd) {
                UserAvatar(peer?.avatarUrl.orEmpty(), peer?.displayName ?: "Creator", size = 40.dp)
                if (headerPresence.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(OnlineGreen)
                            .border(2.dp, pageBg, CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = peer?.displayName ?: "Creator",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        brush = Brush.linearGradient(listOf(ChatBlue, ChatViolet, ChatPink))
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (headerPresence.label.isNotBlank()) "${headerPresence.label} · @${peer?.username ?: peerId.take(6)}" else "@${peer?.username ?: peerId.take(6)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (headerPresence.isOnline) OnlineGreen else muted,
                    maxLines = 1
                )
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Rounded.Flag, contentDescription = strings.report, tint = muted)
            }
        }
        HorizontalDivider(thickness = 0.7.dp, color = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFF0F1F5))

        // Message Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(pageBg),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                val isMine = msg.senderId == myUserId
                val isVoice = msg.text.startsWith("[voice:")
                val isVideo = msg.text.startsWith("[video]")
                val videoUrl = if (isVideo) msg.text.removePrefix("[video]").trim() else ""
                val voiceDuration = if (isVoice) {
                    msg.text.removePrefix("[voice:").removeSuffix("]").ifBlank { "0:03" }
                } else ""
                val gradientColors = OutgoingBubbleGradients[idx % OutgoingBubbleGradients.size]

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (!isMine) {
                            UserAvatar(peer?.avatarUrl.orEmpty(), peer?.displayName ?: "C", size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                        }

                        val bubbleShape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (isMine) 20.dp else 6.dp,
                            bottomEnd = if (isMine) 6.dp else 20.dp
                        )

                        Box(
                            modifier = Modifier
                                .widthIn(max = 276.dp)
                                .clip(bubbleShape)
                                .then(
                                    if (isMine) Modifier.background(Brush.linearGradient(gradientColors))
                                    else Modifier.background(incomingBg)
                                )
                                .padding(horizontal = if (isMine || !msg.imageUrl.startsWith("https://")) 14.dp else 6.dp, vertical = 9.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (msg.imageUrl.startsWith("https://")) {
                                    AsyncImage(
                                        model = msg.imageUrl,
                                        contentDescription = "Shared chat image",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.Black.copy(alpha = 0.08f)),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                if (isVideo && videoUrl.startsWith("https://")) {
                                    ChatVideoBubble(videoUrl = videoUrl, isMine = isMine)
                                } else if (isVoice) {
                                    val filePath = localVoiceFiles[msg.text]
                                    val isThisPlaying = playingVoiceKey == msg.id
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.clickable {
                                            if (filePath != null && File(filePath).exists()) {
                                                if (isThisPlaying) {
                                                    runCatching { voicePlayer?.stop(); voicePlayer?.release() }
                                                    voicePlayer = null
                                                    playingVoiceKey = null
                                                } else {
                                                    runCatching {
                                                        voicePlayer?.release()
                                                        val mp = MediaPlayer().apply {
                                                            setDataSource(filePath)
                                                            prepare()
                                                            start()
                                                            setOnCompletionListener {
                                                                playingVoiceKey = null
                                                                release()
                                                            }
                                                        }
                                                        voicePlayer = mp
                                                        playingVoiceKey = msg.id
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isMine) Color.White.copy(alpha = 0.25f) else ChatPurple),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isThisPlaying) "Pause voice" else "Play voice",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = if (isMine) Color.White else ChatPurple,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = voiceDuration,
                                            color = if (isMine) Color.White else onBg,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                } else if (msg.text.startsWith("[note_reply]")) {
                                    val body = msg.text.removePrefix("[note_reply]").trim()
                                    val lines = body.split("\n", limit = 2)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isMine) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.06f)
                                        ) {
                                            Text(
                                                text = "Replied to note · ${lines.firstOrNull().orEmpty()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) Color.White.copy(alpha = 0.9f) else muted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (lines.size > 1) {
                                            Text(
                                                text = lines[1],
                                                color = if (isMine) Color.White else onBg,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp)
                                            )
                                        }
                                    }
                                } else if (msg.text.isNotBlank()) {
                                    Text(
                                        text = msg.text,
                                        color = if (isMine) Color.White else onBg,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val ts = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                    Text(
                                        text = formatRelativeTime(ts),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isMine) Color.White.copy(alpha = 0.78f) else muted
                                    )
                                    if (isMine && msg.read) {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.DoneAll,
                                            contentDescription = "Read",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (idx == lastMineReadIndex) {
                        Text(
                            text = strings.seenLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = muted,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 3.dp, end = 6.dp)
                        )
                    }
                }
            }
        }

        // Recording banner
        AnimatedVisibility(
            visible = isRecording,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(ChatPurple, ChatPink)))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${strings.recordingLabel} 0:${String.format(Locale.US, "%02d", recordSeconds.coerceAtMost(59))}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = cancelRecording) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = Color.White)
                    }
                    Surface(
                        onClick = stopAndSendRecording,
                        shape = RoundedCornerShape(50),
                        color = Color.White
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop and send", tint = ChatPink, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.send, color = ChatPink, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // Inline Emoji Picker Tray
        AnimatedVisibility(
            visible = showEmojiTray,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pillBg)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ChatQuickEmojis) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(pageBg)
                            .clickable { draft += emoji },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = 22.sp)
                    }
                }
            }
        }

        // Screenshot 3 Floating Pill Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(pillBg)
                    .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Blue/Purple Gradient Camera Button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ChatBlue, ChatIndigo, ChatPurple)))
                        .clickable { runCatching { cameraLauncher.launch(null) } },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Camera",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (draft.isEmpty()) {
                        Text(
                            text = strings.messageHintShort,
                            color = muted,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = onBg, fontSize = 15.sp),
                        cursorBrush = SolidColor(ChatPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input")
                    )
                }

                if (draft.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(ChatPurple, ChatPink, ChatBlue)))
                            .clickable {
                                onSend(draft.trim(), "")
                                draft = ""
                                showEmojiTray = false
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = strings.send,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                if (isRecording) stopAndSendRecording() else startRecording()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Voice message",
                            tint = if (isRecording) ChatPink else onBg,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.testTag("chat_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "Gallery",
                            tint = onBg,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = { showEmojiTray = !showEmojiTray },
                        modifier = Modifier.testTag("chat_emoji_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SentimentSatisfied,
                            contentDescription = "Emoji",
                            tint = if (showEmojiTray) ChatPurple else onBg,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = { showAttachSheet = true },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = "Attach",
                            tint = onBg,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        val isChatUploading = chatUploadState is UploadProgressState.Uploading
        val uploadAndSendSelectedMedia: (Uri, Boolean) -> Unit = { uri, isVid ->
            chatScope.launch {
                storageRepo.uploadMediaResumable(uri, folder = "chat", isVideo = isVid).collect { st ->
                    chatUploadState = st
                    if (st is UploadProgressState.Success) {
                        if (isVid) {
                            onSend("[video] ${st.downloadUrl}", "")
                        } else {
                            onSend(draft.trim(), st.downloadUrl)
                            draft = ""
                        }
                        localPreviewUri = null
                        chatUploadState = UploadProgressState.Idle
                        showAttachSheet = false
                    }
                }
            }
        }

        ModalBottomSheet(onDismissRequest = { if (!isChatUploading) showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Share Media & Links",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                localPreviewUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected media preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    when (val st = chatUploadState) {
                        is UploadProgressState.Uploading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Uploading ${if (localPreviewIsVideo) "video" else "photo"}… ${st.percent}%", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { st.percent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                        is UploadProgressState.Error -> {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    TextButton(onClick = { uploadAndSendSelectedMedia(uri, localPreviewIsVideo) }) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = "Tap Send to upload this ${if (localPreviewIsVideo) "video" else "photo"} to Firebase Storage and deliver it in real time.",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = attachmentImageUrl,
                    onValueChange = { attachmentImageUrl = it },
                    label = { Text(strings.imageUrlHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = attachmentVideoUrl,
                    onValueChange = { attachmentVideoUrl = it },
                    label = { Text(strings.videoUrlHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !isChatUploading,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                    Button(
                        enabled = !isChatUploading,
                        onClick = {
                            val img = attachmentImageUrl.trim()
                            val vid = attachmentVideoUrl.trim()
                            val picked = localPreviewUri
                            when {
                                picked != null -> uploadAndSendSelectedMedia(picked, localPreviewIsVideo)
                                vid.startsWith("https://") -> {
                                    onSend("[video] $vid", "")
                                    attachmentVideoUrl = ""
                                    showAttachSheet = false
                                }
                                img.startsWith("https://") -> {
                                    onSend(draft.trim(), img)
                                    draft = ""
                                    attachmentImageUrl = ""
                                    showAttachSheet = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChatPurple),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isChatUploading) "Uploading…" else strings.send, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatVideoBubble(videoUrl: String, isMine: Boolean) {
    var playing by remember(videoUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .clickable { playing = !playing },
        contentAlignment = Alignment.Center
    ) {
        if (playing) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(videoUrl))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ChatMagenta, ChatBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tap to play video", color = if (isMine) Color.White else Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
