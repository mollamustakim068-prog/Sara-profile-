package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.accentColor
import com.example.ui.theme.secondaryAuraColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed fluid dark-mode background field that continuously breathes, drifts,
 * and morphs its aurora halos and geometric field lines to match Sara AI's active
 * emotional state and arousal level.
 */
@Composable
fun EmotionAtmosphereBackground(
    emotion: EmotionalProfile,
    isProcessing: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryAura by animateColorAsState(
        targetValue = emotion.tone.accentColor(),
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "bgPrimaryAura"
    )
    val secondaryAura by animateColorAsState(
        targetValue = emotion.tone.secondaryAuraColor(),
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "bgSecondaryAura"
    )
    val targetAlpha by animateFloatAsState(
        targetValue = (0.12f + emotion.intensity * 0.14f + if (isProcessing) 0.08f else 0f).coerceIn(0.10f, 0.34f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f),
        label = "bgAuraIntensity"
    )

    val transition = rememberInfiniteTransition(label = "bgFluidDrift")
    val driftPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bgDriftPhase"
    )
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = emotion.tone.pulsePeriodMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bgPulsePhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianVoid)

        val w = size.width
        val h = size.height

        // Primary drifting aurora orb (top-right / upper zone)
        val c1 = Offset(
            x = w * (0.72f + 0.14f * cos(driftPhase)),
            y = h * (0.18f + 0.08f * sin(driftPhase * 1.2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryAura.copy(alpha = targetAlpha * (0.85f + 0.25f * pulsePhase)),
                    primaryAura.copy(alpha = targetAlpha * 0.28f),
                    Color.Transparent
                ),
                center = c1,
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = c1
        )

        // Secondary counter-drifting aurora orb (bottom-left / mid zone)
        val c2 = Offset(
            x = w * (0.24f + 0.15f * sin(driftPhase * 0.8f)),
            y = h * (0.64f + 0.10f * cos(driftPhase))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryAura.copy(alpha = targetAlpha * 0.75f),
                    secondaryAura.copy(alpha = targetAlpha * 0.18f),
                    Color.Transparent
                ),
                center = c2,
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = c2
        )

        // Emotion-tailored ambient backdrop geometry
        when (emotion.tone) {
            EmotionTone.CURIOUS -> {
                // Drifting synaptic constellation dots connected by faint lines
                val nodes = (0 until 5).map { idx ->
                    val a = driftPhase + idx * 1.25f
                    Offset(
                        x = w * (0.18f + idx * 0.16f) + cos(a) * 18.dp.toPx(),
                        y = h * 0.28f + sin(a * 1.3f) * 26.dp.toPx()
                    )
                }
                for (i in 0 until nodes.lastIndex) {
                    drawLine(
                        color = primaryAura.copy(alpha = 0.09f + 0.06f * pulsePhase),
                        start = nodes[i],
                        end = nodes[i + 1],
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                nodes.forEach { n ->
                    drawCircle(
                        color = secondaryAura.copy(alpha = 0.28f),
                        radius = (2.5f + 1.5f * pulsePhase).dp.toPx(),
                        center = n
                    )
                }
            }
            EmotionTone.JOYFUL -> {
                // Rising radiant harmonic horizon waves
                val wave = Path()
                val yBase = h * 0.34f
                val amp = 14.dp.toPx() * (0.7f + pulsePhase * 0.5f)
                for (step in 0..32) {
                    val t = step / 32f
                    val x = t * w
                    val y = yBase + sin(t * 4f * PI.toFloat() + driftPhase * 2f) * amp
                    if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
                }
                drawPath(
                    path = wave,
                    color = primaryAura.copy(alpha = 0.13f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            EmotionTone.PROTECTIVE -> {
                // Crisp subtle perimeter defense sweep arc
                val arcCenter = Offset(w * 0.5f, h * 0.24f)
                val r = w * 0.44f
                drawCircle(
                    color = primaryAura.copy(alpha = 0.08f + 0.05f * pulsePhase),
                    radius = r,
                    center = arcCenter,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
            EmotionTone.EMPATHETIC -> {
                // Soft expanding warm twin-ripple
                val heartCenter = Offset(w * 0.5f, h * 0.26f)
                val r1 = w * (0.20f + 0.18f * pulsePhase)
                val r2 = w * (0.30f + 0.22f * pulsePhase)
                drawCircle(
                    color = primaryAura.copy(alpha = 0.11f * (1f - pulsePhase * 0.6f)),
                    radius = r1,
                    center = heartCenter,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = secondaryAura.copy(alpha = 0.08f * (1f - pulsePhase * 0.5f)),
                    radius = r2,
                    center = heartCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            EmotionTone.FOCUSED -> {
                // Horizontal tactical scan beam
                val scanY = h * (0.14f + 0.18f * pulsePhase)
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, primaryAura.copy(alpha = 0.16f), Color.Transparent)
                    ),
                    start = Offset(0f, scanY),
                    end = Offset(w, scanY),
                    strokeWidth = 1.4.dp.toPx()
                )
            }
            EmotionTone.CALM -> {
                // Gentle tranquil horizon glow line
                val horizonY = h * 0.30f
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryAura.copy(alpha = 0.08f + 0.05f * pulsePhase),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
        }
    }
}
