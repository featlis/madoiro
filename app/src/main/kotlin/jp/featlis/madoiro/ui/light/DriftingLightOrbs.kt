package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    phaseProvider: (() -> Float)? = null,
) {
    if (palette.lightMotion == LightMotion.OFF || nonAmbientLightAlpha <= 0.001f) {
        return
    }

    val resolvedPhaseProvider: () -> Float = if (phaseProvider != null) {
        phaseProvider
    } else if (palette.lightMotion == LightMotion.DRIFT && allowInfiniteAnimations) {
        val transition = rememberInfiniteTransition(label = "madoiro_light_orbs_standalone")
        val state = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb_standalone_phase",
        )
        remember(state) { { state.value } }
    } else {
        remember { { 0.14f } }
    }

    val primaryColor = Color(palette.orbPrimaryArgb)
    val secondaryColor = Color(palette.orbSecondaryArgb)
    val spectrumColors = remember(palette.lightSpectrumArgb) {
        palette.lightSpectrumArgb.map { Color(it) }
    }
    val horizonColor = spectrumColors.getOrElse(2) { primaryColor }
    val seaAccentColor = spectrumColors.lastOrNull() ?: secondaryColor
    val clockAlpha = palette.orbClockMaxAlpha * nonAmbientLightAlpha
    val seaAlpha = palette.orbSeaMaxAlpha * nonAmbientLightAlpha

    // Draw-phase multi-stop soft radial gradients (no expensive full-screen blur offscreen buffers).
    Canvas(
        modifier = modifier.fillMaxSize(),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val rawPhase = ((resolvedPhaseProvider() % 1f) + 1f) % 1f
        val p1 = (rawPhase * 2.0 * PI).toFloat()
        val p2 = ((rawPhase * 1.3f + 0.38f) * 2.0 * PI).toFloat()
        val p3 = ((rawPhase * 0.85f + 0.65f) * 2.0 * PI).toFloat()
        val p4 = ((rawPhase * 1.15f + 0.22f) * 2.0 * PI).toFloat()
        val baseDim = minOf(w, h)

        // Orb 1: Upper sky / clock zone (strictly clamped to orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val c1 = Offset(
                x = w * (0.28f + 0.12f * cos(p1)),
                y = h * (0.18f + 0.08f * sin(p1)),
            )
            val r1 = baseDim * 0.44f * (1f + 0.08f * sin(p2))
            drawSoftOrb(c1, r1, primaryColor, clockAlpha)
        }

        // Orb 2: Mid-upper transition zone (strictly clamped to orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val c2 = Offset(
                x = w * (0.76f + 0.14f * sin(p2)),
                y = h * (0.31f + 0.09f * cos(p2)),
            )
            val r2 = baseDim * 0.38f * (1f + 0.07f * cos(p1))
            drawSoftOrb(c2, r2, secondaryColor, clockAlpha)
        }

        // Orb 3: Horizon zone (rich sea-region glow scaled strongly by LightIntensity)
        if (seaAlpha > 0f) {
            val c3 = Offset(
                x = w * (0.56f + 0.16f * cos(p3)),
                y = h * (0.62f + 0.11f * sin(p3)),
            )
            val r3 = baseDim * 0.50f * (1f + 0.08f * sin(p3))
            drawSoftOrb(c3, r3, horizonColor, seaAlpha)

            // Orb 4: Lower sea shimmer depth orb
            val c4 = Offset(
                x = w * (0.32f + 0.13f * sin(p4)),
                y = h * (0.80f + 0.09f * cos(p4)),
            )
            val r4 = baseDim * 0.42f * (1f + 0.06f * cos(p4))
            drawSoftOrb(c4, r4, seaAccentColor, seaAlpha * 0.78f)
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
            0.28f to color.copy(alpha = peakAlpha * 0.65f),
            0.55f to color.copy(alpha = peakAlpha * 0.28f),
            0.80f to color.copy(alpha = peakAlpha * 0.08f),
            1.0f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
