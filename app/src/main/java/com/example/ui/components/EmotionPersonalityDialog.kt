package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.data.PersonalityMode
import com.example.data.PersonalityProfile
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.accentColor

@Composable
fun EmotionPersonalityDialog(
    assistantName: String,
    emotion: EmotionalProfile,
    personality: PersonalityProfile,
    onSelectPersonalityMode: (PersonalityMode) -> Unit,
    onUpdateTraits: (warmth: Float, wit: Float, directness: Float, curiosity: Float) -> Unit,
    onToggleAutoAdapt: (Boolean) -> Unit,
    onPreviewEmotionTone: (EmotionTone) -> Unit,
    onDismiss: () -> Unit
) {
    val activeAccent by animateColorAsState(
        targetValue = emotion.tone.accentColor(),
        animationSpec = tween(durationMillis = 550),
        label = "dialogEmotionAccent"
    )
    val animatedValence by animateFloatAsState(
        targetValue = ((emotion.valence + 1f) / 2f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "dialogValence"
    )
    val animatedArousal by animateFloatAsState(
        targetValue = emotion.arousal.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "dialogArousal"
    )
    val animatedBond by animateFloatAsState(
        targetValue = emotion.bondStrength.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "dialogBond"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.5.dp, activeAccent.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(16.dp)
                .testTag("emotion_personality_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$assistantName Affect & Personality Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = activeAccent
                        )
                        Text(
                            text = "${emotion.tone.label} (${emotion.tone.subtitle}) • Streak ×${emotion.streakCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_personality_dialog")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Live miniature orb + emotional telemetry gauges
                Surface(
                    color = ObsidianVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        NeuralEmotionOrb(
                            emotion = emotion,
                            isListening = false,
                            isSpeaking = false,
                            audioLevel = 0.25f,
                            onClick = {},
                            size = 86.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GaugeRow("Positivity (Valence)", animatedValence, activeAccent)
                            GaugeRow("Energy (Arousal)", animatedArousal, activeAccent)
                            GaugeRow("Bond Resonance", animatedBond, activeAccent)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("Trail:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                emotion.recentTones.takeLast(7).forEach { tone ->
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(tone.accentColor())
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Emotional State Selector / Preview
                Text(
                    text = "Emotional Core State (Tap to Shift Mood)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmotionTone.entries.forEach { tone ->
                        val toneColor = tone.accentColor()
                        val selected = emotion.tone == tone
                        FilterChip(
                            selected = selected,
                            onClick = { onPreviewEmotionTone(tone) },
                            label = {
                                Text(tone.label, style = MaterialTheme.typography.labelSmall)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = toneColor.copy(alpha = 0.20f),
                                selectedLabelColor = toneColor,
                                containerColor = ObsidianElevated,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("emotion_chip_${tone.name.lowercase()}")
                        )
                    }
                }

                // Personality Archetypes
                Text(
                    text = "Personality Archetype",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PersonalityMode.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { mode ->
                                val selected = personality.mode == mode
                                Surface(
                                    color = if (selected) activeAccent.copy(alpha = 0.14f) else ObsidianElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) activeAccent else ObsidianBorder
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { onSelectPersonalityMode(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("personality_mode_${mode.name.lowercase()}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = mode.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) activeAccent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.tagline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Auto-Adapt Switch
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = activeAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Adapt Personality",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Organically tunes Warmth, Wit, Directness & Curiosity as you talk",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = personality.autoAdaptEnabled,
                            onCheckedChange = onToggleAutoAdapt,
                            modifier = Modifier.testTag("personality_autoadapt_switch")
                        )
                    }
                }

                // Trait Sliders
                TraitSliderRow(
                    label = "Warmth",
                    value = personality.warmth,
                    accent = activeAccent,
                    onValueChange = { w ->
                        onUpdateTraits(w, personality.wit, personality.directness, personality.curiosity)
                    }
                )
                TraitSliderRow(
                    label = "Wit & Spark",
                    value = personality.wit,
                    accent = activeAccent,
                    onValueChange = { wit ->
                        onUpdateTraits(personality.warmth, wit, personality.directness, personality.curiosity)
                    }
                )
                TraitSliderRow(
                    label = "Directness",
                    value = personality.directness,
                    accent = activeAccent,
                    onValueChange = { dir ->
                        onUpdateTraits(personality.warmth, personality.wit, dir, personality.curiosity)
                    }
                )
                TraitSliderRow(
                    label = "Curiosity",
                    value = personality.curiosity,
                    accent = activeAccent,
                    onValueChange = { cur ->
                        onUpdateTraits(personality.warmth, personality.wit, personality.directness, cur)
                    }
                )

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().testTag("confirm_personality_dialog")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun GaugeRow(
    label: String,
    progress: Float,
    accent: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
        }
        LinearProgressIndicator(
            progress = { progress },
            color = accent,
            trackColor = ObsidianElevated,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
private fun TraitSliderRow(
    label: String,
    value: Float,
    accent: androidx.compose.ui.graphics.Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.1f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = ObsidianElevated
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
