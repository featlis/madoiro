package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.sin

private const val WAVE_TWO_PI = (2.0 * PI).toFloat()
private const val WAVE_PHASE_WRAP = 20f * WAVE_TWO_PI // Exact period for both 1.0x and 1.15x frequencies

/**
 * Light-wave progress indicator (replaces spinning circular loaders).
 * Occupies a constant 24dp height slot; uses continuous phase integration and decays input energy smoothly.
 */
@Composable
fun LightWaveLoader(
    palette: ResolvedScenePalette,
    allowInfiniteAnimations: Boolean,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    inputPulseCounter: Int = 0,
    externalWavePhaseProvider: (() -> Float)? = null,
) {
    val waveColors = remember(palette.horizonRibbonColorsArgb) {
        palette.horizonRibbonColorsArgb.map { Color(it) }
    }

    if (!allowInfiniteAnimations) {
        val barAlpha = if (isActive || inputPulseCounter > 0) 0.85f else 0.35f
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

    val inputEnergy = remember { Animatable(0f) }
    LaunchedEffect(inputPulseCounter) {
        if (inputPulseCounter > 0) {
            inputEnergy.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 140, easing = LinearEasing),
            )
            inputEnergy.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 900, easing = MadoiroMotionEasing),
            )
        }
    }

    var continuousPhaseRad by remember { mutableFloatStateOf(0f) }
    val latestIsActive by rememberUpdatedState(isActive)
    LaunchedEffect(externalWavePhaseProvider) {
        if (externalWavePhaseProvider != null) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((nanos - lastNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                    val speed = 1.6f + inputEnergy.value * 4.2f + if (latestIsActive) 1.4f else 0f
                    continuousPhaseRad = (continuousPhaseRad + dtSec * speed) % WAVE_PHASE_WRAP
                }
                lastNanos = nanos
            }
        }
    }

    val safePhaseProvider: () -> Float = remember(externalWavePhaseProvider) {
        externalWavePhaseProvider ?: { continuousPhaseRad }
    }

    val wave1 = remember { Path() }
    val wave2 = remember { Path() }
    val wave1BaseBrush = remember(waveColors) {
        Brush.horizontalGradient(waveColors)
    }
    val wave2BaseBrush = remember(waveColors) {
        Brush.horizontalGradient(waveColors.reversed())
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.5f
        val phase = safePhaseProvider()
        val strength = maxOf(activityStrength, inputEnergy.value).coerceIn(0f, 1f)

        val amp1 = (0.08f + 0.22f * strength) * h
        val amp2 = (0.05f + 0.15f * strength) * h
        val alpha1 = 0.40f + 0.50f * strength
        val alpha2 = 0.26f + 0.36f * strength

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
    }
}
