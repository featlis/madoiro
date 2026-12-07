package jp.featlis.madoiro.ui.light

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a rounded border whose luminous highlight gently flows around the perimeter.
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
    val loopedColors = safeColors + safeColors.first()
    val cornerPx = cornerRadius.toPx()
    val strokePx = strokeWidth.toPx()
    val staticBrush = Brush.horizontalGradient(safeColors)
    val baseRadius = CornerRadius(cornerPx, cornerPx)
    val strokeStyle = Stroke(width = strokePx)

    onDrawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@onDrawWithContent

        drawRoundRect(
            brush = staticBrush,
            cornerRadius = baseRadius,
            style = strokeStyle,
        )

        if (isAnimated && alpha > 0.01f) {
            val phase = ((phaseProvider() % 1f) + 1f) % 1f
            val angle = phase * 2f * PI.toFloat()
            val travelX = w * (0.5f + 0.58f * cos(angle))
            val travelY = h * (0.5f + 0.58f * sin(angle))
            val span = w * 0.55f
            val flowingBrush = Brush.linearGradient(
                colors = loopedColors,
                start = Offset(travelX - span, travelY - h * 0.8f),
                end = Offset(travelX + span, travelY + h * 0.8f),
            )
            drawRoundRect(
                brush = flowingBrush,
                cornerRadius = baseRadius,
                style = strokeStyle,
            )
        }
    }
}
