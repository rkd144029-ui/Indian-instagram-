package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.CropAspectPreset
import com.example.ui.components.StoryDrawOverlay
import com.example.ui.components.StoryDrawStroke
import com.example.ui.components.StoryEffectPresets
import com.example.ui.components.findStoryEffect
import com.example.ui.components.parseSafeColor
import com.example.ui.components.renderEditedPhotoToCache
import com.example.ui.components.serializeDrawStrokes
import com.example.ui.components.storyColorFilter
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import com.example.ui.theme.StoryYellow
import kotlinx.coroutines.launch
import java.util.UUID

private val StoryColorChoices = listOf(
    "#FFFFFF", "#FDE047", "#FF4D8D", "#38BDF8", "#FB923C", "#111827"
)

private val QuickStoryStickers = listOf(
    "🇮🇳 Jai Hind", "🔥 Trending", "✨ Vibe", "❤️ Love", "🎉 Party", "🙏 Namaste", "🎵 Mood"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryComposerSheet(
    onDismiss: () -> Unit,
    onPublishStory: (
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String,
        stickerText: String,
        musicTitle: String,
        musicArtist: String,
        musicAudioUrl: String,
        mention: String,
        effect: String,
        drawData: String,
        textColorHex: String
    ) -> Unit,
    onPublishStoryAwait: (suspend (
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String,
        stickerText: String,
        musicTitle: String,
        musicArtist: String,
        musicAudioUrl: String,
        mention: String,
        effect: String,
        drawData: String,
        textColorHex: String,
        clientStoryId: String
    ) -> Result<Unit>)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember(context) { StorageRepository(context.applicationContext) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedIsVideo by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }

    // Story creative tools: Text, Music, Stickers, Mention, Draw, Effects
    var activeTool by remember { mutableIntStateOf(0) } // 0=Text, 1=Music, 2=Sticker, 3=Mention, 4=Draw, 5=Effects
    var caption by remember { mutableStateOf("") }
    var textColorHex by remember { mutableStateOf("#FFFFFF") }
    var stickerText by remember { mutableStateOf("") }
    var mention by remember { mutableStateOf("") }
    var effectId by remember { mutableStateOf("none") }
    var cropPreset by remember { mutableStateOf(CropAspectPreset.ORIGINAL) }
    var musicTitle by remember { mutableStateOf("") }
    var musicArtist by remember { mutableStateOf("") }
    var musicAudioUrl by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("public") }
    val clientStoryId = remember { UUID.randomUUID().toString() }

    // Freehand Draw canvas state
    var drawColorHex by remember { mutableStateOf("#FDE047") }
    val drawStrokes = remember { mutableStateListOf<StoryDrawStroke>() }
    var currentStrokePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    var audioUploading by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var uploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedIsVideo = false
            uploadState = UploadProgressState.Idle
            statusMessage = null
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedIsVideo = true
            uploadState = UploadProgressState.Idle
            statusMessage = null
        }
    }
    val cameraPhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingPhotoUri
        if (ok && uri != null) {
            selectedUri = uri
            selectedIsVideo = false
            statusMessage = null
        }
    }
    val cameraVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { ok ->
        val uri = pendingVideoUri
        if (ok && uri != null) {
            selectedUri = uri
            selectedIsVideo = true
            statusMessage = null
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            audioUploading = true
            statusMessage = null
            scope.launch {
                storageRepo.uploadAudioResumable(uri).collect { st ->
                    when (st) {
                        is UploadProgressState.Success -> {
                            musicAudioUrl = st.downloadUrl
                            audioUploading = false
                        }
                        is UploadProgressState.Error -> {
                            statusMessage = st.message
                            audioUploading = false
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    val isUploading = uploadState is UploadProgressState.Uploading || isSubmitting
    val serializedDraw = remember(drawStrokes.size) { serializeDrawStrokes(drawStrokes) }
    val effectPreset = findStoryEffect(effectId)

    fun publishNow() {
        if (isSubmitting || uploadState is UploadProgressState.Uploading) return
        statusMessage = null
        val localUri = selectedUri
        scope.launch {
            isSubmitting = true
            try {
                val uploadedUrl: String
                val mediaType: String
                if (localUri == null) {
                    uploadedUrl = ""
                    mediaType = "text"
                } else {
                    val uriToUpload = if (!selectedIsVideo && (cropPreset != CropAspectPreset.ORIGINAL || effectId != "none")) {
                        renderEditedPhotoToCache(context, localUri, cropPreset, effectId) ?: localUri
                    } else {
                        localUri
                    }
                    var finalState: UploadProgressState = UploadProgressState.Idle
                    storageRepo.uploadMediaResumable(uriToUpload, folder = "stories", isVideo = selectedIsVideo).collect { st ->
                        finalState = st
                        uploadState = st
                    }
                    when (val fin = finalState) {
                        is UploadProgressState.Success -> {
                            uploadedUrl = fin.downloadUrl
                            mediaType = if (selectedIsVideo) "video" else "image"
                        }
                        is UploadProgressState.Error -> {
                            statusMessage = fin.message
                            return@launch
                        }
                        else -> {
                            statusMessage = "Story upload पूरा नहीं हो सका। कृपया पुनः प्रयास करें।"
                            return@launch
                        }
                    }
                }

                val awaitFn = onPublishStoryAwait
                if (awaitFn != null) {
                    val res = awaitFn(
                        caption, uploadedUrl, audience, mediaType, stickerText,
                        musicTitle, musicArtist, musicAudioUrl,
                        mention, effectId, serializedDraw, textColorHex, clientStoryId
                    )
                    res.onSuccess { onDismiss() }
                        .onFailure { err ->
                            statusMessage = err.localizedMessage ?: "Story save नहीं हो सकी। Retry दबाएं।"
                        }
                } else {
                    onPublishStory(
                        caption, uploadedUrl, audience, mediaType, stickerText,
                        musicTitle, musicArtist, musicAudioUrl,
                        mention, effectId, serializedDraw, textColorHex
                    )
                    onDismiss()
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isUploading) onDismiss() },
        sheetState = sheetState,
        containerColor = Color(0xFF0E1117)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Create Story",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    Text(
                        "24 घंटे बाद अपने आप Expire · Story Archive में सुरक्षित",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
                IconButton(onClick = { if (!isUploading) onDismiss() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Media pickers (Photo Gallery, Video Gallery, Camera Photo, Camera Video)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("story_pick_photo_btn")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Photo", color = Color.White, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("story_pick_video_btn")
                ) {
                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Video", color = Color.White, maxLines = 1)
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val u = StorageRepository.createCameraPhotoUri(context)
                            pendingPhotoUri = u
                            cameraPhoto.launch(u)
                        }.onFailure { statusMessage = "Camera उपलब्ध नहीं है।" }
                    },
                    enabled = !isUploading
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera Photo", tint = Color.White)
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val u = StorageRepository.createCameraVideoUri(context)
                            pendingVideoUri = u
                            cameraVideo.launch(u)
                        }.onFailure { statusMessage = "Camera Video उपलब्ध नहीं है।" }
                    },
                    enabled = !isUploading
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Camera Video", tint = Color.White)
                }
            }

            // Live 9:16 Story Preview Canvas with Effects, Draw, Text, Stickers, Mention & Music
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 12f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(StoryPurple, StoryPink, StoryOrange)))
                    .onSizeChanged { canvasSize = it }
                    .then(
                        if (activeTool == 4 && !isUploading) {
                            Modifier.pointerInput(drawColorHex, canvasSize) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val nx = (offset.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val ny = (offset.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        currentStrokePoints = listOf(nx to ny)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val ny = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        currentStrokePoints = currentStrokePoints + (nx to ny)
                                    },
                                    onDragEnd = {
                                        if (currentStrokePoints.size >= 2) {
                                            drawStrokes.add(StoryDrawStroke(drawColorHex, currentStrokePoints))
                                        }
                                        currentStrokePoints = emptyList()
                                    },
                                    onDragCancel = { currentStrokePoints = emptyList() }
                                )
                            }
                        } else Modifier
                    )
            ) {
                selectedUri?.let { uri ->
                    if (selectedIsVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(uri)
                                    setOnPreparedListener { mp -> mp.isLooping = true; start() }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val imgScale = if (cropPreset == CropAspectPreset.ORIGINAL) ContentScale.Crop else ContentScale.Fit
                        val cropRatio = cropPreset.ratio
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Story preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (cropRatio != null) Modifier.aspectRatio(cropRatio)
                                        else Modifier.fillMaxSize()
                                    ),
                                contentScale = imgScale,
                                colorFilter = storyColorFilter(effectId)
                            )
                        }
                    }
                }

                // Live tint overlay for Warm/Cool effects
                if (effectPreset.tintOverlay != Color.Transparent) {
                    Box(modifier = Modifier.fillMaxSize().background(effectPreset.tintOverlay))
                }

                // Freehand drawing layer
                val allStrokes = if (currentStrokePoints.size >= 2) {
                    drawStrokes + StoryDrawStroke(drawColorHex, currentStrokePoints)
                } else drawStrokes
                StoryDrawOverlay(strokes = allStrokes, modifier = Modifier.fillMaxSize())

                // Music pill overlay
                if (musicTitle.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = buildString {
                                    append(musicTitle)
                                    if (musicArtist.isNotBlank()) append(" · $musicArtist")
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Sticker + Mention + Text preview
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (stickerText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = stickerText,
                                color = Color(0xFF0E1210),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                    if (mention.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StoryPink.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "@${mention.removePrefix("@")}",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            color = parseSafeColor(textColorHex),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (activeTool == 4) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                    ) {
                        Text(
                            "Draw Mode ON · उंगली से फोटो पर बनाएं",
                            color = Color(0xFFFDE047),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Story Studio Tool Tabs: Text | Music | Stickers | Mention | Draw | Effects
            val tools = listOf(
                Triple(0, "Text", Icons.Rounded.TextFields),
                Triple(1, "Music", Icons.Rounded.MusicNote),
                Triple(2, "Stickers", Icons.Rounded.EmojiEmotions),
                Triple(3, "Mention", Icons.Rounded.AlternateEmail),
                Triple(4, "Draw", Icons.Rounded.Brush),
                Triple(5, "Effects", Icons.Rounded.AutoAwesome)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tools, key = { it.first }) { (idx, label, icon) ->
                    FilterChip(
                        selected = activeTool == idx,
                        onClick = { activeTool = idx },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("story_tool_${label.lowercase()}")
                    )
                }
            }

            // Active Tool Controls
            when (activeTool) {
                0 -> {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(240) },
                        label = { Text("Story Text") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("story_caption_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(StoryColorChoices) { hex ->
                            val selected = textColorHex == hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parseSafeColor(hex))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) StoryPink else Color.Gray, CircleShape)
                                    .clickable { textColorHex = hex }
                            )
                        }
                    }
                }
                1 -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = musicTitle,
                            onValueChange = { musicTitle = it.take(80) },
                            label = { Text("Song Name") },
                            leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = StoryPink) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("story_music_title_input")
                        )
                        OutlinedTextField(
                            value = musicArtist,
                            onValueChange = { musicArtist = it.take(80) },
                            label = { Text("Artist") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                    OutlinedButton(
                        onClick = { audioPicker.launch("audio/*") },
                        enabled = !isUploading && !audioUploading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("story_pick_audio_btn")
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                audioUploading -> "Uploading song clip..."
                                musicAudioUrl.isNotBlank() -> "Song Clip Attached ✓"
                                else -> "Upload Song Clip (MP3/M4A)"
                            },
                            color = Color.White
                        )
                    }
                }
                2 -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QuickStoryStickers) { st ->
                            FilterChip(
                                selected = stickerText == st,
                                onClick = { stickerText = if (stickerText == st) "" else st },
                                label = { Text(st) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = stickerText,
                        onValueChange = { stickerText = it.take(60) },
                        label = { Text("Custom Sticker") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("story_sticker_input")
                    )
                }
                3 -> {
                    OutlinedTextField(
                        value = mention,
                        onValueChange = { mention = it.removePrefix("@").take(38) },
                        label = { Text("Mention @username") },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = StoryPink) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("story_mention_input")
                    )
                }
                4 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(StoryColorChoices) { hex ->
                                val selected = drawColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(parseSafeColor(hex))
                                        .border(if (selected) 3.dp else 1.dp, if (selected) StoryPink else Color.Gray, CircleShape)
                                        .clickable { drawColorHex = hex }
                                )
                            }
                        }
                        IconButton(
                            onClick = { if (drawStrokes.isNotEmpty()) drawStrokes.removeAt(drawStrokes.lastIndex) },
                            enabled = drawStrokes.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo stroke", tint = Color.White)
                        }
                        IconButton(
                            onClick = { drawStrokes.clear() },
                            enabled = drawStrokes.isNotEmpty()
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear drawing", tint = Color.White)
                        }
                    }
                }
                5 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Effects", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(StoryEffectPresets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = effectId == preset.id,
                                    onClick = { effectId = preset.id },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        if (!selectedIsVideo && selectedUri != null) {
                            Text("Crop Ratio", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CropAspectPreset.entries, key = { it.id }) { preset ->
                                    FilterChip(
                                        selected = cropPreset == preset,
                                        onClick = { cropPreset = preset },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Audience toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = audience == "public",
                    onClick = { audience = "public" },
                    label = { Text("Public (All)") }
                )
                FilterChip(
                    selected = audience == "followers",
                    onClick = { audience = "followers" },
                    label = { Text("Followers Only") }
                )
            }

            // Upload progress & error
            when (val u = uploadState) {
                is UploadProgressState.Uploading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Uploading Story… ${u.percent}%", color = StoryYellow, style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(
                            progress = { u.percent / 100f },
                            color = StoryPink,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                        )
                    }
                }
                is UploadProgressState.Error -> {
                    Text(u.message, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall)
                }
                else -> Unit
            }
            statusMessage?.let { Text(it, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall) }

            val canPublish = !isUploading && !audioUploading && (
                selectedUri != null || caption.isNotBlank() || stickerText.isNotBlank() || drawStrokes.isNotEmpty()
            )
            Button(
                onClick = { publishNow() },
                enabled = canPublish,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_story_button")
            ) {
                Text(
                    when {
                        uploadState is UploadProgressState.Uploading -> "Uploading Story…"
                        isSubmitting -> "Saving Story…"
                        statusMessage != null -> "Retry Story Upload"
                        else -> "Share to Story (24h)"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
