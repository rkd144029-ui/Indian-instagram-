package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import com.example.ui.theme.StoryPurple

/**
 * Instagram-style 3-option Upload Selection Menu opened by the Header '+' button:
 * 1. Post  — Photo/Video, Song, Tag People & Location (permanent on Profile)
 * 2. Story — Photo/Video, Text, Music, Stickers, Mention, Draw & Effects (24h auto-expire + Archive)
 * 3. Reel  — Short Video, Music, Cover Photo, Effects & Tag People
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateMenuPopup(
    onDismiss: () -> Unit,
    onSelectReel: () -> Unit,
    onSelectPost: () -> Unit,
    onSelectStory: () -> Unit,
    onSelectLive: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Create New",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFF0E1210)
                    )
                    Text(
                        text = "Indian Instagram Creator Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6B7280)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF0E1210))
                }
            }

            CreateMenuOptionRow(
                number = "1",
                title = "Post",
                subtitle = "Photo, Video, Song, Tag People & Location",
                icon = Icons.Rounded.GridOn,
                gradient = listOf(ChatPink, ChatPurple),
                tag = "create_menu_post",
                onClick = { onDismiss(); onSelectPost() }
            )

            CreateMenuOptionRow(
                number = "2",
                title = "Story",
                subtitle = "Photo/Video, Text, Music, Stickers, Mention, Draw & Effects (24h)",
                icon = Icons.Rounded.AutoAwesome,
                gradient = listOf(StoryPurple, ChatBlue),
                tag = "create_menu_story",
                onClick = { onDismiss(); onSelectStory() }
            )

            CreateMenuOptionRow(
                number = "3",
                title = "Reel",
                subtitle = "Short Video, Music, Cover Photo, Effects & Tag People",
                icon = Icons.Rounded.PlayCircle,
                gradient = listOf(StoryOrange, StoryPink),
                tag = "create_menu_reels",
                onClick = { onDismiss(); onSelectReel() }
            )
        }
    }
}

@Composable
private fun CreateMenuOptionRow(
    number: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(gradient))
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$number. $title",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp)
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2
                )
            }
        }
    }
}

/**
 * Honest Live Stream Setup dialog.
 * Per strict engineering rules, we NEVER simulate fake viewers, fake live chat, or fake video broadcasting.
 * Users can prepare their Live Title & Thumbnail and see exact SDK/API integration requirements.
 */
@Composable
fun LiveStreamSetupDialog(onDismiss: () -> Unit) {
    var liveTitle by remember { mutableStateOf("") }
    var thumbUri by remember { mutableStateOf<Uri?>(null) }

    val thumbPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) thumbUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFFF97316)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.LiveTv, contentDescription = "Live Streaming", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        },
        title = {
            Text(
                text = "Go Live (Setup)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color(0xFF0E1210)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = liveTitle,
                    onValueChange = { liveTitle = it.take(80) },
                    label = { Text("Live Stream Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("live_title_input")
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF3F4F6))
                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(14.dp))
                        .clickable {
                            thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbUri != null) {
                        AsyncImage(
                            model = thumbUri,
                            contentDescription = "Live thumbnail",
                            modifier = Modifier.fillMaxWidth().height(104.dp),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color(0xFFDC2626))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Thumbnail", style = MaterialTheme.typography.labelLarge, color = Color(0xFF374151))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Real Live Streaming SDK abhi connect nahi hai (no fake viewers/comments shown). Live broadcast shuru karne ke liye Secrets panel mein apna real WebRTC / RTMP SDK (jaise Agora, LiveKit ya YouTube Live API) key jodein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("live_setup_close_button")
            ) {
                Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
