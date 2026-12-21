package com.example.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firestore.formatRelativeTime
import com.example.data.model.UserNote
import com.example.data.model.UserProfile
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StoryOrange
import kotlinx.coroutines.launch

private const val ONLINE_FRESHNESS_MS = 3L * 60L * 1000L

private val NoteMoodEmojis = listOf(
    "✨", "😍", "🔥", "🎵", "☕", "🇮🇳",
    "😎", "🥳", "💭", "❤️", "🌙", "🙏",
    "😊", "🚀", "🎧", "🌟"
)

data class PresenceDisplay(
    val isOnline: Boolean,
    val label: String,
    val hidden: Boolean
)

/**
 * Computes real-time presence respecting the user's Hide Online Status toggle.
 */
fun presenceFor(profile: UserProfile?, nowMs: Long = System.currentTimeMillis()): PresenceDisplay {
    if (profile == null) return PresenceDisplay(false, "", hidden = false)
    if (!profile.showActivityStatus) return PresenceDisplay(false, "", hidden = true)
    val lastSeenMs = profile.lastSeenAt?.toDate()?.time ?: 0L
    val fresh = lastSeenMs == 0L || (nowMs - lastSeenMs) <= ONLINE_FRESHNESS_MS
    if (profile.onlineNow && fresh) {
        return PresenceDisplay(isOnline = true, label = "Active now", hidden = false)
    }
    return if (lastSeenMs > 0L) {
        PresenceDisplay(isOnline = false, label = "Last seen ${formatRelativeTime(lastSeenMs)}", hidden = false)
    } else {
        PresenceDisplay(isOnline = false, label = "", hidden = false)
    }
}

fun formatNoteTimeLeft(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffMs = (expiresAtMs - nowMs).coerceAtLeast(0L)
    val hours = diffMs / (1000L * 60L * 60L)
    val mins = (diffMs / (1000L * 60L)) % 60L
    return when {
        hours >= 1 -> "${hours}h left"
        mins >= 1 -> "${mins}m left"
        else -> "Expiring soon"
    }
}

@Composable
fun NotesAndOnlineStrip(
    myProfile: UserProfile?,
    myNote: UserNote?,
    friendNotes: List<UserNote>,
    onlineFriends: List<UserProfile>,
    profilesById: Map<String, UserProfile>,
    onClickMyNote: () -> Unit,
    onClickFriendNote: (UserNote) -> Unit,
    onClickOnlinePeer: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    val bubbleBg = if (isDark) Color(0xFF232730) else Color.White
    val bubbleBorder = if (isDark) Color(0xFF343A46) else Color(0xFFE5E7EB)

    // Combine friends with notes first, then remaining online friends without notes
    val notedUserIds = remember(friendNotes) { friendNotes.map { it.userId }.toSet() }
    val onlineWithoutNote = remember(onlineFriends, notedUserIds) {
        onlineFriends.filter { it.userId !in notedUserIds }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().background(pageBg)
    ) {
        // Your Note slot (always first!)
        item(key = "my_note_slot") {
            val myPresence = presenceFor(myProfile)
            NoteAvatarItem(
                avatarUrl = myProfile?.avatarUrl.orEmpty(),
                displayName = myProfile?.displayName ?: "You",
                bottomLabel = "Your note",
                note = myNote,
                showOnlineDot = myPresence.isOnline,
                isMine = true,
                bubbleBg = bubbleBg,
                bubbleBorder = bubbleBorder,
                onBg = onBg,
                muted = muted,
                pageBg = pageBg,
                onClick = onClickMyNote
            )
        }

        // Friends with active 24h Notes
        items(friendNotes, key = { "note_${it.userId}" }) { note ->
            val peer = profilesById[note.userId]
            val peerPresence = presenceFor(peer)
            NoteAvatarItem(
                avatarUrl = note.avatarUrl.ifBlank { peer?.avatarUrl.orEmpty() },
                displayName = note.displayName.ifBlank { peer?.displayName ?: note.username },
                bottomLabel = note.username.ifBlank { peer?.username.orEmpty() },
                note = note,
                showOnlineDot = peerPresence.isOnline,
                isMine = false,
                bubbleBg = bubbleBg,
                bubbleBorder = bubbleBorder,
                onBg = onBg,
                muted = muted,
                pageBg = pageBg,
                onClick = { onClickFriendNote(note) }
            )
        }

        // Other online friends (green dot, quick chat)
        items(onlineWithoutNote, key = { "online_${it.userId}" }) { peer ->
            NoteAvatarItem(
                avatarUrl = peer.avatarUrl,
                displayName = peer.displayName,
                bottomLabel = peer.username,
                note = null,
                showOnlineDot = true,
                isMine = false,
                bubbleBg = bubbleBg,
                bubbleBorder = bubbleBorder,
                onBg = onBg,
                muted = muted,
                pageBg = pageBg,
                onClick = { onClickOnlinePeer(peer.userId) }
            )
        }
    }
}

@Composable
private fun NoteAvatarItem(
    avatarUrl: String,
    displayName: String,
    bottomLabel: String,
    note: UserNote?,
    showOnlineDot: Boolean,
    isMine: Boolean,
    bubbleBg: Color,
    bubbleBorder: Color,
    onBg: Color,
    muted: Color,
    pageBg: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(82.dp)
            .clickable(onClick = onClick)
            .testTag(if (isMine) "my_note_item" else "friend_note_item")
    ) {
        // Floating thought bubble above avatar
        Box(
            modifier = Modifier.height(46.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (note != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bubbleBg,
                    modifier = Modifier
                        .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = ChatPurple.copy(alpha = 0.18f), spotColor = ChatPink.copy(alpha = 0.22f))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(listOf(ChatPurple.copy(alpha = 0.45f), ChatPink.copy(alpha = 0.45f), ChatBlue.copy(alpha = 0.45f))),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .widthIn(max = 80.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        if (note.songTitle.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = "Music note",
                                    tint = ChatPink,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = note.songTitle,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = onBg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val noteLine = buildString {
                            if (note.emoji.isNotBlank()) append("${note.emoji} ")
                            append(note.text)
                        }.trim()
                        if (noteLine.isNotBlank()) {
                            Text(
                                text = noteLine,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                color = onBg,
                                textAlign = TextAlign.Center,
                                maxLines = if (note.songTitle.isNotBlank()) 1 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (isMine) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bubbleBg,
                    modifier = Modifier
                        .shadow(2.dp, RoundedCornerShape(14.dp))
                        .border(0.8.dp, bubbleBorder, RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = "Note…",
                        fontSize = 11.sp,
                        color = muted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Small bubble dot tail overlapping top of avatar
        Box(
            modifier = Modifier
                .offset(y = (-2).dp)
                .size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            UserAvatar(
                imageUrl = avatarUrl,
                displayName = displayName,
                size = 58.dp,
                showStoryRing = note != null
            )

            // Green Online Dot (bottom-right)
            if (showOnlineDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(OnlineGreen)
                        .border(2.5.dp, pageBg, CircleShape)
                )
            } else if (isMine && note == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ChatPurple, ChatPink)))
                        .border(2.dp, pageBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add note", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = bottomLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isMine || note != null) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (isMine) muted else onBg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineFriendsSheet(
    onlineFriends: List<UserProfile>,
    recentFriends: List<UserProfile>,
    showMyActivityStatus: Boolean,
    onToggleMyActivityStatus: (Boolean) -> Unit,
    onSelectFriend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(OnlineGreen))
                    Text(
                        text = "${onlineFriends.size} Online Now",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = onBg
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Hide / Show Online Status Toggle Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (showMyActivityStatus) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = if (showMyActivityStatus) OnlineGreen else muted
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Show Online Status",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = onBg
                            )
                            Text(
                                text = if (showMyActivityStatus) "Friends can see when you're Active now" else "Hidden — friends won't see your Active or Last seen status",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                    }
                    Switch(
                        checked = showMyActivityStatus,
                        onCheckedChange = onToggleMyActivityStatus,
                        modifier = Modifier.testTag("toggle_online_status_switch")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onlineFriends.isEmpty()) {
                    item {
                        Text(
                            text = "No friends are online right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(onlineFriends, key = { "act_${it.userId}" }) { friend ->
                        FriendPresenceRow(friend = friend, isOnline = true, statusText = "Active now") {
                            onDismiss()
                            onSelectFriend(friend.userId)
                        }
                    }
                }

                if (recentFriends.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Recently Active",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = muted
                        )
                    }
                    items(recentFriends, key = { "rec_${it.userId}" }) { friend ->
                        val p = presenceFor(friend)
                        FriendPresenceRow(
                            friend = friend,
                            isOnline = false,
                            statusText = if (p.hidden) "Activity hidden" else p.label.ifBlank { "@${friend.username}" }
                        ) {
                            onDismiss()
                            onSelectFriend(friend.userId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendPresenceRow(
    friend: UserProfile,
    isOnline: Boolean,
    statusText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            UserAvatar(friend.avatarUrl, friend.displayName, size = 46.dp, showStoryRing = isOnline)
            if (isOnline) {
                Box(
                    Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(OnlineGreen)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(friend.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnline) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Message", tint = ChatPurple, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteComposerSheet(
    existingNote: UserNote?,
    onDismiss: () -> Unit,
    onPublish: (text: String, emoji: String, songTitle: String, songArtist: String, songAudioUrl: String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember(context) { StorageRepository(context.applicationContext) }

    var noteText by remember { mutableStateOf(existingNote?.text.orEmpty()) }
    var selectedEmoji by remember { mutableStateOf(existingNote?.emoji.orEmpty()) }
    var songTitle by remember { mutableStateOf(existingNote?.songTitle.orEmpty()) }
    var songArtist by remember { mutableStateOf(existingNote?.songArtist.orEmpty()) }
    var songAudioUrl by remember { mutableStateOf(existingNote?.songAudioUrl.orEmpty()) }
    var pickedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var uploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }

    val isUploading = uploadState is UploadProgressState.Uploading

    val uploadAudio: (Uri) -> Unit = { uri ->
        scope.launch {
            storageRepo.uploadAudioResumable(uri).collect { st ->
                uploadState = st
                if (st is UploadProgressState.Success) {
                    songAudioUrl = st.downloadUrl
                }
            }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pickedAudioUri = uri
            if (songTitle.isBlank()) {
                songTitle = "My Audio Track"
            }
            uploadAudio(uri)
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!isUploading) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingNote != null) "Update Your Note" else "Share a Note",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        brush = Brush.linearGradient(listOf(ChatPurple, ChatPink, ChatBlue))
                    )
                )
                if (existingNote != null) {
                    IconButton(onClick = { onDelete(); onDismiss() }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it.take(120) },
                label = { Text("Share a thought (auto-deletes after 24h)") },
                supportingText = { Text("${noteText.length}/120") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_text_input")
            )

            // Mood Emoji Selector
            Text("Add Mood Emoji", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NoteMoodEmojis) { em ->
                    val chosen = selectedEmoji == em
                    Surface(
                        onClick = { selectedEmoji = if (chosen) "" else em },
                        shape = CircleShape,
                        color = if (chosen) ChatPurple.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .size(44.dp)
                            .border(
                                width = if (chosen) 2.dp else 0.dp,
                                color = if (chosen) ChatPurple else Color.Transparent,
                                shape = CircleShape
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(em, fontSize = 20.sp)
                        }
                    }
                }
            }

            // Music Attachment Card (Honest legal audio upload or HTTPS stream URL)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(StoryOrange, ChatPink, ChatPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Attach Music / Audio", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Upload your own audio or paste a legal HTTPS audio link", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    OutlinedTextField(
                        value = songTitle,
                        onValueChange = { songTitle = it.take(80) },
                        label = { Text("Song name (e.g., Monsoon Flute)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = songArtist,
                        onValueChange = { songArtist = it.take(80) },
                        label = { Text("Artist name (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        enabled = !isUploading,
                        onClick = { runCatching { audioPicker.launch("audio/*") } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("note_upload_audio_button")
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Audio File (MP3 / M4A / WAV)")
                    }
                    OutlinedTextField(
                        value = songAudioUrl,
                        onValueChange = { songAudioUrl = it },
                        label = { Text("Or direct HTTPS audio URL (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (val st = uploadState) {
                        is UploadProgressState.Uploading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Uploading audio… ${st.percent}%", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { st.percent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                        is UploadProgressState.Success -> {
                            Text("Audio uploaded and ready for preview!", style = MaterialTheme.typography.labelSmall, color = OnlineGreen)
                        }
                        is UploadProgressState.Error -> {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    pickedAudioUri?.let { u ->
                                        TextButton(onClick = { uploadAudio(u) }) { Text("Retry") }
                                    }
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }

            val canPublish = !isUploading && (noteText.isNotBlank() || selectedEmoji.isNotBlank() || songTitle.isNotBlank())
            Button(
                enabled = canPublish,
                onClick = {
                    onPublish(noteText, selectedEmoji, songTitle, songArtist, songAudioUrl)
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChatPurple),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("note_publish_button")
            ) {
                Text(if (isUploading) "Uploading Audio…" else "Share Note (24h)", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteViewerSheet(
    note: UserNote,
    isOwnNote: Boolean,
    presence: PresenceDisplay,
    onDismiss: () -> Unit,
    onEditOwnNote: () -> Unit,
    onDeleteOwnNote: () -> Unit,
    onReply: (replyText: String) -> Unit
) {
    var replyDraft by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var playerRef by remember(note.songAudioUrl) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(note.songAudioUrl) {
        onDispose {
            runCatching {
                playerRef?.stop()
                playerRef?.release()
            }
            playerRef = null
        }
    }

    val toggleAudio: () -> Unit = {
        val url = note.songAudioUrl.trim()
        if (url.startsWith("https://")) {
            if (isPlaying) {
                runCatching { playerRef?.pause() }
                isPlaying = false
            } else if (playerRef != null) {
                runCatching { playerRef?.start(); isPlaying = true }
            } else {
                audioError = null
                isBuffering = true
                runCatching {
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .build()
                        )
                        setDataSource(url)
                        setOnPreparedListener {
                            isBuffering = false
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                        }
                        setOnErrorListener { _, _, _ ->
                            isBuffering = false
                            isPlaying = false
                            audioError = "Audio preview unavailable. Check URL or format."
                            true
                        }
                        prepareAsync()
                    }
                    playerRef = mp
                }.onFailure {
                    isBuffering = false
                    audioError = "Unable to play this audio link."
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UserAvatar(note.avatarUrl, note.displayName, size = 48.dp, showStoryRing = true)
                    if (presence.isOnline) {
                        Box(
                            Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(OnlineGreen)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(note.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    val meta = buildString {
                        append("@${note.username}")
                        if (presence.label.isNotBlank()) append(" · ${presence.label}")
                        append(" · ${formatNoteTimeLeft(note.expiresAtMs)}")
                    }
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Highlighted Note Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(ChatPurple.copy(alpha = 0.14f), ChatPink.copy(alpha = 0.12f), ChatBlue.copy(alpha = 0.14f))))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (note.emoji.isNotBlank()) {
                        Text(note.emoji, fontSize = 36.sp)
                    }
                    if (note.text.isNotBlank()) {
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Music Preview Card
            if (note.songTitle.isNotBlank() || note.songAudioUrl.startsWith("https://")) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(StoryOrange, ChatPink, ChatPurple)))
                                    .clickable(enabled = note.songAudioUrl.startsWith("https://"), onClick = toggleAudio),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isBuffering -> CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                    note.songAudioUrl.startsWith("https://") -> Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    else -> Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(note.songTitle.ifBlank { "Music Track" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = note.songArtist.ifBlank { if (note.songAudioUrl.startsWith("https://")) "Tap play to preview audio" else "Song label attached" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isPlaying) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = "Playing", tint = ChatPink)
                            }
                        }
                        if (audioError != null) {
                            Text(audioError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (isOwnNote) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onDismiss(); onDeleteOwnNote() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                    Button(
                        onClick = { onDismiss(); onEditOwnNote() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChatPurple),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Edit Note", color = Color.White)
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        placeholder = { Text("Reply to @${note.username}'s note…") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).testTag("note_reply_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (replyDraft.isNotBlank()) {
                                onReply(replyDraft.trim())
                                replyDraft = ""
                                onDismiss()
                            }
                        },
                        modifier = Modifier.testTag("note_reply_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send reply", tint = ChatPurple)
                    }
                }
            }
        }
    }
}
