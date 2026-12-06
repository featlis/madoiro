package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.PI
import kotlin.math.sin

/**
 * Light-wave progress indicator (replaces spinning circular loaders).
 * Draws two undulating gradient waves with light particles converging toward the center.
 */
@Composable
fun LightWaveLoader(
    palette: ResolvedScenePalette,
    allowInfiniteAnimations: Boolean,
    modifier: Modifier = Modifier,
) {
    val waveColors = remember(palette.horizonRibbonColorsArgb) {
        palette.horizonRibbonColorsArgb.map { Color(it) }
    }

    if (!allowInfiniteAnimations) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                    .background(Brush.horizontalGradient(waveColors)),
            )
            Text(
                text = "検索中",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Normal,
                color = Color(palette.secondaryInkArgb),
            )
        }
        return
    }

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
    val safePhase = remember(phaseState) { phaseState }
    val safeParticle = remember(particleState) { particleState }
    val particleColor = Color(palette.accentArgb)
    val secondaryParticle = Color(palette.orbPrimaryArgb)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.5f
        val phase = safePhase.value
        val pProgress = safeParticle.value

        val wave1 = Path()
        val wave2 = Path()
        val steps = 36
        for (i in 0..steps) {
            val fraction = i.toFloat() / steps.toFloat()
            val x = w * fraction
            val envelope = sin(fraction * PI).toFloat()
            val y1 = centerY + sin(fraction * 4f * PI.toFloat() + phase) * (h * 0.24f) * envelope
            val y2 = centerY + sin(fraction * 3.2f * PI.toFloat() - phase * 1.15f) * (h * 0.18f) * envelope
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
            brush = Brush.horizontalGradient(waveColors.map { it.copy(alpha = 0.85f) }),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = wave2,
            brush = Brush.horizontalGradient(waveColors.reversed().map { it.copy(alpha = 0.55f) }),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )

        // 8 particles (4 per side) gently converging toward center
        val countPerSide = 4
        for (idx in 0 until countPerSide) {
            val offset = (pProgress + idx / countPerSide.toFloat()) % 1f
            val alpha = sin(offset * PI).toFloat().coerceIn(0f, 1f) * 0.85f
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
