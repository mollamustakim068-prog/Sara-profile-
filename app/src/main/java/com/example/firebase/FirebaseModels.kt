package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val voicePersona: String = "SARA",
    val assistantName: String = "Sarajivkon",
    val nameLocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LicenseEntitlementDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planTier: String = "FREE_TRIAL",
    val promoCodeHash: String = "",
    @ServerTimestamp val trialStartAt: Timestamp? = null,
    val dailyDate: String = "",
    val dailyUsedSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanionProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val age: Int = 18,
    val photoBase64: String = "",
    val voiceNote: String = "",
    val voiceSignatureHz: Int = 0,
    val voicePersonaTag: String = "NATURAL",
    val aiChatRestricted: Boolean = false,
    val publishedOnline: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val age: Int = 18,
    val photoBase64: String = "",
    val voiceNote: String = "",
    val voiceSignatureHz: Int = 0,
    val voicePersonaTag: String = "NATURAL",
    val publishedOnline: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
