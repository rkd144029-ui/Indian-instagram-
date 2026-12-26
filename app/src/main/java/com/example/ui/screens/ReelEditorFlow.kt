package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.local.ReelDraftStore
import com.example.data.local.SavedReelEntry
import com.example.data.storage.StorageRepository
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class ReelFlowStep {
    SELECT_VIDEO,
    EDIT_VIDEO,
    POSTING_DETAILS,
    MORE_OPTIONS
}

private enum class ReelEditTool(val label: String, val icon: ImageVector) {
    AUDIO("Audio", Icons.Rounded.MusicNote),
    TRIM("Trim", Icons.Rounded.ContentCut),
    TEXT("Text", Icons.Rounded.TextFields),
    VOICEOVER("Voice", Icons.Rounded.Mic),
    CAPTIONS("Captions", Icons.Rounded.ClosedCaption),
    STICKERS("Stickers", Icons.Rounded.AutoAwesome),
    COVER("Cover", Icons.Rounded.Image)
}

@Composable
fun ReelEditorFlow(
    ownerKey: String,
    isLocalMode: Boolean,
    initialVideoUri: Uri? = null,
    onDismiss: () -> Unit,
    onPublishedCloud: suspend (
        caption: String,
        videoUrl: String,
        thumbnailUrl: String,
        hashtags: String,
        visibility: String,
        extras: Map<String, Any>,
        shareToStory: Boolean
    ) -> Result<String> = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("Cloud upload unavailable")) },
    onSavedLocalReel: (SavedReelEntry) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draftStore = remember(context) { ReelDraftStore(context) }

    var step by remember {
        mutableStateOf(if (initialVideoUri != null) ReelFlowStep.EDIT_VIDEO else ReelFlowStep.SELECT_VIDEO)
    }
    var state by remember { mutableStateOf(ReelComposerState(videoUri = initialVideoUri)) }
    var drafts by remember { mutableStateOf(draftStore.loadAll(ownerKey, isDraft = true)) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }

    // Fetch real duration & auto-generate an initial cover frame whenever video changes
    LaunchedEffect(state.videoUri) {
        val uri = state.videoUri ?: return@LaunchedEffect
        val dur = getVideoDurationMs(context, uri)
        val initialTrimEnd = if (state.trimEndMs > 0L && (dur == 0L || state.trimEndMs <= dur)) state.trimEndMs else dur
        val autoCover = if (state.coverUri == null) {
            extractVideoThumbnailFile(context, uri, (dur / 5L).coerceIn(200L, 1500L))?.let(Uri::fromFile)
        } else state.coverUri
        state = state.copy(
            videoDurationMs = dur,
            trimEndMs = initialTrimEnd,
            coverUri = autoCover
        )
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            state = state.copy(videoUri = uri, coverUri = null, trimStartMs = 0L, trimEndMs = 0L)
        }
    }

    val cameraVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { saved ->
        if (saved && pendingCameraVideoUri != null) {
            state = state.copy(videoUri = pendingCameraVideoUri, coverUri = null, trimStartMs = 0L, trimEndMs = 0L)
        }
    }

    val launchCameraVideo: () -> Unit = {
        val uri = StorageRepository.createCameraVideoUri(context)
        pendingCameraVideoUri = uri
        runCatching { cameraVideoLauncher.launch(uri) }
            .onFailure { Toast.makeText(context, "Camera unavailable on this device.", Toast.LENGTH_SHORT).show() }
    }

    val saveDraftAndToast: () -> Unit = {
        val video = state.videoUri
        if (video == null) {
            Toast.makeText(context, "पहले एक वीडियो चुनें।", Toast.LENGTH_SHORT).show()
        } else {
            scope.launch {
                val res = draftStore.saveEntry(
                    entry = state.toSavedEntry(ownerKey = ownerKey, isDraft = true),
                    videoUri = video,
                    coverUri = state.coverUri,
                    voiceoverUri = state.voiceoverUri
                )
                res.onSuccess { saved ->
                    state = state.copy(entryId = saved.id)
                    drafts = draftStore.loadAll(ownerKey, isDraft = true)
                    Toast.makeText(context, "Draft सुरक्षित रूप से सेव हो गया!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Draft save failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            when (step) {
                ReelFlowStep.MORE_OPTIONS -> step = ReelFlowStep.POSTING_DETAILS
                ReelFlowStep.POSTING_DETAILS -> step = ReelFlowStep.EDIT_VIDEO
                ReelFlowStep.EDIT_VIDEO -> step = ReelFlowStep.SELECT_VIDEO
                ReelFlowStep.SELECT_VIDEO -> onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0D))
                .windowInsetsPadding(WindowInsets.safeDrawing),
            color = Color(0xFF0A0A0D)
        ) {
            when (step) {
                ReelFlowStep.SELECT_VIDEO -> {
                    BackHandler(onBack = onDismiss)
                    ReelStepSelectVideo(
                        state = state,
                        drafts = drafts,
                        onPickGallery = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onRecordCamera = launchCameraVideo,
                        onRemoveVideo = {
                            state = state.copy(videoUri = null, coverUri = null, videoDurationMs = 0L, trimStartMs = 0L, trimEndMs = 0L)
                        },
                        onLoadDraft = { draft ->
                            state = ReelComposerState.fromSavedEntry(draft)
                            step = ReelFlowStep.EDIT_VIDEO
                        },
                        onDeleteDraft = { draftId ->
                            drafts = draftStore.deleteEntry(ownerKey, isDraft = true, id = draftId)
                        },
                        onClose = onDismiss,
                        onNext = {
                            if (state.videoUri != null) step = ReelFlowStep.EDIT_VIDEO
                            else Toast.makeText(context, "पहले गैलरी या कैमरा से वीडियो चुनें।", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                ReelFlowStep.EDIT_VIDEO -> {
                    BackHandler { step = ReelFlowStep.SELECT_VIDEO }
                    ReelStepEditVideo(
                        state = state,
                        onStateChange = { state = it },
                        onBack = { step = ReelFlowStep.SELECT_VIDEO },
                        onNext = { step = ReelFlowStep.POSTING_DETAILS }
                    )
                }

                ReelFlowStep.POSTING_DETAILS -> {
                    BackHandler { step = ReelFlowStep.EDIT_VIDEO }
                    ReelPostingDetailsScreen(
                        ownerKey = ownerKey,
                        isLocalMode = isLocalMode,
                        state = state,
                        onStateChange = { state = it },
                        onBack = { step = ReelFlowStep.EDIT_VIDEO },
                        onOpenMoreOptions = { step = ReelFlowStep.MORE_OPTIONS },
                        onSaveDraft = saveDraftAndToast,
                        onPublishedCloud = onPublishedCloud,
                        onSuccessClose = { publishedEntry ->
                            if (publishedEntry != null) {
                                onSavedLocalReel(publishedEntry)
                            }
                            if (state.entryId.isNotBlank()) {
                                draftStore.deleteEntry(ownerKey, isDraft = true, id = state.entryId)
                            }
                            onDismiss()
                        }
                    )
                }

                ReelFlowStep.MORE_OPTIONS -> {
                    BackHandler { step = ReelFlowStep.POSTING_DETAILS }
                    ReelMoreOptionsScreen(
                        state = state,
                        onStateChange = { state = it },
                        onBack = { step = ReelFlowStep.POSTING_DETAILS }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelStepSelectVideo(
    state: ReelComposerState,
    drafts: List<SavedReelEntry>,
    onPickGallery: () -> Unit,
    onRecordCamera: () -> Unit,
    onRemoveVideo: () -> Unit,
    onLoadDraft: (SavedReelEntry) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit
) {
    var showDraftsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("reel_step1_close")) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "New Reel",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    "Step 1 of 3 · Select Video",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            TextButton(
                onClick = { showDraftsSheet = true },
                modifier = Modifier.testTag("reel_drafts_button")
            ) {
                Icon(Icons.Rounded.Drafts, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Drafts (${drafts.size})", color = Color(0xFFFCAF45), style = MaterialTheme.typography.labelMedium)
            }
        }

        // 9:16 Preview Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val videoUri = state.videoUri
            if (videoUri != null) {
                Box(
                    modifier = Modifier
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                ) {
                    var isPlaying by remember(videoUri) { mutableStateOf(true) }
                    var vvRef by remember(videoUri) { mutableStateOf<VideoView?>(null) }

                    DisposableEffect(videoUri) {
                        onDispose {
                            runCatching { vvRef?.stopPlayback() }
                            vvRef = null
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(videoUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                                vvRef = this
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                isPlaying = !isPlaying
                                runCatching {
                                    if (isPlaying) vvRef?.start() else vvRef?.pause()
                                }
                            }
                    )

                    if (state.videoDurationMs > 0L) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = formatDurationMmSs(state.videoDurationMs),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Remove & Replace controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = onPickGallery,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Replace video",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(20.dp)
                            )
                        }
                        Surface(
                            onClick = onRemoveVideo,
                            shape = CircleShape,
                            color = Color(0xCCDC2626)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove video",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(20.dp)
                            )
                        }
                    }

                    if (!isPlaying) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = Color.White,
                                modifier = Modifier.padding(14.dp).size(36.dp)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1F1135), Color(0xFF121218), Color(0xFF2B0E24))
                            )
                        )
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple)),
                            RoundedCornerShape(22.dp)
                        )
                        .clickable(onClick = onPickGallery)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        Text(
                            "9:16 Reel Video चुनें",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Gallery से MP4/MOV वीडियो चुनें या Camera से नया वीडियो रिकॉर्ड करें।",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111116))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onPickGallery,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("reel_pick_gallery_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.videoUri == null) "Gallery" else "Replace", color = Color.White)
                }
                OutlinedButton(
                    onClick = onRecordCamera,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("reel_record_camera_button")
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera", color = Color.White)
                }
            }
            Button(
                onClick = onNext,
                enabled = state.videoUri != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StoryPink,
                    disabledContainerColor = Color(0xFF2B2B35)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("reel_step1_next_button")
            ) {
                Text("Edit Video", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showDraftsSheet) {
        ReelDraftsSheet(
            drafts = drafts,
            onDismiss = { showDraftsSheet = false },
            onSelect = {
                showDraftsSheet = false
                onLoadDraft(it)
            },
            onDelete = onDeleteDraft
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReelDraftsSheet(
    drafts: List<SavedReelEntry>,
    onDismiss: () -> Unit,
    onSelect: (SavedReelEntry) -> Unit,
    onDelete: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF17171F)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Saved Reel Drafts (${drafts.size})",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            if (drafts.isEmpty()) {
                Text(
                    "अभी कोई Draft सेव नहीं है। Step 3 पर जाकर 'Save Draft' दबाएँ।",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        Surface(
                            onClick = { onSelect(draft) },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF23232F)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp, 72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val cov = draft.coverFile
                                    if (cov != null) {
                                        AsyncImage(
                                            model = cov,
                                            contentDescription = "Draft cover",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        draft.caption.ifBlank { "Untitled Reel Draft" },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        draft.audioTitle.ifBlank { "Original audio" },
                                        color = Color.White.copy(alpha = 0.65f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { onDelete(draft.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete draft", tint = Color(0xFFFCA5A5))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReelStepEditVideo(
    state: ReelComposerState,
    onStateChange: (ReelComposerState) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTool by remember { mutableStateOf<ReelEditTool?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    // Voiceover Recorder state
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableStateOf(0) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var micDeniedMessage by remember { mutableStateOf<String?>(null) }
    var voPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val startRecordingInternal: () -> Unit = {
        runCatching {
            val dir = File(context.cacheDir, "voiceovers").apply { mkdirs() }
            val outFile = File(dir, "vo_${System.currentTimeMillis()}.m4a")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(96_000)
            rec.setAudioSamplingRate(44_100)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            recorderRef = rec
            recordingFile = outFile
            recordSeconds = 0
            isRecording = true
            micDeniedMessage = null
        }.onFailure {
            micDeniedMessage = "Voiceover रिकॉर्ड नहीं हो सका: ${it.localizedMessage ?: "mic error"}"
            isRecording = false
        }
    }

    val stopRecordingInternal: () -> Unit = {
        runCatching {
            recorderRef?.stop()
            recorderRef?.release()
        }
        recorderRef = null
        isRecording = false
        val f = recordingFile
        if (f != null && f.exists() && f.length() > 0L) {
            onStateChange(state.copy(voiceoverUri = Uri.fromFile(f)))
            Toast.makeText(context, "Voiceover जुड़ गया!", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecordingInternal()
        else micDeniedMessage = "Voiceover रिकॉर्ड करने के लिए Microphone permission आवश्यक है।"
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val displayName = uri.lastPathSegment?.substringAfterLast('/')?.take(40) ?: "Custom Audio"
            onStateChange(state.copy(audioUri = uri, audioTitle = displayName, audioArtist = "Your File"))
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onStateChange(state.copy(coverUri = uri))
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1
        }
    }

    LaunchedEffect(isMuted, state.audioVolume, mediaPlayerRef) {
        val vol = if (isMuted) 0f else (state.audioVolume / 100f).coerceIn(0f, 1f)
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            runCatching { if (isRecording) recorderRef?.stop() }
            runCatching { recorderRef?.release() }
            runCatching { voPlayer?.release() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Edit Reel", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                Text("Step 2 of 3", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.testTag("reel_step2_next_button")
            ) {
                Text("Next", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }

        // Video Preview Canvas with Live Overlays
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .clickable {
                        isPlaying = !isPlaying
                        runCatching {
                            if (isPlaying) videoViewRef?.start() else videoViewRef?.pause()
                        }
                    }
            ) {
                val uri = state.videoUri
                if (uri != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(uri)
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else (state.audioVolume / 100f)
                                    mp.setVolume(vol, vol)
                                    if (state.trimStartMs > 0L) seekTo(state.trimStartMs.toInt())
                                    start()
                                }
                                videoViewRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Audio pill badge at top
                if (state.audioTitle.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${state.audioTitle} · ${state.audioVolume}%",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Mute button
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.48f), CircleShape)
                ) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Mute toggle",
                        tint = Color.White
                    )
                }

                // Text Overlay Preview
                if (state.overlayText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            state.overlayText,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Sticker Overlay Preview
                if (state.stickerText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StoryPink.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 12.dp, bottom = 48.dp)
                    ) {
                        Text(
                            state.stickerText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Caption Overlay Preview
                if (state.overlayCaption.isNotBlank()) {
                    Text(
                        state.overlayCaption,
                        color = Color(0xFFFDE047),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (!isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.padding(14.dp).size(34.dp))
                    }
                }
            }
        }

        // Active Tool Panel
        if (activeTool != null) {
            Surface(
                color = Color(0xFF16161E),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 270.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(activeTool!!.label, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        IconButton(onClick = { activeTool = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close tool", tint = Color.White)
                        }
                    }

                    when (activeTool!!) {
                        ReelEditTool.AUDIO -> {
                            var searchQuery by remember { mutableStateOf("") }
                            val filtered = remember(searchQuery) {
                                if (searchQuery.isBlank()) TrendingReelAudioPresets
                                else TrendingReelAudioPresets.filter {
                                    it.title.contains(searchQuery, true) || it.artist.contains(searchQuery, true) || it.category.contains(searchQuery, true)
                                }
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Music Search (Desi, Lo-Fi, Flute...)", color = Color.White.copy(alpha = 0.5f)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White) },
                                singleLine = true,
                                colors = darkTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Audio Volume: ${state.audioVolume}%", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = state.audioVolume.toFloat(),
                                onValueChange = { onStateChange(state.copy(audioVolume = it.toInt())) },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(thumbColor = StoryPink, activeTrackColor = StoryPink)
                            )
                            OutlinedButton(
                                onClick = { audioPicker.launch("audio/*") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFFFCAF45))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Own Audio (MP3/M4A)", color = Color.White)
                            }
                            filtered.forEach { track ->
                                val selected = state.audioTitle == track.title
                                Surface(
                                    onClick = {
                                        onStateChange(
                                            state.copy(
                                                audioUri = if (track.id == "orig") null else state.audioUri,
                                                audioTitle = track.title,
                                                audioArtist = track.artist
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) StoryPink.copy(alpha = 0.25f) else Color(0xFF23232F)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(track.title, color = Color.White, style = MaterialTheme.typography.labelLarge)
                                            Text("${track.artist} · ${track.category}", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text(if (selected) "Selected" else "Use", color = if (selected) Color(0xFFFCAF45) else StoryPink, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        ReelEditTool.TRIM -> {
                            val dur = state.videoDurationMs.coerceAtLeast(1000L).toFloat()
                            val startVal = state.trimStartMs.toFloat().coerceIn(0f, dur)
                            val endVal = (if (state.trimEndMs > 0L) state.trimEndMs.toFloat() else dur).coerceIn(startVal, dur)
                            Text(
                                "Trim: ${formatDurationMmSs(startVal.toLong())} – ${formatDurationMmSs(endVal.toLong())} / ${formatDurationMmSs(dur.toLong())}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                            RangeSlider(
                                value = startVal..endVal,
                                onValueChange = { range ->
                                    val s = range.start.toLong()
                                    val e = range.endInclusive.toLong()
                                    onStateChange(state.copy(trimStartMs = s, trimEndMs = e))
                                    runCatching { videoViewRef?.seekTo(s.toInt()) }
                                },
                                valueRange = 0f..dur,
                                colors = SliderDefaults.colors(thumbColor = StoryPink, activeTrackColor = StoryPink)
                            )
                            Text(
                                "Trim start/end timestamps saved with the Reel for playback.",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        ReelEditTool.TEXT -> {
                            OutlinedTextField(
                                value = state.overlayText,
                                onValueChange = { onStateChange(state.copy(overlayText = it.take(120))) },
                                label = { Text("On-video Text", color = Color.White.copy(alpha = 0.7f)) },
                                colors = darkTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ReelEditTool.VOICEOVER -> {
                            micDeniedMessage?.let { msg ->
                                Text(msg, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.labelSmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            stopRecordingInternal()
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (granted) startRecordingInternal() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) Color(0xFFDC2626) else StoryPink),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isRecording) "Stop (${recordSeconds}s)" else "Record Voiceover", color = Color.White)
                                }
                                if (state.voiceoverUri != null) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                voPlayer?.release()
                                                voPlayer = MediaPlayer().apply {
                                                    setDataSource(context, state.voiceoverUri)
                                                    prepare()
                                                    start()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play voiceover", tint = Color.White)
                                    }
                                    IconButton(onClick = { onStateChange(state.copy(voiceoverUri = null)) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove voiceover", tint = Color(0xFFFCA5A5))
                                    }
                                }
                            }
                            if (state.voiceoverUri != null) {
                                Text("Voiceover attached ✓", color = Color(0xFF4ADE80), style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        ReelEditTool.CAPTIONS -> {
                            OutlinedTextField(
                                value = state.overlayCaption,
                                onValueChange = { onStateChange(state.copy(overlayCaption = it.take(240))) },
                                label = { Text("On-screen Captions / Subtitles", color = Color.White.copy(alpha = 0.7f)) },
                                maxLines = 3,
                                colors = darkTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ReelEditTool.STICKERS -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReelStickerPresets.forEach { preset ->
                                    val selected = state.stickerText == preset
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onStateChange(state.copy(stickerText = if (selected) "" else preset)) },
                                        label = { Text(preset) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StoryPink,
                                            selectedLabelColor = Color.White,
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = state.stickerText,
                                onValueChange = { onStateChange(state.copy(stickerText = it.take(60))) },
                                label = { Text("Custom Sticker Text", color = Color.White.copy(alpha = 0.7f)) },
                                singleLine = true,
                                colors = darkTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ReelEditTool.COVER -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp, 96.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (state.coverUri != null) {
                                        AsyncImage(model = state.coverUri, contentDescription = "Cover preview", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else {
                                        CircularProgressIndicator(color = StoryPink, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    OutlinedButton(
                                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Gallery Cover", color = Color.White)
                                    }
                                    val dur = state.videoDurationMs.coerceAtLeast(1000L).toFloat()
                                    var framePos by remember(state.coverFrameMs) { mutableFloatStateOf(state.coverFrameMs.toFloat().coerceIn(0f, dur)) }
                                    Text("Video Frame: ${formatDurationMmSs(framePos.toLong())}", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = framePos,
                                        onValueChange = { framePos = it },
                                        onValueChangeFinished = {
                                            val vUri = state.videoUri ?: return@Slider
                                            val ms = framePos.toLong()
                                            scope.launch {
                                                val file = extractVideoThumbnailFile(context, vUri, ms)
                                                if (file != null) {
                                                    onStateChange(state.copy(coverUri = Uri.fromFile(file), coverFrameMs = ms))
                                                }
                                            }
                                        },
                                        valueRange = 0f..dur,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFCAF45), activeTrackColor = Color(0xFFFCAF45))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Scrollable Edit Dock
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111116))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReelEditTool.entries.forEach { tool ->
                val isSelected = activeTool == tool
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) StoryPink.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { activeTool = if (isSelected) null else tool }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("reel_tool_${tool.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(tool.icon, contentDescription = tool.label, tint = if (isSelected) Color(0xFFFCAF45) else Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(tool.label, color = if (isSelected) Color(0xFFFCAF45) else Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
internal fun darkTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = StoryPink,
    unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
    cursorColor = StoryPink
)
