package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.aspectRatio
import com.example.core.i18n.LocalAppStrings
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.CropAspectPreset
import com.example.ui.components.StoryEffectPresets
import com.example.ui.components.findStoryEffect
import com.example.ui.components.renderEditedPhotoToCache
import com.example.ui.components.storyColorFilter
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateContentSheet(
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onPublishPost: (
        caption: String,
        mediaUrl: String,
        hashtags: String,
        visibility: String,
        mediaUrls: List<String>,
        location: String,
        taggedPeople: String,
        musicTitle: String,
        musicArtist: String,
        musicAudioUrl: String
    ) -> Unit,
    onPublishReel: (caption: String, videoUrl: String, thumbUrl: String, hashtags: String) -> Unit,
    onPublishStory: (caption: String, mediaUrl: String, audience: String, mediaType: String, stickerText: String, musicTitle: String, musicArtist: String, musicAudioUrl: String) -> Unit,
    onPublishPostAwait: (suspend (
        caption: String,
        mediaUrl: String,
        hashtags: String,
        visibility: String,
        mediaUrls: List<String>,
        location: String,
        taggedPeople: String,
        musicTitle: String,
        musicArtist: String,
        musicAudioUrl: String,
        mediaType: String,
        clientPostId: String
    ) -> Result<Unit>)? = null,
    onPublishStoryAwait: (suspend (
        caption: String,
        mediaUrl: String,
        audience: String,
        mediaType: String,
        stickerText: String,
        musicTitle: String,
        musicArtist: String,
        musicAudioUrl: String,
        clientStoryId: String
    ) -> Result<Unit>)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember(context) { StorageRepository(context.applicationContext) }

    var tab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var step by remember { mutableIntStateOf(0) } // 0 = Pick & Edit (Preview/Crop/Filter), 1 = Details & Upload
    var cropPreset by remember { mutableStateOf(CropAspectPreset.ORIGINAL) }
    var effectId by remember { mutableStateOf("none") }
    val clientRequestId = remember { UUID.randomUUID().toString() }

    var caption by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var hashtags by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var taggedPeople by remember { mutableStateOf("") }
    var stickerText by remember { mutableStateOf("") }
    var musicTitle by remember { mutableStateOf("") }
    var musicArtist by remember { mutableStateOf("") }
    var musicAudioUrl by remember { mutableStateOf("") }
    var audioUploading by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var publishError by remember { mutableStateOf<String?>(null) }
    var visibility by remember { mutableStateOf("public") }
    var showUrlFields by remember { mutableStateOf(false) }

    var selectedLocalUri by remember { mutableStateOf<Uri?>(null) }
    var selectedMultiUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedIsVideo by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(false) }
    var uploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }
    var multiUploadLabel by remember { mutableStateOf("") }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pickerMessage by remember { mutableStateOf<String?>(null) }

    val galleryPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedLocalUri = uri
            selectedMultiUris = emptyList()
            selectedIsVideo = false
            previewPlaying = false
            uploadState = UploadProgressState.Idle
            pickerMessage = null
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedMultiUris = uris
            selectedLocalUri = uris.first()
            selectedIsVideo = false
            previewPlaying = false
            uploadState = UploadProgressState.Idle
            pickerMessage = null
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            audioUploading = true
            pickerMessage = null
            scope.launch {
                storageRepo.uploadAudioResumable(uri).collect { st ->
                    when (st) {
                        is UploadProgressState.Success -> {
                            musicAudioUrl = st.downloadUrl
                            audioUploading = false
                        }
                        is UploadProgressState.Error -> {
                            pickerMessage = st.message
                            audioUploading = false
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    val galleryVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedLocalUri = uri
            selectedMultiUris = emptyList()
            selectedIsVideo = true
            previewPlaying = false
            uploadState = UploadProgressState.Idle
            pickerMessage = null
        }
    }

    val cameraPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraPhotoUri
        if (success && uri != null) {
            selectedLocalUri = uri
            selectedIsVideo = false
            previewPlaying = false
            uploadState = UploadProgressState.Idle
            pickerMessage = null
        }
    }

    val cameraVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCameraVideoUri
        if (success && uri != null) {
            selectedLocalUri = uri
            selectedIsVideo = true
            previewPlaying = false
            uploadState = UploadProgressState.Idle
            pickerMessage = null
        }
    }

    fun startUploadAndPublish() {
        if (isSubmitting || uploadState is UploadProgressState.Uploading) return
        publishError = null
        val multi = selectedMultiUris
        val localUri = selectedLocalUri
        val needsEditRender = cropPreset != CropAspectPreset.ORIGINAL || effectId != "none"

        scope.launch {
            isSubmitting = true
            try {
                // Multi-photo carousel post
                if (tab == 0 && multi.size > 1) {
                    val uploadedUrls = mutableListOf<String>()
                    var failed = false
                    for ((idx, uri) in multi.withIndex()) {
                        multiUploadLabel = "Photo ${idx + 1} / ${multi.size}"
                        val uriToUpload = if (needsEditRender) {
                            renderEditedPhotoToCache(context, uri, cropPreset, effectId) ?: uri
                        } else uri
                        var lastState: UploadProgressState = UploadProgressState.Idle
                        storageRepo.uploadMediaResumable(uriToUpload, folder = "posts", isVideo = false).collect { st ->
                            lastState = st
                            uploadState = st
                        }
                        when (val fin = lastState) {
                            is UploadProgressState.Success -> uploadedUrls.add(fin.downloadUrl)
                            is UploadProgressState.Error -> {
                                publishError = fin.message
                                failed = true
                            }
                            else -> {
                                publishError = "Upload पूरा नहीं हो सका। कृपया पुनः प्रयास करें।"
                                failed = true
                            }
                        }
                        if (failed) break
                    }
                    multiUploadLabel = ""
                    if (!failed && uploadedUrls.isNotEmpty()) {
                        val awaitFn = onPublishPostAwait
                        if (awaitFn != null) {
                            val res = awaitFn(
                                caption, uploadedUrls.first(), hashtags, visibility, uploadedUrls,
                                location, taggedPeople, musicTitle, musicArtist, musicAudioUrl,
                                "image", clientRequestId
                            )
                            res.onSuccess { onDismiss() }
                                .onFailure { err -> publishError = err.localizedMessage ?: "Post save नहीं हो सकी। Retry दबाएं।" }
                        } else {
                            onPublishPost(caption, uploadedUrls.first(), hashtags, visibility, uploadedUrls, location, taggedPeople, musicTitle, musicArtist, musicAudioUrl)
                            onDismiss()
                        }
                    }
                    return@launch
                }

                // HTTPS URL or text-only publish (no local file upload needed)
                if (localUri == null) {
                    when (tab) {
                        1 -> {
                            onPublishReel(caption, videoUrl, mediaUrl, hashtags)
                            onDismiss()
                        }
                        2 -> {
                            val mt = if (mediaUrl.lowercase().contains(".mp4")) "video" else if (mediaUrl.startsWith("https://")) "image" else "text"
                            val awaitStory = onPublishStoryAwait
                            if (awaitStory != null) {
                                val res = awaitStory(caption, mediaUrl, visibility, mt, stickerText, musicTitle, musicArtist, musicAudioUrl, clientRequestId)
                                res.onSuccess { onDismiss() }
                                    .onFailure { err -> publishError = err.localizedMessage ?: "Story save नहीं हो सकी।" }
                            } else {
                                onPublishStory(caption, mediaUrl, visibility, mt, stickerText, musicTitle, musicArtist, musicAudioUrl)
                                onDismiss()
                            }
                        }
                        else -> {
                            val mt = when {
                                mediaUrl.isBlank() -> "text"
                                mediaUrl.lowercase().let { it.contains(".mp4") || it.contains(".webm") || it.contains(".mov") } -> "video"
                                else -> "image"
                            }
                            val awaitFn = onPublishPostAwait
                            if (awaitFn != null) {
                                val res = awaitFn(
                                    caption, mediaUrl, hashtags, visibility, emptyList(),
                                    location, taggedPeople, musicTitle, musicArtist, musicAudioUrl,
                                    mt, clientRequestId
                                )
                                res.onSuccess { onDismiss() }
                                    .onFailure { err -> publishError = err.localizedMessage ?: "Post save नहीं हो सकी। Retry दबाएं।" }
                            } else {
                                onPublishPost(caption, mediaUrl, hashtags, visibility, emptyList(), location, taggedPeople, musicTitle, musicArtist, musicAudioUrl)
                                onDismiss()
                            }
                        }
                    }
                    return@launch
                }

                // Single local photo or video upload
                val folder = when (tab) {
                    1 -> "reels"
                    2 -> "stories"
                    else -> "posts"
                }
                val uriToUpload = if (!selectedIsVideo && needsEditRender) {
                    renderEditedPhotoToCache(context, localUri, cropPreset, effectId) ?: localUri
                } else localUri

                var finalState: UploadProgressState = UploadProgressState.Idle
                storageRepo.uploadMediaResumable(
                    fileUri = uriToUpload,
                    folder = folder,
                    isVideo = selectedIsVideo
                ).collect { state ->
                    finalState = state
                    uploadState = state
                }

                when (val fin = finalState) {
                    is UploadProgressState.Success -> {
                        val uploadedUrl = fin.downloadUrl
                        val explicitType = if (selectedIsVideo) "video" else "image"
                        when (tab) {
                            1 -> {
                                onPublishReel(caption, uploadedUrl, mediaUrl, hashtags)
                                onDismiss()
                            }
                            2 -> {
                                val awaitStory = onPublishStoryAwait
                                if (awaitStory != null) {
                                    val res = awaitStory(caption, uploadedUrl, visibility, explicitType, stickerText, musicTitle, musicArtist, musicAudioUrl, clientRequestId)
                                    res.onSuccess { onDismiss() }
                                        .onFailure { err -> publishError = err.localizedMessage ?: "Story save नहीं हो सकी। Retry दबाएं।" }
                                } else {
                                    onPublishStory(caption, uploadedUrl, visibility, explicitType, stickerText, musicTitle, musicArtist, musicAudioUrl)
                                    onDismiss()
                                }
                            }
                            else -> {
                                val awaitFn = onPublishPostAwait
                                if (awaitFn != null) {
                                    val res = awaitFn(
                                        caption, uploadedUrl, hashtags, visibility, listOf(uploadedUrl),
                                        location, taggedPeople, musicTitle, musicArtist, musicAudioUrl,
                                        explicitType, clientRequestId
                                    )
                                    res.onSuccess { onDismiss() }
                                        .onFailure { err -> publishError = err.localizedMessage ?: "Post save नहीं हो सकी। Retry दबाएं।" }
                                } else {
                                    onPublishPost(caption, uploadedUrl, hashtags, visibility, listOf(uploadedUrl), location, taggedPeople, musicTitle, musicArtist, musicAudioUrl)
                                    onDismiss()
                                }
                            }
                        }
                    }
                    is UploadProgressState.Error -> publishError = fin.message
                    else -> publishError = "Upload पूरा नहीं हो सका। कृपया पुनः प्रयास करें।"
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    val isUploading = uploadState is UploadProgressState.Uploading || isSubmitting
    val effectPreset = findStoryEffect(effectId)

    ModalBottomSheet(
        onDismissRequest = { if (!isUploading) onDismiss() },
        containerColor = Color.White
    ) {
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
                    text = when (tab) {
                        1 -> strings.createReel
                        2 -> strings.addStory
                        else -> strings.createPost
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF0E1210)
                )
                IconButton(
                    onClick = {
                        if (isUploading) storageRepo.cancelActiveUpload()
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val labels = listOf("Post", "Reel / Video", "Story")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = tab == index,
                        onClick = {
                            if (!isUploading) {
                                tab = index
                                step = 0
                                uploadState = UploadProgressState.Idle
                                publishError = null
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            // Compact 2-step indicator: 1. Preview & Edit -> 2. Details & Upload
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (step == 0) ChatPurple else Color(0xFFF3F4F6),
                    modifier = Modifier.weight(1f).clickable(enabled = !isUploading) { step = 0 }
                ) {
                    Text(
                        text = "1. Preview & Edit",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (step == 0) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (step == 1) StoryPink else Color(0xFFF3F4F6),
                    modifier = Modifier.weight(1f).clickable(enabled = !isUploading) { step = 1 }
                ) {
                    Text(
                        text = "2. Details & Upload",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (step == 1) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                    )
                }
            }

            if (step == 0) {

            // Prominent dedicated Video Upload Button + Gallery Photo + Camera Photo/Video row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatPurple)))
                        .clickable(enabled = !isUploading) {
                            galleryVideoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                        .padding(vertical = 12.dp, horizontal = 10.dp)
                        .testTag("upload_video_gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Video Gallery", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }

                OutlinedButton(
                    onClick = {
                        galleryPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("upload_photo_gallery_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Photo Gallery", maxLines = 1)
                }
            }

            if (tab == 0) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("upload_multi_photo_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (selectedMultiUris.size > 1) "${selectedMultiUris.size} Photos Selected (Change)"
                        else "Multiple Photos (Carousel up to 10)"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val uri = StorageRepository.createCameraPhotoUri(context)
                            pendingCameraPhotoUri = uri
                            cameraPhotoLauncher.launch(uri)
                        }.onFailure {
                            pickerMessage = "Camera इस डिवाइस पर उपलब्ध नहीं है। Gallery से Photo चुनें।"
                        }
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("camera_photo_button")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera Photo", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            val uri = StorageRepository.createCameraVideoUri(context)
                            pendingCameraVideoUri = uri
                            cameraVideoLauncher.launch(uri)
                        }.onFailure {
                            pickerMessage = "Camera Video इस डिवाइस पर उपलब्ध नहीं है। Gallery से Video चुनें।"
                        }
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("camera_video_button")
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera Video", maxLines = 1)
                }
            }

            pickerMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }

            // Multi-Photo Carousel Preview Strip
            if (tab == 0 && selectedMultiUris.size > 1) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Carousel Preview (${selectedMultiUris.size} photos)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0E1210)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(selectedMultiUris) { idx, uri ->
                                Box(modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Photo ${idx + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                                    ) {
                                        Text("${idx + 1}", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (!isUploading) {
                                                val updated = selectedMultiUris.toMutableList().apply { removeAt(idx) }
                                                selectedMultiUris = updated
                                                selectedLocalUri = updated.firstOrNull()
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.TopEnd).size(26.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Photo / Video Preview
            selectedLocalUri?.takeIf { !(tab == 0 && selectedMultiUris.size > 1) }?.let { uri ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black)
                                .clickable { if (selectedIsVideo) previewPlaying = !previewPlaying },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedIsVideo) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setVideoURI(uri)
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                                if (previewPlaying) start() else seekTo(100)
                                            }
                                        }
                                    },
                                    update = { vv ->
                                        runCatching {
                                            if (previewPlaying) vv.start() else vv.pause()
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (!previewPlaying) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview video", tint = Color.White, modifier = Modifier.size(32.dp))
                                    }
                                }
                            } else {
                                val imgScale = if (cropPreset == CropAspectPreset.ORIGINAL) ContentScale.Crop else ContentScale.Fit
                                val cropRatio = cropPreset.ratio
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Selected photo preview",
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
                                if (effectPreset.tintOverlay != Color.Transparent) {
                                    Box(modifier = Modifier.fillMaxSize().background(effectPreset.tintOverlay))
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (!isUploading) {
                                        selectedLocalUri = null
                                        previewPlaying = false
                                        uploadState = UploadProgressState.Idle
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove media", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }

                        val sizeBytes = remember(uri) { storageRepo.getFileSizeBytes(uri) }
                        val sizeLabel = if (sizeBytes > 0) formatFileSize(sizeBytes) else "Ready"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedIsVideo) "Video Preview · $sizeLabel (tap to play/pause)" else "Photo Preview · $sizeLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF374151)
                            )
                            Text(
                                text = "Resumable Upload",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChatPurple
                            )
                        }
                    }
                }
            }

            // Real Crop & Filter controls shown right below the preview for photos
            if (!selectedIsVideo && (selectedLocalUri != null || selectedMultiUris.isNotEmpty())) {
                Text("Crop Ratio", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0E1210))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CropAspectPreset.entries, key = { it.id }) { preset ->
                        FilterChip(
                            selected = cropPreset == preset,
                            onClick = { cropPreset = preset },
                            enabled = !isUploading,
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("crop_chip_${preset.id}")
                        )
                    }
                }
                Text("Filter / Effect", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0E1210))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StoryEffectPresets, key = { it.id }) { preset ->
                        FilterChip(
                            selected = effectId == preset.id,
                            onClick = { effectId = preset.id },
                            enabled = !isUploading,
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("effect_chip_${preset.id}")
                        )
                    }
                }
            }

            // URL option accessible in Step 0 too
            TextButton(onClick = { showUrlFields = !showUrlFields }) {
                Text(if (showUrlFields) "Hide HTTPS URL fields" else "Or paste HTTPS photo/video URL")
            }
            if (showUrlFields) {
                if (tab == 1) {
                    OutlinedTextField(
                        value = videoUrl,
                        onValueChange = { videoUrl = it },
                        label = { Text(strings.videoUrlHint) },
                        placeholder = { Text("https://example.com/reel.mp4") },
                        singleLine = true,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("composer_video_url_input")
                    )
                }
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it },
                    label = { Text(if (tab == 1) "Thumbnail HTTPS URL (optional)" else strings.imageUrlHint) },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("composer_media_url_input")
                )
            }

            val canProceed = when (tab) {
                1 -> (selectedLocalUri != null && selectedIsVideo) || videoUrl.trim().startsWith("https://")
                else -> true // allows text-only Post/Story or selected media
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (canProceed) Brush.linearGradient(listOf(StoryOrange, ChatPink, ChatBlue))
                        else Brush.linearGradient(listOf(Color(0xFFD1D5DB), Color(0xFFD1D5DB)))
                    )
                    .clickable(enabled = canProceed) { step = 1 }
                    .testTag("composer_next_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedLocalUri != null || selectedMultiUris.isNotEmpty() || videoUrl.startsWith("https://") || mediaUrl.startsWith("https://"))
                        "Next · Add Music & Caption"
                    else
                        "Next · Write Caption",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            } else {
            // STEP 1: Compact edited preview header + Music, Caption, Tags, Audience & Upload
            if (selectedLocalUri != null || selectedMultiUris.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedIsVideo) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                            } else {
                                AsyncImage(
                                    model = selectedMultiUris.firstOrNull() ?: selectedLocalUri,
                                    contentDescription = "Edited preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    colorFilter = storyColorFilter(effectId)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    selectedMultiUris.size > 1 -> "${selectedMultiUris.size} Photos Carousel"
                                    selectedIsVideo -> "Video Ready to Upload"
                                    else -> "Photo Ready · ${cropPreset.label}"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0E1210)
                            )
                            Text(
                                text = "Filter: ${effectPreset.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6B7280)
                            )
                        }
                        TextButton(onClick = { if (!isUploading) step = 0 }) {
                            Text("Edit")
                        }
                    }
                }
            } else {
                TextButton(onClick = { if (!isUploading) step = 0 }) {
                    Text("← Back to Pick Photo/Video")
                }
            }

            // Resumable Upload Progress Card
            when (val uState = uploadState) {
                is UploadProgressState.Uploading -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF5F3FF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildString {
                                        if (multiUploadLabel.isNotEmpty()) append("$multiUploadLabel · ")
                                        append(if (uState.paused) "Upload Paused (${uState.percent}%)" else "Uploading… ${uState.percent}%")
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = ChatPurple
                                )
                                Text(
                                    text = "${formatFileSize(uState.bytesTransferred)} / ${formatFileSize(uState.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF4B5563)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { uState.percent / 100f },
                                color = ChatPink,
                                trackColor = Color(0xFFE5E7EB),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (uState.paused) storageRepo.resumeActiveUpload()
                                        else storageRepo.pauseActiveUpload()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (uState.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (uState.paused) "Resume" else "Pause")
                                }
                                OutlinedButton(
                                    onClick = {
                                        storageRepo.cancelActiveUpload()
                                        uploadState = UploadProgressState.Idle
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
                is UploadProgressState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFEE2E2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF7F1D1D)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { startUploadAndPublish() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", color = Color.White)
                                }
                                if (uState.isStorageNotConfigured) {
                                    TextButton(onClick = { showUrlFields = true }) {
                                        Text("Use HTTPS URL")
                                    }
                                }
                            }
                        }
                    }
                }
                is UploadProgressState.Success -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                        Spacer(Modifier.width(6.dp))
                        Text("Uploaded successfully!", color = EmeraldBright, style = MaterialTheme.typography.labelLarge)
                    }
                }
                UploadProgressState.Idle -> Unit
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(if (tab == 2) 240 else 1000) },
                label = { Text(strings.captionHint) },
                maxLines = 3,
                enabled = !isUploading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("composer_caption_input")
            )

            if (tab != 2) {
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = { hashtags = it },
                    label = { Text(strings.hashtagsHint) },
                    singleLine = true,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("composer_hashtags_input")
                )
            }

            if (tab == 0) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(100) },
                    label = { Text("Location (optional)") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StoryPink) },
                    singleLine = true,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("composer_location_input")
                )
                OutlinedTextField(
                    value = taggedPeople,
                    onValueChange = { taggedPeople = it.take(200) },
                    label = { Text("Tag People (@username, comma separated)") },
                    singleLine = true,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("composer_tag_people_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = musicTitle,
                        onValueChange = { musicTitle = it.take(80) },
                        label = { Text("Add Song Name") },
                        leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ChatPurple) },
                        singleLine = true,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("post_music_title_input")
                    )
                    OutlinedTextField(
                        value = musicArtist,
                        onValueChange = { musicArtist = it.take(80) },
                        label = { Text("Artist") },
                        singleLine = true,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.85f)
                    )
                }
                OutlinedButton(
                    onClick = { audioPicker.launch("audio/*") },
                    enabled = !isUploading && !audioUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("post_pick_audio_button")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            audioUploading -> "Uploading song clip…"
                            musicAudioUrl.isNotBlank() -> "Song Clip Attached ✓"
                            else -> "Upload Song Clip (MP3/M4A)"
                        }
                    )
                }
                Text(
                    "Post हमेशा आपकी Profile पर रहेगा जब तक आप Delete या Archive न करें।",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6B7280)
                )
            }

            if (tab == 2) {
                val quickStickers = listOf("🇮🇳 Jai Hind", "🔥 Trending", "✨ Vibe", "❤️ Love", "🎉 Party", "🙏 Namaste")
                Text("Stickers (24h Story)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickStickers) { st ->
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
                    label = { Text("Custom Sticker Text (optional)") },
                    singleLine = true,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("story_sticker_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = musicTitle,
                        onValueChange = { musicTitle = it.take(80) },
                        label = { Text("Song Name") },
                        leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ChatPurple) },
                        singleLine = true,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("story_music_title_input")
                    )
                    OutlinedTextField(
                        value = musicArtist,
                        onValueChange = { musicArtist = it.take(80) },
                        label = { Text("Artist") },
                        singleLine = true,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.85f)
                    )
                }
                OutlinedButton(
                    onClick = { audioPicker.launch("audio/*") },
                    enabled = !isUploading && !audioUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("story_pick_audio_button")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            audioUploading -> "Uploading music clip…"
                            musicAudioUrl.isNotBlank() -> "Music Clip Attached ✓"
                            else -> "Upload Music Clip (MP3/M4A)"
                        }
                    )
                }
            }

            if (tab == 0 || tab == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        enabled = !isUploading,
                        label = { Text(strings.storyAudiencePublic) }
                    )
                    FilterChip(
                        selected = visibility == "followers",
                        onClick = { visibility = "followers" },
                        enabled = !isUploading,
                        label = { Text(strings.storyAudienceFollowers) }
                    )
                }
            }

            publishError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFF7F1D1D), modifier = Modifier.weight(1f))
                    }
                }
            }

            val canPublish = !isUploading && !audioUploading && when (tab) {
                1 -> (selectedLocalUri != null && selectedIsVideo) || videoUrl.trim().startsWith("https://")
                2 -> selectedLocalUri != null || caption.isNotBlank() || stickerText.isNotBlank() || mediaUrl.trim().startsWith("https://")
                else -> selectedMultiUris.isNotEmpty() || selectedLocalUri != null || caption.isNotBlank() || mediaUrl.trim().startsWith("https://")
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (canPublish) Brush.linearGradient(listOf(StoryOrange, ChatPink, ChatBlue))
                        else Brush.linearGradient(listOf(Color(0xFFD1D5DB), Color(0xFFD1D5DB)))
                    )
                    .clickable(enabled = canPublish) { startUploadAndPublish() }
                    .testTag("publish_content_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        uploadState is UploadProgressState.Uploading -> "Uploading…"
                        isSubmitting -> "Saving…"
                        publishError != null -> "Retry Upload & ${strings.publish}"
                        selectedLocalUri != null || selectedMultiUris.isNotEmpty() -> "Upload & ${strings.publish}"
                        else -> strings.publish
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            } // end step == 1
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
