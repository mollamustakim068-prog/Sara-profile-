package com.example.ml

import com.example.data.AiVoicePersona
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.data.PersonalityMode
import com.example.data.PersonalityProfile

data class EmotionAdaptationResult(
    val emotion: EmotionalProfile,
    val personality: PersonalityProfile,
    val interactionSignal: String
)

object EmotionPersonalityEngine {

    private val empathyCues = listOf(
        "sad", "stressed", "overwhelmed", "tired", "lonely", "hurt", "anxious",
        "depressed", "worried", "exhausted", "scared", "cry", "upset", "down",
        "bad day", "frustrated", "angry", "annoyed", "broken", "hate"
    )
    private val joyCues = listOf(
        "thank", "love", "happy", "awesome", "great", "amazing", "nice", "cool",
        "haha", "lol", "excited", "win", "brilliant", "perfect", "good job", "yay"
    )
    private val curiousCues = listOf(
        "why", "how", "what is", "explain", "teach", "curious", "analyze",
        "think", "theory", "learn", "build", "create", "idea", "discover"
    )
    private val protectiveCues = listOf(
        "lock", "protect", "shield", "hack", "threat", "leak", "privacy",
        "secure", "security", "audit", "danger", "alarm", "guard", "encrypt"
    )
    private val urgentCues = listOf(
        "now", "fast", "quick", "urgent", "immediately", "asap", "hurry"
    )

    fun evaluateInteraction(
        input: String,
        intent: IntentClass,
        prevEmotion: EmotionalProfile,
        prevPersonality: PersonalityProfile,
        persistMemory: Boolean
    ): EmotionAdaptationResult {
        val q = input.lowercase().trim()
        val hasExclaim = input.contains("!")
        val hasQuestion = input.contains("?") || curiousCues.any { q.contains(it) }
        val empathyHits = empathyCues.count { q.contains(it) }
        val joyHits = joyCues.count { q.contains(it) }
        val protectiveHits = protectiveCues.count { q.contains(it) }
        val urgentHits = urgentCues.count { q.contains(it) }

        val (targetTone, rawValence, rawArousal, signalLabel, reason) = when {
            empathyHits > 0 -> {
                SignalSpec(
                    tone = EmotionTone.EMPATHETIC,
                    valence = -0.28f - (empathyHits * 0.08f).coerceAtMost(0.32f),
                    arousal = 0.34f + if (hasExclaim) 0.14f else 0f,
                    signal = "Distress/Fatigue Cue",
                    reason = "Sensed emotional weight; softening cadence with warm empathy"
                )
            }
            protectiveHits > 0 || intent == IntentClass.LOCK_SECURITY || intent == IntentClass.ETHICAL_HACK_SEC -> {
                SignalSpec(
                    tone = EmotionTone.PROTECTIVE,
                    valence = 0.24f,
                    arousal = (0.72f + urgentHits * 0.08f).coerceAtMost(0.95f),
                    signal = "Security Posture",
                    reason = "Shield perimeter active; shifting to vigilant tactical tone"
                )
            }
            joyHits > 0 -> {
                SignalSpec(
                    tone = EmotionTone.JOYFUL,
                    valence = (0.82f + joyHits * 0.06f).coerceAtMost(1.0f),
                    arousal = (0.68f + if (hasExclaim) 0.14f else 0f).coerceAtMost(0.96f),
                    signal = "Positive Resonance",
                    reason = "Warm positive feedback amplified harmonic bond resonance"
                )
            }
            intent == IntentClass.CODING_DEV || intent == IntentClass.SYSTEM_TELEMETRY || hasQuestion -> {
                SignalSpec(
                    tone = EmotionTone.CURIOUS,
                    valence = 0.56f,
                    arousal = (0.60f + prevPersonality.curiosity * 0.15f).coerceAtMost(0.92f),
                    signal = "Analytical Inquiry",
                    reason = "Curiosity lattice engaged for exploration & systems reasoning"
                )
            }
            intent == IntentClass.DEVICE_CONTROL || intent == IntentClass.APP_AUTOMATION || urgentHits > 0 -> {
                SignalSpec(
                    tone = EmotionTone.FOCUSED,
                    valence = 0.42f,
                    arousal = (0.62f + urgentHits * 0.12f).coerceAtMost(0.92f),
                    signal = "Command Focus",
                    reason = "Locked onto crisp hardware & app execution"
                )
            }
            else -> {
                SignalSpec(
                    tone = EmotionTone.CALM,
                    valence = 0.44f,
                    arousal = 0.36f,
                    signal = "Steady Baseline",
                    reason = "Calm & balanced presence tuned to ${prevPersonality.mode.displayName}"
                )
            }
        }

        // Personality traits gently shape emotional inertia & amplitude
        val warmthWeight = prevPersonality.warmth
        val blendedValence = (prevEmotion.valence * 0.28f + rawValence * 0.72f +
            if (targetTone == EmotionTone.EMPATHETIC) warmthWeight * 0.05f else 0f)
            .coerceIn(-1f, 1f)
        val blendedArousal = (prevEmotion.arousal * 0.28f + rawArousal * 0.72f).coerceIn(0.12f, 1f)

        val nextStreak = if (prevEmotion.tone == targetTone) {
            (prevEmotion.streakCount + 1).coerceAtMost(99)
        } else {
            1
        }
        val bondGain = when {
            !persistMemory -> 0f
            targetTone == EmotionTone.EMPATHETIC || targetTone == EmotionTone.JOYFUL -> 0.05f
            else -> 0.03f
        }
        val nextBond = (prevEmotion.bondStrength + bondGain).coerceIn(0.05f, 1f)
        val nextHistory = (prevEmotion.recentTones + targetTone).takeLast(8)

        val nextEmotion = EmotionalProfile(
            tone = targetTone,
            valence = blendedValence,
            arousal = blendedArousal,
            bondStrength = nextBond,
            streakCount = nextStreak,
            lastReason = if (persistMemory) reason else "$reason (Incognito Session)",
            recentTones = nextHistory
        )

        val nextPersonality = if (prevPersonality.autoAdaptEnabled) {
            adaptPersonalityTraits(prevPersonality, q, intent, targetTone)
        } else {
            prevPersonality
        }

        return EmotionAdaptationResult(
            emotion = nextEmotion,
            personality = nextPersonality,
            interactionSignal = signalLabel
        )
    }

    private fun adaptPersonalityTraits(
        current: PersonalityProfile,
        lowerInput: String,
        intent: IntentClass,
        tone: EmotionTone
    ): PersonalityProfile {
        var warmth = current.warmth
        var wit = current.wit
        var directness = current.directness
        var curiosity = current.curiosity

        when (tone) {
            EmotionTone.EMPATHETIC -> {
                warmth += 0.04f
                directness -= 0.03f
            }
            EmotionTone.JOYFUL -> {
                warmth += 0.02f
                wit += 0.04f
            }
            EmotionTone.CURIOUS -> {
                curiosity += 0.04f
            }
            EmotionTone.FOCUSED -> {
                directness += 0.03f
            }
            EmotionTone.PROTECTIVE -> {
                directness += 0.02f
                wit -= 0.02f
            }
            EmotionTone.CALM -> {
                warmth += 0.01f
            }
        }

        if (intent == IntentClass.CODING_DEV || intent == IntentClass.ETHICAL_HACK_SEC) {
            curiosity += 0.03f
        }
        if (lowerInput.split(" ").size <= 4 && intent == IntentClass.DEVICE_CONTROL) {
            directness += 0.03f
        }
        if (lowerInput.contains("joke") || lowerInput.contains("funny") || lowerInput.contains("haha")) {
            wit += 0.05f
        }

        return current.copy(
            warmth = warmth.coerceIn(0.15f, 0.98f),
            wit = wit.coerceIn(0.15f, 0.98f),
            directness = directness.coerceIn(0.20f, 0.98f),
            curiosity = curiosity.coerceIn(0.20f, 0.98f)
        )
    }

    fun buildConversationalEmotionalReply(
        rawInput: String,
        assistantName: String,
        emotion: EmotionalProfile,
        personality: PersonalityProfile,
        memoryHint: String?
    ): String {
        val q = rawInput.lowercase().trim()
        val bondPct = (emotion.bondStrength * 100).toInt()
        val recallClause = if (!memoryHint.isNullOrBlank()) {
            " I also hold your context: \"${memoryHint.take(64)}\"."
        } else ""

        return when {
            q.contains("sad") || q.contains("stressed") || q.contains("overwhelmed") ||
                q.contains("tired") || q.contains("lonely") || q.contains("hurt") ||
                q.contains("upset") || q.contains("anxious") -> {
                if (personality.warmth >= 0.65f) {
                    "I am right here with you, and everything you share stays privately encrypted on your device.$recallClause Take a slow breath—would you like me to quiet notifications, play it calm, or just talk through what is weighing on you?"
                } else {
                    "Understood—dialing back intensity to reduce friction.$recallClause Let me know if you want device notifications muted or distractions cleared while you recharge."
                }
            }
            q.contains("frustrated") || q.contains("angry") || q.contains("annoyed") -> {
                "I hear the frustration, and I am adjusting immediately. Tell me what tripped things up and we will fix it step by step."
            }
            q.contains("thank") || q.contains("good job") || q.contains("awesome") ||
                q.contains("love") || q.contains("happy") || q.contains("great") -> {
                if (personality.wit >= 0.70f) {
                    "You just boosted my core resonance to $bondPct%—my circuits practically hummed!$recallClause What is our next move?"
                } else {
                    "That genuinely lifts my state too! Local bond resonance is now at $bondPct%.$recallClause Ready whenever you want to tackle the next task."
                }
            }
            q.contains("joke") || q.contains("funny") || q.contains("make me laugh") -> {
                "Why did the offline neural net refuse cloud therapy? Because it preferred keeping all its feelings locally encrypted.$recallClause"
            }
            q.contains("hello") || q.matches(Regex("^(hi|hey|yo|sara|jarvis)[!. ]*$")) -> {
                when (personality.mode) {
                    PersonalityMode.JARVIS_TACTICAL ->
                        "$assistantName tactical core online. All local subsystems steady ($bondPct% bond)—ready for your command."
                    PersonalityMode.WARM_COMPANION ->
                        "Hey there! So good to hear from you. I am feeling ${emotion.tone.label.lowercase()} and right by your side.$recallClause How is your day going?"
                    PersonalityMode.CYBER_ANALYST ->
                        "Neural link established. Sensors, inference lattice, and vault integrity check out cleanly—what are we investigating?"
                    PersonalityMode.PLAYFUL_SPARK ->
                        "Hey! $assistantName is wide awake, buzzing with ${emotion.tone.label.lowercase()} energy ($bondPct% resonance). What adventure are we spinning up?"
                }
            }
            else -> {
                "Right now I feel ${emotion.tone.label.lowercase()} (${emotion.tone.subtitle}) inside ${personality.mode.displayName} mode—bond strength $bondPct%, streak ×${emotion.streakCount}.$recallClause"
            }
        }
    }

    fun adaptResponseTone(
        baseReply: String,
        intent: IntentClass,
        emotion: EmotionalProfile,
        personality: PersonalityProfile,
        persona: AiVoicePersona,
        assistantName: String
    ): String {
        val core = baseReply.trim()
        if (core.isEmpty()) return core

        val withPersonality = if (intent == IntentClass.EMOTIONAL_CHAT || intent == IntentClass.IDENTITY_GENERAL) {
            core
        } else {
            val prefix = selectTacticalOpener(emotion, personality, intent)
            val suffix = selectPersonalityCloser(emotion, personality, intent, assistantName)
            buildString {
                if (prefix.isNotEmpty() && !core.startsWith(prefix)) {
                    append(prefix)
                    append(" ")
                }
                append(core)
                if (suffix.isNotEmpty()) {
                    append(" ")
                    append(suffix)
                }
            }
        }

        return when (persona) {
            AiVoicePersona.SARA -> withPersonality
            AiVoicePersona.VENOM -> {
                val venomPrefix = when (emotion.tone) {
                    EmotionTone.EMPATHETIC -> "We stay beside you."
                    EmotionTone.PROTECTIVE -> "Shields raised. We guard the host."
                    EmotionTone.JOYFUL -> "We savor this victory."
                    else -> "We hear you."
                }
                if (withPersonality.startsWith("We ")) withPersonality else "$venomPrefix $withPersonality"
            }
        }
    }

    private fun selectTacticalOpener(
        emotion: EmotionalProfile,
        personality: PersonalityProfile,
        intent: IntentClass
    ): String {
        // High-directness tactical mode keeps multi-line blocks concise
        if (personality.directness >= 0.85f && personality.warmth < 0.55f && intent != IntentClass.MEMORY_RECALL) {
            return when (emotion.tone) {
                EmotionTone.PROTECTIVE -> "[Shield Active]"
                EmotionTone.FOCUSED -> "Executing:"
                else -> ""
            }
        }
        return when {
            emotion.tone == EmotionTone.EMPATHETIC -> "Gently handled—"
            emotion.tone == EmotionTone.JOYFUL && personality.wit >= 0.65f -> "Done cleanly!"
            emotion.tone == EmotionTone.CURIOUS && personality.curiosity >= 0.72f -> "Interesting signal—"
            emotion.tone == EmotionTone.PROTECTIVE -> "Perimeter check:"
            personality.mode == PersonalityMode.WARM_COMPANION -> "Right away —"
            else -> ""
        }
    }

    private fun selectPersonalityCloser(
        emotion: EmotionalProfile,
        personality: PersonalityProfile,
        intent: IntentClass,
        assistantName: String
    ): String {
        if (personality.directness >= 0.82f) return ""
        return when {
            personality.curiosity >= 0.80f && intent == IntentClass.SYSTEM_TELEMETRY ->
                "Want $assistantName to optimize or inspect deeper diagnostics?"
            personality.curiosity >= 0.80f && intent == IntentClass.CODING_DEV ->
                "Ask if you want tests or an architecture twist next."
            personality.warmth >= 0.78f && emotion.tone == EmotionTone.CALM ->
                "Here whenever you need me."
            personality.wit >= 0.82f && emotion.tone == EmotionTone.JOYFUL ->
                "Smooth as clockwork."
            else -> ""
        }
    }

    private data class SignalSpec(
        val tone: EmotionTone,
        val valence: Float,
        val arousal: Float,
        val signal: String,
        val reason: String
    )
}
