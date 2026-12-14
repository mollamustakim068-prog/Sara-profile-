package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.AssistantStateStore
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object CredentialAuthHelper {

    const val COMPANION_ALLOWED_EMAIL = "mollamustakim068@gmail.com"
    private const val EMAIL_LINK_CONTINUE_URL =
        "https://gen-lang-client-0073858050.firebaseapp.com/sara-continue"

    fun isAuthorizedForCompanionEmail(email: String?): Boolean =
        email?.trim()?.lowercase(Locale.US) == COMPANION_ALLOWED_EMAIL

    fun isAuthorizedForCompanionApp(user: FirebaseUser?): Boolean =
        user != null && isAuthorizedForCompanionEmail(user.email)

    fun isEmailSignInLink(rawLink: String?): Boolean {
        val link = rawLink?.trim().orEmpty()
        if (link.isEmpty()) return false
        val sdkMatch = runCatching { Firebase.auth.isSignInWithEmailLink(link) }.getOrDefault(false)
        if (sdkMatch) return true
        val parsed = runCatching { Uri.parse(link) }.getOrNull() ?: return false
        val hasOobCode = !parsed.getQueryParameter("oobCode").isNullOrBlank()
        val mode = parsed.getQueryParameter("mode")
        return hasOobCode && (mode == "signIn" || mode == "emailSignIn")
    }

    suspend fun sendSignInLinkToGmail(
        context: Context,
        email: String,
        stateStore: AssistantStateStore,
        restrictToCompanionEmail: Boolean = false
    ): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid Gmail address."))
        }
        if (restrictToCompanionEmail && !isAuthorizedForCompanionEmail(cleanEmail)) {
            return Result.failure(
                SecurityException("Access restricted: Only $COMPANION_ALLOWED_EMAIL can log into Sara Profile.")
            )
        }
        return try {
            val actionCodeSettings = ActionCodeSettings.newBuilder()
                .setUrl(EMAIL_LINK_CONTINUE_URL)
                .setHandleCodeInApp(true)
                .setAndroidPackageName(
                    context.packageName,
                    true,
                    null
                )
                .build()
            stateStore.setPendingEmailForLinkSignIn(cleanEmail)
            Firebase.auth.sendSignInLinkToEmail(cleanEmail, actionCodeSettings).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            val code = e.errorCode
            val friendly = if (
                code.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                code.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                e.message?.contains("disabled", ignoreCase = true) == true
            ) {
                "Email link sign-in is not yet enabled in Firebase Console (Authentication -> Sign-in method -> Email/Password -> Email link). You can also use Log in with Google Account below."
            } else {
                e.localizedMessage ?: "Failed to send sign-in email."
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeEmailLinkSignIn(
        email: String,
        emailLink: String,
        credentialManager: CredentialManager,
        stateStore: AssistantStateStore,
        restrictToCompanionEmail: Boolean = false
    ): Result<Unit> {
        val cleanEmail = email.trim()
        val cleanLink = emailLink.trim()
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter the Gmail address used to request the link."))
        }
        if (!isEmailSignInLink(cleanLink)) {
            return Result.failure(IllegalArgumentException("Invalid or expired sign-in email link."))
        }
        if (restrictToCompanionEmail && !isAuthorizedForCompanionEmail(cleanEmail)) {
            return Result.failure(
                SecurityException("Access restricted: Only $COMPANION_ALLOWED_EMAIL can log into Sara Profile.")
            )
        }
        return try {
            val result = Firebase.auth.signInWithEmailLink(cleanEmail, cleanLink).await()
            if (restrictToCompanionEmail && !isAuthorizedForCompanionApp(result.user)) {
                clearCredentialsAndSignOut(credentialManager)
                return Result.failure(
                    SecurityException("Access denied: Sara Profile only allows $COMPANION_ALLOWED_EMAIL.")
                )
            }
            stateStore.clearPendingEmailForLinkSignIn()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openGmailApp(context: Context): Boolean {
        val launchGmail = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
        val targetIntent = launchGmail ?: Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_EMAIL
        )
        targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(targetIntent)
            true
        }.getOrDefault(false)
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope,
        restrictToCompanionEmail: Boolean = false
    ) {
        val existingUser = Firebase.auth.currentUser
        if (existingUser != null) {
            if (!restrictToCompanionEmail || isAuthorizedForCompanionApp(existingUser)) {
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(!restrictToCompanionEmail)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    if (restrictToCompanionEmail && !isAuthorizedForCompanionApp(result.user)) {
                        clearCredentialsAndSignOut(credentialManager)
                        onUnauthenticated()
                    } else {
                        onAuthSuccess()
                    }
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {},
        restrictToCompanionEmail: Boolean = false
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Account selector without an Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    if (restrictToCompanionEmail && !isAuthorizedForCompanionApp(result.user)) {
                        val attemptedEmail = result.user?.email.orEmpty().ifBlank { "another account" }
                        clearCredentialsAndSignOut(credentialManager)
                        onAuthError(
                            "Access denied for $attemptedEmail. Sara Profile only allows $COMPANION_ALLOWED_EMAIL."
                        )
                    } else {
                        onAuthSuccess()
                    }
                } else {
                    onAuthError("Unexpected credential type returned.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    suspend fun clearCredentialsAndSignOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
            }
        }
    }

    fun reauthenticateWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onError("Activity context required for Google verification.")
            return
        }
        val user = Firebase.auth.currentUser ?: run {
            onError("No active signed-in user found.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onError("Google Sign-In configuration missing.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
                    onSuccess()
                } else {
                    onError("Unexpected credential type.")
                }
            } catch (e: GetCredentialCancellationException) {
                onError("Google re-verification was cancelled.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Google re-verification failed.")
            }
        }
    }
}
