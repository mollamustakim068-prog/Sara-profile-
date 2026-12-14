package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.companion.AppDownloadHelper
import com.example.data.AssistantStateStore
import com.example.firebase.CredentialAuthHelper
import kotlinx.coroutines.launch
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    isCompanionLauncherMode: Boolean = false,
    incomingEmailLink: String? = null,
    onConsumeIncomingEmailLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val stateStore = remember(context) { AssistantStateStore(context.applicationContext) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var gmailInput by remember {
        mutableStateOf(if (isCompanionLauncherMode) CredentialAuthHelper.COMPANION_ALLOWED_EMAIL else "")
    }
    var linkSentToEmail by remember { mutableStateOf<String?>(null) }
    var showPasteLink by remember { mutableStateOf(false) }
    var pastedLinkInput by remember { mutableStateOf("") }
    var pendingDeepLinkToVerify by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isCompanionLauncherMode) {
        val savedPendingEmail = stateStore.getPendingEmailForLinkSignIn()
        if (savedPendingEmail.isNotBlank() && gmailInput.isBlank()) {
            gmailInput = savedPendingEmail
        }
        CredentialAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
            restrictToCompanionEmail = isCompanionLauncherMode
        )
    }

    LaunchedEffect(incomingEmailLink) {
        val link = incomingEmailLink?.trim().orEmpty()
        if (link.isNotEmpty() && CredentialAuthHelper.isEmailSignInLink(link)) {
            onConsumeIncomingEmailLink()
            val savedEmail = stateStore.getPendingEmailForLinkSignIn()
                .ifBlank { gmailInput.trim() }
            if (savedEmail.isNotBlank()) {
                gmailInput = savedEmail
                isLoading = true
                errorMessage = null
                val res = CredentialAuthHelper.completeEmailLinkSignIn(
                    email = savedEmail,
                    emailLink = link,
                    credentialManager = credentialManager,
                    stateStore = stateStore,
                    restrictToCompanionEmail = isCompanionLauncherMode
                )
                isLoading = false
                if (res.isSuccess) {
                    onAuthSuccess()
                } else {
                    errorMessage = res.exceptionOrNull()?.localizedMessage
                        ?: "Could not verify email sign-in link."
                }
            } else {
                pendingDeepLinkToVerify = link
                errorMessage = "Enter your Gmail address above and tap 'Verify Sign-In Link' to complete login."
            }
        }
    }

    fun launchGooglePicker() {
        errorMessage = null
        isLoading = true
        CredentialAuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            },
            restrictToCompanionEmail = isCompanionLauncherMode
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid))
            )
            .safeDrawingPadding()
            .padding(20.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_sara_emblem_1797239559587),
                contentDescription = "Sara AI Neural Emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (isCompanionLauncherMode) "Sara Profile" else "Sara AI",
                style = MaterialTheme.typography.displaySmall,
                color = ElectricCyan
            )
            Text(
                text = if (isCompanionLauncherMode) {
                    "Restricted Login • Only ${CredentialAuthHelper.COMPANION_ALLOWED_EMAIL}"
                } else {
                    "Offline LiteRT Core • 4-Day Free Trial (10 min/day)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(Modifier.height(18.dp))

            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // 1. Primary Gmail Email Link Login ("Continue to Sara AI" -> Deep Link into App)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Gmail Login (Email Link)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Enter your Gmail address. A 'Continue to Sara AI' message will be sent to your inbox — tap it to return straight to this app and log in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = gmailInput,
                        onValueChange = { gmailInput = it; errorMessage = null },
                        label = { Text("Gmail Address") },
                        placeholder = { Text("example@gmail.com") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gmail_input")
                    )
                    Spacer(Modifier.height(12.dp))

                    if (pendingDeepLinkToVerify != null) {
                        Button(
                            onClick = {
                                val link = pendingDeepLinkToVerify ?: return@Button
                                val mail = gmailInput.trim()
                                scope.launch {
                                    isLoading = true
                                    errorMessage = null
                                    val res = CredentialAuthHelper.completeEmailLinkSignIn(
                                        email = mail,
                                        emailLink = link,
                                        credentialManager = credentialManager,
                                        stateStore = stateStore,
                                        restrictToCompanionEmail = isCompanionLauncherMode
                                    )
                                    isLoading = false
                                    if (res.isSuccess) {
                                        pendingDeepLinkToVerify = null
                                        onAuthSuccess()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.localizedMessage
                                            ?: "Sign-in verification failed."
                                    }
                                }
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldVault,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_pending_link_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Verify Sign-In Link & Enter Sara AI")
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Button(
                        onClick = {
                            val trimmedMail = gmailInput.trim()
                            scope.launch {
                                isLoading = true
                                errorMessage = null
                                val res = CredentialAuthHelper.sendSignInLinkToGmail(
                                    context = context,
                                    email = trimmedMail,
                                    stateStore = stateStore,
                                    restrictToCompanionEmail = isCompanionLauncherMode
                                )
                                isLoading = false
                                if (res.isSuccess) {
                                    linkSentToEmail = trimmedMail
                                } else {
                                    errorMessage = res.exceptionOrNull()?.localizedMessage
                                        ?: "Unable to send 'Continue to Sara AI' email."
                                }
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("gmail_continue_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ObsidianVoid,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.MarkEmailRead, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (linkSentToEmail == null) "Send 'Continue to Sara AI' Link"
                                else "Resend 'Continue to Sara AI' Link"
                            )
                        }
                    }

                    if (!linkSentToEmail.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldVault.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Message sent to $linkSentToEmail. Open Gmail and tap 'Continue to Sara AI' to log straight in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldVault
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { CredentialAuthHelper.openGmailApp(context) },
                                        modifier = Modifier.weight(1f).testTag("open_gmail_inbox_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Gmail")
                                    }
                                    TextButton(
                                        onClick = { showPasteLink = !showPasteLink }
                                    ) {
                                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Paste Link")
                                    }
                                }
                                if (showPasteLink) {
                                    OutlinedTextField(
                                        value = pastedLinkInput,
                                        onValueChange = { pastedLinkInput = it; errorMessage = null },
                                        label = { Text("Paste Gmail sign-in link") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isLoading = true
                                                errorMessage = null
                                                val res = CredentialAuthHelper.completeEmailLinkSignIn(
                                                    email = gmailInput.trim(),
                                                    emailLink = pastedLinkInput.trim(),
                                                    credentialManager = credentialManager,
                                                    stateStore = stateStore,
                                                    restrictToCompanionEmail = isCompanionLauncherMode
                                                )
                                                isLoading = false
                                                if (res.isSuccess) {
                                                    onAuthSuccess()
                                                } else {
                                                    errorMessage = res.exceptionOrNull()?.localizedMessage
                                                        ?: "Invalid sign-in link."
                                                }
                                            }
                                        },
                                        enabled = !isLoading && pastedLinkInput.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Verify & Sign In")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianBorder)
                        Text(
                            text = "  OR  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianBorder)
                    }
                    Spacer(Modifier.height(16.dp))

                    // 2. Direct Google Account Option with Google Symbol (Directly Below Gmail Login)
                    OutlinedButton(
                        onClick = { launchGooglePicker() },
                        enabled = !isLoading,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ObsidianElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        GoogleSymbolMark(modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Log in with Google Account",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Full Internet access & web lookup unlock upon Google/Gmail sign-in.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RoseEmpathy.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseEmpathy,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = EmeraldVault,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Local NLU & memories stay AES-256 encrypted (Zero Personal Upload).",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    val opened = AppDownloadHelper.openDownloadLink(
                        context,
                        AppDownloadHelper.DEFAULT_SARA_DOWNLOAD_URL
                    )
                    if (!opened) {
                        errorMessage = "Unable to open browser for Sara AI download link."
                    }
                },
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("auth_download_sara_ai_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Download Sara AI App", color = ElectricCyan)
            }
        }
    }
}

@Composable
private fun GoogleSymbolMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.20f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow arc (left-bottom)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue arc (right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue crossbar of the "G"
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width - inset, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
