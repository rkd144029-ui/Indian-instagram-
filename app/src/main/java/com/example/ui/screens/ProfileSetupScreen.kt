package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.firestore.isValidUsername
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.TricolorDivider
import com.example.ui.components.UserAvatar

@Composable
fun ProfileSetupScreen(
    suggestedName: String,
    suggestedAvatarUrl: String,
    language: AppLanguage,
    isBusy: Boolean,
    onSubmit: (username: String, displayName: String, bio: String, avatarUrl: String) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val defaultHandle = remember(suggestedName) {
        suggestedName.lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(20)
            .let { if (it.length < 3) "creator_${it}" else it }
    }

    var username by remember { mutableStateOf(defaultHandle) }
    var displayName by remember { mutableStateOf(suggestedName.ifBlank { "Creator" }) }
    var bio by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf(suggestedAvatarUrl) }
    val usernameValid = isValidUsername(username.trim().lowercase())

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrandLogoMark(size = 44.dp)
                Text(strings.setupProfileTitle, style = MaterialTheme.typography.headlineLarge)
                Text(
                    strings.setupProfileSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TricolorDivider(modifier = Modifier.fillMaxWidth(0.5f))
                Spacer(Modifier.height(6.dp))

                UserAvatar(
                    imageUrl = avatarUrl,
                    displayName = displayName,
                    size = 84.dp,
                    showStoryRing = true
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24) },
                    label = { Text(strings.usernameLabel) },
                    prefix = { Text("@") },
                    isError = username.isNotEmpty() && !usernameValid,
                    supportingText = {
                        Text(
                            if (usernameValid || username.isEmpty()) "3–24 lowercase letters, numbers, or _"
                            else "Invalid username format"
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("setup_username_input")
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(60) },
                    label = { Text(strings.displayNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("setup_display_name_input")
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(280) },
                    label = { Text(strings.bioLabel) },
                    placeholder = { Text("Photographer · Traveler · Storyteller") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("setup_bio_input")
                )

                OutlinedTextField(
                    value = avatarUrl,
                    onValueChange = { avatarUrl = it },
                    label = { Text(strings.imageUrlHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("setup_avatar_input")
                )

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = { onSubmit(username, displayName, bio, avatarUrl) },
                    enabled = !isBusy && usernameValid && displayName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("complete_setup_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(strings.completeSetup, style = MaterialTheme.typography.titleMedium)
                    }
                }

                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(14.dp)) {
                        Text(strings.signOut)
                    }
                }
            }
        }
    }
}
