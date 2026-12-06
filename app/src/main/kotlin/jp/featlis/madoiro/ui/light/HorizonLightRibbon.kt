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
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.LightIntensity

@Composable
fun HorizonLightRibbon(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    allowInfiniteAnimations: Boolean,
    modifier: Modifier = Modifier,
    sunDotFraction: Float = 0.12f,
) {
    val breathAlpha: State<Float> = if (isAmbient && allowInfiniteAnimations) {
        val transition = rememberInfiniteTransition(label = "ambient_horizon_breath")
        transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ambient_breath_alpha",
        )
    } else if (isAmbient) {
        remember { mutableFloatStateOf(0.85f) }
    } else {
        val normalAlpha = when (palette.lightIntensity) {
            LightIntensity.WEAK -> 0.72f
            LightIntensity.MEDIUM -> 0.92f
            LightIntensity.STRONG -> 1.0f
        }
        remember(normalAlpha) { mutableFloatStateOf(normalAlpha) }
    }

    val ribbonColors = palette.horizonRibbonColorsArgb.map { Color(it) }
    val clampedSunFraction = sunDotFraction.coerceIn(0.06f, 0.94f)
    val intensityFactor = palette.lightIntensity.scale

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || ribbonColors.size < 2) return@Canvas

        val centerY = h * 0.5f
        val alphaMultiplier = breathAlpha.value

        val glowColors = ribbonColors.map { it.copy(alpha = (0.34f * intensityFactor * alphaMultiplier).coerceIn(0f, 0.65f)) }
        val coreColors = ribbonColors.map { it.copy(alpha = (0.94f * alphaMultiplier).coerceIn(0f, 1f)) }

        // Soft 6dp diffused glow band
        drawLine(
            brush = Brush.horizontalGradient(glowColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Sharp 1.5dp core ribbon
        drawLine(
            brush = Brush.horizontalGradient(coreColors),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Sun Dot (日の点) + diffused luminous tail
        val dotX = w * clampedSunFraction
        val tailLength = (dotX - w * 0.02f).coerceAtLeast(24.dp.toPx()).coerceAtMost(w * 0.28f)
        val tailStartX = (dotX - tailLength).coerceAtLeast(0f)
        val dotProximity = ((clampedSunFraction - 0.12f) / (0.88f - 0.12f)).coerceIn(0f, 1f)
        val dotGlowAlpha = ((0.38f + dotProximity * 0.42f) * alphaMultiplier).coerceIn(0f, 0.95f)
        val dotColor = ribbonColors.last()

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

        val haloRadius = (9.dp + (dotProximity * 4f).dp).toPx()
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

        // The Sun Dot itself (the ONLY true circle)
        drawCircle(
            color = Color.White.copy(alpha = alphaMultiplier),
            radius = 3.2.dp.toPx(),
            center = Offset(dotX, centerY),
        )
    }
}
