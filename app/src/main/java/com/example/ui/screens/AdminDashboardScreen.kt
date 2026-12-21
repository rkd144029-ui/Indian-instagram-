package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.formatRelativeTime
import com.example.data.model.AdminLog
import com.example.data.model.ModerationReport
import com.example.data.model.MonetizationApplication
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.ui.components.TricolorDivider

@Composable
fun AdminDashboardScreen(
    profiles: List<UserProfile>,
    posts: List<Post>,
    reels: List<Reel>,
    reports: List<ModerationReport>,
    logs: List<AdminLog>,
    monetizationApps: List<MonetizationApplication> = emptyList(),
    onBack: () -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit,
    onSetSuspended: (userId: String, suspend: Boolean) -> Unit,
    onModerateContent: (targetType: String, targetId: String, remove: Boolean) -> Unit,
    onReviewMonetization: (targetUid: String, approve: Boolean, note: String) -> Unit = { _, _, _ -> }
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reports", "Users", "Content", "Earn", "Logs")

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(strings.adminDashboard, style = MaterialTheme.typography.headlineMedium)
        }
        TricolorDivider()

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                // Analytics Row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard("Users", profiles.size.toString(), Modifier.weight(1f))
                    MetricCard("Posts", posts.size.toString(), Modifier.weight(1f))
                    MetricCard("Reels", reels.size.toString(), Modifier.weight(1f))
                    MetricCard("Open", reports.count { it.status == "open" }.toString(), Modifier.weight(1f))
                }

                TabRow(selectedTabIndex = tab) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) })
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    when (tab) {
                        0 -> {
                            if (reports.isEmpty()) item { Text("No moderation reports in queue.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(reports, key = { it.id }) { r ->
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${r.targetType.uppercase()} · ${r.reason}", style = MaterialTheme.typography.titleSmall)
                                        if (r.details.isNotBlank()) Text(r.details, style = MaterialTheme.typography.bodySmall)
                                        Text("Status: ${r.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        if (r.status == "open") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(onClick = { onResolveReport(r.id, "resolved", "Reviewed and resolved") }) { Text(strings.resolveReport) }
                                                OutlinedButton(onClick = { onResolveReport(r.id, "dismissed", "Dismissed after review") }) { Text("Dismiss") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            items(profiles, key = { it.userId }) { u ->
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text("@${u.username} · ${if (u.suspended) "Suspended" else "Active"}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(onClick = { onSetSuspended(u.userId, !u.suspended) }) {
                                            Text(if (u.suspended) strings.restoreAccount else strings.suspendAccount)
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            items(posts, key = { it.id }) { p ->
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("@${p.authorUsername}", style = MaterialTheme.typography.titleSmall)
                                            Text(p.caption.ifBlank { "Photo post" }, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                        }
                                        OutlinedButton(onClick = { onModerateContent("post", p.id, !p.removed) }) {
                                            Text(if (p.removed) "Restore" else "Hide")
                                        }
                                    }
                                }
                            }
                            items(reels, key = { "reel_${it.id}" }) { r ->
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Reel · @${r.authorUsername}", style = MaterialTheme.typography.titleSmall)
                                            Text(r.caption, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                        }
                                        OutlinedButton(onClick = { onModerateContent("reel", r.id, !r.removed) }) {
                                            Text(if (r.removed) "Restore" else "Hide")
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (monetizationApps.isEmpty()) {
                                item {
                                    Text(
                                        "No monetization applications yet.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(monetizationApps, key = { it.userId }) { app ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "${app.displayName} (@${app.username})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            "Followers: ${formatIndianNumber(app.followersAtApply)} · Valid Views (90d): ${formatIndianNumber(app.validViews90dAtApply)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Status: ${app.status.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (app.adminNote.isNotBlank()) {
                                            Text(app.adminNote, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (app.status == "pending") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        onReviewMonetization(
                                                            app.userId,
                                                            true,
                                                            "Approved by Admin. Monetization is now active!"
                                                        )
                                                    }
                                                ) {
                                                    Text("Approve")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        onReviewMonetization(
                                                            app.userId,
                                                            false,
                                                            "Rejected after valid view review."
                                                        )
                                                    }
                                                ) {
                                                    Text("Reject")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (logs.isEmpty()) item { Text("Moderation audit logs appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(logs, key = { it.id }) { log ->
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("${log.action} (${log.targetType})", style = MaterialTheme.typography.titleSmall)
                                        Text(log.note, style = MaterialTheme.typography.bodySmall)
                                        val ts = log.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                        Text(formatRelativeTime(ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(60.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
