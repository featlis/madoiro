package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.OklabColor
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HorizonLightRibbon(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    allowInfiniteAnimations: Boolean,
    modifier: Modifier = Modifier,
    sunDotFraction: Float = 0.12f,
    shimmerPhaseProvider: () -> Float = { 0.35f },
) {
    // Dedicated ambient breath curve (7.2s cycle = 3600ms reverse) mounted ONLY during Ambient.
    val ambientBreathProvider: () -> Float = if (isAmbient && allowInfiniteAnimations) {
        val transition = rememberInfiniteTransition(label = "ambient_horizon_breath")
        val state = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ambient_breath_phase",
        )
        remember(state) { { state.value } }
    } else {
        remember { { 0.7f } }
    }

    val ribbonColors = remember(palette.horizonRibbonColorsArgb) {
        palette.horizonRibbonColorsArgb.map { Color(it) }
    }
    val coreRibbonColors = remember(palette.horizonRibbonColorsArgb, palette.isLight) {
        palette.horizonRibbonColorsArgb.map { argb ->
            Color(OklabColor.liftGlowCore(argb, isLightScene = palette.isLight))
        }
    }
    val glowWidthDp = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 8.dp
        LightIntensity.MEDIUM -> 14.dp
        LightIntensity.STRONG -> 22.dp
    }
    val coreWidthDp = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 1.8.dp
        LightIntensity.MEDIUM -> 2.1.dp
        LightIntensity.STRONG -> 2.5.dp
    }
    val glowBaseAlpha = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 0.48f
        LightIntensity.MEDIUM -> 0.72f
        LightIntensity.STRONG -> 0.94f
    }
    val normalAlpha = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 0.85f
        LightIntensity.MEDIUM -> 0.96f
        LightIntensity.STRONG -> 1.0f
    }
    val precomputedGlowColors = remember(ribbonColors, glowBaseAlpha, normalAlpha, isAmbient) {
        val a = if (isAmbient) 0.74f else (glowBaseAlpha * normalAlpha).coerceIn(0f, 0.96f)
        ribbonColors.map { it.copy(alpha = a) }
    }
    val precomputedCoreColors = remember(coreRibbonColors, normalAlpha, isAmbient) {
        val a = if (isAmbient) 0.94f else (0.98f * normalAlpha).coerceIn(0f, 1f)
        coreRibbonColors.map { it.copy(alpha = a) }
    }
    val ribbonBlend = if (palette.isLight) BlendMode.SrcOver else BlendMode.Screen

    val clampedSunFraction = sunDotFraction.coerceIn(0.06f, 0.94f)
    val shouldFlowShimmer = !isAmbient && allowInfiniteAnimations && palette.lightMotion == LightMotion.DRIFT

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || ribbonColors.size < 2) return@Canvas

        val centerY = h * 0.5f
        val dotX = w * clampedSunFraction
        val dotProximity = ((clampedSunFraction - 0.12f) / (0.88f - 0.12f)).coerceIn(0f, 1f)
        val dotColor = ribbonColors.last()
        val dotCoreColor = coreRibbonColors.last()

        if (isAmbient) {
            val breath = ambientBreathProvider().coerceIn(0f, 1f)
            val breathGlowAlpha = (0.50f + 0.46f * breath).coerceIn(0f, 0.96f)
            val breathCoreAlpha = (0.72f + 0.28f * breath).coerceIn(0f, 1f)
            val breathWidth = (6.dp + 10.dp * breath).toPx()
            val haloScale = 0.95f + 0.55f * breath

            drawLine(
                brush = Brush.horizontalGradient(ribbonColors.map { it.copy(alpha = breathGlowAlpha) }),
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = breathWidth,
                cap = StrokeCap.Round,
                blendMode = ribbonBlend,
            )
            drawLine(
                brush = Brush.horizontalGradient(coreRibbonColors.map { it.copy(alpha = breathCoreAlpha) }),
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = coreWidthDp.toPx(),
                cap = StrokeCap.Round,
            )

            val dotGlowAlpha = (0.52f + 0.44f * breath).coerceIn(0f, 0.96f)
            val haloRadius = ((11.dp + (dotProximity * 5f).dp) * haloScale).toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to dotCoreColor.copy(alpha = dotGlowAlpha * 0.90f),
                    0.45f to dotColor.copy(alpha = dotGlowAlpha * 0.58f),
                    1.0f to Color.Transparent,
                    center = Offset(dotX, centerY),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(dotX, centerY),
                blendMode = ribbonBlend,
            )
            drawCircle(
                color = Color.White.copy(alpha = breathCoreAlpha),
                radius = (3.4f + 0.6f * breath).dp.toPx(),
                center = Offset(dotX, centerY),
            )
            return@Canvas
        }

        // Normal mode 2-layer glow: wide bloom halo + sharp hue-shifted core ribbon
        drawLine(
            brush = Brush.horizontalGradient(precomputedGlowColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = glowWidthDp.toPx(),
            cap = StrokeCap.Round,
            blendMode = ribbonBlend,
        )
        drawLine(
            brush = Brush.horizontalGradient(precomputedCoreColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = coreWidthDp.toPx(),
            cap = StrokeCap.Round,
        )

        val shimmerPhase = if (shouldFlowShimmer) {
            ((shimmerPhaseProvider() % 1f) + 1f) % 1f
        } else {
            0.35f
        }

        if (shouldFlowShimmer) {
            val shimmerHead = w * shimmerPhase
            val tailSpan = w * 0.24f
            val leadSpan = w * 0.045f
            val shimmerStart = (shimmerHead - tailSpan).coerceAtLeast(0f)
            val shimmerEnd = (shimmerHead + leadSpan).coerceAtMost(w)
            val shimmerAlpha = (0.58f * palette.glowCoreBoost).coerceIn(0.32f, 0.95f)
            if (shimmerEnd > shimmerStart) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.45f to dotColor.copy(alpha = shimmerAlpha * 0.42f),
                        0.82f to Color.White.copy(alpha = shimmerAlpha),
                        1.0f to Color.Transparent,
                        startX = shimmerStart,
                        endX = shimmerEnd,
                    ),
                    start = Offset(shimmerStart, centerY),
                    end = Offset(shimmerEnd, centerY),
                    strokeWidth = 3.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    blendMode = ribbonBlend,
                )
            }
        }

        // Sun Dot (日の点): Core + double glow + diffused tail
        val tailLength = (dotX - w * 0.02f).coerceAtLeast(28.dp.toPx()).coerceAtMost(w * 0.34f)
        val tailStartX = (dotX - tailLength).coerceAtLeast(0f)
        val dotPulse = if (shouldFlowShimmer) {
            0.88f + 0.16f * sin(shimmerPhase * 2f * PI.toFloat())
        } else {
            1f
        }
        val dotGlowAlpha = ((0.52f + dotProximity * 0.42f) * normalAlpha * dotPulse).coerceIn(0f, 0.98f)

        drawLine(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.55f to dotColor.copy(alpha = dotGlowAlpha * 0.42f),
                0.88f to dotCoreColor.copy(alpha = dotGlowAlpha * 0.88f),
                1.0f to Color.White.copy(alpha = dotGlowAlpha),
                startX = tailStartX,
                endX = dotX,
            ),
            start = Offset(tailStartX, centerY),
            end = Offset(dotX, centerY),
            strokeWidth = 4.6.dp.toPx(),
            cap = StrokeCap.Round,
            blendMode = ribbonBlend,
        )

        val outerHaloRadius = (12.dp + (dotProximity * 5f).dp).toPx() * palette.glowHaloScale * dotPulse
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to dotCoreColor.copy(alpha = dotGlowAlpha * 0.65f),
                0.50f to dotColor.copy(alpha = dotGlowAlpha * 0.34f),
                1.0f to Color.Transparent,
                center = Offset(dotX, centerY),
                radius = outerHaloRadius,
            ),
            radius = outerHaloRadius,
            center = Offset(dotX, centerY),
            blendMode = ribbonBlend,
        )

        val innerHaloRadius = (6.5.dp + (dotProximity * 2.5f).dp).toPx() * dotPulse
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = dotGlowAlpha * 0.94f),
                0.55f to dotCoreColor.copy(alpha = dotGlowAlpha * 0.65f),
                1.0f to Color.Transparent,
                center = Offset(dotX, centerY),
                radius = innerHaloRadius,
            ),
            radius = innerHaloRadius,
            center = Offset(dotX, centerY),
        )

        drawCircle(
            color = Color.White.copy(alpha = normalAlpha),
            radius = 3.4.dp.toPx(),
            center = Offset(dotX, centerY),
        )
    }
}
