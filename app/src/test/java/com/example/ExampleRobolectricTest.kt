package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.companion.AppDownloadHelper
import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.AssistantStateStore
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.data.PersonalityMode
import com.example.data.PersonalityProfile
import com.example.data.SaraVaultDatabase
import com.example.data.SaraVaultRepository
import com.example.data.TrialLicenseState
import com.example.device.DeviceController
import com.example.device.PermissionMatrixStatus
import com.example.firebase.CompanionProfileDoc
import com.example.firebase.CredentialAuthHelper
import com.example.firebase.PublicProfileDoc
import com.example.ml.DevSecurityGenerator
import com.example.ml.EmotionPersonalityEngine
import com.example.ml.IntentClass
import com.example.ml.LiteRtIntentClassifier
import com.example.ml.OfflineAcousticRecognizer
import com.example.ml.SaraNluEngine
import com.example.security.LocalVaultCrypto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun app_name_and_package_match_sara_ai() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Sara AI", context.getString(R.string.app_name))
        assertTrue(context.packageName.contains("saraai"))
    }

    @Test
    fun one_time_name_customization_locks_permanently_to_sara_ai() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        val initial = store.getCurrentSnapshot()
        assertEquals(AssistantIdentityState.DEFAULT_NAME, initial.assistantName)
        assertFalse(initial.isNameLocked)

        val firstAttempt = store.lockToSaraAiOnce()
        assertTrue(firstAttempt)

        val lockedSnapshot = store.getCurrentSnapshot()
        assertEquals("Sara ai", lockedSnapshot.assistantName)
        assertTrue(lockedSnapshot.isNameLocked)

        val secondAttempt = store.lockAssistantNameOnce("OtherName")
        assertFalse(secondAttempt)
        assertEquals("Sara ai", store.getCurrentSnapshot().assistantName)
    }

    @Test
    fun offline_neural_classifier_routes_core_intents() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classifier = LiteRtIntentClassifier(context)
        val acoustic = OfflineAcousticRecognizer(context)
        try {
            acoustic.initialize()

            val lockRes = classifier.classify("lock my phone screen now")
            assertEquals(IntentClass.LOCK_SECURITY, lockRes.intent)

            val devRes = classifier.classify("write kotlin jetpack compose code")
            assertEquals(IntentClass.CODING_DEV, devRes.intent)

            val secRes = classifier.classify("run security audit on installed apps")
            assertEquals(IntentClass.ETHICAL_HACK_SEC, secRes.intent)

            val emoRes = classifier.classify("i feel stressed overwhelmed tired today")
            assertEquals(IntentClass.EMOTIONAL_CHAT, emoRes.intent)
        } finally {
            classifier.close()
            acoustic.close()
        }
    }

    @Test
    fun vault_crypto_roundtrip_and_entropy_work() {
        val secret = "Sarajivkon offline private note #42"
        val cipher = LocalVaultCrypto.encrypt(secret)
        assertNotEquals(secret, cipher)
        assertTrue(cipher.startsWith("v1:"))
        assertEquals(secret, LocalVaultCrypto.decrypt(cipher))

        val (bits, rating, _) = DevSecurityGenerator.analyzePasswordEntropy("CorrectHorse#99!Battery")
        assertTrue(bits > 80.0)
        assertEquals("Hardened", rating)
    }

    @Test
    fun trial_quota_and_promo_code_validation_work() = runTest {
        val now = System.currentTimeMillis()
        val activeTrial = TrialLicenseState(
            isProUnlocked = false,
            trialStartEpochMs = now,
            dailyUsedSeconds = 120L
        )
        assertEquals(1, activeTrial.trialDayNumber)
        assertEquals(480L, activeTrial.secondsRemainingToday)
        assertFalse(activeTrial.isDailyQuotaExhausted)

        val exhaustedDaily = activeTrial.copy(dailyUsedSeconds = 600L)
        assertTrue(exhaustedDaily.isDailyQuotaExhausted)

        val expiredWindow = TrialLicenseState(
            isProUnlocked = false,
            trialStartEpochMs = now - (4L * 24L * 60L * 60L * 1000L + 1000L),
            dailyUsedSeconds = 0L
        )
        assertTrue(expiredWindow.isTrialWindowExpired)
        assertTrue(expiredWindow.isDailyQuotaExhausted)

        // En-dash promo code (exact prompt format) and standard hyphen
        assertTrue(TrialLicenseState.isValidPromoCode("mustakim\u2013853742"))
        assertTrue(TrialLicenseState.isValidPromoCode("mustakim-853742"))
        assertFalse(TrialLicenseState.isValidPromoCode("wrong-000000"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        assertFalse(store.unlockProWithPromo("bad-code"))
        assertTrue(store.unlockProWithPromo("mustakim\u2013853742"))
        assertTrue(store.getCurrentSnapshot().license.isProUnlocked)
        assertFalse(store.getCurrentSnapshot().license.isDailyQuotaExhausted)

        assertTrue(AiVoicePersona.SARA.basePitch > AiVoicePersona.VENOM.basePitch)
    }

    @Test
    fun memory_toggle_controls_parameter_retention_and_gate_checks_permissions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = SaraVaultDatabase.getInstance(context)
        val repo = SaraVaultRepository(db.vaultDao())
        repo.clearMemories()
        val classifier = LiteRtIntentClassifier(context)
        val controller = DeviceController(context)
        val nlu = SaraNluEngine(classifier, controller, repo)
        try {
            // Memory OFF -> does NOT store parameters
            val offIdentity = AssistantIdentityState(memoryRetentionEnabled = false)
            assertFalse(offIdentity.allowCloudUploadPersonalData)
            nlu.processInput("remember my secret code 9911", offIdentity) {}
            assertEquals(0, repo.memories.first().size)

            // Memory ON -> retains parameter encrypted locally
            val onIdentity = AssistantIdentityState(memoryRetentionEnabled = true)
            nlu.processInput("remember my secret code 9911", onIdentity) {}
            assertEquals(1, repo.memories.first().size)
        } finally {
            classifier.close()
        }

        val incomplete = PermissionMatrixStatus(
            microphoneGranted = true,
            notificationsGranted = true,
            deviceAdminActive = false,
            accessibilityActive = true,
            assistantRoleHeld = false,
            alwaysActiveRunning = false,
            torchOn = false
        )
        assertFalse(incomplete.isActivationGateSatisfied)

        val complete = incomplete.copy(deviceAdminActive = true)
        assertTrue(complete.isActivationGateSatisfied)
    }

    @Test
    fun companion_profile_mode_restriction_and_account_wipe_work() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        val db = SaraVaultDatabase.getInstance(context)
        val repo = SaraVaultRepository(db.vaultDao())

        store.setCompanionAppMode(true)
        store.setAiChatRestricted(true)
        val snap = store.getCurrentSnapshot()
        assertTrue(snap.companionAppMode)
        assertTrue(snap.aiChatRestricted)

        val privModel = CompanionProfileDoc(
            userId = "uid_1",
            fullName = "Test User",
            age = 24,
            publishedOnline = false,
            aiChatRestricted = true
        )
        assertFalse(privModel.publishedOnline)
        assertTrue(privModel.aiChatRestricted)

        val pubModel = PublicProfileDoc(
            userId = "uid_1",
            fullName = "Test User",
            age = 24,
            publishedOnline = true
        )
        assertTrue(pubModel.publishedOnline)

        repo.saveMemory("Private Key", "Local test data", "CALM")
        repo.clearAllData()
        store.clearAllForAccountDeletion()

        val afterWipe = store.getCurrentSnapshot()
        assertFalse(afterWipe.companionAppMode)
        assertFalse(afterWipe.aiChatRestricted)
        assertEquals(0, repo.memories.first().size)
    }

    @Test
    fun companion_email_allowlist_only_permits_authorized_account() {
        assertTrue(CredentialAuthHelper.isAuthorizedForCompanionEmail("mollamustakim068@gmail.com"))
        assertTrue(CredentialAuthHelper.isAuthorizedForCompanionEmail(" Mollamustakim068@Gmail.com "))
        assertFalse(CredentialAuthHelper.isAuthorizedForCompanionEmail("otheruser@gmail.com"))
        assertFalse(CredentialAuthHelper.isAuthorizedForCompanionEmail(""))
        assertFalse(CredentialAuthHelper.isAuthorizedForCompanionEmail(null))
    }

    @Test
    fun download_link_validation_and_persistence_work() = runBlocking {
        assertTrue(AppDownloadHelper.isValidHttpsUrl(AppDownloadHelper.DEFAULT_SARA_DOWNLOAD_URL))
        assertTrue(AppDownloadHelper.isValidHttpsUrl("https://github.com/example/sara-ai/releases/latest"))
        assertFalse(AppDownloadHelper.isValidHttpsUrl("http://insecure.example.com"))
        assertFalse(AppDownloadHelper.isValidHttpsUrl("not-a-url"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        assertFalse(store.setDownloadUrl("http://invalid.example.com"))
        assertTrue(store.setDownloadUrl("https://github.com/example/sara-ai/releases/latest"))
        assertEquals(
            "https://github.com/example/sara-ai/releases/latest",
            store.getCurrentSnapshot().downloadUrl
        )
    }

    @Test
    fun pending_email_link_persistence_and_link_validation_work() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)

        assertEquals("", store.getPendingEmailForLinkSignIn())
        store.setPendingEmailForLinkSignIn("  mollamustakim068@gmail.com ")
        assertEquals("mollamustakim068@gmail.com", store.getPendingEmailForLinkSignIn())
        store.clearPendingEmailForLinkSignIn()
        assertEquals("", store.getPendingEmailForLinkSignIn())

        assertTrue(
            CredentialAuthHelper.isEmailSignInLink(
                "https://gen-lang-client-0073858050.firebaseapp.com/__/auth/action?mode=signIn&oobCode=abc123"
            )
        )
        assertTrue(
            CredentialAuthHelper.isEmailSignInLink(
                "https://gen-lang-client-0073858050.web.app/sara-continue?mode=emailSignIn&oobCode=xyz789"
            )
        )
        assertFalse(CredentialAuthHelper.isEmailSignInLink(""))
        assertFalse(CredentialAuthHelper.isEmailSignInLink("https://example.com/no-oob-code"))
        assertFalse(
            CredentialAuthHelper.isEmailSignInLink(
                "https://gen-lang-client-0073858050.firebaseapp.com/__/auth/action?mode=resetPassword&oobCode=abc123"
            )
        )
    }

    @Test
    fun emotion_and_personality_engine_adapts_traits_tones_and_persists() = runBlocking {
        val baseEmotion = EmotionalProfile()
        val basePersonality = PersonalityProfile(
            mode = PersonalityMode.JARVIS_TACTICAL,
            autoAdaptEnabled = true
        )

        // Distress cue -> EMPATHETIC + warmth increases
        val empResult = EmotionPersonalityEngine.evaluateInteraction(
            input = "I am so stressed and tired today",
            intent = IntentClass.EMOTIONAL_CHAT,
            prevEmotion = baseEmotion,
            prevPersonality = basePersonality,
            persistMemory = true
        )
        assertEquals(EmotionTone.EMPATHETIC, empResult.emotion.tone)
        assertTrue(empResult.personality.warmth > basePersonality.warmth)
        assertEquals(listOf(EmotionTone.CALM, EmotionTone.EMPATHETIC), empResult.emotion.recentTones)

        // Praise cue -> JOYFUL + wit increases + higher valence
        val joyResult = EmotionPersonalityEngine.evaluateInteraction(
            input = "Awesome, thank you so much!",
            intent = IntentClass.EMOTIONAL_CHAT,
            prevEmotion = empResult.emotion,
            prevPersonality = empResult.personality,
            persistMemory = true
        )
        assertEquals(EmotionTone.JOYFUL, joyResult.emotion.tone)
        assertTrue(joyResult.emotion.valence > empResult.emotion.valence)
        assertTrue(joyResult.personality.wit > empResult.personality.wit)

        // Response tone adaptation varies cleanly by PersonalityMode & AiVoicePersona
        val warmReply = EmotionPersonalityEngine.adaptResponseTone(
            baseReply = "Flashlight toggled on.",
            intent = IntentClass.DEVICE_CONTROL,
            emotion = empResult.emotion,
            personality = PersonalityProfile(mode = PersonalityMode.WARM_COMPANION),
            persona = AiVoicePersona.SARA,
            assistantName = "Sara ai"
        )
        assertTrue(warmReply.contains("Gently handled"))

        val venomReply = EmotionPersonalityEngine.adaptResponseTone(
            baseReply = "Shields engaged.",
            intent = IntentClass.LOCK_SECURITY,
            emotion = EmotionalProfile(tone = EmotionTone.PROTECTIVE),
            personality = PersonalityProfile(mode = PersonalityMode.JARVIS_TACTICAL),
            persona = AiVoicePersona.VENOM,
            assistantName = "Sara ai"
        )
        assertTrue(venomReply.startsWith("Shields raised."))

        // DataStore persistence for PersonalityProfile + EmotionalProfile streak/history
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        val savedPersonality = PersonalityProfile(
            mode = PersonalityMode.PLAYFUL_SPARK,
            warmth = 0.85f,
            wit = 0.92f,
            directness = 0.45f,
            curiosity = 0.76f,
            autoAdaptEnabled = false
        )
        store.updatePersonality(savedPersonality)
        store.updateEmotion(joyResult.emotion)

        val snapshot = store.getCurrentSnapshot()
        assertEquals(PersonalityMode.PLAYFUL_SPARK, snapshot.personality.mode)
        assertEquals(0.92f, snapshot.personality.wit, 0.01f)
        assertFalse(snapshot.personality.autoAdaptEnabled)
        assertEquals(EmotionTone.JOYFUL, snapshot.emotion.tone)
        assertTrue(snapshot.emotion.recentTones.contains(EmotionTone.EMPATHETIC))
    }
}
