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
import androidx.compose.ui.graphics.BlendMode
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

    val primaryHaloColor = Color(palette.orbPrimaryArgb)
    val secondaryHaloColor = Color(palette.orbSecondaryArgb)
    val primaryCoreColor = Color(palette.orbPrimaryCoreArgb)
    val secondaryCoreColor = Color(palette.orbSecondaryCoreArgb)
    val spectrumColors = remember(palette.lightSpectrumArgb) {
        palette.lightSpectrumArgb.map { Color(it) }
    }
    val horizonHaloColor = spectrumColors.getOrElse(2) { primaryHaloColor }
    val seaAccentHaloColor = spectrumColors.lastOrNull() ?: secondaryHaloColor
    val horizonCoreColor = Color(palette.lightPathCoreArgb)
    val clockAlpha = palette.orbClockMaxAlpha * nonAmbientLightAlpha
    val seaAlpha = palette.orbSeaMaxAlpha * nonAmbientLightAlpha
    val haloScale = palette.glowHaloScale
    val coreBoost = palette.glowCoreBoost
    val orbBlendMode = if (palette.isLight) BlendMode.SrcOver else BlendMode.Screen

    // Draw-phase 2-layer Core+Halo radial gradients (no full-screen blur buffers).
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

        // Orb 1: Upper sky / clock zone (bounded by ContrastGuard orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val c1 = Offset(
                x = w * (0.28f + 0.19f * cos(p1)),
                y = h * (0.18f + 0.12f * sin(p1)),
            )
            val r1 = baseDim * 0.44f * haloScale * (1f + 0.09f * sin(p2))
            drawTwoLayerOrb(
                center = c1,
                haloRadius = r1,
                haloColor = primaryHaloColor,
                coreColor = primaryCoreColor,
                haloAlpha = (clockAlpha * 0.62f).coerceIn(0f, 0.90f),
                coreAlpha = (clockAlpha * 0.56f).coerceIn(0f, 0.90f),
                blendMode = orbBlendMode,
            )
        }

        // Orb 2: Mid-upper transition zone (bounded by ContrastGuard orbClockMaxAlpha)
        if (clockAlpha > 0f) {
            val c2 = Offset(
                x = w * (0.72f + 0.21f * sin(p2)),
                y = h * (0.30f + 0.13f * cos(p2)),
            )
            val r2 = baseDim * 0.38f * haloScale * (1f + 0.08f * cos(p1))
            drawTwoLayerOrb(
                center = c2,
                haloRadius = r2,
                haloColor = secondaryHaloColor,
                coreColor = secondaryCoreColor,
                haloAlpha = (clockAlpha * 0.62f).coerceIn(0f, 0.90f),
                coreAlpha = (clockAlpha * 0.56f).coerceIn(0f, 0.90f),
                blendMode = orbBlendMode,
            )
        }

        // Orb 3: Horizon zone (rich 2-layer Core+Halo scaled by LightIntensity)
        if (seaAlpha > 0f) {
            val c3 = Offset(
                x = w * (0.54f + 0.22f * cos(p3)),
                y = h * (0.62f + 0.14f * sin(p3)),
            )
            val r3 = baseDim * 0.48f * haloScale * (1f + 0.09f * sin(p3))
            drawTwoLayerOrb(
                center = c3,
                haloRadius = r3,
                haloColor = horizonHaloColor,
                coreColor = horizonCoreColor,
                haloAlpha = (seaAlpha * 0.72f).coerceIn(0f, 0.92f),
                coreAlpha = (seaAlpha * coreBoost * 0.78f).coerceIn(0f, 0.95f),
                blendMode = orbBlendMode,
            )

            // Orb 4: Lower sea shimmer depth orb
            val c4 = Offset(
                x = w * (0.34f + 0.20f * sin(p4)),
                y = h * (0.78f + 0.13f * cos(p4)),
            )
            val r4 = baseDim * 0.42f * haloScale * (1f + 0.07f * cos(p4))
            drawTwoLayerOrb(
                center = c4,
                haloRadius = r4,
                haloColor = seaAccentHaloColor,
                coreColor = secondaryCoreColor,
                haloAlpha = (seaAlpha * 0.60f).coerceIn(0f, 0.88f),
                coreAlpha = (seaAlpha * coreBoost * 0.65f).coerceIn(0f, 0.90f),
                blendMode = orbBlendMode,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTwoLayerOrb(
    center: Offset,
    haloRadius: Float,
    haloColor: Color,
    coreColor: Color,
    haloAlpha: Float,
    coreAlpha: Float,
    blendMode: BlendMode,
) {
    // Layer 1: Wide diffused bloom halo
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to haloColor.copy(alpha = haloAlpha),
            0.34f to haloColor.copy(alpha = haloAlpha * 0.56f),
            0.66f to haloColor.copy(alpha = haloAlpha * 0.20f),
            1.0f to Color.Transparent,
            center = center,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = center,
        blendMode = blendMode,
    )
    // Layer 2: Luminous hue-shifted core
    val coreRadius = (haloRadius * 0.44f).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to coreColor.copy(alpha = coreAlpha),
            0.40f to coreColor.copy(alpha = coreAlpha * 0.52f),
            0.78f to coreColor.copy(alpha = coreAlpha * 0.12f),
            1.0f to Color.Transparent,
            center = center,
            radius = coreRadius,
        ),
        radius = coreRadius,
        center = center,
        blendMode = blendMode,
    )
}
