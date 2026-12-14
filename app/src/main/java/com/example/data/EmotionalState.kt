package com.example.data

import kotlin.math.abs

enum class EmotionTone(
    val label: String,
    val subtitle: String,
    val pitchMultiplier: Float,
    val speechRate: Float,
    val pulsePeriodMs: Int,
    val orbitSpeedMultiplier: Float,
    val waveTurbulence: Float
) {
    CALM(
        label = "Calm",
        subtitle = "Serene & privacy-anchored",
        pitchMultiplier = 1.0f,
        speechRate = 0.96f,
        pulsePeriodMs = 2600,
        orbitSpeedMultiplier = 0.75f,
        waveTurbulence = 0.35f
    ),
    CURIOUS(
        label = "Curious",
        subtitle = "Analytical & exploring",
        pitchMultiplier = 1.08f,
        speechRate = 1.04f,
        pulsePeriodMs = 1750,
        orbitSpeedMultiplier = 1.25f,
        waveTurbulence = 0.65f
    ),
    FOCUSED(
        label = "Focused",
        subtitle = "Locked on execution",
        pitchMultiplier = 0.95f,
        speechRate = 1.06f,
        pulsePeriodMs = 1900,
        orbitSpeedMultiplier = 1.15f,
        waveTurbulence = 0.45f
    ),
    EMPATHETIC(
        label = "Empathetic",
        subtitle = "Warm & attentive to you",
        pitchMultiplier = 0.92f,
        speechRate = 0.88f,
        pulsePeriodMs = 2100,
        orbitSpeedMultiplier = 0.65f,
        waveTurbulence = 0.30f
    ),
    JOYFUL(
        label = "Joyful",
        subtitle = "Energized & resonant",
        pitchMultiplier = 1.12f,
        speechRate = 1.05f,
        pulsePeriodMs = 1350,
        orbitSpeedMultiplier = 1.45f,
        waveTurbulence = 0.85f
    ),
    PROTECTIVE(
        label = "Protective",
        subtitle = "Shields & lock active",
        pitchMultiplier = 0.90f,
        speechRate = 0.98f,
        pulsePeriodMs = 1550,
        orbitSpeedMultiplier = 1.35f,
        waveTurbulence = 0.55f
    );

    companion object {
        fun fromNameSafe(raw: String?): EmotionTone =
            entries.firstOrNull { it.name == raw } ?: CALM
    }
}

enum class PersonalityMode(
    val displayName: String,
    val tagline: String,
    val defaultWarmth: Float,
    val defaultWit: Float,
    val defaultDirectness: Float,
    val defaultCuriosity: Float
) {
    JARVIS_TACTICAL(
        displayName = "Tactical HUD",
        tagline = "Poised, sharp & mission-first",
        defaultWarmth = 0.48f,
        defaultWit = 0.62f,
        defaultDirectness = 0.88f,
        defaultCuriosity = 0.64f
    ),
    WARM_COMPANION(
        displayName = "Warm Companion",
        tagline = "Gentle, encouraging & deeply attentive",
        defaultWarmth = 0.92f,
        defaultWit = 0.42f,
        defaultDirectness = 0.45f,
        defaultCuriosity = 0.70f
    ),
    CYBER_ANALYST(
        displayName = "Cyber Analyst",
        tagline = "Systems-deep, inquisitive & forensic",
        defaultWarmth = 0.36f,
        defaultWit = 0.50f,
        defaultDirectness = 0.82f,
        defaultCuriosity = 0.95f
    ),
    PLAYFUL_SPARK(
        displayName = "Playful Spark",
        tagline = "Upbeat, clever & creatively resonant",
        defaultWarmth = 0.78f,
        defaultWit = 0.90f,
        defaultDirectness = 0.52f,
        defaultCuriosity = 0.80f
    );

    companion object {
        fun fromNameSafe(raw: String?): PersonalityMode =
            entries.firstOrNull { it.name == raw } ?: JARVIS_TACTICAL
    }
}

data class PersonalityProfile(
    val mode: PersonalityMode = PersonalityMode.JARVIS_TACTICAL,
    val warmth: Float = mode.defaultWarmth,
    val wit: Float = mode.defaultWit,
    val directness: Float = mode.defaultDirectness,
    val curiosity: Float = mode.defaultCuriosity,
    val autoAdaptEnabled: Boolean = true
) {
    fun normalized(): PersonalityProfile = copy(
        warmth = warmth.coerceIn(0f, 1f),
        wit = wit.coerceIn(0f, 1f),
        directness = directness.coerceIn(0f, 1f),
        curiosity = curiosity.coerceIn(0f, 1f)
    )
}

data class EmotionalProfile(
    val tone: EmotionTone = EmotionTone.CALM,
    val valence: Float = 0.35f,      // -1.0 (distressed) to +1.0 (elated)
    val arousal: Float = 0.40f,      // 0.0 (still) to 1.0 (high energy)
    val bondStrength: Float = 0.25f, // Grows with meaningful offline interactions
    val streakCount: Int = 1,
    val lastReason: String = "Idle baseline on local neural core",
    val recentTones: List<EmotionTone> = listOf(EmotionTone.CALM)
) {
    val intensity: Float
        get() = ((abs(valence) + arousal) / 2f).coerceIn(0.15f, 1f)
}
