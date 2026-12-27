package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.formatRelativeTime
import com.example.data.model.Comment
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SaffronBright
import com.example.ui.theme.SaffronPrimary

/** Exact uploaded Indian Instagram logo image without cropping or modification. */
@Composable
fun BrandLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Image(
        painter = painterResource(id = R.drawable.img_indian_instagram_logo),
        contentDescription = "Indian Instagram logo",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.14f))
    )
}

@Composable
fun BrandGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(SaffronPrimary, SaffronBright, EmeraldBright)
)

fun storyRingBrush(): Brush = Brush.sweepGradient(
    colors = listOf(
        Color(0xFFFCAF45),
        Color(0xFFF77737),
        Color(0xFFE1306C),
        Color(0xFFC13584),
        Color(0xFF833AB4),
        Color(0xFFFCAF45)
    )
)

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000f).replace(".0M", "M")
    count >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", count / 1_000f).replace(".0K", "K")
    else -> count.toString()
}

@Composable
fun UserAvatar(
    imageUrl: String,
    displayName: String,
    size: Dp = 42.dp,
    showStoryRing: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "I"
    val ringModifier = if (showStoryRing) {
        Modifier
            .border(width = 2.5.dp, brush = storyRingBrush(), shape = CircleShape)
            .padding(3.dp)
            .border(width = 1.5.dp, color = MaterialTheme.colorScheme.surface, shape = CircleShape)
            .padding(1.5.dp)
    } else Modifier

    val baseModifier = Modifier
        .size(size)
        .clip(CircleShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Box(
        modifier = Modifier
            .then(ringModifier)
            .then(baseModifier)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.startsWith("https://") || imageUrl.startsWith("content://") || imageUrl.startsWith("file://")) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "$displayName avatar",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Verified creator",
        tint = EmeraldBright,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun TricolorDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
    ) {
        Box(Modifier.weight(1f).fillMaxSize().background(SaffronPrimary))
        Box(Modifier.weight(1f).fillMaxSize().background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)))
        Box(Modifier.weight(1f).fillMaxSize().background(EmeraldPrimary))
    }
}

@Composable
fun FollowActionButton(
    isFollowing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    if (isFollowing) {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            modifier = modifier.testTag("unfollow_button")
        ) {
            Text(strings.following, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = modifier.testTag("follow_button")
        ) {
            Text(strings.follow, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    comments: List<Comment>,
    onDismiss: () -> Unit,
    onSubmit: (text: String, parentCommentId: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${strings.comment}s (${comments.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close comments")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            if (comments.isEmpty()) {
                Text(
                    text = "Start the conversation with a thoughtful comment.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val groupedComments = remember(comments) { groupCommentsWithReplies(comments) }
                    groupedComments.take(150).forEach { c ->
                        val isReply = c.parentCommentId.isNotBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (isReply) 28.dp else 0.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            UserAvatar(c.authorAvatarUrl, c.authorUsername, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "@${c.authorUsername}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    val ts = c.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                    Text(
                                        formatRelativeTime(ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(c.text, style = MaterialTheme.typography.bodyMedium)
                                if (!isReply) {
                                    Text(
                                        text = strings.replyLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { replyingTo = c }
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            replyingTo?.let { parent ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Replying to @${parent.authorUsername}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(onClick = { replyingTo = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(strings.writeCommentHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSubmit(draft, replyingTo?.id.orEmpty())
                            draft = ""
                            replyingTo = null
                        }
                    },
                    modifier = Modifier.testTag("comment_send_button")
                ) {
                    Icon(
                        Icons.Rounded.Send,
                        contentDescription = strings.send,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBottomSheet(
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val reasons = listOf("Spam or scam", "Harassment or hate", "Unsafe content", "Impersonation", "Privacy violation")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("${strings.report} $targetLabel", style = MaterialTheme.typography.titleLarge)
            reasons.forEach { reason ->
                val selected = selectedReason == reason
                Surface(
                    onClick = { selectedReason = reason },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        reason,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text("Optional context") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = { onSubmit(selectedReason, details) },
                    modifier = Modifier.weight(1f).testTag("submit_report_button")
                ) {
                    Text(strings.report)
                }
            }
        }
    }
}

/**
 * Pure helper ordering top-level comments chronologically and nesting each reply
 * directly underneath its parent comment.
 */
fun groupCommentsWithReplies(comments: List<Comment>): List<Comment> {
    if (comments.isEmpty()) return emptyList()
    val byId = comments.associateBy { it.id }
    val repliesByParent = comments
        .filter { it.parentCommentId.isNotBlank() && it.parentCommentId in byId }
        .groupBy { it.parentCommentId }
    val topLevel = comments.filter { it.parentCommentId.isBlank() || it.parentCommentId !in byId }
    return buildList(comments.size) {
        topLevel.forEach { parent ->
            add(parent)
            repliesByParent[parent.id]?.let { addAll(it) }
        }
    }
}

