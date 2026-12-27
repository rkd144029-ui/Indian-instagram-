package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ReelDraftStore
import com.example.data.local.SavedReelEntry
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun ReelPostingDetailsScreen(
    ownerKey: String,
    isLocalMode: Boolean,
    state: ReelComposerState,
    onStateChange: (ReelComposerState) -> Unit,
    onBack: () -> Unit,
    onOpenMoreOptions: () -> Unit,
    onSaveDraft: () -> Unit,
    onPublishedCloud: suspend (
        caption: String,
        videoUrl: String,
        thumbnailUrl: String,
        hashtags: String,
        visibility: String,
        extras: Map<String, Any>,
        shareToStory: Boolean
    ) -> Result<String>,
    onSuccessClose: (SavedReelEntry?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember(context) { StorageRepository(context) }
    val draftStore = remember(context) { ReelDraftStore(context) }

    var isUploading by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var uploadPercent by remember { mutableIntStateOf(0) }
    var uploadStage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var uploadJob by remember { mutableStateOf<Job?>(null) }

    var showPollFields by remember { mutableStateOf(state.pollQuestion.isNotBlank()) }
    var showPromptField by remember { mutableStateOf(state.promptText.isNotBlank()) }
    var showTagField by remember { mutableStateOf(state.taggedPeople.isNotBlank()) }
    var showLocationField by remember { mutableStateOf(state.location.isNotBlank()) }
    var showLinkField by remember { mutableStateOf(state.linkUrl.isNotBlank()) }
    var showRenameAudio by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onStateChange(state.copy(coverUri = uri))
    }

    val startShare: () -> Unit = share@{
        if (isUploading) return@share
        val vUri = state.videoUri
        if (vUri == null) {
            errorMessage = "वीडियो उपलब्ध नहीं है। कृपया Step 1 पर जाकर वीडियो चुनें।"
        } else if (state.linkUrl.isNotBlank() && !state.linkUrl.trim().startsWith("https://")) {
            errorMessage = "Link केवल सुरक्षित https:// URL होना चाहिए।"
        } else {
            errorMessage = null
            isUploading = true
            isPaused = false
            uploadPercent = 5

            uploadJob = scope.launch {
                if (isLocalMode) {
                    uploadStage = "Saving video permanently to your profile..."
                    // Ensure a real cover image exists before persisting
                    val coverUri = state.coverUri ?: extractVideoThumbnailFile(context, vUri, 500L)?.let(Uri::fromFile)
                    val saveRes = draftStore.saveEntry(
                        entry = state.toSavedEntry(ownerKey = ownerKey, isDraft = false),
                        videoUri = vUri,
                        coverUri = coverUri,
                        voiceoverUri = state.voiceoverUri
                    )
                    isUploading = false
                    saveRes.onSuccess { saved ->
                        uploadPercent = 100
                        Toast.makeText(context, "Reel आपके Profile और Reels सेक्शन में सेव हो गई!", Toast.LENGTH_SHORT).show()
                        if (state.shareToWhatsApp) {
                            shareReelExternal(context, "com.whatsapp", state.caption, "")
                        } else if (state.shareToFacebook) {
                            shareReelExternal(context, "com.facebook.katana", state.caption, "")
                        }
                        onSuccessClose(saved)
                    }.onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Local save failed. Please retry."
                    }
                } else {
                    // 1. Upload Video to Firebase Storage (real resumable upload)
                    uploadStage = "Uploading video to Cloud Storage..."
                    val uploadedVideoUrl = uploadUriAndAwait(
                        repo = storageRepo,
                        uri = vUri,
                        folder = "reels",
                        isVideo = true,
                        onProgress = { pct -> uploadPercent = (pct * 0.72f).toInt().coerceIn(5, 72) },
                        onError = { msg -> errorMessage = msg }
                    )
                    if (uploadedVideoUrl == null) {
                        isUploading = false
                        return@launch
                    }

                    // 2. Upload Cover Thumbnail (custom or auto-extracted frame)
                    uploadStage = "Uploading cover thumbnail..."
                    var uploadedCoverUrl = ""
                    val coverToUpload = state.coverUri ?: extractVideoThumbnailFile(context, vUri, 500L)?.let(Uri::fromFile)
                    if (coverToUpload != null) {
                        uploadedCoverUrl = uploadUriAndAwait(
                            repo = storageRepo,
                            uri = coverToUpload,
                            folder = "reels",
                            isVideo = false,
                            onProgress = { pct -> uploadPercent = 72 + (pct * 0.14f).toInt() },
                            onError = { /* Non-fatal thumbnail error; keep real video URL */ }
                        ).orEmpty()
                    }

                    // 3. Upload Voiceover (if recorded)
                    var uploadedVoiceUrl = ""
                    if (state.voiceoverUri != null) {
                        uploadStage = "Uploading voiceover..."
                        uploadedVoiceUrl = uploadAudioAndAwait(
                            repo = storageRepo,
                            uri = state.voiceoverUri,
                            onProgress = { pct -> uploadPercent = 86 + (pct * 0.05f).toInt() }
                        ).orEmpty()
                    }

                    // 4. Upload Custom Audio file (if selected)
                    var uploadedAudioUrl = ""
                    if (state.audioUri != null) {
                        uploadStage = "Uploading audio track..."
                        uploadedAudioUrl = uploadAudioAndAwait(
                            repo = storageRepo,
                            uri = state.audioUri,
                            onProgress = { pct -> uploadPercent = 91 + (pct * 0.04f).toInt() }
                        ).orEmpty()
                    }

                    // 5. Commit permanent Reel document to Cloud Firestore (ONLY close on confirmed success!)
                    uploadStage = "Saving Reel to Database..."
                    uploadPercent = 96
                    val extras = state.toFirestoreExtras(
                        uploadedAudioUrl = uploadedAudioUrl,
                        uploadedVoiceoverUrl = uploadedVoiceUrl
                    )
                    val dbRes = onPublishedCloud(
                        state.caption,
                        uploadedVideoUrl,
                        uploadedCoverUrl,
                        state.hashtags,
                        state.visibility,
                        extras,
                        state.shareToStory
                    )
                    isUploading = false
                    dbRes.onSuccess {
                        uploadPercent = 100
                        if (state.shareToWhatsApp) {
                            shareReelExternal(context, "com.whatsapp", state.caption, uploadedVideoUrl)
                        } else if (state.shareToFacebook) {
                            shareReelExternal(context, "com.facebook.katana", state.caption, uploadedVideoUrl)
                        }
                        onSuccessClose(null)
                    }.onFailure { err ->
                        errorMessage = "Database में सेव नहीं हो सकी: ${err.localizedMessage ?: "unknown error"}"
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, enabled = !isUploading) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("New Reel", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                Text("Step 3 of 3 · Posting Details", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.width(48.dp))
        }

        // Scrollable form body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cover + Caption Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp, 128.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E1E28))
                        .clickable(enabled = !isUploading) {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    if (state.coverUri != null) {
                        AsyncImage(
                            model = state.coverUri,
                            contentDescription = "Reel cover",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.align(Alignment.Center).size(32.dp)
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        Text(
                            "Edit Cover",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 10.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.caption,
                        onValueChange = { onStateChange(state.copy(caption = it.take(600))) },
                        placeholder = { Text("Write a caption...", color = Color.White.copy(alpha = 0.5f)) },
                        minLines = 3,
                        maxLines = 5,
                        colors = darkTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reel_caption_input")
                    )
                    OutlinedTextField(
                        value = state.hashtags,
                        onValueChange = { onStateChange(state.copy(hashtags = it.take(200))) },
                        placeholder = { Text("#reels #india #viral", color = Color.White.copy(alpha = 0.5f)) },
                        leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, tint = Color(0xFFFCAF45), modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = darkTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Quick chips: Poll & Prompt
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showPollFields,
                    onClick = { showPollFields = !showPollFields },
                    label = { Text("Poll") },
                    leadingIcon = { Icon(Icons.Rounded.Poll, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPink, selectedLabelColor = Color.White, labelColor = Color.White)
                )
                FilterChip(
                    selected = showPromptField,
                    onClick = { showPromptField = !showPromptField },
                    label = { Text("Prompt") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPurple, selectedLabelColor = Color.White, labelColor = Color.White)
                )
            }

            if (showPollFields) {
                Surface(color = Color(0xFF17171F), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.pollQuestion,
                            onValueChange = { onStateChange(state.copy(pollQuestion = it.take(120))) },
                            label = { Text("Poll Question", color = Color.White.copy(alpha = 0.7f)) },
                            singleLine = true,
                            colors = darkTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.pollOption1,
                                onValueChange = { onStateChange(state.copy(pollOption1 = it.take(40))) },
                                label = { Text("Option 1", color = Color.White.copy(alpha = 0.7f)) },
                                singleLine = true,
                                colors = darkTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.pollOption2,
                                onValueChange = { onStateChange(state.copy(pollOption2 = it.take(40))) },
                                label = { Text("Option 2", color = Color.White.copy(alpha = 0.7f)) },
                                singleLine = true,
                                colors = darkTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (showPromptField) {
                OutlinedTextField(
                    value = state.promptText,
                    onValueChange = { onStateChange(state.copy(promptText = it.take(120))) },
                    label = { Text("Add Yours / Prompt", color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Expandable detail rows
            ReelOptionRow(Icons.Rounded.PersonAdd, "Tag People", state.taggedPeople.ifBlank { "Add usernames" }) {
                showTagField = !showTagField
            }
            if (showTagField) {
                OutlinedTextField(
                    value = state.taggedPeople,
                    onValueChange = { onStateChange(state.copy(taggedPeople = it.take(160))) },
                    placeholder = { Text("@friend1, @friend2", color = Color.White.copy(alpha = 0.5f)) },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ReelOptionRow(Icons.Rounded.LocationOn, "Add Location", state.location.ifBlank { "Mumbai, Delhi, Jaipur..." }) {
                showLocationField = !showLocationField
            }
            if (showLocationField) {
                OutlinedTextField(
                    value = state.location,
                    onValueChange = { onStateChange(state.copy(location = it.take(100))) },
                    placeholder = { Text("City or place name", color = Color.White.copy(alpha = 0.5f)) },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ReelOptionRow(Icons.Rounded.Link, "Add Link", state.linkUrl.ifBlank { "HTTPS link (optional)" }) {
                showLinkField = !showLinkField
            }
            if (showLinkField) {
                OutlinedTextField(
                    value = state.linkUrl,
                    onValueChange = { onStateChange(state.copy(linkUrl = it.take(300))) },
                    placeholder = { Text("https://example.com", color = Color.White.copy(alpha = 0.5f)) },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ReelOptionRow(Icons.Rounded.MusicNote, "Rename Audio", state.audioTitle.ifBlank { "Original audio" }) {
                showRenameAudio = !showRenameAudio
            }
            if (showRenameAudio) {
                OutlinedTextField(
                    value = state.audioTitle,
                    onValueChange = { onStateChange(state.copy(audioTitle = it.take(80))) },
                    label = { Text("Audio Name", color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Toggles
            ReelSwitchRow(Icons.Rounded.AutoAwesome, "Add AI Label", "Mark if created or edited with AI", state.isAiGenerated) {
                onStateChange(state.copy(isAiGenerated = it))
            }

            // Audience selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(if (state.visibility == "public") Icons.Rounded.Public else Icons.Rounded.Groups, contentDescription = null, tint = Color.White)
                    Text("Audience", color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.visibility == "public",
                        onClick = { onStateChange(state.copy(visibility = "public")) },
                        label = { Text("Everyone") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPink, selectedLabelColor = Color.White, labelColor = Color.White)
                    )
                    FilterChip(
                        selected = state.visibility == "followers",
                        onClick = { onStateChange(state.copy(visibility = "followers")) },
                        label = { Text("Followers") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPurple, selectedLabelColor = Color.White, labelColor = Color.White)
                    )
                }
            }

            ReelSwitchRow(Icons.Rounded.PlayArrow, "Trial Reel", "Share quietly on your profile first", state.isTrialReel) {
                onStateChange(state.copy(isTrialReel = it))
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Text("Also Share On", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            ReelSwitchRow(Icons.Rounded.Share, "Your Story", "Automatically cross-post Reel to Stories", state.shareToStory) {
                onStateChange(state.copy(shareToStory = it))
            }
            ReelSwitchRow(Icons.Rounded.Share, "WhatsApp", "Open WhatsApp share after publishing", state.shareToWhatsApp) {
                onStateChange(state.copy(shareToWhatsApp = it))
            }
            ReelSwitchRow(Icons.Rounded.Share, "Facebook", "Open Facebook share after publishing", state.shareToFacebook) {
                onStateChange(state.copy(shareToFacebook = it))
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Dedicated More Options entry
            Surface(
                onClick = onOpenMoreOptions,
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF17171F),
                modifier = Modifier.testTag("reel_more_options_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("More options", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Products, Reminder, Gifts, Schedule, Quality, Template, Likes & Download",
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open more options", tint = Color.White)
                }
            }

            // Live Upload Progress
            if (isUploading) {
                Surface(color = Color(0xFF1C1C28), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(uploadStage, color = Color.White, style = MaterialTheme.typography.labelLarge)
                            Text("$uploadPercent%", color = Color(0xFFFCAF45), fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { uploadPercent / 100f },
                            color = StoryPink,
                            trackColor = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!isLocalMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (isPaused) storageRepo.resumeActiveUpload() else storageRepo.pauseActiveUpload()
                                        isPaused = !isPaused
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPaused) "Resume" else "Pause", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        storageRepo.cancelActiveUpload()
                                        uploadJob?.cancel()
                                        isUploading = false
                                        errorMessage = "Upload रद्द किया गया।"
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel", color = Color(0xFFFCA5A5))
                                }
                            }
                        }
                    }
                }
            }

            // Real Error Banner + Retry
            if (errorMessage != null) {
                Surface(color = Color(0xFF3F131A), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFFCA5A5))
                            Text("Upload Error", color = Color(0xFFFCA5A5), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                        Text(errorMessage.orEmpty(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = startShare) {
                            Text("Retry Upload", color = Color(0xFFFCAF45), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        // Sticky Bottom Bar: Save Draft | Share
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111116))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSaveDraft,
                enabled = !isUploading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("reel_save_draft_button")
            ) {
                Icon(Icons.Rounded.Drafts, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Draft", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(listOf(StoryOrange, StoryPink, StoryPurple))
                    )
                    .clickable(enabled = !isUploading, onClick = startShare)
                    .testTag("reel_share_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isUploading) "Uploading..." else if (errorMessage != null) "Retry Share" else "Share",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }
}

@Composable
fun ReelMoreOptionsScreen(
    state: ReelComposerState,
    onStateChange: (ReelComposerState) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("More options", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Product Tagging / Details
            Surface(color = Color(0xFF17171F), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = Color(0xFFFCAF45))
                        Text("Add Products", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedTextField(
                        value = state.productTitle,
                        onValueChange = { onStateChange(state.copy(productTitle = it.take(80))) },
                        label = { Text("Product Name", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = darkTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.productPriceInr,
                            onValueChange = { onStateChange(state.copy(productPriceInr = it.filter(Char::isDigit).take(7))) },
                            label = { Text("Price (₹)", color = Color.White.copy(alpha = 0.7f)) },
                            singleLine = true,
                            colors = darkTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.productLink,
                            onValueChange = { onStateChange(state.copy(productLink = it.take(300))) },
                            label = { Text("Product HTTPS Link", color = Color.White.copy(alpha = 0.7f)) },
                            singleLine = true,
                            colors = darkTextFieldColors(),
                            modifier = Modifier.weight(1.5f)
                        )
                    }
                }
            }

            // Reminder & Content/Ad Labels
            OutlinedTextField(
                value = state.reminderText,
                onValueChange = { onStateChange(state.copy(reminderText = it.take(100))) },
                label = { Text("Add Reminder (Event / Launch)", color = Color.White.copy(alpha = 0.7f)) },
                leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFFFCAF45)) },
                singleLine = true,
                colors = darkTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.adLabel,
                onValueChange = { onStateChange(state.copy(adLabel = it.take(60))) },
                label = { Text("Content & Ad Label (e.g. Paid Partnership)", color = Color.White.copy(alpha = 0.7f)) },
                singleLine = true,
                colors = darkTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Schedule Reel (honest local-saved metadata)
            Surface(color = Color(0xFF17171F), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFF93C5FD))
                        Text("Schedule this Reel", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Now" to 0L, "+1 Hour" to 3_600_000L, "+24 Hours" to 86_400_000L).forEach { (label, offset) ->
                            val selected = (offset == 0L && state.scheduledAtMs == 0L) || (offset > 0L && state.scheduledDateLabel == label)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val ts = if (offset == 0L) 0L else System.currentTimeMillis() + offset
                                    onStateChange(state.copy(scheduledAtMs = ts, scheduledDateLabel = label))
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPink, selectedLabelColor = Color.White, labelColor = Color.White)
                            )
                        }
                    }
                    Text(
                        "Note: Scheduled badge saves immediately; automatic background cloud publishing requires Cloud Functions.",
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Gifts (honest note)
            ReelSwitchRow(
                Icons.Rounded.AutoAwesome,
                "Allow Gifts",
                "Badge saved on Reel (live payout transfers need payment gateway backend)",
                state.allowGifts
            ) { onStateChange(state.copy(allowGifts = it)) }

            ReelSwitchRow(
                Icons.Rounded.Hd,
                "Upload at Highest Quality",
                "Preserve full selected video bitrate & resolution",
                state.highQuality
            ) { onStateChange(state.copy(highQuality = it)) }

            ReelSwitchRow(
                Icons.Rounded.AutoAwesome,
                "Don't Let Others Use as Template",
                "Prevent remixing this Reel's structure",
                !state.allowTemplate
            ) { block -> onStateChange(state.copy(allowTemplate = !block)) }

            // Voice Translations
            Surface(color = Color(0xFF17171F), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = Color(0xFF4ADE80))
                        Text("Voice Translations", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Off" to "", "Hindi" to "hi", "English" to "en", "Tamil" to "ta").forEach { (label, code) ->
                            FilterChip(
                                selected = state.voiceTranslation == code,
                                onClick = { onStateChange(state.copy(voiceTranslation = code)) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StoryPurple, selectedLabelColor = Color.White, labelColor = Color.White)
                            )
                        }
                    }
                    Text(
                        "Preference saved on Reel. Automatic AI audio dubbing requires a cloud dubbing service.",
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            ReelSwitchRow(Icons.Rounded.FavoriteBorder, "Hide Like Count", "Hide total likes from viewers", state.hideLikeCount) {
                onStateChange(state.copy(hideLikeCount = it))
            }
            ReelSwitchRow(Icons.Rounded.Share, "Hide Share Count", "Hide total shares from viewers", state.hideShareCount) {
                onStateChange(state.copy(hideShareCount = it))
            }
            ReelSwitchRow(Icons.Rounded.Download, "Allow People to Download Reels", "Enable Download button on this Reel", state.allowDownloads) {
                onStateChange(state.copy(allowDownloads = it))
            }

            Button(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ReelOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Column {
                Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
    }
}

@Composable
private fun ReelSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Column {
                Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.labelSmall)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = StoryPink, checkedThumbColor = Color.White)
        )
    }
}

private suspend fun uploadUriAndAwait(
    repo: StorageRepository,
    uri: Uri,
    folder: String,
    isVideo: Boolean,
    onProgress: (Int) -> Unit,
    onError: (String) -> Unit
): String? {
    var result: String? = null
    repo.uploadMediaResumable(uri, folder, isVideo).collect { progress ->
        when (progress) {
            is UploadProgressState.Uploading -> onProgress(progress.percent)
            is UploadProgressState.Success -> result = progress.downloadUrl
            is UploadProgressState.Error -> onError(progress.message)
            UploadProgressState.Idle -> {}
        }
    }
    return result
}

private suspend fun uploadAudioAndAwait(
    repo: StorageRepository,
    uri: Uri,
    onProgress: (Int) -> Unit
): String? {
    var result: String? = null
    repo.uploadAudioResumable(uri).collect { progress ->
        when (progress) {
            is UploadProgressState.Uploading -> onProgress(progress.percent)
            is UploadProgressState.Success -> result = progress.downloadUrl
            is UploadProgressState.Error -> {}
            UploadProgressState.Idle -> {}
        }
    }
    return result
}
