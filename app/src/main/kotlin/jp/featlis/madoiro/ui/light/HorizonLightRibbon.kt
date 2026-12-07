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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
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
    val glowWidthDp = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 4.dp
        LightIntensity.MEDIUM -> 8.dp
        LightIntensity.STRONG -> 14.dp
    }
    val glowBaseAlpha = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 0.24f
        LightIntensity.MEDIUM -> 0.50f
        LightIntensity.STRONG -> 0.85f
    }
    val normalAlpha = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 0.72f
        LightIntensity.MEDIUM -> 0.94f
        LightIntensity.STRONG -> 1.0f
    }
    val precomputedGlowColors = remember(ribbonColors, glowBaseAlpha, normalAlpha, isAmbient) {
        val a = if (isAmbient) 0.58f else (glowBaseAlpha * normalAlpha).coerceIn(0f, 0.92f)
        ribbonColors.map { it.copy(alpha = a) }
    }
    val precomputedCoreColors = remember(ribbonColors, normalAlpha, isAmbient) {
        val a = if (isAmbient) 0.88f else (0.94f * normalAlpha).coerceIn(0f, 1f)
        ribbonColors.map { it.copy(alpha = a) }
    }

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

        if (isAmbient) {
            val breath = ambientBreathProvider().coerceIn(0f, 1f)
            val breathGlowAlpha = 0.42f + 0.53f * breath
            val breathCoreAlpha = 0.65f + 0.35f * breath
            val breathWidth = (4.dp + 7.dp * breath).toPx()
            val haloScale = 0.85f + 0.43f * breath

            drawLine(
                brush = Brush.horizontalGradient(ribbonColors.map { it.copy(alpha = breathGlowAlpha * glowBaseAlpha / 0.50f) }),
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = breathWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.horizontalGradient(ribbonColors.map { it.copy(alpha = breathCoreAlpha) }),
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )

            val dotGlowAlpha = (0.45f + 0.45f * breath).coerceIn(0f, 0.95f)
            val haloRadius = ((9.dp + (dotProximity * 4f).dp) * haloScale).toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color.White.copy(alpha = dotGlowAlpha * 0.85f),
                    0.45f to dotColor.copy(alpha = dotGlowAlpha * 0.55f),
                    1.0f to Color.Transparent,
                    center = Offset(dotX, centerY),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(dotX, centerY),
            )
            drawCircle(
                color = Color.White.copy(alpha = breathCoreAlpha),
                radius = (3.0f + 0.6f * breath).dp.toPx(),
                center = Offset(dotX, centerY),
            )
            return@Canvas
        }

        // Normal mode diffused glow band + sharp core ribbon
        drawLine(
            brush = Brush.horizontalGradient(precomputedGlowColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = glowWidthDp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            brush = Brush.horizontalGradient(precomputedCoreColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val shimmerPhase = if (shouldFlowShimmer) {
            ((shimmerPhaseProvider() % 1f) + 1f) % 1f
        } else {
            0.35f
        }

        if (shouldFlowShimmer) {
            val shimmerCenter = w * shimmerPhase
            val shimmerHalfW = w * 0.18f
            val shimmerAlpha = (0.35f * palette.lightIntensity.scale).coerceIn(0.14f, 0.72f)
            drawLine(
                brush = Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.5f to Color.White.copy(alpha = shimmerAlpha),
                    1.0f to Color.Transparent,
                    startX = shimmerCenter - shimmerHalfW,
                    endX = shimmerCenter + shimmerHalfW,
                ),
                start = Offset((shimmerCenter - shimmerHalfW).coerceAtLeast(0f), centerY),
                end = Offset((shimmerCenter + shimmerHalfW).coerceAtMost(w), centerY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Sun Dot (日の点) + diffused luminous tail
        val tailLength = (dotX - w * 0.02f).coerceAtLeast(24.dp.toPx()).coerceAtMost(w * 0.28f)
        val tailStartX = (dotX - tailLength).coerceAtLeast(0f)
        val dotPulse = if (shouldFlowShimmer) {
            0.88f + 0.16f * sin(shimmerPhase * 2f * PI.toFloat())
        } else {
            1f
        }
        val dotGlowAlpha = ((0.38f + dotProximity * 0.42f) * normalAlpha * dotPulse).coerceIn(0f, 0.95f)

        drawLine(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.65f to dotColor.copy(alpha = dotGlowAlpha * 0.45f),
                1.0f to dotColor.copy(alpha = dotGlowAlpha),
                startX = tailStartX,
                endX = dotX,
            ),
            start = Offset(tailStartX, centerY),
            end = Offset(dotX, centerY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val haloRadius = (9.dp + (dotProximity * 4f).dp).toPx() * dotPulse
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = dotGlowAlpha * 0.85f),
                0.45f to dotColor.copy(alpha = dotGlowAlpha * 0.55f),
                1.0f to Color.Transparent,
                center = Offset(dotX, centerY),
                radius = haloRadius,
            ),
            radius = haloRadius,
            center = Offset(dotX, centerY),
        )

        drawCircle(
            color = Color.White.copy(alpha = normalAlpha),
            radius = 3.2.dp.toPx(),
            center = Offset(dotX, centerY),
        )
    }
}
