package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.companion.AppDownloadHelper
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun DownloadSaraCard(
    downloadUrl: String,
    allowEditUrl: Boolean,
    onSaveDownloadUrl: (String) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editingUrl by remember { mutableStateOf(false) }
    var draftUrl by remember(downloadUrl) { mutableStateOf(downloadUrl) }
    var urlError by remember { mutableStateOf<String?>(null) }

    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = AppDownloadHelper.exportInstalledApkToUri(context, uri)
                if (res.isSuccess) {
                    val mb = (res.getOrDefault(0L) / (1024.0 * 1024.0))
                    onFeedback("SaraAI-v1.0.apk saved (${"%.1f".format(mb)} MB).")
                } else {
                    onFeedback(res.exceptionOrNull()?.localizedMessage ?: "Failed to save APK file.")
                }
            }
        }
    }

    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Download Sara AI",
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sara AI App Download",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Tap Download to get the Sara AI app or save the offline APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (allowEditUrl) {
                    TextButton(onClick = { editingUrl = !editingUrl; urlError = null }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (editingUrl) "Cancel" else "Edit Link")
                    }
                }
            }

            Surface(
                color = ObsidianElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = downloadUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldVault,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (editingUrl && allowEditUrl) {
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it; urlError = null },
                    label = { Text("Official HTTPS Download / Release Link") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_download_url_input")
                )
                if (!urlError.isNullOrBlank()) {
                    Text(urlError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = RoseEmpathy)
                }
                Button(
                    onClick = {
                        if (AppDownloadHelper.isValidHttpsUrl(draftUrl)) {
                            onSaveDownloadUrl(draftUrl.trim())
                            editingUrl = false
                        } else {
                            urlError = "Enter a valid https:// URL."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_download_url_button")
                ) {
                    Text("Save Download Link")
                }
            }

            Button(
                onClick = {
                    val opened = AppDownloadHelper.openDownloadLink(context, downloadUrl)
                    onFeedback(
                        if (opened) "Opening Sara AI download link..."
                        else "Unable to open link. Try saving offline APK or copying the URL."
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("download_sara_ai_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Download Sara AI App")
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { saveApkLauncher.launch("SaraAI-v1.0.apk") },
                    modifier = Modifier.weight(1f).testTag("export_apk_button")
                ) {
                    Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save APK", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        AppDownloadHelper.copyDownloadLink(context, downloadUrl)
                        onFeedback("Download link copied to clipboard.")
                    },
                    modifier = Modifier.testTag("copy_download_link_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Link", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = { AppDownloadHelper.shareDownloadLink(context, downloadUrl) },
                    modifier = Modifier.testTag("share_download_link_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Share Link", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
