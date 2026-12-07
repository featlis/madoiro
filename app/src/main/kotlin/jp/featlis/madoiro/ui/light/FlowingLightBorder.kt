package jp.featlis.madoiro.ui.light

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a 2-layer rounded border (outer bloom halo + perimeter core with orbiting sharp head & diffusing tail).
 * Uses draw-phase [phaseProvider] reads to avoid recomposition per frame.
 */
fun Modifier.flowingLightBorder(
    colors: List<Color>,
    phaseProvider: () -> Float,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.5.dp,
    alpha: Float = 0.85f,
    isAnimated: Boolean = true,
): Modifier = drawWithCache {
    val safeColors = if (colors.size >= 2) {
        colors.map { it.copy(alpha = (it.alpha * alpha).coerceIn(0f, 1f)) }
    } else {
        listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.5f))
    }
    val headAccent = safeColors.last()
    val cornerPx = cornerRadius.toPx()
    val strokePx = strokeWidth.toPx()
    val bloomStrokePx = strokePx * 3.0f
    val staticBrush = Brush.horizontalGradient(safeColors.map { it.copy(alpha = it.alpha * 0.55f) })
    val outerBloomStaticBrush = Brush.horizontalGradient(safeColors.map { it.copy(alpha = it.alpha * 0.28f) })
    val baseRadius = CornerRadius(cornerPx, cornerPx)
    val coreStyle = Stroke(width = strokePx)
    val bloomStyle = Stroke(width = bloomStrokePx)

    onDrawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@onDrawWithContent

        // Outer ambient bloom
        drawRoundRect(
            brush = outerBloomStaticBrush,
            cornerRadius = baseRadius,
            style = bloomStyle,
        )
        // Base perimeter rim
        drawRoundRect(
            brush = staticBrush,
            cornerRadius = baseRadius,
            style = coreStyle,
        )

        if (isAnimated && alpha > 0.01f) {
            val phase = ((phaseProvider() % 1f) + 1f) % 1f
            val angle = phase * 2f * PI.toFloat()
            val headCenter = Offset(
                x = w * (0.5f + 0.56f * cos(angle)),
                y = h * (0.5f + 0.56f * sin(angle)),
            )
            val tailSpan = maxOf(w * 0.42f, 48.dp.toPx())
            val headRadius = maxOf(w * 0.46f, 56.dp.toPx())

            // Layer 1: Outer radial bloom anchored at orbiting light head
            val bloomBrush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = (alpha * 0.45f).coerceIn(0f, 0.85f)),
                0.36f to headAccent.copy(alpha = (alpha * 0.42f).coerceIn(0f, 0.85f)),
                1.0f to Color.Transparent,
                center = headCenter,
                radius = headRadius,
            )
            drawRoundRect(
                brush = bloomBrush,
                cornerRadius = baseRadius,
                style = bloomStyle,
                blendMode = BlendMode.Screen,
            )

            // Layer 2: Sharp high-luminance head fading along a diffusing tail
            val tailBrush = Brush.linearGradient(
                0.0f to Color.Transparent,
                0.38f to safeColors.first().copy(alpha = (alpha * 0.48f).coerceIn(0f, 0.90f)),
                0.76f to headAccent.copy(alpha = (alpha * 0.90f).coerceIn(0f, 1f)),
                0.92f to Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
                1.0f to Color.Transparent,
                start = Offset(headCenter.x - tailSpan, headCenter.y - h * 0.7f),
                end = Offset(headCenter.x + tailSpan * 0.35f, headCenter.y + h * 0.7f),
            )
            drawRoundRect(
                brush = tailBrush,
                cornerRadius = baseRadius,
                style = coreStyle,
            )
        }
    }
}
