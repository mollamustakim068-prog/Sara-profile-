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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.ui.theme.accentColor
import com.example.ui.theme.secondaryAuraColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fluid J.A.R.V.I.S. Holographic Arc Reactor & Adaptive Emotion Core.
 * Morphs its color spectrum, pulse rhythm, harmonic wave geometry, protective/curious
 * perimeter rings, and orbital velocity smoothly in real time based on Sara AI's mood.
 */
@Composable
fun NeuralEmotionOrb(
    emotion: EmotionalProfile,
    isListening: Boolean,
    isSpeaking: Boolean,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val accentColor by animateColorAsState(
        targetValue = emotion.tone.accentColor(),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "jarvisAccent"
    )
    val secondaryAura by animateColorAsState(
        targetValue = emotion.tone.secondaryAuraColor(),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "jarvisSecondaryAura"
    )
    val levelBoost by animateFloatAsState(
        targetValue = when {
            isListening -> 0.30f + audioLevel * 0.70f
            isSpeaking -> 0.56f
            else -> 0.12f + emotion.arousal * 0.16f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 300f),
        label = "jarvisLevel"
    )
    val animatedTurbulence by animateFloatAsState(
        targetValue = emotion.tone.waveTurbulence,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 220f),
        label = "jarvisTurbulence"
    )

    val speedFactor = emotion.tone.orbitSpeedMultiplier * (if (isListening || isSpeaking) 1.55f else 1f)
    val transition = rememberInfiniteTransition(label = "jarvisMotion")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (10500 / speedFactor).toInt().coerceIn(3200, 14000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisOuterAngle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (7400 / speedFactor).toInt().coerceIn(2400, 10000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisInnerAngle"
    )
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 1800 else 3600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisPhase"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = emotion.tone.pulsePeriodMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvisBreathe"
    )
    val rippleProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = emotion.tone.pulsePeriodMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisRipple"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("neural_emotion_orb")
            .semantics {
                contentDescription = "Sara AI emotional core feeling ${emotion.tone.label}. Tap to toggle voice command."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = accentColor),
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension * 0.34f * breathe

            // 1. Multi-stop fluid emotional reactor aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.42f + levelBoost * 0.22f),
                        secondaryAura.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.60f
                ),
                radius = baseRadius * 1.60f,
                center = center
            )

            // 1b. Expanding emotional pulse halo (strongest in Empathetic, Calm, and Joyful states)
            val rippleRadius = baseRadius * (0.72f + rippleProgress * 0.80f)
            val rippleAlpha = ((1f - rippleProgress) * (0.35f + levelBoost * 0.25f)).coerceIn(0f, 0.55f)
            drawCircle(
                color = secondaryAura.copy(alpha = rippleAlpha),
                radius = rippleRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // 2. Outer HUD 36-tick holographic calibration ring
            val tickInner = baseRadius * 1.32f
            val tickOuter = baseRadius * 1.41f
            for (t in 0 until 36) {
                val deg = t * 10f + outerAngle * 0.25f
                val rad = deg * (PI.toFloat() / 180f)
                val major = t % 3 == 0
                val rEnd = if (major) tickOuter * 1.04f else tickOuter
                drawLine(
                    color = accentColor.copy(alpha = if (major) 0.78f else 0.28f),
                    start = Offset(center.x + cos(rad) * tickInner, center.y + sin(rad) * tickInner),
                    end = Offset(center.x + cos(rad) * rEnd, center.y + sin(rad) * rEnd),
                    strokeWidth = if (major) 1.9.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Emotion-morphing perimeter geometry
            val quadRadius = baseRadius * 1.21f
            val quadTopLeft = Offset(center.x - quadRadius, center.y - quadRadius)
            val quadSize = Size(quadRadius * 2f, quadRadius * 2f)
            when (emotion.tone) {
                EmotionTone.PROTECTIVE -> {
                    // 6 Heavy Shield Segments
                    for (s in 0 until 6) {
                        drawArc(
                            color = if (s % 2 == 0) accentColor.copy(alpha = 0.92f) else secondaryAura.copy(alpha = 0.75f),
                            startAngle = outerAngle + s * 60f,
                            sweepAngle = 42f,
                            useCenter = false,
                            topLeft = quadTopLeft,
                            size = quadSize,
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                EmotionTone.CURIOUS -> {
                    // Tilted orbital inquiry brackets
                    for (q in 0 until 3) {
                        drawArc(
                            color = if (q == 0) secondaryAura.copy(alpha = 0.9f) else accentColor.copy(alpha = 0.8f),
                            startAngle = outerAngle * 1.15f + q * 120f,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = quadTopLeft,
                            size = quadSize,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                else -> {
                    // 4 Balanced holographic arcs
                    for (q in 0 until 4) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.85f),
                            startAngle = outerAngle + q * 90f,
                            sweepAngle = if (emotion.tone == EmotionTone.FOCUSED) 38f else 54f,
                            useCenter = false,
                            topLeft = quadTopLeft,
                            size = quadSize,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 4. Counter-rotating segmented telemetry coils
            val segRadius = baseRadius * 0.96f
            val segTopLeft = Offset(center.x - segRadius, center.y - segRadius)
            val segSize = Size(segRadius * 2f, segRadius * 2f)
            for (s in 0 until 8) {
                drawArc(
                    color = if (s % 2 == 0) accentColor.copy(alpha = 0.75f) else secondaryAura.copy(alpha = 0.58f),
                    startAngle = innerAngle + s * 45f,
                    sweepAngle = 24f,
                    useCenter = false,
                    topLeft = segTopLeft,
                    size = segSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 5. Emotion-modulated harmonic acoustic waveform ring
            val wavePath = Path()
            val segments = 96
            val harmonicFreqA = when (emotion.tone) {
                EmotionTone.JOYFUL -> 8f
                EmotionTone.CURIOUS -> 5f
                EmotionTone.EMPATHETIC -> 3f
                EmotionTone.PROTECTIVE -> 6f
                else -> 4f
            }
            val amplitude = baseRadius * (0.04f + levelBoost * 0.16f) * (0.7f + animatedTurbulence * 0.7f)
            for (i in 0..segments) {
                val theta = (i.toFloat() / segments) * (2f * PI.toFloat())
                val harmonic = sin(theta * harmonicFreqA + phase * 2f) * 0.62f +
                    cos(theta * (harmonicFreqA * 0.5f) - phase) * 0.38f
                val r = baseRadius * 0.78f + harmonic * amplitude
                val x = center.x + cos(theta) * r
                val y = center.y + sin(theta) * r
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            wavePath.close()
            drawPath(
                path = wavePath,
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor, secondaryAura, accentColor),
                    center = center
                ),
                style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
            )

            // 6. Luminous Reactor Core & Geometric Heart
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f),
                        accentColor.copy(alpha = 0.92f),
                        secondaryAura.copy(alpha = 0.24f)
                    ),
                    center = center,
                    radius = baseRadius * 0.50f
                ),
                radius = baseRadius * 0.50f,
                center = center
            )

            val sides = when (emotion.tone) {
                EmotionTone.PROTECTIVE -> 6
                EmotionTone.FOCUSED -> 4
                EmotionTone.JOYFUL -> 5
                else -> 3
            }
            val corePolyRadius = baseRadius * 0.33f
            val polyPath = Path()
            for (v in 0 until sides) {
                val a = (innerAngle * 0.5f + 90f + v * (360f / sides)) * (PI.toFloat() / 180f)
                val vx = center.x + cos(a) * corePolyRadius
                val vy = center.y + sin(a) * corePolyRadius
                if (v == 0) polyPath.moveTo(vx, vy) else polyPath.lineTo(vx, vy)
            }
            polyPath.close()
            drawPath(
                path = polyPath,
                color = Color.White.copy(alpha = 0.90f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // 7. Orbiting synaptic emotion nodes
            val nodeCount = if (emotion.tone == EmotionTone.JOYFUL || emotion.tone == EmotionTone.CURIOUS) 8 else 6
            for (node in 0 until nodeCount) {
                val angle = phase + node * (2f * PI.toFloat() / nodeCount)
                val orbitR = baseRadius * (1.08f + 0.04f * sin(phase + node))
                val nx = center.x + cos(angle) * orbitR
                val ny = center.y + sin(angle) * orbitR
                drawCircle(
                    color = when (node % 3) {
                        0 -> accentColor
                        1 -> secondaryAura
                        else -> Color.White.copy(alpha = 0.85f)
                    },
                    radius = (2.2f + levelBoost * 2.2f).dp.toPx(),
                    center = Offset(nx, ny)
                )
            }
        }
    }
}
