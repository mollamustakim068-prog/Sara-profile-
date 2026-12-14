package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.companion.AppDownloadHelper
import com.example.companion.ProfileMediaHelper
import com.example.firebase.CompanionProfileDoc
import com.example.firebase.PublicProfileDoc
import com.example.ui.components.DownloadSaraCard
import com.example.ui.theme.AmberShield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun CompanionAppScreen(
    userEmail: String,
    defaultDisplayName: String,
    myProfile: CompanionProfileDoc?,
    publishedProfiles: List<PublicProfileDoc>,
    aiChatRestricted: Boolean,
    downloadUrl: String,
    sampledVoiceHz: Int,
    sampledVoiceSummary: String,
    isBusy: Boolean,
    requiresReauthForDelete: Boolean,
    onSampleVoicePrint: () -> Unit,
    onSaveProfile: (
        fullName: String,
        age: Int,
        photoBase64: String,
        voiceNote: String,
        voiceSignatureHz: Int,
        voicePersonaTag: String,
        aiChatRestricted: Boolean,
        publishedOnline: Boolean
    ) -> Unit,
    onToggleAiChatRestricted: (Boolean) -> Unit,
    onSaveDownloadUrl: (String) -> Unit,
    onFeedback: (String) -> Unit,
    onSwitchToAiApp: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthAndDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var fullName by remember { mutableStateOf(defaultDisplayName.ifBlank { "Member" }) }
    var ageText by remember { mutableStateOf("21") }
    var photoBase64 by remember { mutableStateOf("") }
    var voiceNote by remember { mutableStateOf("") }
    var voiceTag by remember { mutableStateOf("NATURAL") }
    var publishedOnline by remember { mutableStateOf(false) }
    var initializedFromCloud by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(myProfile) {
        if (myProfile != null && !initializedFromCloud) {
            fullName = myProfile.fullName
            ageText = myProfile.age.toString()
            photoBase64 = myProfile.photoBase64
            voiceNote = myProfile.voiceNote
            voiceTag = myProfile.voicePersonaTag
            publishedOnline = myProfile.publishedOnline
            initializedFromCloud = true
        }
    }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ProfileMediaHelper.encodePhotoUriToBase64(context, uri)
                if (encoded != null) {
                    photoBase64 = encoded
                    validationError = null
                } else {
                    validationError = "Could not compress selected image."
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSampleVoicePrint()
        } else {
            validationError = "Microphone permission denied for voice sampling."
        }
    }

    val activeHz = if (sampledVoiceHz > 0) sampledVoiceHz else (myProfile?.voiceSignatureHz ?: 0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Companion Header Banner: Explicit No-AI-Talk Enforcement
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = "AI chat disabled",
                        tint = AmberShield,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sara Profile • Companion App",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                        Text(
                            text = "AI chat is disabled here — Manage profile, voice, visibility & account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (!aiChatRestricted) {
                        OutlinedButton(
                            onClick = onSwitchToAiApp,
                            modifier = Modifier.testTag("switch_to_ai_app_button")
                        ) {
                            Text("Sara AI", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Surface(
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RoseEmpathy.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "AI locked",
                                    tint = RoseEmpathy,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "AI Locked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoseEmpathy
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val opened = AppDownloadHelper.openDownloadLink(context, downloadUrl)
                        onFeedback(
                            if (opened) "Opening Sara AI download link..."
                            else "Open Tab 'Account & Control' to copy or save offline APK."
                        )
                    },
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("header_download_sara_ai_button")
                ) {
                    Text(
                        text = "Download Sara AI App Link",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                }
            }
        }

        val tabs = listOf("My Profile", "Online (${publishedProfiles.size})", "Account & Control")
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = ElectricCyan
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("companion_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Identity & Photo (No AI Talk)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricCyan
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ProfileAvatarView(
                                    photoBase64 = photoBase64,
                                    fallbackName = fullName,
                                    sizeDp = 76
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.testTag("pick_profile_photo_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (photoBase64.isBlank()) "Choose Photo" else "Change Photo")
                                    }
                                    if (photoBase64.isNotBlank()) {
                                        TextButton(onClick = { photoBase64 = "" }) {
                                            Text("Remove Photo", color = RoseEmpathy)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it.take(80); validationError = null },
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                            )

                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { input ->
                                    ageText = input.filter { it.isDigit() }.take(3)
                                    validationError = null
                                },
                                label = { Text("Age (13 - 120)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_age_input")
                            )
                        }
                    }
                }

                // Voice Signature Card (Captures vocal profile without talking to AI)
                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ElectricCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Voice Profile Signature", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Record your vocal pitch offline for your profile card. AI chat and replies stay disabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("NATURAL", "SARA", "VENOM").forEach { tag ->
                                    FilterChip(
                                        selected = voiceTag == tag,
                                        onClick = { voiceTag = tag },
                                        label = { Text(tag) }
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) onSampleVoicePrint()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("sample_voice_print_button")
                                ) {
                                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sample Voice Print")
                                }
                                Text(
                                    text = if (activeHz > 0) "$activeHz Hz" else "Not sampled",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (activeHz > 0) EmeraldVault else TextMuted
                                )
                            }
                            if (sampledVoiceSummary.isNotBlank()) {
                                Text(
                                    text = sampledVoiceSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }

                            OutlinedTextField(
                                value = voiceNote,
                                onValueChange = { voiceNote = it.take(200) },
                                label = { Text("Voice description / Bio") },
                                placeholder = { Text("e.g., Calm natural speaker, Bengali & English") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("profile_voice_note_input")
                            )
                        }
                    }
                }

                // Online vs Unpublished Visibility Card
                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(
                            1.dp,
                            if (publishedOnline) EmeraldVault.copy(alpha = 0.6f) else ObsidianBorder
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (publishedOnline) Icons.Filled.Public else Icons.Filled.PublicOff,
                                    contentDescription = null,
                                    tint = if (publishedOnline) EmeraldVault else AmberShield
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Publish Information Online", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (publishedOnline) {
                                            "PUBLISHED: Your Name, Age, Photo & Voice info are accessible in the Online Directory."
                                        } else {
                                            "UNPUBLISHED (PRIVATE): Not published online. No other user can access your details."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (publishedOnline) EmeraldVault else TextSecondary
                                    )
                                }
                                Switch(
                                    checked = publishedOnline,
                                    onCheckedChange = { publishedOnline = it },
                                    modifier = Modifier.testTag("publish_online_switch")
                                )
                            }

                            if (!validationError.isNullOrBlank()) {
                                Text(
                                    text = validationError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoseEmpathy
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanName = fullName.trim()
                                    val parsedAge = ageText.toIntOrNull()
                                    when {
                                        cleanName.isEmpty() -> validationError = "Please enter your name."
                                        parsedAge == null || parsedAge !in 13..120 -> {
                                            validationError = "Please enter a valid age between 13 and 120."
                                        }
                                        else -> {
                                            validationError = null
                                            onSaveProfile(
                                                cleanName,
                                                parsedAge,
                                                photoBase64,
                                                voiceNote,
                                                activeHz,
                                                voiceTag,
                                                aiChatRestricted,
                                                publishedOnline
                                            )
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_companion_profile_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = ObsidianVoid,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (publishedOnline) "Save & Publish Online" else "Save Privately (Unpublished)")
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Surface(
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, EmeraldVault.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldVault)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Showing ONLY information published online. Unpublished profiles and private fields are strictly blocked at the server rules layer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                if (publishedProfiles.isEmpty()) {
                    item {
                        Surface(
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Filled.PublicOff,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "No Published Profiles Online Yet",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Turn ON 'Publish Information Online' in My Profile to appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(publishedProfiles, key = { it.userId.ifBlank { it.id } }) { pub ->
                        Surface(
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileAvatarView(
                                    photoBase64 = pub.photoBase64,
                                    fallbackName = pub.fullName,
                                    sizeDp = 58
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pub.fullName} • Age ${pub.age}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ElectricCyan
                                    )
                                    val hzLabel = if (pub.voiceSignatureHz > 0) "${pub.voiceSignatureHz} Hz" else "Voice"
                                    Text(
                                        text = "Voice: ${pub.voicePersonaTag} ($hzLabel)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldVault
                                    )
                                    if (pub.voiceNote.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = pub.voiceNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    DownloadSaraCard(
                        downloadUrl = downloadUrl,
                        allowEditUrl = true,
                        onSaveDownloadUrl = onSaveDownloadUrl,
                        onFeedback = onFeedback,
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }

                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("AI Access Control", style = MaterialTheme.typography.titleMedium, color = AmberShield)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Lock Signed-In User Out of AI Chat",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = if (aiChatRestricted) {
                                            "ACTIVE: The person logged in cannot talk to the AI and stays in Companion Profile mode."
                                        } else {
                                            "OFF: Switching back to Sara AI assistant is allowed."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (aiChatRestricted) RoseEmpathy else TextSecondary
                                    )
                                }
                                Switch(
                                    checked = aiChatRestricted,
                                    onCheckedChange = onToggleAiChatRestricted,
                                    modifier = Modifier.testTag("restrict_ai_chat_switch")
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, RoseEmpathy.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = ElectricCyan)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = userEmail.ifBlank { "Signed-In Account" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.fillMaxWidth().testTag("companion_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out")
                            }

                            if (requiresReauthForDelete) {
                                Button(
                                    onClick = onReauthAndDeleteAccount,
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RoseEmpathy,
                                        contentColor = ObsidianVoid
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("reauth_delete_account_button")
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verify Google & Complete Account Deletion")
                                }
                            } else {
                                Button(
                                    onClick = { showDeleteConfirmDialog = true },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RoseEmpathy,
                                        contentColor = ObsidianVoid
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("delete_account_button")
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Delete Account Permanently")
                                }
                            }
                            Text(
                                text = "Deleting your account removes your online profile, private records, license, local vault data, and authentication login immediately.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = ObsidianSurface,
            title = { Text("Delete Account Permanently?") },
            text = {
                Text(
                    "All your online published information, private profile data, trial/license state, and encrypted local vault will be permanently deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoseEmpathy,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileAvatarView(
    photoBase64: String,
    fallbackName: String,
    sizeDp: Int
) {
    val bitmap = remember(photoBase64) { ProfileMediaHelper.decodeBase64ToBitmap(photoBase64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Profile photo for $fallbackName",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        Surface(
            color = ObsidianElevated,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
            shape = CircleShape,
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                val initial = fallbackName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge,
                    color = ElectricCyan
                )
            }
        }
    }
}
