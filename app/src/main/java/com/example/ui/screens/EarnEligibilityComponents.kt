package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalIsDarkTheme

@Composable
internal fun EligibilityStatusPill(monetizationActive: Boolean, appStatus: String, isEligible: Boolean) {
    val (label, bg, fg) = when {
        monetizationActive -> Triple("Approved • Active", StudioGreenTint, StudioGreen)
        appStatus == "pending" -> Triple("Pending Review", StudioAmberTint, StudioAmber)
        appStatus == "rejected" -> Triple("Rejected", StudioRedTint, StudioRed)
        isEligible -> Triple("Eligible to Apply", StudioBlueTint, StudioBlue)
        else -> Triple("In Progress", Color(0xFFF3F4F6), Color(0xFF4B5563))
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
internal fun EligibilityTargetCard(
    title: String,
    subtitle: String,
    currentValue: Long,
    targetValue: Long,
    unitLabel: String,
    accentColor: Color
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    val progress = (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)
    val pct = (progress * 100f).toInt()
    val completed = currentValue >= targetValue
    val remaining = (targetValue - currentValue).coerceAtLeast(0L)
    val barColor = if (completed) StudioGreen else accentColor

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = onBg
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (completed) StudioGreenTint else barColor.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = if (completed) "Done ✓" else "$pct%",
                        color = barColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = formatIndianNumber(currentValue),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = onBg
                    )
                    Text(
                        text = "/ ${formatIndianNumber(targetValue)} $unitLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = if (isDark) Color(0xFF2B3137) else Color(0xFFE5E7EB),
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )

            Text(
                text = if (completed) {
                    "Target reached! Required ${formatIndianNumber(targetValue)} $unitLabel complete."
                } else {
                    "${formatIndianNumber(remaining)} $unitLabel remaining"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (completed) StudioGreen else muted
            )
        }
    }
}

@Composable
internal fun NextStepRow(
    stepNumber: Int,
    title: String,
    description: String,
    statusLabel: String,
    completed: Boolean,
    showLineBelow: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val lineColor = if (isDark) Color(0xFF2B3137) else StudioBorder

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(30.dp)) {
            if (completed) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "$title completed",
                    tint = StudioGreen,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "$title pending",
                    tint = StudioBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (showLineBelow) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(2.dp)
                        .height(if (actionLabel != null) 58.dp else 36.dp)
                        .background(if (completed) StudioGreen.copy(alpha = 0.45f) else lineColor)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(bottom = if (showLineBelow) 14.dp else 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step $stepNumber • $title",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = onBg
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (completed) StudioGreen else StudioBlue
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(actionLabel, color = StudioBlue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
internal fun StudioBenefitCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    locked: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        modifier = modifier
            .height(132.dp)
            .border(1.dp, if (locked) border else accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Column(
                modifier = Modifier.fillMaxSize().alpha(if (locked) 0.56f else 1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = onBg)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 2)
                }
            }
            if (locked) {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF374151) else Color(0xFFF3F4F6),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "$title Locked",
                        tint = if (isDark) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.padding(6.dp).size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CreatorGuidelinesDialog(
    alreadyAccepted: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StudioBlue) },
        title = { Text("Creator Guidelines", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("To stay eligible for Indian Instagram monetization, you agree to:", style = MaterialTheme.typography.bodyMedium)
                Text("• Share original, authentic Posts and Reels.", style = MaterialTheme.typography.bodySmall)
                Text("• Never buy fake followers, use bots, or inflate views with self-views.", style = MaterialTheme.typography.bodySmall)
                Text("• Respect copyright, privacy, and community safety rules.", style = MaterialTheme.typography.bodySmall)
                Text("• Understand that Admin approval is required before Add, Shopping, Sell, and Share unlock.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAccept()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                modifier = Modifier.testTag("accept_guidelines_button")
            ) {
                Text(if (alreadyAccepted) "Understood" else "Accept Guidelines", color = Color.White)
            }
        },
        dismissButton = {
            if (!alreadyAccepted) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
internal fun TwoStepVerificationDialog(
    isProtected: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("2-Step Verification", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                if (isProtected) {
                    "Your account is authenticated via verified Google Sign-In. You can review or manage 2-Step Verification directly in your Google Account Security settings."
                } else {
                    "Turn on 2-Step Verification in your Google Account Security settings to protect your creator account before applying for monetization."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/security"))
                        )
                    }
                    onDismiss()
                }
            ) {
                Text("Open Google Security")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
