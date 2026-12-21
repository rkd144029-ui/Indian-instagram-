package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.HighlightsStore
import com.example.data.local.ProfileHighlight
import com.example.data.model.Story
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val InstagramHighlightPalettes = listOf(
    listOf(Color(0xFFFFD600), Color(0xFFFF7A00), Color(0xFFFF0069)),
    listOf(Color(0xFFFCAF45), Color(0xFFEF4444), Color(0xFFD946EF)),
    listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF3B82F6)),
    listOf(Color(0xFFFF5F00), Color(0xFFFFB020), Color(0xFFE1306C)),
    listOf(Color(0xFF22C55E), Color(0xFF06B6D4), Color(0xFF6366F1))
)

/**
 * Reusable Instagram-style circular Story Highlights strip matching Screenshot 4.
 * Supports:
 * - First circle "+ New" opening Android Photo Picker (photo or video)
 * - Persistent storage via HighlightsStore (copies media to internal filesDir)
 * - Naming, changing cover photo, full-screen photo/video viewer, and Delete
 * - Optional read-only display of active cloud [storyHighlights] alongside saved highlights
 */
@Composable
fun ProfileHighlightsSection(
    ownerKey: String,
    isOwnProfile: Boolean,
    onBg: Color,
    muted: Color,
    storyHighlights: List<Story> = emptyList(),
    onOpenStoryHighlight: ((Story) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { HighlightsStore(context.applicationContext) }

    var highlights by remember(ownerKey) { mutableStateOf(store.load(ownerKey)) }
    var pendingCreateUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCreateIsVideo by remember { mutableStateOf(false) }
    var viewingHighlight by remember { mutableStateOf<ProfileHighlight?>(null) }
    var editingHighlight by remember { mutableStateOf<ProfileHighlight?>(null) }
    var confirmDeleteHighlight by remember { mutableStateOf<ProfileHighlight?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            pendingCreateIsVideo = mime.startsWith("video/")
            pendingCreateUri = uri
            errorMsg = null
        }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("profile_highlights_row")
    ) {
        if (isOwnProfile) {
            item(key = "new_highlight_btn") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clickable {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                        .testTag("profile_new_highlight_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(1.3.dp, onBg.copy(alpha = 0.72f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Highlight",
                            tint = onBg,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelSmall,
                        color = onBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        itemsIndexed(highlights, key = { _, h -> h.id }) { idx, item ->
            val ringColors = InstagramHighlightPalettes[idx % InstagramHighlightPalettes.size]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable { viewingHighlight = item }
                    .testTag("highlight_circle_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .border(2.5.dp, Brush.linearGradient(ringColors), CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(ringColors)),
                    contentAlignment = Alignment.Center
                ) {
                    val coverModel = item.effectiveCoverModel
                    if (coverModel != null) {
                        AsyncImage(
                            model = coverModel,
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else if (item.isVideo) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = item.title,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Text(
                            text = item.title.trim().take(1).uppercase().ifBlank { "H" },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                    if (item.isVideo && coverModel != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = onBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Also show any active cloud stories seamlessly if provided
        if (onOpenStoryHighlight != null) {
            itemsIndexed(storyHighlights, key = { _, s -> "story_${s.id}" }) { idx, story ->
                val ringColors = InstagramHighlightPalettes[(idx + highlights.size) % InstagramHighlightPalettes.size]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clickable { onOpenStoryHighlight(story) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .border(2.5.dp, Brush.linearGradient(ringColors), CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(ringColors)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (story.mediaUrl.startsWith("https://")) {
                            AsyncImage(
                                model = story.mediaUrl,
                                contentDescription = story.caption,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = story.caption.trim().take(1).uppercase().ifBlank { "★" },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = story.caption.trim().take(10).ifBlank { "Story" },
                        style = MaterialTheme.typography.labelSmall,
                        color = onBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // Create Highlight Dialog (after picking photo/video from Gallery)
    pendingCreateUri?.let { mediaUri ->
        CreateOrEditHighlightDialog(
            dialogTitle = "New Highlight",
            initialTitle = "",
            previewModel = if (!pendingCreateIsVideo) mediaUri else null,
            isVideo = pendingCreateIsVideo,
            saving = saving,
            errorText = errorMsg,
            confirmLabel = "Save Highlight",
            onDismiss = {
                if (!saving) {
                    pendingCreateUri = null
                    errorMsg = null
                }
            },
            onSave = { title, coverUri ->
                saving = true
                errorMsg = null
                scope.launch {
                    val result = store.create(
                        ownerKey = ownerKey,
                        title = title,
                        mediaUri = mediaUri,
                        isVideo = pendingCreateIsVideo,
                        coverUri = coverUri
                    )
                    saving = false
                    result.onSuccess { updated ->
                        highlights = updated
                        pendingCreateUri = null
                    }.onFailure {
                        errorMsg = it.localizedMessage ?: "Failed to save Highlight."
                    }
                }
            }
        )
    }

    // Edit Highlight Dialog (rename / change cover photo)
    editingHighlight?.let { target ->
        CreateOrEditHighlightDialog(
            dialogTitle = "Edit Highlight",
            initialTitle = target.title,
            previewModel = target.effectiveCoverModel,
            isVideo = target.isVideo,
            saving = saving,
            errorText = errorMsg,
            confirmLabel = "Update",
            onDismiss = {
                if (!saving) {
                    editingHighlight = null
                    errorMsg = null
                }
            },
            onSave = { newTitle, newCoverUri ->
                saving = true
                errorMsg = null
                scope.launch {
                    val result = store.update(
                        ownerKey = ownerKey,
                        highlightId = target.id,
                        newTitle = newTitle,
                        newCoverUri = newCoverUri
                    )
                    saving = false
                    result.onSuccess { updated ->
                        highlights = updated
                        editingHighlight = null
                        if (viewingHighlight?.id == target.id) {
                            viewingHighlight = updated.firstOrNull { it.id == target.id }
                        }
                    }.onFailure {
                        errorMsg = it.localizedMessage ?: "Failed to update Highlight."
                    }
                }
            }
        )
    }

    // Full-screen Highlight Viewer Dialog
    viewingHighlight?.let { current ->
        HighlightViewerDialog(
            highlight = current,
            isOwnProfile = isOwnProfile,
            onEdit = {
                editingHighlight = current
            },
            onDelete = {
                confirmDeleteHighlight = current
            },
            onDismiss = { viewingHighlight = null }
        )
    }

    // Delete Confirmation Dialog
    confirmDeleteHighlight?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteHighlight = null },
            title = { Text("Delete Highlight?") },
            text = { Text("\"${target.title}\" will be permanently removed from your profile.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            highlights = store.delete(ownerKey, target.id)
                            if (viewingHighlight?.id == target.id) viewingHighlight = null
                            confirmDeleteHighlight = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_highlight_button")
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteHighlight = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CreateOrEditHighlightDialog(
    dialogTitle: String,
    initialTitle: String,
    previewModel: Any?,
    isVideo: Boolean,
    saving: Boolean,
    errorText: String?,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (title: String, coverUri: Uri?) -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var customCoverUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            customCoverUri = uri
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .border(2.5.dp, Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple)), CircleShape)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple)))
                        .clickable {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val activeModel = customCoverUri ?: previewModel
                    if (activeModel != null) {
                        AsyncImage(
                            model = activeModel,
                            contentDescription = "Highlight cover preview",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else if (isVideo) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                    } else {
                        Text(
                            text = title.trim().take(1).uppercase().ifBlank { "H" },
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("change_highlight_cover_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Cover Photo")
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(24)
                        localError = null
                    },
                    label = { Text("Highlight Name") },
                    placeholder = { Text("e.g. Travel, Friends, Memories") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("highlight_name_input")
                )

                val displayError = localError ?: errorText
                if (!displayError.isNullOrBlank()) {
                    Text(displayError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        localError = "Please enter a name for your Highlight."
                    } else {
                        onSave(title.trim(), customCoverUri)
                    }
                },
                enabled = !saving,
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                modifier = Modifier.testTag("save_highlight_button")
            ) {
                if (saving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(confirmLabel, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        }
    )
}

@Composable
private fun HighlightViewerDialog(
    highlight: ProfileHighlight,
    isOwnProfile: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateLabel = remember(highlight.createdAtMs) {
        SimpleDateFormat("dd MMM yyyy", Locale("en", "IN")).format(Date(highlight.createdAtMs))
    }
    var isMuted by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoRef by remember { mutableStateOf<VideoView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val file = highlight.mediaFile
            if (highlight.isVideo && file != null) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.fromFile(file))
                            setOnPreparedListener { mp ->
                                playerRef = mp
                                mp.isLooping = true
                                mp.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                                start()
                            }
                            videoRef = this
                        }
                    },
                    update = { vv ->
                        playerRef?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                        if (isPaused && vv.isPlaying) vv.pause()
                        else if (!isPaused && !vv.isPlaying) vv.start()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { isPaused = !isPaused }
                )
            } else if (file != null) {
                AsyncImage(
                    model = file,
                    contentDescription = highlight.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(48.dp))
                    Text("Media file unavailable", color = Color.White)
                }
            }

            // Top overlay bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.9f))
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, Color.White, CircleShape)
                                .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            val cover = highlight.effectiveCoverModel
                            if (cover != null) {
                                AsyncImage(
                                    model = cover,
                                    contentDescription = highlight.title,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    highlight.title.trim().take(1).uppercase().ifBlank { "H" },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = highlight.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (highlight.isVideo) "Video • $dateLabel" else dateLabel,
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (highlight.isVideo) {
                            IconButton(onClick = { isPaused = !isPaused }) {
                                Icon(
                                    if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (isPaused) "Play" else "Pause",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = { isMuted = !isMuted }) {
                                Icon(
                                    if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White
                                )
                            }
                        }
                        if (isOwnProfile) {
                            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_highlight_button")) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit Highlight", tint = Color.White)
                            }
                            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_highlight_button")) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Highlight", tint = Color(0xFFFF6B6B))
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_highlight_viewer_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
            }

            if (highlight.isVideo && isPaused) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Paused",
                        tint = Color.White,
                        modifier = Modifier.padding(16.dp).size(40.dp)
                    )
                }
            }
        }
    }
}
