package jp.featlis.madoiro.ui.light

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.LightMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DriftingLightOrbs(
    palette: ResolvedScenePalette,
    allowInfiniteAnimations: Boolean,
    nonAmbientLightAlpha: Float,
    modifier: Modifier = Modifier,
) {
    if (palette.lightMotion == LightMotion.OFF || nonAmbientLightAlpha <= 0.001f) {
        return
    }

    val shouldAnimate = palette.lightMotion == LightMotion.DRIFT && allowInfiniteAnimations
    val phase1: State<Float>
    val phase2: State<Float>
    val phase3: State<Float>

    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "madoiro_light_orbs")
        phase1 = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 13_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb1_phase",
        )
        phase2 = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 17_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb2_phase",
        )
        phase3 = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb3_phase",
        )
    } else {
        phase1 = remember { mutableFloatStateOf(0.8f) }
        phase2 = remember { mutableFloatStateOf(2.4f) }
        phase3 = remember { mutableFloatStateOf(4.1f) }
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(radius = 24.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        Modifier
    }

    val primaryColor = Color(palette.orbPrimaryArgb)
    val secondaryColor = Color(palette.orbSecondaryArgb)
    val clockAlpha = palette.orbClockMaxAlpha * nonAmbientLightAlpha
    val seaAlpha = palette.orbSeaMaxAlpha * nonAmbientLightAlpha

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(blurModifier),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Orb 1: Upper sky / clock zone (strictly clamped to orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val p1 = phase1.value
            val c1 = Offset(
                x = w * (0.28f + 0.06f * cos(p1)),
                y = h * (0.18f + 0.04f * sin(p1)),
            )
            val r1 = minOf(w, h) * 0.42f
            drawSoftOrb(c1, r1, primaryColor, clockAlpha)
        }

        // Orb 2: Mid-upper transition zone (strictly clamped to orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val p2 = phase2.value
            val c2 = Offset(
                x = w * (0.76f + 0.07f * sin(p2)),
                y = h * (0.31f + 0.05f * cos(p2)),
            )
            val r2 = minOf(w, h) * 0.36f
            drawSoftOrb(c2, r2, secondaryColor, clockAlpha)
        }

        // Orb 3: Lower horizon / sea zone (up to 0.20 * intensity.scale)
        if (seaAlpha > 0f) {
            val p3 = phase3.value
            val c3 = Offset(
                x = w * (0.56f + 0.08f * cos(p3)),
                y = h * (0.64f + 0.06f * sin(p3)),
            )
            val r3 = minOf(w, h) * 0.48f
            drawSoftOrb(c3, r3, primaryColor, seaAlpha)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoftOrb(
    center: Offset,
    radius: Float,
    color: Color,
    peakAlpha: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to color.copy(alpha = peakAlpha),
            0.35f to color.copy(alpha = peakAlpha * 0.58f),
            0.70f to color.copy(alpha = peakAlpha * 0.16f),
            1.0f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
