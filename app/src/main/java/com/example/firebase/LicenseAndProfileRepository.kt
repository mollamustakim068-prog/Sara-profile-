package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.AiVoicePersona
import com.example.data.TrialLicenseState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LicenseAndProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeLicense(userId: String): Flow<LicenseEntitlementDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        emitAll(
            db.collection("users").document(userId)
                .collection("entitlements").document("license")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            LicenseEntitlementDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    suspend fun ensureUserInitialized(
        email: String,
        displayName: String,
        assistantName: String,
        nameLocked: Boolean,
        voicePersona: AiVoicePersona
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val safeEmail = email.take(200)
                val safeDisplay = displayName.ifBlank { "Sara User" }.take(100)
                val safeAssistant = assistantName.ifBlank { "Sarajivkon" }.take(30)
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to safeEmail,
                        "displayName" to safeDisplay,
                        "voicePersona" to voicePersona.name,
                        "assistantName" to safeAssistant,
                        "nameLocked" to nameLocked,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val licRef = userRef.collection("entitlements").document("license")
            path = licRef.path
            val licSnap = licRef.get().await()
            if (!licSnap.exists()) {
                licRef.set(
                    mapOf(
                        "userId" to uid,
                        "planTier" to "FREE_TRIAL",
                        "promoCodeHash" to "",
                        "trialStartAt" to FieldValue.serverTimestamp(),
                        "dailyDate" to TrialLicenseState.todayDateString(),
                        "dailyUsedSeconds" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVoicePersona(persona: AiVoicePersona): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "voicePersona" to persona.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lockAssistantName(newName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "assistantName" to newName.trim().take(30),
                    "nameLocked" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDailyUsage(date: String, usedSeconds: Long): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("entitlements").document("license")
            path = ref.path
            ref.update(
                mapOf(
                    "dailyDate" to date.take(10),
                    "dailyUsedSeconds" to usedSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemPromoUnlock(rawCode: String, date: String, usedSeconds: Long): Result<Unit> {
        if (!TrialLicenseState.isValidPromoCode(rawCode)) {
            return Result.failure(IllegalArgumentException("Invalid promo code."))
        }
        val hash = TrialLicenseState.normalizeAndHashPromo(rawCode)
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("entitlements").document("license")
            path = ref.path
            ref.update(
                mapOf(
                    "planTier" to "PRO_PROMO",
                    "promoCodeHash" to hash,
                    "dailyDate" to date.take(10),
                    "dailyUsedSeconds" to usedSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyCompanionProfile(userId: String): Flow<CompanionProfileDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        emitAll(
            db.collection("users").document(userId)
                .collection("companionProfile").document("card")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CompanionProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    fun observePublishedProfiles(): Flow<List<PublicProfileDoc>> = flow {
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("publishedOnline", true)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(
                            PublicProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedBy { it.fullName.lowercase() }
                }
        )
    }

    suspend fun saveCompanionProfile(
        fullName: String,
        age: Int,
        photoBase64: String,
        voiceNote: String,
        voiceSignatureHz: Int,
        voicePersonaTag: String,
        aiChatRestricted: Boolean,
        publishedOnline: Boolean
    ): Result<Unit> {
        val cleanName = fullName.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Name is required."))
        }
        val cleanAge = age.coerceIn(13, 120)
        val cleanPhoto = photoBase64.take(70000)
        val cleanVoiceNote = voiceNote.trim().take(200)
        val cleanHz = voiceSignatureHz.coerceIn(0, 1000)
        val cleanTag = if (voicePersonaTag in setOf("NATURAL", "SARA", "VENOM")) {
            voicePersonaTag
        } else {
            "NATURAL"
        }

        var path = "users"
        return try {
            val uid = requireUserId()
            val privRef = db.collection("users").document(uid)
                .collection("companionProfile").document("card")
            path = privRef.path
            val privExists = privRef.get().await().exists()
            if (privExists) {
                privRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "age" to cleanAge,
                        "photoBase64" to cleanPhoto,
                        "voiceNote" to cleanVoiceNote,
                        "voiceSignatureHz" to cleanHz,
                        "voicePersonaTag" to cleanTag,
                        "aiChatRestricted" to aiChatRestricted,
                        "publishedOnline" to publishedOnline,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "age" to cleanAge,
                        "photoBase64" to cleanPhoto,
                        "voiceNote" to cleanVoiceNote,
                        "voiceSignatureHz" to cleanHz,
                        "voicePersonaTag" to cleanTag,
                        "aiChatRestricted" to aiChatRestricted,
                        "publishedOnline" to publishedOnline,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val pubRef = db.collection("publicProfiles").document(uid)
            path = pubRef.path
            if (publishedOnline) {
                val pubExists = pubRef.get().await().exists()
                if (pubExists) {
                    pubRef.update(
                        mapOf(
                            "fullName" to cleanName,
                            "age" to cleanAge,
                            "photoBase64" to cleanPhoto,
                            "voiceNote" to cleanVoiceNote,
                            "voiceSignatureHz" to cleanHz,
                            "voicePersonaTag" to cleanTag,
                            "publishedOnline" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    pubRef.set(
                        mapOf(
                            "userId" to uid,
                            "fullName" to cleanName,
                            "age" to cleanAge,
                            "photoBase64" to cleanPhoto,
                            "voiceNote" to cleanVoiceNote,
                            "voiceSignatureHz" to cleanHz,
                            "voicePersonaTag" to cleanTag,
                            "publishedOnline" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                pubRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountCloudData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val pubRef = db.collection("publicProfiles").document(uid)
            path = pubRef.path
            pubRef.delete().await()

            val privRef = db.collection("users").document(uid)
                .collection("companionProfile").document("card")
            path = privRef.path
            privRef.delete().await()

            val licRef = db.collection("users").document(uid)
                .collection("entitlements").document("license")
            path = licRef.path
            licRef.delete().await()

            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.delete().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFirebaseAuthUser(): Result<Unit> {
        return try {
            val current = auth.currentUser
                ?: return Result.failure(IllegalStateException("No signed-in user."))
            current.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
