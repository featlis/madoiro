package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.PI
import kotlin.math.sin

/**
 * Light-wave progress indicator (replaces spinning circular loaders).
 * Occupies a constant 24dp height slot; breathes subtly when idle and intensifies while active.
 */
@Composable
fun LightWaveLoader(
    palette: ResolvedScenePalette,
    allowInfiniteAnimations: Boolean,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    externalWavePhaseProvider: (() -> Float)? = null,
    externalParticlePhaseProvider: (() -> Float)? = null,
) {
    val waveColors = remember(palette.horizonRibbonColorsArgb) {
        palette.horizonRibbonColorsArgb.map { Color(it) }
    }

    if (!allowInfiniteAnimations) {
        val barAlpha = if (isActive) 0.90f else 0.35f
        val barBrush = remember(waveColors, barAlpha) {
            Brush.horizontalGradient(waveColors.map { it.copy(alpha = barAlpha) })
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isActive) 4.dp else 2.dp)
                    .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                    .background(barBrush),
            )
        }
        return
    }

    val activityStrength by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = MadoiroMotionEasing),
        label = "wave_loader_activity",
    )

    val safePhaseProvider: () -> Float
    val safeParticleProvider: () -> Float
    if (externalWavePhaseProvider != null && externalParticlePhaseProvider != null) {
        safePhaseProvider = externalWavePhaseProvider
        safeParticleProvider = externalParticlePhaseProvider
    } else {
        val transition = rememberInfiniteTransition(label = "light_wave_loader")
        val phaseState: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_phase",
        )
        val particleState: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "particle_converge",
        )
        safePhaseProvider = remember(phaseState) { { phaseState.value } }
        safeParticleProvider = remember(particleState) { { particleState.value } }
    }

    val wave1 = remember { Path() }
    val wave2 = remember { Path() }
    val wave1BaseBrush = remember(waveColors) {
        Brush.horizontalGradient(waveColors)
    }
    val wave2BaseBrush = remember(waveColors) {
        Brush.horizontalGradient(waveColors.reversed())
    }
    val particleColor = Color(palette.accentArgb)
    val secondaryParticle = Color(palette.orbPrimaryArgb)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.5f
        val phase = safePhaseProvider()
        val pProgress = ((safeParticleProvider() % 1f) + 1f) % 1f
        val strength = activityStrength.coerceIn(0f, 1f)

        val amp1 = (0.08f + 0.20f * strength) * h
        val amp2 = (0.06f + 0.14f * strength) * h
        val alpha1 = 0.42f + 0.48f * strength
        val alpha2 = 0.28f + 0.34f * strength

        wave1.reset()
        wave2.reset()
        val steps = 36
        for (i in 0..steps) {
            val fraction = i.toFloat() / steps.toFloat()
            val x = w * fraction
            val envelope = sin(fraction * PI).toFloat()
            val y1 = centerY + sin(fraction * 4f * PI.toFloat() + phase) * amp1 * envelope
            val y2 = centerY + sin(fraction * 3.2f * PI.toFloat() - phase * 1.15f) * amp2 * envelope
            if (i == 0) {
                wave1.moveTo(x, y1)
                wave2.moveTo(x, y2)
            } else {
                wave1.lineTo(x, y1)
                wave2.lineTo(x, y2)
            }
        }

        drawPath(
            path = wave1,
            brush = wave1BaseBrush,
            alpha = alpha1,
            style = Stroke(width = (1.5f + 0.7f * strength).dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = wave2,
            brush = wave2BaseBrush,
            alpha = alpha2,
            style = Stroke(width = (1.1f + 0.5f * strength).dp.toPx(), cap = StrokeCap.Round),
        )

        if (strength > 0.02f) {
            val countPerSide = 4
            for (idx in 0 until countPerSide) {
                val offset = (pProgress + idx / countPerSide.toFloat()) % 1f
                val alpha = sin(offset * PI).toFloat().coerceIn(0f, 1f) * 0.85f * strength
                val radius = (1.6f + (1f - offset) * 1.4f).dp.toPx()
                val leftX = w * 0.5f * offset
                val rightX = w - w * 0.5f * offset
                val yShift = sin(offset * 2f * PI.toFloat() + idx) * (h * 0.16f)
                val color = if (idx % 2 == 0) particleColor else secondaryParticle
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(leftX, centerY + yShift),
                )
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(rightX, centerY - yShift),
                )
            }
        }
    }
}
